package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus

/** The chips offered by the Tonight picker (also used by the AI concierge). */
object TonightOptions {
    val moods = listOf("Mind-Bending", "Feel-Good", "Edge-of-Seat Thriller", "Cozy Comedy", "Epic Sci-Fi", "True Crime / Doc")
    val budgets = listOf("Quick < 45m Ep", "Under 2h Movie", "Weekend Binge")
    val audiences = listOf("Solo", "Date Night", "Friends", "Family")
}

data class TonightPick(val media: MediaEntity, val score: Float, val reason: String, val providers: List<String> = emptyList())

/**
 * Picks what to watch tonight without any network or AI call: the same inputs always give the
 * same ranking. Expects candidates already verified (real runtime, streams in the region). Works for new users too, because it falls back on onboarding genres, the chosen
 * apps and the quality of the title when there is no watch history yet.
 */
object TonightPicker {

    /** A pick must be rated at least this on TMDB (verified rating, out of 10). */
    const val MIN_RATING = 6.0f
    /** Ratings from fewer votes than this say little, so such titles are not picked. */
    const val MIN_VOTES = 20

    fun hasEnoughVotes(voteCount: Int?): Boolean = (voteCount ?: 0) >= MIN_VOTES

    /** Add-on channels sold inside another store (e.g. "Sonyliv Amazon Channel") need a separate subscription. */
    private fun isAddOnChannel(name: String): Boolean = name.lowercase().contains("channel")

    /**
     * Where to watch, as shown to the user: direct services first, and an add-on channel only when the
     * same service is not available directly.
     */
    internal fun displayProviders(providers: List<String>, subs: Set<String>): List<String> {
        val direct = providers.filterNot(::isAddOnChannel)
        val directCanon = direct.map { OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() }.toSet()
        val channels = providers.filter(::isAddOnChannel).filter { ch ->
            OttMoneySaverCalculator.canonicalizeProvider(ch.lowercase().replace("amazon channel", "").replace("apple tv channel", "").replace("channel", "").trim())
                .lowercase() !in directCanon
        }
        return direct.sortedBy { OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() !in subs }
            .distinctBy { OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() } + channels
    }

    private val moodGenres = mapOf(
        "Mind-Bending" to setOf("sci-fi", "science fiction", "mystery", "thriller"),
        "Feel-Good" to setOf("comedy", "family", "romance", "animation", "music"),
        "Edge-of-Seat Thriller" to setOf("thriller", "crime", "horror", "mystery", "action"),
        "Cozy Comedy" to setOf("comedy", "family", "romance"),
        "Epic Sci-Fi" to setOf("sci-fi", "science fiction", "adventure", "fantasy", "action"),
        "True Crime / Doc" to setOf("crime", "documentary", "mystery")
    )
    private val darkGenres = setOf("horror", "thriller", "crime", "war")
    private val audienceBoost = mapOf(
        "Family" to setOf("family", "animation", "adventure", "comedy"),
        "Date Night" to setOf("romance", "comedy", "drama"),
        "Friends" to setOf("comedy", "action", "horror", "adventure"),
        "Solo" to emptySet()
    )

    private fun genresOf(m: MediaEntity): Set<String> =
        m.genres.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }.toSet()

    private fun hasAny(genres: Set<String>, wanted: Set<String>) =
        genres.any { g -> wanted.any { w -> g.contains(w) } }

    /** Names of the providers streaming [m] in [region], empty when unknown. */
    private fun providersIn(m: MediaEntity, region: String): List<String> =
        m.streamingProviders.split("|").firstNotNullOfOrNull { block ->
            val parts = block.split(":")
            if (parts.size == 2 && parts[0].equals(region, ignoreCase = true))
                parts[1].split(",").map { it.trim() }.filter { it.isNotBlank() } else null
        }.orEmpty()

    fun rank(
        candidates: List<MediaEntity>,
        mood: String,
        timeBudget: String,
        audience: String,
        likedGenres: Set<String>,
        favoriteNames: Set<String>,
        subscribedProviders: Set<String>,
        region: String,
        languageSelection: String? = null,
        limit: Int = 12,
        strict: Boolean = true,
        myAppsOnly: Boolean = false
    ): List<TonightPick> {
        val moodSet = moodGenres[mood].orEmpty()
        val audienceSet = audienceBoost[audience].orEmpty()
        val liked = likedGenres.map { it.lowercase() }.toSet()
        val favs = favoriteNames.map { it.lowercase() }.toSet()
        val subs = subscribedProviders.map { OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() }.filter { it.isNotBlank() }.toSet()

        return candidates
            .distinctBy { it.id }
            .asSequence()
            .filter { it.getWatchStatusEnum().let { s -> s != WatchStatus.COMPLETED && s != WatchStatus.DROPPED } }
            .filter { LanguageSelection.matches(languageSelection, it.originalLanguage) }
            .filter { it.posterUrl.isNotBlank() }
            .mapNotNull { m ->
                val isMovie = m.getMediaTypeEnum() == MediaType.MOVIE
                val genres = genresOf(m)
                var score = 0f
                var reason: String? = null
                fun why(r: String) { if (reason == null) reason = r }

                // Time budget, on verified runtimes only: unknown never passes.
                when (timeBudget) {
                    TonightOptions.budgets[0] -> {
                        if (isMovie || (strict && m.runtimeMinutes !in 1..45)) return@mapNotNull null
                        score += 3f; if (strict) why("Episodes of about ${m.runtimeMinutes} minutes")
                    }
                    TonightOptions.budgets[1] -> {
                        if (!isMovie || (strict && m.runtimeMinutes !in 1..120)) return@mapNotNull null
                        score += 3f; if (strict) why("A movie of ${m.runtimeMinutes / 60}h ${m.runtimeMinutes % 60}m")
                    }
                    TonightOptions.budgets[2] -> {
                        if (isMovie || (strict && m.totalEpisodes < 6)) return@mapNotNull null
                        score += 3f; if (strict) why("${m.totalEpisodes} episodes to settle into")
                    }
                }

                // Mood is a requirement, not a bonus: a title outside the chosen mood is never picked,
                // however well it scores on apps or taste.
                if (moodSet.isNotEmpty() && !hasAny(genres, moodSet)) return@mapNotNull null
                score += 3f; why("Fits a ${mood.lowercase()} mood")

                // Quality floor on the verified TMDB rating.
                if (strict && m.communityRating < MIN_RATING) return@mapNotNull null

                // Audience.
                if (audience == "Family" && hasAny(genres, darkGenres)) return@mapNotNull null
                if (audience == "Date Night" && genres.any { it.contains("horror") }) score -= 3f
                if (hasAny(genres, audienceSet)) { score += 1.5f; if (audience != "Solo") why("Good for ${audience.lowercase()}") }

                // Taste.
                val tasteHits = genres.count { g -> liked.any { g.contains(it) || it.contains(g) } }
                if (tasteHits > 0) { score += 1.5f * minOf(tasteHits, 2); why("Matches genres you like") }
                if (favs.isNotEmpty() && (m.cast + "," + m.directorOrCreator).split(",")
                        .any { it.trim().lowercase() in favs }) { score += 2f; why("Has someone you follow") }

                // Where it is available.
                val providers = providersIn(m, region)
                if (strict && providers.isEmpty()) return@mapNotNull null
                // An add-on channel never counts as an app the user has.
                val mine = providers.filterNot(::isAddOnChannel)
                    .firstOrNull { OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() in subs }
                if (strict && myAppsOnly && subs.isNotEmpty() && mine == null) return@mapNotNull null
                if (mine != null) { score += 3f; reason = "On $mine, which you have" }
                else if (subs.isNotEmpty()) score -= 1f

                // Already wanted, and overall quality.
                if (m.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH) { score += 1.5f; why("In your watchlist") }
                if (m.getWatchStatusEnum() == WatchStatus.WATCHING) score += 1f
                score += ((m.communityRating - 6f) * 0.5f).coerceIn(-1.5f, 2f)
                if (reason == null && m.communityRating >= 7.5f) reason = "Well rated by viewers"

                TonightPick(m, score, reason ?: "A good fit for tonight", displayProviders(providers, subs))
            }
            .sortedWith(compareByDescending<TonightPick> { it.score }.thenBy { it.media.id })
            .take(limit)
            .toList()
    }
}
