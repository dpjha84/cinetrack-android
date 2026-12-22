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

    /** Whether the time chosen allows movies and series, so the mood query asks only for what can be picked. */
    fun allowsMovies(timeBudget: String): Boolean = timeBudget !in seriesBudgets
    fun allowsSeries(timeBudget: String): Boolean = timeBudget !in movieBudgets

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
        "Feel-Good" to "10751|16|10762",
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
    internal fun fitsMood(genres: Set<String>, mood: String): Boolean {
        val rule = moodRules[mood] ?: return true
        return hasAny(genres, rule.include) && !hasAny(genres, rule.exclude)
    }

    /** Pick shown third; kept for a recent title when the first three are all older (see [withRecentPick]). */
    const val RECENT_SLOT = 2

    /** Released this year or last year. */
    fun isRecent(m: MediaEntity, thisYear: Int): Boolean = m.releaseYear >= thisYear - 1

    /**
     * Of the three picks shown, the first two go purely by score, so a cult classic can lead; when
     * none of the three is recent, the best recent title moves into the third, so Tonight is not all
     * old films. It must be in a chosen language at least as preferred as the pick it replaces, and a
     * saved title in the third place keeps it.
     */
    internal fun withRecentPick(picks: List<TonightPick>, languageSelection: String?, thisYear: Int): List<TonightPick> {
        if (picks.size <= RECENT_SLOT) return picks
        val top = picks.take(RECENT_SLOT + 1)
        if (top.any { isRecent(it.media, thisYear) }) return picks
        val third = top[RECENT_SLOT].media
        if (third.getWatchStatusEnum().let { it == WatchStatus.PLAN_TO_WATCH || it == WatchStatus.WATCHING }) return picks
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

    /** Finished, dropped, or rated without a status: the user has seen it (or doesn't want it). */
    private fun isDone(m: MediaEntity): Boolean = when (m.getWatchStatusEnum()) {
        WatchStatus.COMPLETED, WatchStatus.DROPPED -> true
        WatchStatus.NONE -> m.userRating > 0f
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
        return items.mapNotNull { item ->
            val m = media(item)
            val saved = byId[m.id]
            if (saved?.let(::isDone) ?: (titleKey(m) in doneKeys)) return@mapNotNull null
            val status = saved?.status ?: WatchStatus.NONE.name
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
        thisYear: Int = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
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
                var score = 0f

                // Time budget, on verified runtimes only: unknown never passes. Runtime is already on
                // the card, so it is not repeated as a reason.
                if (!fitsTime(m, isMovie, timeBudget, strict)) return@mapNotNull null
                score += 3f

                // Mood is a requirement, not a bonus: a title outside the chosen mood is never picked,
                // however well it scores on apps or taste.
                if (!fitsMood(genres, mood)) return@mapNotNull null
                score += 3f

                // Quality floor on the verified TMDB rating.
                if (strict && m.communityRating < MIN_RATING) return@mapNotNull null

                // Audience.
                if (audience == "Family" && hasAny(genres, darkGenres)) return@mapNotNull null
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
                if (owned.isNotEmpty()) score += 3f
                else if (subs.isNotEmpty()) score -= 1f

                // The user's first language comes first (see FIRST_LANGUAGE_BOOST).
                score += languageBoost(languageSelection, m.originalLanguage)

                // Already wanted, and overall quality.
                val inWatchlist = m.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH
                if (inWatchlist) score += 1.5f
                if (m.getWatchStatusEnum() == WatchStatus.WATCHING) score += 1f
                score += ((m.communityRating - 6f) * 0.5f).coerceIn(-1.5f, 2f)

                // Why it fits, strongest signal first.
                val reason = when {
                    followedActor != null -> "With $followedActor, who you follow"
                    followedDirector != null -> if (m.getMediaTypeEnum() == com.example.data.model.MediaType.MOVIE) "Directed by $followedDirector, who you follow" else "Created by $followedDirector, who you follow"
                    inWatchlist -> "From your watchlist"
                    likedGenre != null -> "You like ${likedGenre.replaceFirstChar { it.uppercase() }}"
                    strict && m.communityRating >= 7.5f -> "Highly rated by viewers"
                    audienceFit && audience != "Solo" -> "Good for ${audience.lowercase()}"
                    mood == TonightOptions.SURPRISE_ME -> "A good fit for tonight"
                    else -> "Matches your “$mood” mood"
                }

                // Once the user has chosen apps, only those are shown: Tonight is about what they can
                // play now, not every service the title is on.
                val shown = displayProviders(providers, subs).let { all ->
                    if (subs.isEmpty()) all
                    else all.filter { !isAddOnChannel(it) && OttMoneySaverCalculator.canonicalizeProvider(it).lowercase() in subs }
                }
                TonightPick(m, score, reason, shown, owned.toSet())
            }
            // Titles the user already saved (watchlist or in progress) always come before new ones.
            .sortedWith(
                compareByDescending<TonightPick> {
                    it.media.getWatchStatusEnum().let { st -> st == WatchStatus.PLAN_TO_WATCH || st == WatchStatus.WATCHING }
                }.thenByDescending { it.score }.thenBy { it.media.id }
            )
            // The same film can arrive under two ids (e.g. a saved custom entry and the catalog one);
            // it is shown once, keeping the better-ranked copy.
            .distinctBy { Triple(it.media.title.trim().lowercase(), it.media.mediaType, it.media.releaseYear) }
            .toList()
            .let { if (strict) withRecentPick(it, languageSelection, thisYear) else it }
            .take(limit)
    }
}
