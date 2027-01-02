package com.example.util

import com.example.data.catalog.StreamingCatalog
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Everything the picks depend on that the user chose: a search is only reused for the same answers. */
data class TonightAsk(
    val mood: String, val time: String, val audience: String, val watchlistOnly: Boolean,
    val apps: Set<String>, val language: String?, val region: String
)

/** What the Tonight screen shows. */
data class TonightUiState(
    val mood: String = TonightOptions.moods[0],
    val time: String = TonightOptions.ANY_LENGTH_MOVIE,
    val audience: String = TonightOptions.audiences[0],
    val page: Int = 0,
    /** Null while the picks are being checked against live data. */
    val picks: List<TonightPick>? = null,
    /** True while more picks are being checked under the ones already shown. */
    val stillLooking: Boolean = false,
    /** The user's apps when [picks] were asked for. */
    val apps: Set<String> = emptySet()
)

/**
 * Finds tonight's picks, for the phone, TV and web alike. [homeTitles] are titles already loaded for
 * other screens, which may be picked too.
 */
class TonightFinder(
    private val catalog: StreamingCatalog,
    private val apiKey: () -> String,
    private val library: () -> List<MediaEntity> = { emptyList() },
    private val chosenGenres: () -> Set<String> = { emptySet() },
    private val favoriteNames: () -> Set<String> = { emptySet() },
    private val homeTitles: () -> List<MediaEntity> = { emptyList() },
    /** Shows the ranking while testing. */
    private val log: ((String) -> Unit)? = null
) {
    private data class TonightDiscovery(
        val titles: List<MediaEntity>, val similarTo: Map<String, String>, val moodTagged: Set<String> = emptySet()
    )

    /**
     * New titles for Tonight from the whole catalog, whatever Home has loaded: of the mood (or, for Any
     * Mood, of the genres the user likes and in general), plus titles similar to what they liked.
     */
    private suspend fun discoverForTonight(
        mood: String, timeBudget: String, region: String, languages: String?, apps: Set<String>, liked: Set<String>, seed: Long
    ): TonightDiscovery = coroutineScope {
        val picker = TonightPicker
        val options = TonightOptions
        val movies = picker.allowsMovies(timeBudget)
        val apiKey = this@TonightFinder.apiKey()
        val seeds = picker.tasteSeeds(library(), movies, seed)
        val similar = seeds.map { s -> async { s to catalog.fetchTonightSimilar(s, apiKey) } }

        val providerIds = if (apps.isEmpty()) emptyList() else {
            val ids = catalog.fetchProviderIds(region, apiKey)
            apps.mapNotNull { ids[it] }
        }
        val moodGenres = picker.moodGenreIds(mood, movies)
        val anyMood = mood == options.SURPRISE_ME
        val moodKeywords = picker.moodKeywordIds(mood, movies)
        // Apps TMDB doesn't know can't be asked for: without their ids the answer would be titles on any app.
        val canAsk = (anyMood || moodGenres != null || moodKeywords != null) && (apps.isEmpty() || providerIds.isNotEmpty())
        val genreSets = if (anyMood) listOfNotNull(picker.tasteGenreIds(liked, movies)) + listOf(null) else listOf(moodGenres)
        val runtime = when (timeBudget) { options.UNDER_2H_MOVIE -> 120; options.QUICK_EPISODE -> 45; else -> null }
        // The most popular page, and one further down that changes with each opening.
        val pages = listOf(1, 2 + seed.mod(3L).toInt())
        val catalogTitles = if (!canAsk) emptyList() else genreSets.flatMap { g ->
            pages.map { p ->
                async { catalog.fetchTonightCatalog(region, apiKey, languages, g, movies, providerIds, p, runtime, miniseries = timeBudget == options.SHORT_SERIES, keywords = moodKeywords) }
            }
        }.awaitAll().flatten().distinctBy { it.id }
            // Marked as on the user's apps so they are checked early; the check replaces this with live data.
            .let { t -> if (apps.isEmpty()) t else picker.onApps(apps.map { it to t }, region) }

        val similarTo = linkedMapOf<String, String>()
        val similarTitles = similar.awaitAll().flatMap { (s, titles) ->
            titles.onEach { similarTo.getOrPut(it.id) { picker.similarReason(s) } }
        }
        TonightDiscovery(
            (catalogTitles + similarTitles).distinctBy { it.id }, similarTo,
            moodTagged = if (moodKeywords == null) emptySet() else catalogTitles.mapTo(HashSet()) { it.id }
        )
    }

    private val tonightLanguagePoolLock = Mutex()
    private var tonightLanguagePool: Pair<String, List<MediaEntity>>? = null

    /** Recent titles in [language] on the user's apps (up to 4 apps), fetched once per app session. */
    private suspend fun firstLanguageTitlesOnMyApps(language: String?, region: String, apps: Set<String>): List<MediaEntity> {
        if (language == null || apps.isEmpty()) return emptyList()
        val key = "$region|$language|${apps.sorted().joinToString(",")}"
        return tonightLanguagePoolLock.withLock {
            tonightLanguagePool?.takeIf { it.first == key }?.second ?: run {
                val apiKey = this@TonightFinder.apiKey()
                val ids = catalog.fetchProviderIds(region, apiKey)
                val titles = coroutineScope {
                    apps.mapNotNull { app -> ids[app]?.let { app to it } }.take(4).map { (app, id) ->
                        async {
                            app to runCatching { catalog.fetchTitlesOnProvider(id, region, apiKey, language, waiting = true) }
                                .getOrNull()?.let { it.items.take(it.inLanguageCount) }.orEmpty()
                        }
                    }.awaitAll()
                }.let { TonightPicker.onApps(it, region) }
                // An empty result is not cached, so a failed fetch is tried again next time.
                if (titles.isNotEmpty()) tonightLanguagePool = key to titles
                titles
            }
        }
    }

    private val tonightMoodPoolLock = Mutex()
    private val tonightMoodPools = mutableMapOf<String, List<MediaEntity>>()

    /** Well-rated titles of [mood]'s genres in [language] on the user's apps (up to 4), any year; once per app session. */
    private suspend fun firstLanguageMoodTitlesOnMyApps(
        language: String,
        mood: String,
        timeBudget: String,
        region: String,
        apps: Set<String>
    ): List<MediaEntity> {
        if (apps.isEmpty()) return emptyList()
        val picker = TonightPicker
        val movieGenres = if (picker.allowsMovies(timeBudget)) picker.moodGenreIds(mood, isMovie = true) else null
        val tvGenres = if (picker.allowsSeries(timeBudget)) picker.moodGenreIds(mood, isMovie = false) else null
        if (movieGenres == null && tvGenres == null) return emptyList()
        val key = "$region|$language|$movieGenres|$tvGenres|${apps.sorted().joinToString(",")}"
        return tonightMoodPoolLock.withLock {
            tonightMoodPools[key] ?: run {
                val apiKey = this@TonightFinder.apiKey()
                val ids = catalog.fetchProviderIds(region, apiKey)
                val titles = coroutineScope {
                    apps.mapNotNull { app -> ids[app]?.let { app to it } }.take(4).map { (app, id) ->
                        async {
                            app to runCatching {
                                catalog.fetchMoodTitlesOnProvider(
                                    id, region, apiKey, language, movieGenres, tvGenres, picker.MIN_VOTES, waiting = true
                                )
                            }.getOrDefault(emptyList())
                        }
                    }.awaitAll()
                }.let { picker.onApps(it, region) }.filter { it.communityRating >= picker.MIN_RATING }
                // An empty result is not cached, so a failed fetch is tried again next time.
                if (titles.isNotEmpty()) tonightMoodPools[key] = titles
                titles
            }
        }
    }


    /**
     * Picks for tonight. Candidates are shortlisted from local data, then every one is checked live
     * (real runtime, streams in the user's country) before it may be shown. Unverifiable titles are dropped.
     * [onConfirmed] gets the ranked picks so far each time another title passes every check.
     */
    suspend fun find(
        ask: TonightAsk, seed: Long, seenBefore: Set<String>, onConfirmed: (List<TonightPick>) -> Unit
    ): List<TonightPick> = coroutineScope {
        val (mood, timeBudget, audience, watchlistOnly) = ask
        val tracked = library()
        val basePool: List<MediaEntity> = (if (watchlistOnly) {
            tracked.filter { it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH }
        } else {
            tracked.filter {
                it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH || it.getWatchStatusEnum() == WatchStatus.WATCHING
            } + homeTitles()
        }).distinctBy { it.id }
        // Everything fetched goes through this: fetched copies don't know what the user has finished.
        fun current(items: List<MediaEntity>) =
            TonightPicker.candidatesWithLibraryStatus(items, library())
        val liked = PersonalizationEngine.extractTopGenres(
            TonightPicker.likedLibrary(tracked), chosenGenres(), limit = 4
        ).toSet()
        val region = ask.region
        val favNames = favoriteNames()
        val subscribed = ask.apps
        val lang = if (watchlistOnly) null else ask.language
        // Titles in the user's first language on their own apps, so those picks don't depend on
        // which Home rows happen to have loaded (Home mixes all chosen languages in one list).
        val poolLang = TonightPicker.poolLanguage(lang)
        val languagePool = async {
            if (watchlistOnly) emptyList() else firstLanguageTitlesOnMyApps(poolLang, region, subscribed)
        }
        // Well-rated titles of the mood's genres in the first language, any year, on the user's apps
        // (see TonightPicker.wantsMoodPool).
        val moodPool = async {
            if (watchlistOnly || poolLang == null || !TonightPicker.wantsMoodPool(poolLang, mood)) emptyList()
            else firstLanguageMoodTitlesOnMyApps(poolLang, mood, timeBudget, region, subscribed)
        }
        val likelyApps = if (subscribed.isEmpty()) TonightPicker.likelyApps(region) else emptySet()
        val discovery = if (watchlistOnly) TonightDiscovery(emptyList(), emptyMap())
            else discoverForTonight(mood, timeBudget, region, lang, subscribed, liked, seed)
        // Catalog copies first: the same title from Home doesn't say it is on the user's apps.
        val pool = current((discovery.titles + basePool + languagePool.await() + moodPool.await()).distinctBy { it.id })

        val shortlist = TonightPicker.rank(
            pool, mood, timeBudget, audience, liked, favNames, subscribed, region, lang, limit = 80, strict = false,
            similarTo = discovery.similarTo, moodTagged = discovery.moodTagged, seenBefore = seenBefore, seed = seed,
            likelyApps = likelyApps
        ).map { it.media }
        // Verify in batches of 20 and stop as soon as there are enough confirmed picks.
        val verified = mutableListOf<MediaEntity>()
        var picks = emptyList<TonightPick>()
        fun ranked(titles: List<MediaEntity>) = TonightPicker.rank(
            titles, mood, timeBudget, audience, liked, favNames, subscribed, region, lang,
            similarTo = discovery.similarTo, facts = catalog.tonightFacts, moodTagged = discovery.moodTagged, seenBefore = seenBefore, seed = seed,
            likelyApps = likelyApps
        )
        for (batch in shortlist.chunked(20)) {
            val answers = Channel<MediaEntity>(Channel.UNLIMITED)
            val checking = async {
                try {
                    catalog.verifyForTonight(batch, region, apiKey(), limit = 20) { answers.trySend(it) }
                } finally {
                    answers.close()
                }
            }
            // Checked titles are remembered for hours with the status they had then.
            val soFar = verified.toMutableList()
            for (title in answers) {
                soFar += current(listOf(title))
                onConfirmed(ranked(soFar))
            }
            verified += current(checking.await())
            picks = ranked(verified)
            if (picks.size >= 9) break
        }
        if (log != null) {
            log("== $mood | $timeBudget | $audience: ${pool.size} found, ${shortlist.size} shortlisted, ${verified.size} confirmed")
            picks.forEachIndexed { i, p ->
                log("${i + 1}. ${p.media.title} (${p.media.releaseYear}, ${p.media.originalLanguage}) ${p.media.status} ${p.score} " +
                    "★${p.media.communityRating} ${catalog.tonightFacts[p.media.id]} ${p.media.runtimeMinutes}m S${p.media.totalSeasons}E${p.media.totalEpisodes} [${p.media.genres}] ${p.providers} ${p.reason}")
            }
        }
        picks
    }
}
