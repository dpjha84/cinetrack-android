package com.example.util

import com.example.data.local.FavoritePersonEntity
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus

object PersonalizationEngine {

    private fun normalizeTitleKey(item: MediaEntity): String {
        val clean = item.title.lowercase().replace(Regex("[^a-z0-9]"), "")
        return "${clean}_${item.mediaType}"
    }

    /** From this many titles the person clearly likes, those say more than genres picked in setup long ago. */
    private const val TITLES_THAT_SHOW_TASTE = 3

    private fun likes(item: MediaEntity): Boolean =
        item.isFavorite || item.userRating >= 4.0f || item.getWatchStatusEnum() == WatchStatus.COMPLETED

    /**
     * [preferredGenres] were picked in setup until 5.8 and can't be changed any more, so they only
     * help until the library shows the person's taste.
     */
    fun extractTopGenres(
        trackedMedia: List<MediaEntity>,
        preferredGenres: Set<String> = emptySet(),
        limit: Int = 4
    ): List<String> {
        if (trackedMedia.isEmpty() && preferredGenres.isEmpty()) return emptyList()
        val counts = mutableMapOf<String, Int>()

        val pickedGenres = if (trackedMedia.count(::likes) >= TITLES_THAT_SHOW_TASTE) emptySet() else preferredGenres
        pickedGenres.forEach { genre ->
            val clean = genre.trim()
            if (clean.isNotBlank()) {
                counts[clean] = (counts[clean] ?: 0) + 4
            }
        }

        trackedMedia.forEach { item ->
            val weight = when (item.getWatchStatusEnum()) {
                WatchStatus.COMPLETED -> 3
                WatchStatus.WATCHING -> 2
                WatchStatus.PLAN_TO_WATCH -> 1
                else -> 0
            } + (if (item.isFavorite) 3 else 0) + (if (item.userRating >= 4.0f) 2 else 0)

            if (weight > 0) {
                item.getGenreList().forEach { genre ->
                    val normalized = genre.trim()
                    if (normalized.isNotBlank()) {
                        counts[normalized] = (counts[normalized] ?: 0) + weight
                    }
                }
            }
        }
        return counts.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
    }

    fun mapGenreNameToTmdbIds(genreName: String): Pair<String?, String?> {
        return when (genreName.trim().lowercase()) {
            "action" -> "28" to "10759"
            "adventure" -> "12" to "10759"
            "animation", "anime" -> "16" to "16"
            "comedy" -> "35" to "35"
            "crime" -> "80" to "80"
            "documentary" -> "99" to "99"
            "drama" -> "18" to "18"
            "family" -> "10751" to "10751"
            "fantasy" -> "14" to "10765"
            "history" -> "36" to null
            "horror" -> "27" to null
            "music" -> "10402" to null
            "mystery" -> "9648" to "9648"
            "romance" -> "10749" to null
            "sci-fi", "science fiction", "sci-fi & fantasy" -> "878" to "10765"
            "thriller" -> "53" to "80"
            "war", "war & politics" -> "10752" to "10768"
            "western" -> "37" to "37"
            "action & adventure" -> "28,12" to "10759"
            else -> null to null
        }
    }

    /** One title in this many is there for a favourite star, while the library has enough to offer. */
    private const val STAR_EVERY = 3

    private class Ranked(val item: MediaEntity, val star: String?, val fitsTaste: Boolean, val score: Float)

    /**
     * Best first within each kind, then mixed: a favourite star's title, two for the person's taste,
     * and so on. Stars alone used to fill the whole row as soon as a few were picked.
     */
    private fun mix(ranked: List<Ranked>, maxItems: Int): List<MediaEntity> {
        if (ranked.none { it.star != null }) return ranked.take(maxItems).map { it.item }
        val byStar = ranked.filter { it.star != null }.groupBy { it.star }.values.toList()
        // Each star in turn, so one with many titles doesn't take every place.
        val stars = ArrayDeque(
            (0 until (byStar.maxOfOrNull { it.size } ?: 0)).flatMap { i -> byStar.mapNotNull { it.getOrNull(i) } }
        )
        val taste = ArrayDeque(ranked.filter { it.star == null && it.fitsTaste })
        val rest = ArrayDeque(ranked.filter { it.star == null && !it.fitsTaste })
        return buildList {
            while (size < maxItems) {
                val starsTurn = size % STAR_EVERY == 0
                val next = (if (starsTurn) stars.removeFirstOrNull() else taste.removeFirstOrNull())
                    ?: taste.removeFirstOrNull() ?: stars.removeFirstOrNull() ?: rest.removeFirstOrNull() ?: break
                add(next.item)
            }
        }
    }

    fun rankAndDeduplicateRecommendations(
        candidates: List<MediaEntity>,
        trackedMedia: List<MediaEntity>,
        favoritePeople: List<FavoritePersonEntity>,
        regionCode: String,
        preferredGenres: Set<String> = emptySet(),
        maxItems: Int = 18
    ): List<MediaEntity> {
        if (candidates.isEmpty()) return emptyList()

        val hasSignals = trackedMedia.isNotEmpty() || favoritePeople.isNotEmpty() || preferredGenres.isNotEmpty()
        if (!hasSignals) return emptyList()

        val trackedIds = trackedMedia.map { it.id }.toHashSet()
        val trackedKeys = trackedMedia.map { normalizeTitleKey(it) }.toHashSet()
        val topGenres = extractTopGenres(trackedMedia, preferredGenres = preferredGenres, limit = 5)
        val topGenreSet = topGenres.map { it.lowercase() }.toSet()
        val favoriteNames = favoritePeople
            .map { it.name.trim().lowercase() }
            .filter { it.isNotBlank() }

        val deduped = candidates
            .filter { candidate ->
                candidate.title.isNotBlank() &&
                    candidate.id !in trackedIds &&
                    normalizeTitleKey(candidate) !in trackedKeys &&
                    candidate.status == WatchStatus.NONE.name &&
                    !candidate.isFavorite
            }
            .groupBy { normalizeTitleKey(it) }
            .values
            .map { group ->
                // Prefer TMDB live entries with posters
                group.maxBy { item ->
                    var q = 0
                    if (item.id.startsWith("tmdb_")) q += 4
                    if (item.posterUrl.isNotBlank()) q += 3
                    if (item.cast.isNotBlank()) q += 1
                    q
                }
            }

        val ranked = deduped
            .filter { it.posterUrl.isNotBlank() || it.backdropUrl.isNotBlank() }
            .map { item ->
                var score = 0f

                // Strong signal: matches one of the user's favorite actors or directors
                val castLower = item.cast.lowercase()
                val directorLower = item.directorOrCreator.lowercase()
                val matchedStars = favoriteNames.filter { personName ->
                    castLower.contains(personName) || directorLower.contains(personName)
                }
                score += matchedStars.size * 48f

                // Genre affinity with preferred onboarding genres & watched/liked titles
                val genreMatches = item.getGenreList().count { genre ->
                    val gLower = genre.trim().lowercase()
                    gLower in topGenreSet || topGenreSet.any { tg -> gLower.contains(tg) || tg.contains(gLower) }
                }
                score += genreMatches * 18f

                // Region boost
                if (item.originCountry.equals(regionCode, ignoreCase = true)) {
                    score += 8f
                }

                // Community quality & recency
                score += item.communityRating.coerceIn(0f, 10f) * 2.2f
                if (item.releaseYear >= 2022) score += 5f
                if (item.id.startsWith("tmdb_")) score += 4f
                Ranked(item, star = matchedStars.firstOrNull(), fitsTaste = genreMatches > 0, score = score)
            }
            .sortedByDescending { it.score }
        return mix(ranked, maxItems)
    }

    fun buildRecommendationReason(
        candidate: MediaEntity,
        trackedMedia: List<MediaEntity>,
        favoritePeople: List<FavoritePersonEntity>,
        preferredGenres: Set<String> = emptySet()
    ): String {
        val castLower = candidate.cast.lowercase()
        val directorLower = candidate.directorOrCreator.lowercase()
        val matchedPerson = favoritePeople.firstOrNull { person ->
            val pLower = person.name.trim().lowercase()
            pLower.isNotBlank() && (castLower.contains(pLower) || directorLower.contains(pLower))
        }
        if (matchedPerson != null) {
            return "★ ${matchedPerson.name}"
        }

        val topGenres = extractTopGenres(trackedMedia, preferredGenres = preferredGenres, limit = 5)
        val candidateGenres = candidate.getGenreList()
        val matchedGenre = candidateGenres.firstOrNull { cg ->
            val cgLower = cg.trim().lowercase()
            topGenres.any { tg ->
                val tgLower = tg.trim().lowercase()
                cgLower == tgLower || cgLower.contains(tgLower) || tgLower.contains(cgLower)
            }
        }
        if (!matchedGenre.isNullOrBlank()) {
            return "$matchedGenre Pick"
        }

        if (trackedMedia.any { it.isFavorite || it.getWatchStatusEnum() == WatchStatus.COMPLETED }) {
            return "Taste Match"
        }
        // Only claim "Top Rated" when the rating backs it up.
        return if (candidate.communityRating >= 7.5f) "Top Rated" else "Suggested"
    }
}
