package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus

/** The chips offered by the Tonight picker. */
object TonightOptions {
    /**
     * Moods in the words people use when they ask for something to watch. Each maps to genres (and
     * genres it must avoid, so titles don't spill across moods) in [TonightPicker].
     * "Any Mood" applies no mood filter, so it gives the most results and is the default.
     */
    const val SURPRISE_ME = "Any Mood"
    val moods = listOf(
        SURPRISE_ME, "Make Me Laugh", "Feel-Good", "Love Story", "Action", "Thriller",
        "Sci-Fi & Fantasy", "Emotional", "Real Stories", "Scary"
    )
    const val QUICK_EPISODE = "Quick < 45m Ep"
    const val UNDER_2H_MOVIE = "Under 2h Movie"
    const val ANY_LENGTH_MOVIE = "Any Length Movie"
    const val SHORT_SERIES = "Short Series"
    const val WEEKEND_BINGE = "Weekend Binge"
    val budgets = listOf(QUICK_EPISODE, UNDER_2H_MOVIE, ANY_LENGTH_MOVIE, SHORT_SERIES, WEEKEND_BINGE)
    val audiences = listOf("Solo", "Date Night", "Friends", "Family")
}

/**
 * [reason] says why the title fits (people, watchlist, taste, rating, audience, mood), never where it
 * streams: that is [providers], with the user's own services listed in [ownedProviders].
 */
data class TonightPick(
    val media: MediaEntity,
    val score: Float,
    val reason: String,
    val providers: List<String> = emptyList(),
    val ownedProviders: Set<String> = emptySet()
)

/**
 * What the live check learned about a title besides what [MediaEntity] holds: TMDB [votes], the youngest
 * age it is meant for (null when no certificate is known) and whether it is made [forSmallChildren].
 */
data class TonightFacts(val votes: Int, val minAge: Int? = null, val forSmallChildren: Boolean = false)

/**
 * Picks what to watch tonight without any network or AI call: the same inputs (and seed) always give
 * the same ranking. Saved titles and titles new to the user have the same precedence: being in the
 * library adds nothing and costs nothing, only how well a title fits tonight counts. The library is used
 * to learn taste and to leave out what is already watched. Expects candidates already verified (real runtime, streams in the region). Works for new users too, because it falls back on onboarding genres, the chosen
 * apps and the quality of the title when there is no watch history yet.
 */
object TonightPicker {

    /** A pick must be rated at least this on TMDB (verified rating, out of 10). */
    const val MIN_RATING = 6.0f
    /** Ratings from fewer votes than this say little, so such titles are not picked. */
    const val MIN_VOTES = 20

    fun hasEnoughVotes(voteCount: Int?): Boolean = (voteCount ?: 0) >= MIN_VOTES

    /**
     * Boost for a title in the first language the user chose, when they chose more than one.
     * Their order is their priority: with "हिन्दी, English" a good Hindi title should come before a
     * better-rated English one. It is larger than the most rating can add to a pick (2), but it never
     * lets a title skip the time, mood, rating or app rules.
     */
    const val FIRST_LANGUAGE_BOOST = 3f

    /**
     * The language whose titles Tonight fetches on the user's own apps, so picks don't depend on
     * which Home rows have loaded: the first one chosen, or null for all languages.
     */
    fun poolLanguage(languageSelection: String?): String? = LanguageSelection.parse(languageSelection).firstOrNull()

    /**
     * The language pool holds only last year's titles, so a mood with few recent ones in that
     * language (Hindi sci-fi or horror, say) had no pick in it even when well-rated older titles
     * stream on the user's apps. So for every mood Tonight also asks for the mood's own genres in
     * that language, any year, already filtered to enough votes. It is not skipped when recent titles
     * look like enough: new titles often have a high rating from a few votes and then fail the
     * vote check, which left Make Me Laugh and Feel-Good mostly English.
     */
    fun wantsMoodPool(language: String?, mood: String): Boolean = language != null && mood in moodRules

    /**
     * Titles fetched per app, each marked as on the app it was fetched from (all of them when it came
     * back for several). Without this they lost the "on your apps" points before verification, so
     * titles from Home rows filled the batches that get verified first. Verification replaces the
     * apps with live data, so this only affects which titles are checked first.
     */
    fun onApps(byApp: List<Pair<String, List<MediaEntity>>>, region: String): List<MediaEntity> {
        val apps = linkedMapOf<String, MutableList<String>>()
        val firstSeen = linkedMapOf<String, MediaEntity>()
        byApp.forEach { (app, titles) ->
            titles.forEach { m ->
                firstSeen.putIfAbsent(m.id, m)
                apps.getOrPut(m.id) { mutableListOf() }.let { if (app !in it) it += app }
            }
        }
        return firstSeen.values.map { m ->
            if (providersIn(m, region).isNotEmpty()) m
            else m.copy(streamingProviders = "${region.uppercase()}:${apps[m.id].orEmpty().joinToString(",")}")
        }
    }

    /** TMDB genre ids for a mood ("|" means any of them); null when TMDB has no such genre for that kind. */
    fun moodGenreIds(mood: String, isMovie: Boolean): String? = (if (isMovie) movieMoodGenres else tvMoodGenres)[mood]

    /** TMDB has no horror or romance genre for series, but tags them with these keywords (horror, romance). */
    fun moodKeywordIds(mood: String, isMovie: Boolean): String? =
        if (isMovie) null else when (mood) { "Scary" -> "315058"; "Love Story" -> "9840"; else -> null }

    /** Whether the time chosen allows movies and series, so the mood query asks only for what can be picked. */
    fun allowsMovies(timeBudget: String): Boolean = timeBudget !in seriesBudgets
    fun allowsSeries(timeBudget: String): Boolean = timeBudget !in movieBudgets

    /** A title shown in the last days goes behind equally good ones it hasn't shown; less than a language. */
    const val SEEN_PENALTY = 2.5f
    /** Recommended by TMDB to people who liked something this user liked. */
    const val SIMILAR_BOOST = 2.5f
    /** Small shuffle between nearly equal titles, new each time Tonight is opened. */
    const val SHUFFLE = 1f

    /** TMDB ids ("|" = any) of the user's [likedGenres], for one kind; null when there is none. */
    fun tasteGenreIds(likedGenres: Collection<String>, isMovie: Boolean): String? =
        likedGenres.mapNotNull { PersonalizationEngine.mapGenreNameToTmdbIds(it).let { ids -> if (isMovie) ids.first else ids.second } }
            .flatMap { it.split(",") }.distinct().joinToString("|").ifBlank { null }

    private fun isDisliked(m: MediaEntity) =
        m.getWatchStatusEnum() == WatchStatus.DROPPED || (m.userRating > 0f && m.userRating < 3f)

    /** The library as a sign of taste: without what the user dropped or rated under 3 of 5. */
    fun likedLibrary(library: List<MediaEntity>): List<MediaEntity> = library.filterNot(::isDisliked)

    /**
     * Up to [limit] titles the user liked or watched, of the kind asked for, to find similar ones: loved
     * first, then the latest. A watchlist title says nothing yet, so it is not used. Which of the best
     * ones are used changes with [seed].
     */
    fun tasteSeeds(library: List<MediaEntity>, movies: Boolean, seed: Long, limit: Int = 4): List<MediaEntity> =
        likedLibrary(library)
            .filter { it.id.startsWith("tmdb_") && (it.getMediaTypeEnum() == MediaType.MOVIE) == movies }
            .filter { isLoved(it) || it.getWatchStatusEnum() == WatchStatus.COMPLETED || it.getWatchStatusEnum() == WatchStatus.WATCHING }
            .sortedWith(compareByDescending<MediaEntity> { isLoved(it) }.thenByDescending { it.lastWatchedDate ?: 0L }.thenBy { it.id })
            .take(limit * 3).shuffled(kotlin.random.Random(seed)).take(limit)

    private fun isLoved(m: MediaEntity) = m.isFavorite || m.userRating >= 4f

    fun similarReason(seed: MediaEntity): String = when {
        isLoved(seed) -> "Because you liked ${seed.title}"
        seed.getWatchStatusEnum() == WatchStatus.WATCHING -> "Because you're watching ${seed.title}"
        else -> "Because you watched ${seed.title}"
    }

    private fun isSaved(m: MediaEntity): Boolean = when (m.getWatchStatusEnum()) {
        WatchStatus.PLAN_TO_WATCH, WatchStatus.WATCHING, WatchStatus.ON_HOLD -> true
        else -> false
    }

    /** Picks shown at a time. */
    const val PAGE = 3

    // Daily shows: popular on TMDB, but rarely what "what should I watch tonight" is asking for.
    private val dailyGenres = setOf("news", "talk", "soap")

    private val movieBudgets = setOf(TonightOptions.UNDER_2H_MOVIE, TonightOptions.ANY_LENGTH_MOVIE)
    private val seriesBudgets = setOf(TonightOptions.QUICK_EPISODE, TonightOptions.SHORT_SERIES, TonightOptions.WEEKEND_BINGE)

    // The same genres as [moodRules], as TMDB ids. TV has no horror or romance genre.
    private val movieMoodGenres = mapOf(
        "Make Me Laugh" to "35",
        "Feel-Good" to "10751|16|10402",
        "Love Story" to "10749",
        "Action" to "28|12|10752",
        "Thriller" to "53|80|9648",
        "Sci-Fi & Fantasy" to "878|14",
        "Emotional" to "18",
        "Real Stories" to "99|36",
        "Scary" to "27"
    )
    private val tvMoodGenres = mapOf(
        "Make Me Laugh" to "35",
        "Feel-Good" to "10751|16|35",
        "Action" to "10759|10768",
        "Thriller" to "80|9648",
        "Sci-Fi & Fantasy" to "10765",
        "Emotional" to "18",
        "Real Stories" to "99"
    )

    fun languageBoost(languageSelection: String?, originalLanguage: String?): Float {
        val chosen = LanguageSelection.parse(languageSelection)
        if (chosen.size < 2) return 0f
        return if (originalLanguage?.trim()?.lowercase() == chosen.first()) FIRST_LANGUAGE_BOOST else 0f
    }

    /** Add-on channels sold inside another store (e.g. "Sonyliv Amazon Channel") need a separate subscription. */
    private fun isAddOnChannel(name: String): Boolean = name.lowercase().contains("channel")

    private val freeServices = setOf("tubi tv", "tubi", "pluto tv", "the roku channel", "plex", "mx player", "amazon mx player")

    /** The country's main apps and the free services, for someone who hasn't told us their apps. */
    fun likelyApps(region: String): Set<String> =
        OttMoneySaverCalculator.servicesForRegion(region).take(OttMoneySaverCalculator.MAIN_APPS)
            .mapTo(HashSet()) { it.canonicalName.lowercase() } +
            freeServices.map { OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() }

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

    /** A mood: a pick needs at least one [include] genre and none of the [exclude] genres. */
    private data class MoodRule(val include: Set<String>, val exclude: Set<String> = emptySet())

    // TMDB gives a title several genres (TV uses combined ones like "Sci-Fi & Fantasy"), so the
    // exclusions keep e.g. a sci-fi action film out of "Action".
    private val sciFiFantasy = setOf("science fiction", "sci-fi", "fantasy")
    private val moodRules = mapOf(
        "Make Me Laugh" to MoodRule(setOf("comedy"), setOf("horror", "thriller", "war")),
        "Feel-Good" to MoodRule(setOf("family", "animation", "music", "kids"), setOf("horror", "crime", "thriller", "war")),
        "Love Story" to MoodRule(setOf("romance"), setOf("horror", "war")),
        "Action" to MoodRule(setOf("action", "adventure", "war"), sciFiFantasy + setOf("animation", "kids")),
        "Thriller" to MoodRule(setOf("thriller", "crime", "mystery"), setOf("horror")),
        "Sci-Fi & Fantasy" to MoodRule(sciFiFantasy, setOf("horror")),
        "Emotional" to MoodRule(setOf("drama"), setOf("action", "thriller", "crime", "horror", "war")),
        "Real Stories" to MoodRule(setOf("documentary", "history")),
        "Scary" to MoodRule(setOf("horror"))
    )

    /**
     * Whether a title fits the time chosen. With [strict] (verified data) unknown runtimes or episode
     * counts never pass; the unverified shortlist only checks movie vs series.
     */
    internal fun fitsTime(m: MediaEntity, isMovie: Boolean, timeBudget: String, strict: Boolean): Boolean = when (timeBudget) {
        TonightOptions.QUICK_EPISODE -> !isMovie && (!strict || m.runtimeMinutes in 1..45)
        TonightOptions.UNDER_2H_MOVIE -> isMovie && (!strict || m.runtimeMinutes in 1..120)
        TonightOptions.ANY_LENGTH_MOVIE -> isMovie && (!strict || m.runtimeMinutes > 0)
        // One season of at most 10 episodes: something you can finish this weekend.
        TonightOptions.SHORT_SERIES -> !isMovie && (!strict || (m.totalSeasons == 1 && m.totalEpisodes in 1..10))
        // Longer than a short series: more seasons or more episodes to settle into.
        TonightOptions.WEEKEND_BINGE -> !isMovie && (!strict || m.totalSeasons > 1 || m.totalEpisodes > 10)
        else -> true
    }

    /** Whether [genres] fit [mood]; any mood without a rule (e.g. Any Mood) fits everything. */
    internal fun fitsMood(genres: Set<String>, mood: String, isMovie: Boolean = true, tagged: Boolean = false): Boolean {
        val rule = moodRules[mood] ?: return true
        // Known by its keyword instead of a genre; crime series are tagged "romance" for a side story.
        if (tagged) return !hasAny(genres, if (mood == "Love Story") rule.exclude + "crime" else rule.exclude)
        // TV has no "Music" and few "Family" series, so without comedies Feel-Good series were all cartoons.
        val include = if (!isMovie && mood == "Feel-Good") rule.include + "comedy" else rule.include
        return hasAny(genres, include) && !hasAny(genres, rule.exclude)
    }

    /**
     * TMDB lists a title's main genres first, so a comedy counts more for Make Me Laugh than a crime
     * drama with some jokes in it.
     */
    internal fun moodStrength(genres: Collection<String>, mood: String): Float {
        val rule = moodRules[mood] ?: return 0f
        return when (genres.indexOfFirst { g -> rule.include.any { g.contains(it) } }) {
            0 -> 1.5f
            1 -> 0.75f
            else -> 0f
        }
    }

    /** Shorter than this is a clip or a short film, not something to sit down for tonight. */
    private const val MIN_MOVIE_MINUTES = 40
    private const val MIN_EPISODE_MINUTES = 10
    /** Oldest certificate that still suits a family evening; a title above the second isn't feel-good. */
    private const val FAMILY_MAX_AGE = 13
    private const val FEEL_GOOD_MAX_AGE = 15

    /** Pick shown third; kept for a recent title when the first three are all older (see [withRecentPick]). */
    const val RECENT_SLOT = 2

    /** Released this year or last year. */
    fun isRecent(m: MediaEntity, thisYear: Int): Boolean = m.releaseYear >= thisYear - 1

    /**
     * Of the three picks shown, the first two go purely by score, so a cult classic can lead; when
     * none of the three is recent, the best recent title moves into the third, so Tonight is not all
     * old films. It must be in a chosen language at least as preferred as the pick it replaces.
     */
    internal fun withRecentPick(picks: List<TonightPick>, languageSelection: String?, thisYear: Int): List<TonightPick> {
        if (picks.size <= RECENT_SLOT) return picks
        val top = picks.take(RECENT_SLOT + 1)
        if (top.any { isRecent(it.media, thisYear) }) return picks
        val third = top[RECENT_SLOT].media
        val minBoost = languageBoost(languageSelection, third.originalLanguage)
        val i = picks.indices.drop(RECENT_SLOT + 1).firstOrNull { idx ->
            isRecent(picks[idx].media, thisYear) && languageBoost(languageSelection, picks[idx].media.originalLanguage) >= minBoost
        } ?: return picks
        return picks.toMutableList().apply { add(RECENT_SLOT, removeAt(i)) }
    }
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

    private fun titleKey(m: MediaEntity) =
        Triple(m.title.lowercase().filter { it.isLetterOrDigit() }, m.mediaType, m.releaseYear)

    /** Finished, dropped, or hearted or rated without a status: the user has seen it (or doesn't want it). */
    private fun isDone(m: MediaEntity): Boolean = when (m.getWatchStatusEnum()) {
        WatchStatus.COMPLETED, WatchStatus.DROPPED -> true
        WatchStatus.NONE -> m.userRating > 0f || m.isFavorite
        else -> false
    }

    /**
     * [items] with the watch status the library has now, minus titles the user is done with.
     * Fetched and cached copies carry no status, or an old one, so a title marked completed kept
     * coming back. A title is matched by id, or by name, type and year when the library holds it
     * under another id (an imported or custom entry).
     */
    fun <T> withLibraryStatus(items: List<T>, library: List<MediaEntity>, media: (T) -> MediaEntity, copy: (T, MediaEntity) -> T): List<T> {
        val byId = library.associateBy { it.id }
        val doneKeys = library.filter(::isDone).mapTo(HashSet(), ::titleKey)
        val savedByKey = library.filter(::isSaved).associateBy(::titleKey)
        return items.mapNotNull { item ->
            val m = media(item)
            val saved = byId[m.id]
            if (saved?.let(::isDone) ?: (titleKey(m) in doneKeys)) return@mapNotNull null
            val status = (saved ?: savedByKey[titleKey(m)])?.status ?: WatchStatus.NONE.name
            if (m.status == status) item else copy(item, m.copy(status = status))
        }
    }

    fun candidatesWithLibraryStatus(items: List<MediaEntity>, library: List<MediaEntity>): List<MediaEntity> =
        withLibraryStatus(items, library, { it }, { _, m -> m })

    /** Picks already on screen, brought up to date after the user changed a title's status. */
    fun picksWithLibraryStatus(picks: List<TonightPick>, library: List<MediaEntity>): List<TonightPick> =
        withLibraryStatus(picks, library, { it.media }, { p, m -> p.copy(media = m) })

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
        thisYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR),
        /** Reason per title id, for titles similar to what the user liked. */
        similarTo: Map<String, String> = emptyMap(),
        /** By id; a title without them counts with its plain rating and an unknown age rating. */
        facts: Map<String, TonightFacts> = emptyMap(),
        /** Ids TMDB tags with the mood's keyword (see [moodKeywordIds]). */
        moodTagged: Set<String> = emptySet(),
        seenBefore: Set<String> = emptySet(),
        seed: Long? = null,
        /** The country's main apps, used only while the user's own are unknown (see [likelyApps]). */
        likelyApps: Set<String> = emptySet()
    ): List<TonightPick> {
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
                val fact = facts[m.id]
                var score = 0f

                // Time budget, on verified runtimes only: unknown never passes. Runtime is already on
                // the card, so it is not repeated as a reason.
                if (!fitsTime(m, isMovie, timeBudget, strict)) return@mapNotNull null
                if (m.runtimeMinutes in 1 until (if (isMovie) MIN_MOVIE_MINUTES else MIN_EPISODE_MINUTES)) return@mapNotNull null
                score += 3f

                // Mood is a requirement, not a bonus: a title outside the chosen mood is never picked,
                // however well it scores on apps or taste.
                if (!fitsMood(genres, mood, isMovie, m.id in moodTagged)) return@mapNotNull null
                score += 3f + moodStrength(genres, mood)
                // Titles for adults (BoJack Horseman is a cartoon too) are not what Feel-Good means.
                val minAge = fact?.minAge
                if (mood == "Feel-Good" && minAge != null && minAge > FEEL_GOOD_MAX_AGE) return@mapNotNull null

                // Quality floor on the verified TMDB rating.
                if (strict && m.communityRating < MIN_RATING) return@mapNotNull null

                // Audience.
                val forChildren = fact?.forSmallChildren == true || "kids" in genres
                if (audience == "Family") {
                    if (hasAny(genres, darkGenres)) return@mapNotNull null
                    // The age rating decides, not the genre: Rick and Morty is a cartoon too.
                    if (minAge != null && minAge > FAMILY_MAX_AGE) return@mapNotNull null
                    if (strict && minAge == null && !forChildren && !hasAny(genres, setOf("family"))) score -= 2f
                } else if (forChildren) score -= 3f
                if (audience == "Date Night" && genres.any { it.contains("horror") }) score -= 3f
                val audienceFit = hasAny(genres, audienceSet)
                if (audienceFit) score += 1.5f

                // Taste.
                val likedGenre = genres.firstOrNull { g -> liked.any { g.contains(it) || it.contains(g) } }
                val tasteHits = genres.count { g -> liked.any { g.contains(it) || it.contains(g) } }
                if (tasteHits > 0) score += 1.5f * minOf(tasteHits, 2)
                val followedActor = if (favs.isEmpty()) null else m.cast.split(",")
                    .map { it.trim() }.firstOrNull { it.lowercase() in favs }
                val followedDirector = if (favs.isEmpty() || followedActor != null) null else m.directorOrCreator.split(",")
                    .map { it.trim() }.firstOrNull { it.lowercase() in favs }
                val followed = followedActor ?: followedDirector
                if (followed != null) score += 2f

                // Where it is available. This ranks titles but is shown on the "Watch on" line, not as the reason.
                val providers = providersIn(m, region)
                if (strict && providers.isEmpty()) return@mapNotNull null
                // An add-on channel never counts as an app the user has.
                val owned = providers.filterNot(::isAddOnChannel)
                    .filter { OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() in subs }
                // Tonight means something the user can press play on: once they have told us their apps,
                // a title on none of them is never picked. With no apps set, any service in the region counts.
                if (strict && subs.isNotEmpty() && owned.isEmpty()) return@mapNotNull null
                // A saved title whose apps were never looked up is checked as early as a catalog title
                // known to be on them; otherwise the shortlist would favour new titles.
                if (owned.isNotEmpty() || (!strict && providers.isEmpty() && isSaved(m))) score += 3f
                else if (subs.isNotEmpty()) score -= 1f
                // Apps not known yet: what most people here have, or what is free, goes first.
                else if (providers.any { !isAddOnChannel(it) && OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() in likelyApps }) score += 3f

                // The user's first language comes first (see FIRST_LANGUAGE_BOOST).
                score += languageBoost(languageSelection, m.originalLanguage)

                // Similar to something they liked.
                val similar = similarTo[m.id]
                if (similar != null) score += SIMILAR_BOOST

                // Overall quality: a 9.0 from 25 people counts for less than an 8.0 from thousands.
                val inWatchlist = m.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH
                val rating = fact?.let { CatalogQuality.score(m.communityRating.toDouble(), it.votes, null, "").toFloat() } ?: m.communityRating
                score += ((rating - 6f) * 0.5f).coerceIn(-1.5f, 2f)
                if (hasAny(genres, dailyGenres)) score -= 2f

                // Something else than last time.
                if (m.id in seenBefore) score -= SEEN_PENALTY
                if (seed != null) score += kotlin.random.Random(seed xor m.id.hashCode().toLong()).nextFloat() * SHUFFLE

                // Why it fits, strongest signal first.
                val reason = when {
                    followedActor != null -> "With $followedActor, who you follow"
                    followedDirector != null -> if (m.getMediaTypeEnum() == com.example.data.model.MediaType.MOVIE) "Directed by $followedDirector, who you follow" else "Created by $followedDirector, who you follow"
                    inWatchlist -> "From your watchlist"
                    similar != null -> similar
                    likedGenre != null -> "You like ${likedGenre.replaceFirstChar { it.uppercase() }}"
                    strict && m.communityRating >= 7.5f -> "Highly rated by viewers"
                    audienceFit && audience != "Solo" -> "Good for ${audience.lowercase()}"
                    mood == TonightOptions.SURPRISE_ME -> "A good fit for tonight"
                    else -> "Matches your “$mood” mood"
                }

                // Once the user has chosen apps, only those are shown: Tonight is about what they can
                // play now, not every service the title is on.
                val shown = displayProviders(providers, subs.ifEmpty { likelyApps }).let { all ->
                    if (subs.isEmpty()) all
                    else all.filter { !isAddOnChannel(it) && OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() in subs }
                }
                TonightPick(m, score, reason, shown, owned.toSet())
            }
            // The same film can arrive under two ids (e.g. a saved custom entry and the catalog one);
            // it is shown once, keeping the saved copy so it isn't offered as something new.
            .sortedWith(compareByDescending<TonightPick> { isSaved(it.media) }.thenByDescending { it.score }.thenBy { it.media.id })
            .distinctBy { Triple(it.media.title.trim().lowercase(), it.media.mediaType, it.media.releaseYear) }
            .sortedWith(compareByDescending<TonightPick> { it.score }.thenBy { it.media.id })
            .toList()
            .let { if (strict) withRecentPick(it, languageSelection, thisYear) else it }
            .take(limit)
    }
}
