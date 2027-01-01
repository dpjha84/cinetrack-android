package com.example.ui.viewmodel

import com.example.util.AlertChoices
import com.example.util.OnboardingTitleGoal
import com.example.util.CaughtUpRules
import com.example.util.HomeFeedRules
import com.example.util.UpcomingCalendarRules
import com.example.util.WhatsNewRules
import com.example.util.LanguageSelection
import com.example.util.TonightNudgeWorker
import com.example.util.WeeklySummaryWorker
import kotlinx.coroutines.flow.retry
import com.example.R
import com.example.util.LibraryNotice
import com.example.util.MomentAsk
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.MutableSharedFlow
import com.example.util.libraryTabFor
import com.example.util.ThemeMode
import com.example.util.YearWrapped
import android.widget.Toast
import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.billing.MonetizationManager
import com.example.data.billing.ProAccess
import com.example.data.local.AppDatabase
import com.example.data.local.FavoritePersonEntity
import com.example.data.local.HomeFeedEntryEntity
import com.example.data.local.MediaEntity
import com.example.data.local.OnboardingPreferences
import com.example.data.local.PopularPersonEntity
import com.example.data.local.SampleMediaData
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.CastMemberItem
import com.example.data.model.DecadeStat
import com.example.data.model.GenreStat
import com.example.data.model.HomeCatalogSection
import com.example.data.model.MatchCandidateCard
import com.example.data.model.MatchRoomUiState
import com.example.data.model.MediaType
import com.example.data.model.MonetizationState
import com.example.data.model.MultiSearchCategory
import com.example.data.model.OttMoneySaverSummary
import com.example.data.model.RegionalDefaults
import com.example.data.model.TmdbSearchResultItem
import com.example.data.model.TrailerItem
import com.example.data.model.ViewingStats
import com.example.data.model.WatchAlertEvent
import com.example.data.model.WatchProvidersInfo
import com.example.data.model.WatchStatus
import com.example.data.model.SeasonItem
import com.example.data.model.EpisodeItem
import com.example.data.model.TvWatchStatus
import com.example.data.remote.firebase.CloudSyncPolicy
import com.example.data.remote.firebase.FirebaseAuthHelper
import com.example.data.remote.firebase.FirestoreSyncManager
import com.example.data.remote.firebase.MatchRoomException
import com.example.data.remote.firebase.MatchRoomRepository
import com.example.util.InstallReferrerReader
import com.example.data.remote.tmdb.TmdbPersonDetailDto
import com.example.data.repository.MediaRepository
import com.example.data.repository.TrackingRules
import com.example.util.AnalyticsTracker
import com.example.util.AppStoreActions
import com.example.util.CsvLibraryPorter
import com.example.util.NetworkConnectivityMonitor
import com.example.util.OttMoneySaverCalculator
import com.example.util.RateAppEngagementPolicy
import com.example.util.EpisodeAlerts
import com.example.util.EpisodeAlertRules
import com.example.util.RewardedTrialAdManager
import com.example.util.WatchAlertsManager
import com.example.util.WatchAlertsWorker
import com.example.util.WrappedCardExporter
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import com.example.util.TodayItem
import com.example.data.model.WatchAlertType
import com.example.util.TodayRules
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.withLock
import java.util.UUID

/** Pages of OnboardingScreen. First setup is Welcome, then the apps question; the other two open later, from Home. */
/** Wait after the last answer on the apps page before looking for picks. */
private const val SETUP_SEARCH_PAUSE_MS = 800L

const val STEP_WELCOME = 0
const val STEP_TASTE = 1
const val STEP_APPS = 2
const val STEP_TITLES = 3

enum class LibraryTab(val label: String) {
    WATCHING("Watching"),
    PLAN_TO_WATCH("Watchlist"),
    COMPLETED("Completed"),
    FAVORITES("Favorites"),
    ALL_TRACKED("All Logged")
}

enum class SortOption(val label: String) {
    RECENT("Recently Active"),
    NEXT_EPISODE("Next Episode"),
    TITLE("Title (A-Z)"),
    RATING("Highest Rated"),
    YEAR("Release Year")
}

enum class TrendingFilterCategory(val label: String) {
    ALL("All Trending"),
    MOVIES("Movies"),
    TV_SHOWS("TV Shows")
}

enum class TrailerCategory(val label: String) {
    ALL("All"),
    NOW_PLAYING("Now Playing"),
    UPCOMING("Upcoming"),
    MOVIES("Movies"),
    TV_SHOWS("Series")
}

enum class TopRatedTab(val label: String) {
    MOVIES("Top Rated Movies"),
    TV_SERIES("Top Rated Series")
}

data class HomeSectionPaginationState(
    val visibleLimit: Int = 24,
    val lastTmdbPage: Int = 1,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true
)

data class HomeSectionGridUiState(
    val section: HomeCatalogSection? = null,
    val items: List<MediaEntity> = emptyList(),
    val people: List<TmdbSearchResultItem.Person> = emptyList(),
    val totalAvailableCount: Int = 0,
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = true
)

internal fun <T> mergeAppendOnlyById(
    existingOrderedIds: MutableList<String>,
    candidates: List<T>,
    idSelector: (T) -> String
): List<T> {
    val candidateById = LinkedHashMap<String, T>(candidates.size)
    for (item in candidates) {
        val id = idSelector(item)
        if (id.isNotBlank() && !candidateById.containsKey(id)) {
            candidateById[id] = item
        }
    }
    existingOrderedIds.retainAll(candidateById.keys)
    val seen = existingOrderedIds.toHashSet()
    for (item in candidates) {
        val id = idSelector(item)
        if (id.isNotBlank() && seen.add(id)) {
            existingOrderedIds.add(id)
        }
    }
    return existingOrderedIds.mapNotNull { candidateById[it] }
}

internal fun filterAndSortLibraryForTab(
    items: List<MediaEntity>,
    tab: LibraryTab,
    sort: SortOption,
    collection: String?,
    monState: MonetizationState,
    regionCode: String,
    caughtUp: Map<String, CaughtUpRules.State> = emptyMap()
): List<MediaEntity> {
    val filtered = items.filter { item ->
        val matchesTab = when (tab) {
            LibraryTab.WATCHING -> item.getWatchStatusEnum() == WatchStatus.WATCHING
            LibraryTab.PLAN_TO_WATCH -> item.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH
            LibraryTab.COMPLETED -> item.getWatchStatusEnum() == WatchStatus.COMPLETED
            LibraryTab.FAVORITES -> item.isFavorite
            LibraryTab.ALL_TRACKED -> true
        }

        val matchesCollection = collection == null || item.customWatchlist == collection

        val matchesMyApps = if (monState.streamOnMyAppsOnly && monState.subscribedProviders.isNotEmpty()) {
            OttMoneySaverCalculator.matchesAnySubscribedApp(
                media = item,
                regionCode = regionCode,
                subscribedCanonicalNames = monState.subscribedProviders
            )
        } else {
            true
        }

        matchesTab && matchesCollection && matchesMyApps
    }

    return when (sort) {
        SortOption.RECENT -> filtered.sortedByDescending { it.lastWatchedDate ?: it.createdAt }
        SortOption.NEXT_EPISODE -> CaughtUpRules.sortByNextEpisode(filtered, caughtUp)
        SortOption.TITLE -> filtered.sortedBy { it.title.lowercase() }
        SortOption.RATING -> filtered.sortedByDescending {
            if (it.userRating > 0) it.getUserRatingOutOfTen() else it.communityRating
        }
        SortOption.YEAR -> filtered.sortedByDescending { it.releaseYear }
    }
}

@OptIn(FlowPreview::class)
class MediaViewModel(application: Application) : AndroidViewModel(application) {

    private companion object {
        const val TODAY_PREFS = "watchpilot_today"
        const val TOP_PICKS_PREFS = "watchpilot_top_picks"
        const val HOME_PREFS = "watchpilot_home"
    }

    val firestoreSyncManager = FirestoreSyncManager(application)

    private val connectivityMonitor = NetworkConnectivityMonitor(application)

    private val repository: MediaRepository = run {
        val db = AppDatabase.getDatabase(application)
        MediaRepository(
            db.mediaDao(),
            db.preferencesDao(),
            db.searchHistoryDao(),
            db.customCollectionDao(),
            db.tvProgressDao(),
            db.favoritePersonDao(),
            firestoreSyncManager,
            db.popularPersonDao(),
            db.tvEpisodeCacheDao(),
            db.cachedPersonDao(),
            db.cachedSearchDao(),
            earlierStatusStore = com.example.data.repository.EarlierStatusStore(application),
            homeFeedDao = db.homeFeedDao()
        )
    }

    val isOffline: StateFlow<Boolean> = connectivityMonitor.isOnline
        .map { !it }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            !connectivityMonitor.isOnline.value
        )

    // Authentication & Cloud Sync
    val currentUser: StateFlow<FirebaseUser?> = FirebaseAuthHelper.currentUser
    val isGuest: StateFlow<Boolean> = FirebaseAuthHelper.isGuest
    val isSyncingCloud = MutableStateFlow(false)
    val syncStatusMessage = MutableStateFlow<String?>(null)
    private var syncJob: kotlinx.coroutines.Job? = null
    private var activeSyncUid: String? = null
    private var signOutJob: kotlinx.coroutines.Job? = null

    // WatchPilot Monetization, AI & Live Match Room Services
    val monetizationManager = MonetizationManager(
        context = application,
        scope = viewModelScope,
        onSyncEntitlementToCloud = { updatedState ->
            val uid = currentUser.value?.uid
            if (!uid.isNullOrBlank()) {
                firestoreSyncManager.uploadMonetizationEntitlement(
                    uid, updatedState,
                    weeklySummary = WeeklySummaryWorker.isEnabled(application),
                    tonightNudge = TonightNudgeWorker.isEnabled(application)
                )
            }
        }
    )
    val monetizationState: StateFlow<MonetizationState> = monetizationManager.state

    private val matchRoomRepo by lazy {
        MatchRoomRepository(
            firestore = firestoreSyncManager.firestore,
            auth = Firebase.auth
        )
    }
    private var matchRoomObserverJob: kotlinx.coroutines.Job? = null


    private val _episodeAlertShows = MutableStateFlow(EpisodeAlerts.selected(application))
    val episodeAlertShows: StateFlow<List<String>> = _episodeAlertShows.asStateFlow()

    private val _watchAlerts = MutableStateFlow(WatchAlertsManager.loadRecentAlerts(application))
    val watchAlerts: StateFlow<List<WatchAlertEvent>> = _watchAlerts.asStateFlow()

    private val _matchRoomState = MutableStateFlow<MatchRoomUiState>(MatchRoomUiState.Idle)
    val matchRoomState: StateFlow<MatchRoomUiState> = _matchRoomState.asStateFlow()
    val skippedMatchCandidateIds = MutableStateFlow<Set<String>>(emptySet())

    val isImportingCsv = MutableStateFlow(false)
    val csvImportMessage = MutableStateFlow<String?>(null)

    // Global Sheet Visibility Controls
    val showPaywallSheet = MutableStateFlow(false)
    val paywallTriggerReason = MutableStateFlow<String?>(null)

    /** Null when the Tonight picker is closed; true means pick only from the watchlist. */
    val tonightPickerWatchlistOnly = MutableStateFlow<Boolean?>(null)

    /** Guests' free Tonight sessions used so far (see [GuestTonightTrial]); signed-in people are never limited. */
    val guestTonightSessionsUsed = MutableStateFlow(com.example.util.GuestTonightTrial.used(application))

    /** True while Tonight is open as the last step of first setup: a gift, not one of a guest's free sessions. */
    val tonightIsFirstOpening = MutableStateFlow(false)

    /** [firstOpening]: opened by first setup, straight after the apps question. */
    fun openTonightPicker(watchlistOnly: Boolean, firstOpening: Boolean = false) {
        val signedIn = currentUser.value != null
        val used = guestTonightSessionsUsed.value
        if (!firstOpening && !com.example.util.GuestTonightTrial.canOpen(signedIn, used)) {
            // The ask comes here, when Tonight is opened after the last free session, never mid-pick.
            AnalyticsTracker.logEvent("tonight_trial_wall", mapOf("used" to used.toString()))
            requestSignIn(com.example.util.GuestTonightTrial.signInReason(trackedMedia.value.size))
            return
        }
        // Tonight is a screen under title pages, so a title left open (say, when a notification
        // opens Tonight) would cover it.
        closeOverlays()
        selectPersonForDetail(null)
        selectMedia(null)
        tonightIsFirstOpening.value = firstOpening
        tonightPickerWatchlistOnly.value = watchlistOnly
        tonightSessionCounted = false
        seenQuestionTitles.value = emptyList()
        // Picks already being found during the apps question keep the seed they started with.
        if (!firstOpening || setupSearch == null) newTonightSeed()
        tonightWaitingSince = android.os.SystemClock.elapsedRealtime()
        tonightLeftLogged = false
        _tonightUi.value = TonightUiState()
        loadTonightPicks(homeIfEmpty = firstOpening)
        AnalyticsTracker.logEvent("tonight_picker_open", mapOf("source" to tonightSource()))
    }

    /** New for each opening: picks vary from one evening to the next but stay put while Tonight is open. */
    private var tonightSeed = 0L
    /** Titles shown on earlier openings this week. */
    private var tonightSeenBefore: Set<String> = emptySet()

    private fun newTonightSeed() {
        tonightSeed = System.nanoTime()
        tonightSeenBefore = com.example.util.TonightHistory.recent(getApplication())
    }

    /** When the open Tonight screen started waiting for its first pick; null once one is there. */
    private var tonightWaitingSince: Long? = null
    private var tonightLeftLogged = false

    /** Someone left Tonight before it had shown a single pick: [how] is "back" or "app_left". Once per opening. */
    private fun logLeftWhileWaiting(how: String) {
        val since = tonightWaitingSince ?: return
        if (tonightLeftLogged) return
        tonightLeftLogged = true
        AnalyticsTracker.logTonightLeftWaiting(android.os.SystemClock.elapsedRealtime() - since, how, tonightSource())
    }

    /** Everything the picks depend on that the user chose: a search is only reused for the same answers. */
    private data class TonightAsk(
        val mood: String, val time: String, val audience: String, val watchlistOnly: Boolean,
        val apps: Set<String>, val language: String?, val region: String
    )

    /** One search for picks. [confirmed] grows, best first, while it runs; [result] is the full list. */
    private class TonightSearch(
        val ask: TonightAsk,
        val confirmed: StateFlow<List<com.example.util.TonightPick>>,
        val result: kotlinx.coroutines.Deferred<List<com.example.util.TonightPick>>
    )

    /** Started during the apps question for the answers so far, so Tonight opens with picks. */
    private var setupSearch: TonightSearch? = null

    private fun tonightAsk(
        mood: String, time: String, audience: String, watchlistOnly: Boolean,
        languageCode: String = userPreferences.value.languageCode,
        filterByLanguage: Boolean = userPreferences.value.filterCatalogByLanguage
    ) = TonightAsk(
        mood, time, audience, watchlistOnly, monetizationState.value.subscribedProviders,
        languageCode.takeIf { filterByLanguage && !com.example.util.LanguageSelection.isAll(it) },
        effectiveRegionCode.value
    )

    private fun startTonightSearch(ask: TonightAsk): TonightSearch {
        val confirmed = MutableStateFlow<List<com.example.util.TonightPick>>(emptyList())
        return TonightSearch(ask, confirmed, viewModelScope.async { tonightPicks(ask) { confirmed.value = it } })
    }

    private fun prepareSetupPicks() {
        val languages = onboardingLanguages.value?.let { LanguageSelection.join(it) }
        val first = TonightUiState()
        // The same reading of the answers as in finishAppsQuestion.
        val ask = if (languages == null) tonightAsk(first.mood, first.time, first.audience, watchlistOnly = false)
            else tonightAsk(first.mood, first.time, first.audience, watchlistOnly = false, languages, !LanguageSelection.isAll(languages))
        if (setupSearch?.ask == ask) return
        dropSetupPicks()
        newTonightSeed()
        setupSearch = startTonightSearch(ask)
    }

    private fun dropSetupPicks() {
        setupSearch?.result?.cancel()
        setupSearch = null
    }

    private data class TonightDiscovery(
        val titles: List<MediaEntity>, val similarTo: Map<String, String>, val moodTagged: Set<String> = emptySet()
    )

    /**
     * New titles for Tonight from the whole catalog, whatever Home has loaded: of the mood (or, for Any
     * Mood, of the genres the user likes and in general), plus titles similar to what they liked.
     */
    private suspend fun discoverForTonight(
        mood: String, timeBudget: String, region: String, languages: String?, apps: Set<String>, liked: Set<String>
    ): TonightDiscovery = coroutineScope {
        val picker = com.example.util.TonightPicker
        val options = com.example.util.TonightOptions
        val movies = picker.allowsMovies(timeBudget)
        val apiKey = getActiveTmdbApiKey()
        val seeds = picker.tasteSeeds(trackedMedia.value, movies, tonightSeed)
        val similar = seeds.map { s -> async { s to repository.fetchTonightSimilar(s, apiKey) } }

        val providerIds = if (apps.isEmpty()) emptyList() else {
            val ids = repository.fetchProviderIds(region, apiKey)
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
        val pages = listOf(1, 2 + Math.floorMod(tonightSeed, 3L).toInt())
        val catalogTitles = if (!canAsk) emptyList() else genreSets.flatMap { g ->
            pages.map { p ->
                async { repository.fetchTonightCatalog(region, apiKey, languages, g, movies, providerIds, p, runtime, miniseries = timeBudget == options.SHORT_SERIES, keywords = moodKeywords) }
            }
        }.awaitAll().flatten().distinctBy { it.id }
            // Marked as on the user's apps so they are checked early; the check replaces this with live data.
            .let { t -> if (apps.isEmpty()) t else picker.onApps(apps.map { it to t }, region) }

        val similarTo = linkedMapOf<String, String>()
        val similarTitles = similar.awaitAll().flatMap { (s, titles) ->
            titles.onEach { similarTo.putIfAbsent(it.id, picker.similarReason(s)) }
        }
        TonightDiscovery(
            (catalogTitles + similarTitles).distinctBy { it.id }, similarTo,
            moodTagged = if (moodKeywords == null) emptySet() else catalogTitles.mapTo(HashSet()) { it.id }
        )
    }

    private val tonightLanguagePoolLock = kotlinx.coroutines.sync.Mutex()
    private var tonightLanguagePool: Pair<String, List<MediaEntity>>? = null

    /** Recent titles in [language] on the user's apps (up to 4 apps), fetched once per app session. */
    private suspend fun firstLanguageTitlesOnMyApps(language: String?, region: String, apps: Set<String>): List<MediaEntity> {
        if (language == null || apps.isEmpty()) return emptyList()
        val key = "$region|$language|${apps.sorted().joinToString(",")}"
        return tonightLanguagePoolLock.withLock {
            tonightLanguagePool?.takeIf { it.first == key }?.second ?: run {
                val apiKey = getActiveTmdbApiKey()
                val ids = repository.fetchProviderIds(region, apiKey)
                val titles = coroutineScope {
                    apps.mapNotNull { app -> ids[app]?.let { app to it } }.take(4).map { (app, id) ->
                        async {
                            app to runCatching { repository.fetchTitlesOnProvider(id, region, apiKey, language, waiting = true) }
                                .getOrNull()?.let { it.items.take(it.inLanguageCount) }.orEmpty()
                        }
                    }.awaitAll()
                }.let { com.example.util.TonightPicker.onApps(it, region) }
                // An empty result is not cached, so a failed fetch is tried again next time.
                if (titles.isNotEmpty()) tonightLanguagePool = key to titles
                titles
            }
        }
    }

    private val tonightMoodPoolLock = kotlinx.coroutines.sync.Mutex()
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
        val picker = com.example.util.TonightPicker
        val movieGenres = if (picker.allowsMovies(timeBudget)) picker.moodGenreIds(mood, isMovie = true) else null
        val tvGenres = if (picker.allowsSeries(timeBudget)) picker.moodGenreIds(mood, isMovie = false) else null
        if (movieGenres == null && tvGenres == null) return emptyList()
        val key = "$region|$language|$movieGenres|$tvGenres|${apps.sorted().joinToString(",")}"
        return tonightMoodPoolLock.withLock {
            tonightMoodPools[key] ?: run {
                val apiKey = getActiveTmdbApiKey()
                val ids = repository.fetchProviderIds(region, apiKey)
                val titles = coroutineScope {
                    apps.mapNotNull { app -> ids[app]?.let { app to it } }.take(4).map { (app, id) ->
                        async {
                            app to runCatching {
                                repository.fetchMoodTitlesOnProvider(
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

    /** Set once picks have been shown since the picker was last opened: one Tonight session. */
    private var tonightSessionCounted = false

    private fun tonightSource(): String = when {
        tonightPickerWatchlistOnly.value == true -> "library"
        tonightIsFirstOpening.value -> "setup"
        else -> "home"
    }

    /** A pick was acted on: [action] is "open", "watchlist" or "watch". The Google Ads in-app conversion. */
    fun onTonightPickChosen(media: MediaEntity, action: String, provider: String? = null) {
        AnalyticsTracker.logTonightPickChosen(
            mediaId = media.id,
            mediaType = media.getMediaTypeEnum(),
            action = action,
            provider = provider,
            source = tonightSource()
        )
        // One question per visit: after a save, the reminder about that title goes first.
        if (action != "watchlist" || !mayAskAboutReminder()) askWhichWereSeen()
    }

    fun closeTonightPicker() {
        if (tonightPickerWatchlistOnly.value != null) logLeftWhileWaiting("back")
        tonightWaitingSince = null
        tonightJob?.cancel()
        tonightPickerWatchlistOnly.value = null
        tonightIsFirstOpening.value = false
    }

    /** What the Tonight screen shows. Kept here so it is unchanged after opening a title and coming back. */
    data class TonightUiState(
        val mood: String = com.example.util.TonightOptions.moods[0],
        val time: String = com.example.util.TonightOptions.ANY_LENGTH_MOVIE,
        val audience: String = com.example.util.TonightOptions.audiences[0],
        val page: Int = 0,
        /** Null while the picks are being checked against live data. */
        val picks: List<com.example.util.TonightPick>? = null,
        /** True while more picks are being checked under the ones already shown. */
        val stillLooking: Boolean = false,
        /** The user's apps when [picks] were asked for. */
        val apps: Set<String> = emptySet()
    )

    private val _tonightUi = MutableStateFlow(TonightUiState())
    private var tonightJob: Job? = null

    fun setTonightOptions(mood: String, time: String, audience: String) {
        val current = _tonightUi.value
        if (current.mood == mood && current.time == time && current.audience == audience) return
        _tonightUi.value = current.copy(mood = mood, time = time, audience = audience)
        loadTonightPicks()
    }

    fun setTonightPage(page: Int) {
        // Forward is "Show me others"; the way back to the top picks isn't counted.
        if (page > _tonightUi.value.page) AnalyticsTracker.logTonightMorePicks(page + 1, tonightSource())
        _tonightUi.value = _tonightUi.value.copy(page = page)
        recordTonightShown()
        askWhichWereSeen()
    }

    /** The languages chosen on Tonight: the same setting as Home and Profile, then new picks. */
    fun setTonightLanguages(codes: List<String>) {
        val prefs = userPreferences.value
        val chosen = com.example.util.LanguageSelection.join(codes)
        val filter = !com.example.util.LanguageSelection.isAll(chosen)
        if (chosen == prefs.languageCode && filter == prefs.filterCatalogByLanguage) return
        AnalyticsTracker.logEvent(
            "tonight_language_change",
            mapOf("languages" to com.example.util.LanguageSelection.parse(chosen).size.toString(), "source" to tonightSource())
        )
        tonightJob?.cancel()
        _tonightUi.value = _tonightUi.value.copy(page = 0, picks = null, stillLooking = false)
        viewModelScope.launch {
            updatePreferences(prefs.copy(languageCode = chosen, filterCatalogByLanguage = filter))
            // The picks read the saved setting, so wait until it is there.
            withTimeoutOrNull(3_000) { userPreferences.first { it.languageCode == chosen && it.filterCatalogByLanguage == filter } }
            if (tonightPickerWatchlistOnly.value != null) loadTonightPicks()
        }
    }

    // ---- "Seen any of these?" under the picks

    /** The titles asked about; empty while the question isn't shown. */
    val seenQuestionTitles = MutableStateFlow<List<MediaEntity>>(emptyList())
    /** Titles saved from the question since it appeared. */
    val seenQuestionSaved = MutableStateFlow(0)
    private val seenQuestionShown = mutableSetOf<String>()

    /** Called once the picks have been looked at: "Show me others", or a pick was acted on. */
    private fun askWhichWereSeen() {
        if (tonightPickerWatchlistOnly.value != false || seenQuestionTitles.value.isNotEmpty()) return
        if (OnboardingTitleGoal.addedCount(trackedMedia.value) >= com.example.util.SeenTitles.ENOUGH_TITLES) return
        if (!mayAsk(MomentAsk.Question.SEEN)) return
        viewModelScope.launch {
            if (seenTitlesOutdated()) loadSeenTitles()
            val picks = _tonightUi.value.picks.orEmpty().mapTo(HashSet()) { it.media.id }
            val titles = com.example.util.SeenTitles.first(onboardingPopularTitles.value, trackedMedia.value, picks)
            // One or two posters would look like leftovers; Tonight may also have been closed meanwhile.
            if (titles.size < com.example.util.SeenTitles.SLOTS || tonightPickerWatchlistOnly.value != false) return@launch
            if (!claimAsk(MomentAsk.Question.SEEN)) return@launch
            seenQuestionShown.clear()
            seenQuestionShown += titles.map { it.id } + picks
            seenQuestionSaved.value = 0
            seenQuestionTitles.value = titles
        }
    }

    /** One tap on "Seen any of these?": saved like a tick on "Tap a few you've enjoyed", and another takes its place. */
    fun onSeenTitleTapped(media: MediaEntity) {
        if (seenQuestionTitles.value.none { it.id == media.id }) return
        val next = com.example.util.SeenTitles.replace(
            seenQuestionTitles.value, media.id, onboardingPopularTitles.value, trackedMedia.value, seenQuestionShown
        )
        seenQuestionShown += next.map { it.id }
        seenQuestionTitles.value = next
        seenQuestionSaved.value += 1
        answerAsk(MomentAsk.Question.SEEN, yes = true)
        viewModelScope.launch { setEnjoyed(media, enjoyed = true, surface = "tonight_seen") }
    }

    fun dismissSeenQuestion() {
        seenQuestionTitles.value = emptyList()
        // After a few taps "Done" is not a no.
        if (seenQuestionSaved.value == 0) answerAsk(MomentAsk.Question.SEEN, yes = false)
    }

    /** Remembers the three titles on screen, so the next opening starts with others. */
    private fun recordTonightShown() {
        val ui = _tonightUi.value
        val size = com.example.util.TonightPicker.PAGE
        com.example.util.TonightHistory.record(getApplication(), ui.picks.orEmpty().drop(ui.page * size).take(size).map { it.media.id })
    }

    private fun loadTonightPicks(afterHomeRows: Boolean = false, homeIfEmpty: Boolean = false) {
        tonightJob?.cancel()
        val apps = monetizationState.value.subscribedProviders
        _tonightUi.value = _tonightUi.value.copy(page = 0, picks = null, stillLooking = false, apps = apps)
        val asked = _tonightUi.value
        tonightJob = viewModelScope.launch {
            if (afterHomeRows) homeRowsJob?.join()
            val ask = tonightAsk(asked.mood, asked.time, asked.audience, tonightPickerWatchlistOnly.value == true)
            val prepared = setupSearch?.takeIf { it.ask == ask }
            if (prepared == null) dropSetupPicks()
            setupSearch = null
            var firstInSession = false
            fun shown(picks: List<com.example.util.TonightPick>) {
                if (picks.isNotEmpty() && noteFirstPicks(prepared != null)) firstInSession = true
                recordTonightShown()
            }
            // The picks of [search], the first of them on screen before the rest are checked.
            suspend fun follow(search: TonightSearch): List<com.example.util.TonightPick> = try {
                val early = launch {
                    delay(com.example.util.FirstPicks.TOGETHER_MS)
                    search.confirmed.collect { confirmed ->
                        val before = _tonightUi.value.picks.orEmpty()
                        val now = com.example.util.FirstPicks.next(before, confirmed)
                        if (now.size > before.size) {
                            _tonightUi.value = _tonightUi.value.copy(picks = now, stillLooking = true)
                            shown(now)
                        }
                    }
                }
                try { search.result.await() } finally { early.cancel() }
            } catch (e: CancellationException) {
                search.result.cancel()
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                emptyList()
            }
            // Nothing found while apps were chosen may only mean the connection dropped then: ask again.
            val ranked = prepared?.let { follow(it) }.orEmpty().ifEmpty { follow(startTonightSearch(ask)) }
            ensureActive()
            val picks = com.example.util.FirstPicks.finish(_tonightUi.value.picks.orEmpty(), ranked)
            if (homeIfEmpty && picks.isEmpty()) {
                // Offline or nothing found: a new user should meet Home, not an empty page.
                AnalyticsTracker.logEvent("onboarding_picks_empty")
                tonightWaitingSince = null
                closeTonightPicker()
                Toast.makeText(getApplication(), R.string.first_picks_empty, Toast.LENGTH_LONG).show()
                return@launch
            }
            _tonightUi.value = _tonightUi.value.copy(picks = picks, stillLooking = false)
            shown(picks)
            // An answer too, though an empty one: leaving now isn't giving up on the wait.
            tonightWaitingSince = null
            AnalyticsTracker.logTonightPicksShown(
                count = picks.size,
                mood = asked.mood,
                timeBudget = asked.time,
                audience = asked.audience,
                source = tonightSource(),
                hasApps = ask.apps.isNotEmpty(),
                firstInSession = firstInSession
            )
        }
    }

    /** The first pick of this opening is on screen; false when one was there already. */
    private fun noteFirstPicks(prepared: Boolean): Boolean {
        tonightWaitingSince?.let {
            if (BuildConfig.DEBUG) android.util.Log.d("WatchPilotTonight", "first pick after ${android.os.SystemClock.elapsedRealtime() - it} ms, prepared=$prepared")
            AnalyticsTracker.logTonightFirstPick(android.os.SystemClock.elapsedRealtime() - it, prepared, tonightSource())
        }
        tonightWaitingSince = null
        if (tonightSessionCounted) return false
        tonightSessionCounted = true
        if (com.example.util.GuestTonightTrial.shouldCount(currentUser.value != null, true, tonightIsFirstOpening.value)) {
            val usedNow = com.example.util.GuestTonightTrial.recordSession(getApplication())
            guestTonightSessionsUsed.value = usedNow
            AnalyticsTracker.logEvent(
                "tonight_trial_session",
                mapOf("used" to usedNow.toString(), "left" to com.example.util.GuestTonightTrial.remaining(usedNow).toString())
            )
        }
        return true
    }

    /** The bell on Home. Kept here so it is open again after Back from a title opened in it. */
    val actionCenterOpen = MutableStateFlow(false)

    private fun closeOverlays() {
        closeTonightPicker()
        upcomingCalendarOpen.value = false
        actionCenterOpen.value = false
    }

    /** Logo for a streaming app name, as seen in Tonight's live provider checks. */
    fun logoForProvider(name: String): String? = repository.logoForProvider(name)

    /**
     * Picks for tonight. Candidates are shortlisted from local data, then every one is checked live
     * (real runtime, streams in the user's country) before it may be shown. Unverifiable titles are dropped.
     * [onConfirmed] gets the ranked picks so far each time another title passes every check.
     */
    private suspend fun tonightPicks(
        ask: TonightAsk, onConfirmed: (List<com.example.util.TonightPick>) -> Unit
    ): List<com.example.util.TonightPick> = coroutineScope {
        val (mood, timeBudget, audience, watchlistOnly) = ask
        val tracked = trackedMedia.value
        val basePool: List<MediaEntity> = (if (watchlistOnly) {
            tracked.filter { it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH }
        } else {
            tracked.filter {
                it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH || it.getWatchStatusEnum() == WatchStatus.WATCHING
            } + pickedForYouItems.value + trendingItems.value + popularHomeItems.value + nowPlayingHomeItems.value +
                // Titles already known to stream on the user's own apps in their country.
                homeMyApps.value?.byApp?.values?.flatten().orEmpty() +
                homeProviderRows.value.flatMap { it.items }
        }).distinctBy { it.id }
        // Everything fetched goes through this: fetched copies don't know what the user has finished.
        fun current(items: List<MediaEntity>) =
            com.example.util.TonightPicker.candidatesWithLibraryStatus(items, trackedMedia.value)
        val liked = com.example.util.PersonalizationEngine.extractTopGenres(
            com.example.util.TonightPicker.likedLibrary(tracked), onboardingSelectedGenres.value, limit = 4
        ).toSet()
        val region = ask.region
        val favNames = favoritePeople.value.map { it.name }.toSet()
        val subscribed = ask.apps
        val lang = if (watchlistOnly) null else ask.language
        // Titles in the user's first language on their own apps, so those picks don't depend on
        // which Home rows happen to have loaded (Home mixes all chosen languages in one list).
        val poolLang = com.example.util.TonightPicker.poolLanguage(lang)
        val languagePool = async {
            if (watchlistOnly) emptyList() else firstLanguageTitlesOnMyApps(poolLang, region, subscribed)
        }
        // Well-rated titles of the mood's genres in the first language, any year, on the user's apps
        // (see TonightPicker.wantsMoodPool).
        val moodPool = async {
            if (watchlistOnly || poolLang == null || !com.example.util.TonightPicker.wantsMoodPool(poolLang, mood)) emptyList()
            else firstLanguageMoodTitlesOnMyApps(poolLang, mood, timeBudget, region, subscribed)
        }
        val likelyApps = if (subscribed.isEmpty()) com.example.util.TonightPicker.likelyApps(region) else emptySet()
        val discovery = if (watchlistOnly) TonightDiscovery(emptyList(), emptyMap())
            else discoverForTonight(mood, timeBudget, region, lang, subscribed, liked)
        // Catalog copies first: the same title from Home doesn't say it is on the user's apps.
        val pool = current((discovery.titles + basePool + languagePool.await() + moodPool.await()).distinctBy { it.id })

        val shortlist = com.example.util.TonightPicker.rank(
            pool, mood, timeBudget, audience, liked, favNames, subscribed, region, lang, limit = 80, strict = false,
            similarTo = discovery.similarTo, moodTagged = discovery.moodTagged, seenBefore = tonightSeenBefore, seed = tonightSeed,
            likelyApps = likelyApps
        ).map { it.media }
        // Verify in batches of 20 and stop as soon as there are enough confirmed picks.
        val verified = mutableListOf<MediaEntity>()
        var picks = emptyList<com.example.util.TonightPick>()
        fun ranked(titles: List<MediaEntity>) = com.example.util.TonightPicker.rank(
            titles, mood, timeBudget, audience, liked, favNames, subscribed, region, lang,
            similarTo = discovery.similarTo, facts = repository.tonightFacts, moodTagged = discovery.moodTagged, seenBefore = tonightSeenBefore, seed = tonightSeed,
            likelyApps = likelyApps
        )
        for (batch in shortlist.chunked(20)) {
            val answers = kotlinx.coroutines.channels.Channel<MediaEntity>(kotlinx.coroutines.channels.Channel.UNLIMITED)
            val checking = async {
                try {
                    repository.verifyForTonight(batch, region, getActiveTmdbApiKey(), limit = 20) { answers.trySend(it) }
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
        // Shows the ranking while testing: adb logcat -s WatchPilotTonight
        if (BuildConfig.DEBUG) {
            android.util.Log.d("WatchPilotTonight", "== $mood | $timeBudget | $audience: ${pool.size} found, ${shortlist.size} shortlisted, ${verified.size} confirmed")
            picks.forEachIndexed { i, p ->
                android.util.Log.d("WatchPilotTonight", "${i + 1}. ${p.media.title} (${p.media.releaseYear}, ${p.media.originalLanguage}) ${p.media.status} ${"%.1f".format(p.score)} " +
                    "★${p.media.communityRating} ${repository.tonightFacts[p.media.id]} ${p.media.runtimeMinutes}m S${p.media.totalSeasons}E${p.media.totalEpisodes} [${p.media.genres}] ${p.providers} ${p.reason}")
            }
        }
        picks
    }
    val showSwipeMatchSheet = MutableStateFlow(false)
    val showOttMoneySaverSheet = MutableStateFlow(false)
    val showStreamingAppsSheet = MutableStateFlow(false)
    private var streamingAppsSource = ""
    val showLegalComplianceDialog = MutableStateFlow(false)
    val reviewRequested = MutableStateFlow(false)
    private var rateAppPromptShownThisSession = false

    // New-User Onboarding & Home Personalization ("Top Picks For You")
    private val _hasCompletedOnboarding = MutableStateFlow(
        OnboardingPreferences.hasCompletedOnboarding(application)
    )
    val hasCompletedOnboarding: StateFlow<Boolean> = _hasCompletedOnboarding.asStateFlow()

    // One-time "What's new" for people who updated from an earlier version. A fresh install is marked as seen.
    private val _showWhatsNew = MutableStateFlow(
        WhatsNewRules.shouldShow(
            OnboardingPreferences.hasCompletedOnboarding(application),
            OnboardingPreferences.whatsNewSeenVersion(application),
            WhatsNewRules.SHEET_VERSION
        )
    )
    val showWhatsNew: StateFlow<Boolean> = _showWhatsNew.asStateFlow()
    /** Set by the What's new sheet; Profile opens its Region and language dialog once and clears it. */
    val openRegionLanguageRequest = MutableStateFlow(false)

    init {
        if (!OnboardingPreferences.hasCompletedOnboarding(application)) {
            OnboardingPreferences.setWhatsNewSeenVersion(application, BuildConfig.VERSION_CODE)
        }
    }

    fun dismissWhatsNew() {
        _showWhatsNew.value = false
        OnboardingPreferences.setWhatsNewSeenVersion(getApplication(), BuildConfig.VERSION_CODE)
    }
    private val _analyticsEnabled = MutableStateFlow(
        OnboardingPreferences.isAnalyticsEnabled(application)
    )
    val analyticsEnabled: StateFlow<Boolean> = _analyticsEnabled.asStateFlow()
    private val _themeMode = MutableStateFlow(
        OnboardingPreferences.getThemeMode(application)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()
    private val _hasDismissedGuestSaveBanner = MutableStateFlow(
        OnboardingPreferences.hasDismissedGuestSaveBanner(application)
    )
    val hasDismissedGuestSaveBanner: StateFlow<Boolean> = _hasDismissedGuestSaveBanner.asStateFlow()
    val onboardingStep = MutableStateFlow(0)

    /** True when the person reopens setup from Tune or Profile: taste only, apps stay in Money saver. */
    val onboardingIsRetune = MutableStateFlow(false)

    /** Setup opened straight on "titles you've watched" from Home: back and Done return to Home. */
    val onboardingTitlesOnly = MutableStateFlow(false)
    val onboardingAuthLoading = MutableStateFlow(false)
    val onboardingAuthError = MutableStateFlow<String?>(null)

    private val _onboardingSelectedGenres = MutableStateFlow(
        OnboardingPreferences.getSelectedGenres(application)
    )
    val onboardingSelectedGenres: StateFlow<Set<String>> = _onboardingSelectedGenres.asStateFlow()

    val onboardingPopularPeople = MutableStateFlow<List<TmdbSearchResultItem.Person>>(emptyList())
    val onboardingPersonQuery = MutableStateFlow("")
    val onboardingPersonSearchResults = MutableStateFlow<List<TmdbSearchResultItem.Person>>(emptyList())
    val isLoadingOnboardingPeople = MutableStateFlow(false)

    val onboardingPopularTitles = MutableStateFlow<List<MediaEntity>>(emptyList())
    val onboardingTitleQuery = MutableStateFlow("")
    val onboardingTitleSearchResults = MutableStateFlow<List<MediaEntity>>(emptyList())
    val isLoadingOnboardingTitles = MutableStateFlow(false)

    val pickedForYouItems = MutableStateFlow<List<MediaEntity>>(emptyList())
    val isLoadingPickedForYou = MutableStateFlow(false)
    private var pickedForYouJob: kotlinx.coroutines.Job? = null
    private var restoreTopPicksJob: kotlinx.coroutines.Job? = null
    private var onboardingCatalogJob: kotlinx.coroutines.Job? = null

    val allMedia: StateFlow<List<MediaEntity>> = repository.allMedia.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val trackedMedia: StateFlow<List<MediaEntity>> = repository.trackedMedia.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList()
    )

    /**
     * True when this year has something to show in Wrapped (a title or episode finished). Kept here, not
     * worked out by each screen: the card then doesn't push a screen down every time it is opened.
     * Follows the library, which changes with an episode tick too.
     */
    val hasWrappedActivity: StateFlow<Boolean> = trackedMedia.map { items ->
        YearWrapped.hasActivity(YearWrapped.statsFor(YearWrapped.wrappedYear(), items, repository.allTvProgress()))
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Tonight's picks follow the library: a title marked completed leaves the list at once. */
    val tonightUi: StateFlow<TonightUiState> = combine(_tonightUi, trackedMedia) { ui, library ->
        ui.copy(picks = ui.picks?.let { com.example.util.TonightPicker.picksWithLibraryStatus(it, library) })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TonightUiState())

    // From the start, not when Home asks: it sits above the other rows and would push them down.
    val continueWatching: StateFlow<List<MediaEntity>> = repository.continueWatching.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList()
    )

    val favorites: StateFlow<List<MediaEntity>> = repository.favorites.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val favoritePeople: StateFlow<List<FavoritePersonEntity>> = repository.favoritePeople.stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        emptyList()
    )

    val watchlistMedia: StateFlow<List<MediaEntity>> = repository.watchlistMedia.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val searchQuery = MutableStateFlow("")
    val selectedTypeFilter = MutableStateFlow<MediaType?>(null) // null = all
    val selectedGenreFilter = MutableStateFlow<String?>(null) // null = all genres

    val selectedLibraryTab = MutableStateFlow(LibraryTab.WATCHING)

    private val _libraryNotices = MutableSharedFlow<LibraryNotice>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    val libraryNotices: SharedFlow<LibraryNotice> = _libraryNotices.asSharedFlow()

    // ---- One question at the right moment (see MomentAsk)

    private var askedThisVisit = false
    private var leftAppAt = 0L

    fun onAppLeft(now: Long = System.currentTimeMillis()) {
        leftAppAt = now
        logLeftWhileWaiting("app_left")
        // A pick opened straight from Tonight may be stored nowhere yet, and the lists can be gone by the time they're back.
        com.example.util.OpenedInApp.get(getApplication())?.let { viewModelScope.launch { ensureMediaInDb(it.mediaId) } }
    }

    fun onAppShown(now: Long = System.currentTimeMillis()) {
        if (MomentAsk.isNewVisit(leftAppAt, now)) askedThisVisit = false
        askAboutOpenedTitle(now)
    }

    /** Back from a streaming app: "Watching it?" or "Watched it?", when they were away long enough for it. */
    private fun askAboutOpenedTitle(now: Long) {
        val app = getApplication<Application>()
        val opened = com.example.util.OpenedInApp.get(app) ?: return
        viewModelScope.launch {
            val media = repository.getMediaByIdDirect(opened.mediaId)
            when (com.example.util.OpenedInApp.next(opened, media, now)) {
                com.example.util.OpenedInApp.Next.WAIT -> return@launch
                com.example.util.OpenedInApp.Next.DROP -> com.example.util.OpenedInApp.clear(app)
                com.example.util.OpenedInApp.Next.ASK -> {
                    _libraryNotices.subscriptionCount.first { it > 0 } // the screen may still be being drawn
                    if (media == null || !hasCompletedOnboarding.value || !claimAsk(MomentAsk.Question.STARTED)) return@launch
                    com.example.util.OpenedInApp.clear(app)
                    _libraryNotices.tryEmit(LibraryNotice.AskStarted(media.id, media.title, media.getMediaTypeEnum() == MediaType.MOVIE))
                }
            }
        }
    }

    /** "Yes" to that question. */
    fun startedFromMessage(id: String, isMovie: Boolean) {
        answerAsk(MomentAsk.Question.STARTED, yes = true)
        updateStatus(id, if (isMovie) WatchStatus.COMPLETED else WatchStatus.WATCHING)
    }

    private fun mayAsk(question: MomentAsk.Question): Boolean = MomentAsk.mayAsk(
        question, MomentAsk.answers(getApplication(), question), askedThisVisit, System.currentTimeMillis()
    )

    /** True when [question] may be shown now; it then is this visit's one question. */
    private fun claimAsk(question: MomentAsk.Question): Boolean {
        if (!mayAsk(question)) return false
        askedThisVisit = true
        AnalyticsTracker.logMomentAsk(question.key, "shown")
        return true
    }

    fun answerAsk(question: MomentAsk.Question, yes: Boolean) {
        AnalyticsTracker.logMomentAsk(question.key, if (yes) "yes" else "no")
        if (yes) MomentAsk.recordYes(getApplication(), question) else MomentAsk.recordNo(getApplication(), question)
    }

    /** The question that goes with the message about [id]'s new [status], or null. */
    private suspend fun questionAfter(status: WatchStatus, id: String, alertsOn: Boolean): MomentAsk.Question? {
        // Backing up a guest's library and the Play review card are asked less often, so they go first.
        if (guestBackupMilestone(repository.trackedMedia.first().size) != null) return null
        return when (status) {
            WatchStatus.COMPLETED -> MomentAsk.Question.LIKED.takeIf {
                // Part of the message that shows anyway, so it doesn't count as the visit's one question.
                !reviewCardDue() && (repository.getMediaByIdDirect(id)?.userRating ?: 0f) <= 0f
            }?.also { AnalyticsTracker.logMomentAsk(it.key, "shown") }
            WatchStatus.WATCHING, WatchStatus.PLAN_TO_WATCH -> MomentAsk.Question.EPISODES.takeIf {
                !alertsOn && mayAskAboutEpisodes(id) && isRunning(id) && claimAsk(it)
            } ?: MomentAsk.Question.REMINDER.takeIf {
                status == WatchStatus.PLAN_TO_WATCH && mayAskAboutReminder() && claimAsk(it)
            }
            else -> null
        }
    }

    /** Until 5.8 Android's own request came up after the first save; whoever turned that down said no. */
    private fun refusedNotifications(): Boolean = !notificationsAllowed() && getApplication<Application>()
        .getSharedPreferences("watchpilot_guest", Context.MODE_PRIVATE).getBoolean("notif_first_ask_done", false)

    private fun mayAskAboutReminder(): Boolean =
        com.example.util.TonightNudgeWorker.isEnabled(getApplication()) && !refusedNotifications() &&
            mayAsk(MomentAsk.Question.REMINDER)

    /** "Yes, remind me": kept even before notifications are allowed; it's only sent once they are. */
    fun remindTomorrow(id: String) {
        answerAsk(MomentAsk.Question.REMINDER, yes = true)
        com.example.util.SavedReminder.save(getApplication(), id)
    }

    private fun mayAskAboutEpisodes(id: String): Boolean {
        if (!EpisodeAlerts.supports(id) || id in _episodeAlertShows.value) return false
        // Nothing to ask when the season alerts, which cover every show in the library, already arrive.
        if (monetizationState.value.proAlertsEnabled && notificationsAllowed()) return false
        return !refusedNotifications() && mayAsk(MomentAsk.Question.EPISODES)
    }

    /** A series that ended has no new episodes to tell about. Quick, because the message waits for it. */
    private suspend fun isRunning(id: String): Boolean =
        withTimeoutOrNull(2_000) { repository.isSeriesRunning(id, getActiveTmdbApiKey()) } == true

    /** After the titles page or a restored library, on Home: the first of [shows] that is still running. */
    private fun askAboutEpisodesOnHome(shows: List<MediaEntity>) {
        viewModelScope.launch {
            val show = shows.asSequence().filter { mayAskAboutEpisodes(it.id) }.take(5).toList()
                .firstOrNull { isRunning(it.id) } ?: return@launch
            _libraryNotices.subscriptionCount.first { it > 0 } // Home is still being drawn
            if (tonightPickerWatchlistOnly.value == null && claimAsk(MomentAsk.Question.EPISODES)) {
                _libraryNotices.tryEmit(LibraryNotice.AskEpisodes(show.id, show.title))
            }
        }
    }

    /** 1 to 10, tapped in the "Marked as Completed" message. */
    fun rateFromMessage(id: String, points: Int) {
        answerAsk(MomentAsk.Question.LIKED, yes = true)
        viewModelScope.launch {
            updateRatingAndReview(id, points / 2f, repository.getMediaByIdDirect(id)?.userReview.orEmpty())
            val app = getApplication<Application>()
            Toast.makeText(app, app.getString(R.string.question_rated, points), Toast.LENGTH_SHORT).show()
        }
    }

    private suspend fun announceStatus(status: WatchStatus, id: String, offerAlerts: Boolean, undoToken: Long? = null, previous: WatchStatus? = null) {
        val showId = id.takeIf { offerAlerts }
        var alertShowId = showId?.takeIf {
            status == WatchStatus.WATCHING && EpisodeAlerts.supports(it) && it !in _episodeAlertShows.value
        }
        // A show someone starts watching gets new-episode alerts by itself when notifications are
        // already allowed and there is room (3 on Free). Otherwise the notice offers "Alert me".
        var turnedOn = false
        if (alertShowId != null && autoEnableEpisodeAlert(alertShowId)) {
            pendingUndo?.takeIf { it.token == undoToken }?.let { pendingUndo = it.copy(alertTurnedOn = alertShowId) }
            alertShowId = null
            turnedOn = true
        }
        val tab = libraryTabFor(status)
        if (tab != null) {
            val question = questionAfter(status, id, turnedOn)
            _libraryNotices.tryEmit(LibraryNotice.Status(status, tab, alertShowId, turnedOn, undoToken, id, question))
        } else if (undoToken != null) {
            _libraryNotices.tryEmit(LibraryNotice.Removed(undoToken, fromWatchlist = previous == WatchStatus.PLAN_TO_WATCH))
        }
    }

    private data class PendingUndo(
        val token: Long,
        val snapshot: MediaRepository.UndoSnapshot,
        /** A show whose episode alert this change switched on, to switch off again on undo. */
        val alertTurnedOn: String? = null
    )

    /** Only the latest change can be undone: the message for an older one has been replaced. */
    @Volatile
    private var pendingUndo: PendingUndo? = null

    private suspend fun rememberForUndo(id: String): Long {
        val token = System.nanoTime()
        pendingUndo = PendingUndo(token, repository.snapshotForUndo(id))
        return token
    }

    fun undoLastChange(token: Long) {
        val pending = pendingUndo?.takeIf { it.token == token } ?: return
        pendingUndo = null
        viewModelScope.launch {
            repository.restoreUndoSnapshot(pending.snapshot)
            pending.alertTurnedOn?.let { showId ->
                if (showId in _episodeAlertShows.value) {
                    val next = _episodeAlertShows.value - showId
                    EpisodeAlerts.save(getApplication(), next)
                    _episodeAlertShows.value = next
                }
            }
            refreshActiveTvSeasonsIfSelected(pending.snapshot.id)
            AnalyticsTracker.logEvent("library_change_undone")
        }
    }

    private fun notificationsAllowed(): Boolean =
        androidx.core.app.NotificationManagerCompat.from(getApplication<Application>()).areNotificationsEnabled()

    /** Switches on alerts for [showId] without asking, when allowed. Returns true when it did. */
    fun autoEnableEpisodeAlert(showId: String): Boolean {
        if (currentUser.value == null || !notificationsAllowed()) return false
        val (next, result) = EpisodeAlertRules.toggle(_episodeAlertShows.value, showId, monetizationState.value.isPro)
        if (result != EpisodeAlertRules.ToggleResult.ADDED) return false
        EpisodeAlerts.save(getApplication(), next)
        _episodeAlertShows.value = next
        AnalyticsTracker.logEvent("episode_alert_auto_enabled")
        viewModelScope.launch { EpisodeAlerts.check(getApplication(), listOf(showId), getActiveTmdbApiKey()) }
        return true
    }

    /**
     * Once per install, for signed-in people who already allow notifications: give their most
     * recently watched shows new-episode alerts (up to the Free three), so the app is not silent.
     */
    private fun autoEnableAlertsForWatchingShowsOnce(media: List<MediaEntity>) {
        val prefs = getApplication<Application>().getSharedPreferences("watchpilot_guest", Context.MODE_PRIVATE)
        if (prefs.getBoolean("auto_alerts_done", false)) return
        if (currentUser.value == null || !notificationsAllowed()) return
        prefs.edit().putBoolean("auto_alerts_done", true).apply()
        media.filter { it.getWatchStatusEnum() == WatchStatus.WATCHING && EpisodeAlerts.supports(it.id) }
            .sortedByDescending { it.lastWatchedDate ?: 0L }
            .take(EpisodeAlertRules.FREE_SHOW_LIMIT)
            .forEach { autoEnableEpisodeAlert(it.id) }
    }

    /** Leaves any open title or person and selects the given Library tab. */
    fun showInLibrary(tab: LibraryTab) {
        closeOverlays()
        selectPersonForDetail(null)
        selectMedia(null)
        closeHomeCatalogSection()
        selectedCollectionFilter.value = null // a collection filter could hide what was added
        selectedLibraryTab.value = tab
    }
    val librarySortOption = MutableStateFlow(SortOption.RECENT)
    val selectedCollectionFilter = MutableStateFlow<String?>(null)

    val selectedMediaId = MutableStateFlow<String?>(null)
    val isSearchingTmdb = MutableStateFlow(false)

    // Multi-Search State & Category Filters
    data class SearchCounts(val all: Int = 0, val movies: Int = 0, val tvShows: Int = 0, val people: Int = 0)

    val multiSearchQuery = MutableStateFlow("")
    val selectedSearchGenre = MutableStateFlow<String?>(null)
    val selectedSearchCategory = MutableStateFlow(MultiSearchCategory.ALL)
    val multiSearchResults = MutableStateFlow<List<TmdbSearchResultItem>>(emptyList())
    val isMultiSearching = MutableStateFlow(false)
    val selectedPersonForDetail = MutableStateFlow<TmdbSearchResultItem.Person?>(null)
    val personDetailData = MutableStateFlow<TmdbPersonDetailDto?>(null)
    val isLoadingPersonDetail = MutableStateFlow(false)
    private var personDetailJob: kotlinx.coroutines.Job? = null
    val activeWatchProviders = MutableStateFlow<WatchProvidersInfo?>(null)
    val isLoadingWatchProviders = MutableStateFlow(false)
    val currentMediaCast = MutableStateFlow<List<CastMemberItem>>(emptyList())
    private var castLoadJob: kotlinx.coroutines.Job? = null
    /** The open title's trailer; null until found, or when it has none. */
    val currentTitleTrailer = MutableStateFlow<com.example.data.remote.tmdb.TmdbVideoDto?>(null)
    private var titleTrailerJob: kotlinx.coroutines.Job? = null

    // TV Seasons & Episodes State
    val selectedSeasonForDetail = MutableStateFlow<SeasonItem?>(null)
    val selectedEpisodeDetail = MutableStateFlow<EpisodeItem?>(null)
    val currentTvSeasons = MutableStateFlow<List<SeasonItem>>(emptyList())
    val currentSeasonEpisodes = MutableStateFlow<List<EpisodeItem>>(emptyList())
    val isLoadingSeasons = MutableStateFlow(false)
    val isLoadingEpisodes = MutableStateFlow(false)
    val searchHistory: StateFlow<List<SearchHistoryEntity>> = repository.searchHistory.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val filteredMultiSearchResults: StateFlow<List<TmdbSearchResultItem>> = combine(
        multiSearchResults,
        selectedSearchCategory
    ) { results, category ->
        when (category) {
            MultiSearchCategory.ALL -> results
            MultiSearchCategory.MOVIES -> results.filter { it is TmdbSearchResultItem.Media && it.isMovie }
            MultiSearchCategory.TV_SHOWS -> results.filter { it is TmdbSearchResultItem.Media && !it.isMovie }
            MultiSearchCategory.PEOPLE -> results.filterIsInstance<TmdbSearchResultItem.Person>()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** The chips above the results: the type of the best match comes right after All. */
    val searchChipOrder: StateFlow<List<MultiSearchCategory>> = multiSearchResults
        .map { com.example.util.SearchRanking.chipOrder(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MultiSearchCategory.entries)

    val searchCounts: StateFlow<SearchCounts> = multiSearchResults.map { list ->
        val movies = list.count { it is TmdbSearchResultItem.Media && it.isMovie }
        val tv = list.count { it is TmdbSearchResultItem.Media && !it.isMovie }
        val people = list.count { it is TmdbSearchResultItem.Person }
        SearchCounts(all = list.size, movies = movies, tvShows = tv, people = people)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SearchCounts())

    // Trending Now (/trending/all/day) State
    val trendingItems = MutableStateFlow<List<MediaEntity>>(emptyList())
    val isTrendingLoading = MutableStateFlow(false)
    /** False until the first Trending list is in (or has failed): Home keeps its place. */
    val trendingReady = MutableStateFlow(false)
    /** Whether the lists saved on the phone have been looked for yet, found or not. */
    private val savedTrendingRead = MutableStateFlow(false)
    private val savedHomeRowsRead = MutableStateFlow(false)

    /** Returns once Home shows the lists saved on the phone, or there are none; never waits for the network. */
    suspend fun awaitSavedHome() {
        if (!hasCompletedOnboarding.value) return
        savedHomeRowsRead.first { it }
        savedTrendingRead.first { it }
    }
    val trendingCategoryFilter = MutableStateFlow(TrendingFilterCategory.ALL)
    val trendingTimeWindow = MutableStateFlow("day")
    val trendingError = MutableStateFlow<String?>(null)

    val filteredTrendingItems: StateFlow<List<MediaEntity>> = combine(
        trendingItems,
        trendingCategoryFilter
    ) { items, category ->
        when (category) {
            TrendingFilterCategory.ALL -> items
            TrendingFilterCategory.MOVIES -> items.filter { it.getMediaTypeEnum() == MediaType.MOVIE }
            TrendingFilterCategory.TV_SHOWS -> items.filter { it.getMediaTypeEnum() == MediaType.TV_SHOW }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Trailers Feed State
    val trailerCategoryFilter = MutableStateFlow(TrailerCategory.ALL)
    private val _trailers = MutableStateFlow<List<TrailerItem>>(emptyList())
    val trailers: StateFlow<List<TrailerItem>> = _trailers.asStateFlow()
    val isTrailersLoading = MutableStateFlow(false)
    private var trailersJob: kotlinx.coroutines.Job? = null
    private var trailersRequestSeq: Long = 0L

    // Top 10 Highest-Rated Titles on TMDB
    val selectedTopRatedTab = MutableStateFlow(TopRatedTab.MOVIES)
    val topRatedMovies = MutableStateFlow<List<MediaEntity>>(emptyList())
    val topRatedTv = MutableStateFlow<List<MediaEntity>>(emptyList())
    val isTopRatedLoading = MutableStateFlow(false)

    val currentTopRatedList: StateFlow<List<MediaEntity>> = combine(
        selectedTopRatedTab,
        topRatedMovies,
        topRatedTv
    ) { tab, movies, tv ->
        when (tab) {
            TopRatedTab.MOVIES -> movies
            TopRatedTab.TV_SERIES -> tv
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Preferences & Localization
    val userPreferences: StateFlow<UserPreferencesEntity> = repository.userPreferences.map {
        it ?: UserPreferencesEntity(id = 1, regionCode = "AUTO", languageCode = "all", autoDetect = true)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        UserPreferencesEntity(id = 1, regionCode = "AUTO", languageCode = "all", autoDetect = true)
    )

    // Effective country / region code (resolves AUTO to device default)
    val effectiveRegionCode: StateFlow<String> = userPreferences.map(::regionOf).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        RegionalDefaults.detectDeviceRegion().code
    )

    val filteredTrailers: StateFlow<List<TrailerItem>> = combine(
        _trailers,
        trailerCategoryFilter,
        effectiveRegionCode,
        userPreferences
    ) { list, category, regionCode, prefs ->
        val relevantList = list
            .filter { it.isWithinRelevanceWindow() }
            .distinctBy { it.mediaId }

        val filtered = when (category) {
            TrailerCategory.ALL -> relevantList
            TrailerCategory.NOW_PLAYING -> relevantList.filter { it.isNowPlaying }
            TrailerCategory.UPCOMING -> relevantList.filter { it.isUpcoming }
            TrailerCategory.MOVIES -> relevantList.filter { it.mediaType == MediaType.MOVIE }
            TrailerCategory.TV_SHOWS -> relevantList.filter { it.mediaType == MediaType.TV_SHOW }
        }

        filtered.sortedWith(
            compareByDescending<TrailerItem> {
                var score = 0
                if (it.originCountry.equals(regionCode, ignoreCase = true)) score += 4
                if (!LanguageSelection.isAll(prefs.languageCode) && LanguageSelection.matches(prefs.languageCode, it.language)) score += 2
                if (it.videoType.equals("Trailer", ignoreCase = true)) score += 2
                score
            }.thenByDescending { it.releaseDate }
                .thenByDescending { it.communityRating }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isTmdbConfigured: StateFlow<Boolean> = userPreferences.map {
        val key = getActiveTmdbApiKey()
        key.isNotBlank() && key != "YOUR_TMDB_API_KEY"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private data class SearchFilters(
        val query: String,
        val type: MediaType?,
        val genre: String?
    )

    private val searchFilters = combine(
        searchQuery,
        selectedTypeFilter,
        selectedGenreFilter
    ) { query, type, genre ->
        SearchFilters(query, type, genre)
    }

    private fun filterHomeSectionList(
        items: List<MediaEntity>,
        section: HomeCatalogSection?,
        filters: SearchFilters,
        prefs: UserPreferencesEntity,
        regionCode: String,
        feed: List<HomeFeedEntryEntity> = emptyList()
    ): List<MediaEntity> {
        val nowPlaying = feed.filter { it.section == HomeCatalogSection.NOW_PLAYING.feedTag }.associateBy { it.mediaId }
        val upcoming = feed.filter { it.section == HomeCatalogSection.UPCOMING.feedTag }.associateBy { it.mediaId }
        val isLocal: (MediaEntity) -> Boolean = {
            it.originCountry.equals(regionCode, ignoreCase = true) ||
                (!LanguageSelection.isAll(prefs.languageCode) && LanguageSelection.matches(prefs.languageCode, it.originalLanguage))
        }
        val query = filters.query.trim()
        val typeFilter = filters.type
        val genreFilter = filters.genre

        return items.filter { item ->
            val matchesSection = when (section) {
                null -> true
                HomeCatalogSection.POPULAR -> item.hasFeedTag(HomeCatalogSection.POPULAR.feedTag) || item.feedTags.isBlank()
                HomeCatalogSection.NOW_PLAYING -> item.id in nowPlaying
                HomeCatalogSection.UPCOMING -> item.id in upcoming && item.id !in nowPlaying
                HomeCatalogSection.POPULAR_PEOPLE -> false
            }

            val matchesQuery = query.isBlank() ||
                item.title.contains(query, ignoreCase = true) ||
                item.cast.contains(query, ignoreCase = true) ||
                item.directorOrCreator.contains(query, ignoreCase = true) ||
                item.genres.contains(query, ignoreCase = true) ||
                item.overview.contains(query, ignoreCase = true)

            val matchesType = typeFilter == null || item.getMediaTypeEnum() == typeFilter

            val matchesGenre = genreFilter == null ||
                item.getGenreList().any { it.equals(genreFilter, ignoreCase = true) }

            val matchesLanguage = if (query.isBlank() && prefs.filterCatalogByLanguage && !LanguageSelection.isAll(prefs.languageCode)) {
                LanguageSelection.matches(prefs.languageCode, item.originalLanguage)
            } else {
                true
            }

            // A series' year is its first season, so a returning one is not old.
            val allowPre2023LiveSeries = item.getMediaTypeEnum() == MediaType.TV_SHOW &&
                item.id.startsWith("tmdb_tv_")

            val allowTbaUpcoming = section == HomeCatalogSection.UPCOMING && item.releaseYear == 0

            val isExcludedLegacy = query.isBlank() && (
                !allowPre2023LiveSeries && !allowTbaUpcoming && item.releaseYear < 2023
                )

            matchesSection && matchesQuery && matchesType && matchesGenre && matchesLanguage && !isExcludedLegacy
        }.groupBy { item ->
            val normTitle = item.title.lowercase().replace(Regex("[^a-z0-9]"), "")
            "${normTitle}_${item.mediaType}"
        }.values.map { group ->
            group.maxBy { item ->
                val isTracked = item.status != WatchStatus.NONE.name ||
                    item.isFavorite ||
                    item.userRating > 0f ||
                    !item.customWatchlist.isNullOrBlank()
                val isTmdbLive = item.id.startsWith("tmdb_m_") || item.id.startsWith("tmdb_tv_")
                when {
                    isTracked && isTmdbLive -> 5
                    isTracked -> 4
                    isTmdbLive -> 3
                    item.isCustom -> 2
                    else -> 1
                }
            }
        }.let { shown ->
            when (section) {
                HomeCatalogSection.NOW_PLAYING -> HomeFeedRules.inCinemas(shown, nowPlaying, isLocal)
                HomeCatalogSection.UPCOMING ->
                    HomeFeedRules.upcoming(shown, upcoming, UpcomingCalendarRules.todayString(), isLocal)
                else -> shown.sortedWith(
                    compareByDescending<MediaEntity> { isLocal(it) }
                        .thenByDescending { it.releaseYear }
                        .thenByDescending { it.communityRating }
                )
            }
        }
    }

    // Filtered Discover list respecting search, type, genre, and regional language preferences
    val filteredDiscover: StateFlow<List<MediaEntity>> = combine(
        allMedia,
        searchFilters,
        userPreferences,
        effectiveRegionCode
    ) { items, filters, prefs, regionCode ->
        filterHomeSectionList(items, HomeCatalogSection.POPULAR, filters, prefs, regionCode)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val popularHomeItems: StateFlow<List<MediaEntity>> = filteredDiscover

    val nowPlayingHomeItems: StateFlow<List<MediaEntity>> = combine(
        allMedia,
        searchFilters,
        userPreferences,
        effectiveRegionCode,
        repository.homeFeed
    ) { items, filters, prefs, regionCode, feed ->
        filterHomeSectionList(items, HomeCatalogSection.NOW_PLAYING, filters, prefs, regionCode, feed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** App logo per title in the home "In cinemas" row, for titles that also stream in the user's country. */
    val nowPlayingAppBadges = MutableStateFlow<Map<String, String>>(emptyMap())

    /** "REGION|mediaId" pairs whose availability was already looked up this session. */
    private val availabilityChecked: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    val upcomingHomeItems: StateFlow<List<MediaEntity>> = combine(
        allMedia,
        searchFilters,
        userPreferences,
        effectiveRegionCode,
        repository.homeFeed
    ) { items, filters, prefs, regionCode, feed ->
        filterHomeSectionList(items, HomeCatalogSection.UPCOMING, filters, prefs, regionCode, feed)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val popularPeopleHomeItems: StateFlow<List<TmdbSearchResultItem.Person>> = combine(
        repository.popularPeople,
        allMedia,
        searchFilters
    ) { entities, mediaList, filters ->
        val query = filters.query.trim()
        val typeFilter = filters.type
        val mediaById = mediaList.associateBy { it.id }
        val sourceEntities = if (entities.isEmpty()) {
            SampleMediaData.getSamplePeople().map { PopularPersonEntity.fromPerson(it, pageLoaded = 1) }
        } else {
            entities
        }
        sourceEntities
            .filter { entity ->
                val matchesType = entity.supportsMediaType(typeFilter)
                val matchesQuery = query.isBlank() ||
                    entity.name.contains(query, ignoreCase = true) ||
                    entity.department.contains(query, ignoreCase = true) ||
                    entity.knownForTitles.contains(query, ignoreCase = true)
                matchesType && matchesQuery
            }
            .map { entity ->
                val knownFor = entity.knownForIds.split(",")
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .mapNotNull { id ->
                        mediaById[id] ?: SampleMediaData.getSamplePeople()
                            .flatMap { it.knownFor }
                            .find { it.id == id }
                    }
                TmdbSearchResultItem.Person(
                    id = entity.personId,
                    name = entity.name,
                    profileUrl = entity.profileUrl.ifBlank { null },
                    department = entity.department.ifBlank { "Acting" },
                    knownFor = knownFor,
                    popularity = entity.popularity
                )
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isHomeCatalogRefreshing = MutableStateFlow(false)
    val activeHomeCatalogSection = MutableStateFlow<HomeCatalogSection?>(null)
    val isHomeSectionFilterLocked = MutableStateFlow(false)
    val isHomeSectionGenreLocked = MutableStateFlow(false)
    private val sectionPageStateMap = MutableStateFlow<Map<String, HomeSectionPaginationState>>(emptyMap())
    private val sectionOrderedIdsCache = java.util.concurrent.ConcurrentHashMap<String, MutableList<String>>()
    private var sectionLoadMoreJob: Job? = null

    private fun sectionStateKey(
        section: HomeCatalogSection,
        typeFilter: MediaType?,
        genreFilter: String? = selectedGenreFilter.value
    ): String = "${section.name}_${typeFilter?.name ?: "ALL"}_${genreFilter ?: "ALL"}"

    private fun sectionOrderKey(
        section: HomeCatalogSection,
        filters: SearchFilters,
        prefs: UserPreferencesEntity,
        regionCode: String
    ): String {
        val lang = if (prefs.filterCatalogByLanguage) prefs.languageCode else "all"
        return "${section.name}_${filters.type?.name ?: "ALL"}_${filters.genre ?: "ALL"}_${regionCode}_${lang}_${filters.query.trim().lowercase()}"
    }

    val activeSectionGridUiState: StateFlow<HomeSectionGridUiState> = combine(
        activeHomeCatalogSection,
        searchFilters,
        userPreferences,
        effectiveRegionCode,
        popularHomeItems,
        nowPlayingHomeItems,
        upcomingHomeItems,
        popularPeopleHomeItems,
        sectionPageStateMap
    ) { args ->
        val section = args[0] as HomeCatalogSection?
        val filters = args[1] as SearchFilters
        val prefs = args[2] as UserPreferencesEntity
        val regionCode = args[3] as String
        @Suppress("UNCHECKED_CAST")
        val popular = args[4] as List<MediaEntity>
        @Suppress("UNCHECKED_CAST")
        val nowPlaying = args[5] as List<MediaEntity>
        @Suppress("UNCHECKED_CAST")
        val upcoming = args[6] as List<MediaEntity>
        @Suppress("UNCHECKED_CAST")
        val peopleList = args[7] as List<TmdbSearchResultItem.Person>
        @Suppress("UNCHECKED_CAST")
        val pageMap = args[8] as Map<String, HomeSectionPaginationState>

        if (section == null) {
            HomeSectionGridUiState()
        } else {
            val stateKey = sectionStateKey(section, filters.type, filters.genre)
            val paging = pageMap[stateKey] ?: HomeSectionPaginationState()
            val orderKey = sectionOrderKey(section, filters, prefs, regionCode)
            if (section == HomeCatalogSection.POPULAR_PEOPLE) {
                val orderedPeople = synchronized(sectionOrderedIdsCache) {
                    val orderedIds = sectionOrderedIdsCache.getOrPut(orderKey) { mutableListOf() }
                    mergeAppendOnlyById(orderedIds, peopleList) { it.id.toString() }
                }
                HomeSectionGridUiState(
                    section = section,
                    people = orderedPeople.take(paging.visibleLimit),
                    totalAvailableCount = orderedPeople.size,
                    isLoadingMore = paging.isLoadingMore,
                    hasMore = paging.hasMore
                )
            } else {
                val fullList = when (section) {
                    HomeCatalogSection.POPULAR -> popular
                    HomeCatalogSection.NOW_PLAYING -> nowPlaying
                    HomeCatalogSection.UPCOMING -> upcoming
                    HomeCatalogSection.POPULAR_PEOPLE -> emptyList()
                }
                val orderedItems = synchronized(sectionOrderedIdsCache) {
                    val orderedIds = sectionOrderedIdsCache.getOrPut(orderKey) { mutableListOf() }
                    mergeAppendOnlyById(orderedIds, fullList) { it.id }
                }
                HomeSectionGridUiState(
                    section = section,
                    items = orderedItems.take(paging.visibleLimit),
                    totalAvailableCount = orderedItems.size,
                    isLoadingMore = paging.isLoadingMore,
                    hasMore = paging.hasMore
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeSectionGridUiState())

    // OTT Subscription Money-Saver Radar Summary
    val ottMoneySaverSummary: StateFlow<OttMoneySaverSummary> = combine(
        trackedMedia,
        effectiveRegionCode,
        monetizationState
    ) { items, regionCode, monState ->
        OttMoneySaverCalculator.calculateAudit(
            trackedMedia = items,
            regionCode = regionCode,
            subscribedCanonicalNames = monState.subscribedProviders,
            customPrices = monState.customMonthlyPrices
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OttMoneySaverSummary())

    private data class LibraryFilterInputs(
        val tab: LibraryTab,
        val sort: SortOption,
        val collection: String?
    )

    private val _caughtUpStates = MutableStateFlow<Map<String, CaughtUpRules.State>>(emptyMap())
    val caughtUpStates: StateFlow<Map<String, CaughtUpRules.State>> = _caughtUpStates.asStateFlow()
    private val trackedWithCaughtUp = combine(trackedMedia, _caughtUpStates) { items, states -> items to states }
    private var caughtUpJob: Job? = null

    /** Works out which Watching series are caught up. TMDB answers are cached for 6 hours. */
    fun refreshCaughtUp() {
        caughtUpJob?.cancel()
        caughtUpJob = viewModelScope.launch {
            val shows = trackedMedia.value.filter(CaughtUpRules::isWatchingSeries)
            if (shows.isEmpty()) {
                _caughtUpStates.value = emptyMap()
                return@launch
            }
            val airing = runCatching { repository.airingFor(getActiveTmdbApiKey(), shows) }
                .getOrElse { if (it is CancellationException) throw it else emptyMap() }
            val progress = repository.allTvProgress().groupBy { it.mediaId }
            _caughtUpStates.value = shows.mapNotNull { show ->
                CaughtUpRules.stateFor(airing[show.id], CaughtUpRules.watchedEpisodes(progress[show.id].orEmpty()))
                    ?.let { show.id to it }
            }.toMap()
        }
    }

    /** Streaming Autopilot: what the plan shows, worked out when Money saver is open. */
    data class AutopilotUiState(
        val plan: com.example.util.StreamingPlanner.StreamingPlan? = null,
        val paceHours: Int = 0,
        val historyWeeklyMinutes: Int? = null,
        val uncheckedTitles: Int = 0,
        val regionCode: String = "US"
    )

    private val _historyWeeklyMinutes = MutableStateFlow<Int?>(null)

    val autopilotState: StateFlow<AutopilotUiState> = combine(
        trackedMedia,
        effectiveRegionCode,
        monetizationState,
        _caughtUpStates,
        _historyWeeklyMinutes
    ) { items, region, monState, caughtUp, history ->
        val services = autopilotServices(region, monState)
        val (unchecked, checked) = items.partition { OttMoneySaverCalculator.needsAvailabilityCheck(it, region) }
        val titles = com.example.util.StreamingPlanner.titlesFrom(
            media = checked,
            caughtUp = caughtUp,
            providersOf = { media ->
                media.getProvidersForRegion(region)
                    .map { OttMoneySaverCalculator.canonicalizeProvider(it) }
                    .filter { it.isNotBlank() }
                    .toSet()
            },
            now = System.currentTimeMillis()
        )
        val weekly = com.example.util.StreamingPlanner.effectiveWeeklyMinutes(monState.plannerWeeklyHours, history)
        val plan = com.example.util.StreamingPlanner.plan(titles, services, weekly)
        if (monState.isPro) saveRenewalSnapshot(region, monState, services, plan)
        AutopilotUiState(
            plan = plan,
            paceHours = monState.plannerWeeklyHours,
            historyWeeklyMinutes = history,
            uncheckedTitles = unchecked.count {
                val st = it.getWatchStatusEnum()
                st == WatchStatus.WATCHING || st == WatchStatus.PLAN_TO_WATCH
            },
            regionCode = region
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AutopilotUiState())

    private fun autopilotServices(region: String, monState: MonetizationState): List<com.example.util.StreamingPlanner.PlanService> {
        fun service(canonical: String, catalogPrice: Float): com.example.util.StreamingPlanner.PlanService {
            val key = OttMoneySaverCalculator.priceKey(region, canonical)
            val subscribed = canonical in monState.subscribedProviders
            return com.example.util.StreamingPlanner.PlanService(
                canonical = canonical,
                displayName = OttMoneySaverCalculator.displayProviderNameForRegion(canonical, region),
                monthlyPrice = monState.customMonthlyPrices[key] ?: catalogPrice,
                subscribed = subscribed,
                lockedIn = subscribed && (monState.billingMonths[key] ?: 1) > 1
            )
        }
        val catalog = OttMoneySaverCalculator.servicesForRegion(region)
        val fromCatalog = catalog.map { service(it.canonicalName, OttMoneySaverCalculator.monthlyPriceForRegion(it, region)) }
        val fallback = OttMoneySaverCalculator.currencySpecForRegion(region).fallbackMonthlyEstimate
        val others = monState.subscribedProviders
            .filter { name -> catalog.none { it.canonicalName == name } }
            .map { service(it, fallback) }
        return fromCatalog + others
    }

    /** Keeps the renewal reminders in step with the plan the person last saw. */
    private fun saveRenewalSnapshot(
        region: String,
        monState: MonetizationState,
        services: List<com.example.util.StreamingPlanner.PlanService>,
        plan: com.example.util.StreamingPlanner.StreamingPlan
    ) {
        val entries = services
            .filter { it.subscribed && !it.freeToUse && it.monthlyPrice > 0f }
            .mapNotNull { svc ->
                val day = monState.renewalDays[OttMoneySaverCalculator.priceKey(region, svc.canonical)] ?: return@mapNotNull null
                com.example.util.RenewalReminderRules.Entry(
                    key = OttMoneySaverCalculator.priceKey(region, svc.canonical),
                    displayName = svc.displayName,
                    amountLabel = OttMoneySaverCalculator.formatAmount(svc.monthlyPrice, region),
                    renewalDay = day,
                    neededMonths = plan.months.filter { svc.canonical in it.paidCanonicals }.map { it.index }.toSet()
                )
            }
        com.example.util.RenewalReminderWorker.update(
            getApplication(),
            com.example.util.RenewalReminderRules.Snapshot(System.currentTimeMillis(), entries)
        )
    }

    private fun refreshAutopilotPace() {
        viewModelScope.launch(Dispatchers.Default) {
            val progress = runCatching { repository.allTvProgress() }
                .getOrElse { if (it is CancellationException) throw it else emptyList() }
            _historyWeeklyMinutes.value = com.example.util.StreamingPlanner.weeklyMinutesFromHistory(
                progress,
                trackedMedia.value,
                System.currentTimeMillis()
            )
        }
    }

    fun setAutopilotPace(hours: Int) {
        monetizationManager.setPlannerWeeklyHours(hours)
        AnalyticsTracker.logEvent("autopilot_pace_set", mapOf("hours" to hours.toString()))
    }

    fun logAutopilotShare() = AnalyticsTracker.logEvent("autopilot_share", emptyMap())

    fun logAutopilotUpgradeTap() = AnalyticsTracker.logEvent("autopilot_upgrade_tap", emptyMap())

    fun setRenewalDay(providerName: String, day: Int?) {
        monetizationManager.setRenewalDay(effectiveRegionCode.value, providerName, day)
    }

    private val libraryFilterInputs = combine(
        selectedLibraryTab,
        librarySortOption,
        selectedCollectionFilter
    ) { tab, sort, collection ->
        LibraryFilterInputs(tab, sort, collection)
    }

    // Filtered Library list for currently active tab (including Pro "On My Apps" OTT filter)
    val filteredLibrary: StateFlow<List<MediaEntity>> = combine(
        trackedWithCaughtUp,
        libraryFilterInputs,
        monetizationState,
        effectiveRegionCode
    ) { (items, caughtUp), inputs, monState, regionCode ->
        filterAndSortLibraryForTab(
            items = items,
            tab = inputs.tab,
            sort = inputs.sort,
            collection = inputs.collection,
            monState = monState,
            regionCode = regionCode,
            caughtUp = caughtUp
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Per-tab filtered Library map so HorizontalPager can render adjacent pages cleanly while swiping
    val libraryItemsByTab: StateFlow<Map<LibraryTab, List<MediaEntity>>> = combine(
        trackedWithCaughtUp,
        librarySortOption,
        selectedCollectionFilter,
        monetizationState,
        effectiveRegionCode
    ) { (items, caughtUp), sort, collection, monState, regionCode ->
        LibraryTab.entries.associateWith { tab ->
            filterAndSortLibraryForTab(
                items = items,
                tab = tab,
                sort = sort,
                collection = collection,
                monState = monState,
                regionCode = regionCode,
                caughtUp = caughtUp
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    internal fun filterAndSortLibraryForTab(
        items: List<MediaEntity>,
        tab: LibraryTab,
        sort: SortOption,
        collection: String?,
        monState: MonetizationState,
        regionCode: String
    ): List<MediaEntity> = com.example.ui.viewmodel.filterAndSortLibraryForTab(
        items = items,
        tab = tab,
        sort = sort,
        collection = collection,
        monState = monState,
        regionCode = regionCode,
        caughtUp = _caughtUpStates.value
    )

    val availableGenres: StateFlow<List<String>> = allMedia.combine(MutableStateFlow(Unit)) { items, _ ->
        items.flatMap { it.getGenreList() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCollections: StateFlow<List<String>> = combine(
        trackedMedia,
        repository.savedCollections
    ) { items, saved ->
        val fromItems = items.mapNotNull { it.customWatchlist }.filter { it.isNotBlank() }
        val fromSaved = saved.map { it.name }.filter { it.isNotBlank() }
        (fromSaved + fromItems).distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stats: StateFlow<ViewingStats> = trackedMedia.combine(MutableStateFlow(Unit)) { items, _ ->
        var totalMinutes: Long = 0
        var completedMovies = 0
        var completedShows = 0
        var activeShows = 0
        var watchlistCount = 0
        var totalEpisodes = 0
        var ratingSum = 0f
        var ratedCount = 0
        val genreCountMap = mutableMapOf<String, Int>()
        val decadeCountMap = mutableMapOf<String, Int>()
        val langCountMap = mutableMapOf<String, Int>()

        items.forEach { item ->
            val isMovie = item.getMediaTypeEnum() == MediaType.MOVIE
            val status = item.getWatchStatusEnum()

            if (status == WatchStatus.PLAN_TO_WATCH) {
                watchlistCount++
            }

            if (isMovie) {
                if (status == WatchStatus.COMPLETED) {
                    completedMovies++
                    totalMinutes += item.runtimeMinutes
                }
            } else {
                if (status == WatchStatus.COMPLETED) {
                    completedShows++
                } else if (status == WatchStatus.WATCHING) {
                    activeShows++
                }
                totalEpisodes += item.watchedEpisodes
                totalMinutes += (item.watchedEpisodes.toLong() * item.runtimeMinutes.toLong())
            }

            if (item.userRating > 0f) {
                ratingSum += item.getUserRatingOutOfTen()
                ratedCount++
            }

            if (status == WatchStatus.COMPLETED || status == WatchStatus.WATCHING) {
                item.getGenreList().forEach { genre ->
                    genreCountMap[genre] = (genreCountMap[genre] ?: 0) + 1
                }
                val decadeLabel = when {
                    item.releaseYear <= 0 -> null
                    item.releaseYear >= 2020 -> "2020s"
                    item.releaseYear >= 2010 -> "2010s"
                    item.releaseYear >= 2000 -> "2000s"
                    item.releaseYear >= 1990 -> "1990s"
                    else -> "Classics"
                }
                if (decadeLabel != null) decadeCountMap[decadeLabel] = (decadeCountMap[decadeLabel] ?: 0) + 1
                val lang = item.originalLanguage.uppercase().ifBlank { "EN" }
                langCountMap[lang] = (langCountMap[lang] ?: 0) + 1
            }
        }

        val totalLoggedMedia = completedMovies + completedShows + activeShows
        val topGenres = genreCountMap.entries
            .sortedByDescending { it.value }
            .take(5)
            .map {
                val pct = if (totalLoggedMedia > 0) (it.value.toFloat() / totalLoggedMedia) else 0f
                GenreStat(it.key, it.value, pct)
            }

        val decadeBreakdown = decadeCountMap.entries
            .sortedByDescending { it.value }
            .map {
                val pct = if (totalLoggedMedia > 0) (it.value.toFloat() / totalLoggedMedia) else 0f
                DecadeStat(it.key, it.value, pct)
            }

        val totalTrackedNonNone = completedMovies + completedShows + activeShows + watchlistCount
        val completionRatePercent = if (totalTrackedNonNone > 0) {
            (((completedMovies + completedShows).toFloat() / totalTrackedNonNone.toFloat()) * 100f).toInt().coerceIn(0, 100)
        } else {
            0
        }

        val topLangCode = langCountMap.maxByOrNull { it.value }?.key ?: "EN"
        val topOriginLanguage = when (topLangCode) {
            "EN" -> "English"
            "HI" -> "Hindi"
            "JA" -> "Japanese"
            "KO" -> "Korean"
            "ES" -> "Spanish"
            "FR" -> "French"
            "TA" -> "Tamil"
            "TE" -> "Telugu"
            else -> topLangCode
        }

        val avgRating = if (ratedCount > 0) ratingSum / ratedCount else 0f

        val (rank, badge) = when {
            totalMinutes >= 20000 -> Pair("Cinema Legend", "🏆")
            totalMinutes >= 10000 -> Pair("Master Cinephile", "🌟")
            totalMinutes >= 5000 -> Pair("Binge Specialist", "🍿")
            totalMinutes >= 1500 -> Pair("Movie Buff", "🎞️")
            totalMinutes > 0 -> Pair("Film Explorer", "🎬")
            else -> Pair("Film Novice", "🎟️")
        }

        ViewingStats(
            totalTimeMinutes = totalMinutes,
            completedMoviesCount = completedMovies,
            completedShowsCount = completedShows,
            activeShowsCount = activeShows,
            watchlistCount = watchlistCount,
            totalEpisodesLogged = totalEpisodes,
            averageUserRating = avgRating,
            ratedItemsCount = ratedCount,
            topGenres = topGenres,
            decadeBreakdown = decadeBreakdown,
            completionRatePercent = completionRatePercent,
            topOriginLanguage = topOriginLanguage,
            cinephileRank = rank,
            cinephileBadge = badge
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ViewingStats())

    init {
        AlertChoices.onLocalChange = {
            currentUser.value?.uid?.takeIf { it.isNotBlank() }?.let { uploadAlertChoices(it) }
        }
        connectivityMonitor.start()
        FirebaseAuthHelper.initialize(viewModelScope)

        viewModelScope.launch {
            connectivityMonitor.isOnline
                .drop(1)
                .distinctUntilChanged()
                .filter { it }
                .collect {
                    if (currentUser.value?.uid != null) {
                        syncWithCloud(force = false)
                    }
                }
        }

        viewModelScope.launch {
            try {
                repository.seedIfEmpty()
                // Only auto-complete for legacy pre-onboarding local upgrades when signed out
                val signedInUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                if (!_hasCompletedOnboarding.value &&
                    onboardingStep.value == 0 &&
                    signedInUser == null &&
                    repository.hasAnyUserTrackedData()
                ) {
                    completeOnboarding()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
            try {
                currentUser
                    .map { it?.uid }
                    .distinctUntilChanged()
                    .filter { !it.isNullOrBlank() }
                    .collect {
                        syncWithCloud(force = false)
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        if (!_hasCompletedOnboarding.value) {
            loadOnboardingCatalog()
        }

        // Real runtimes for tracked titles saved from list rows (unknown or old placeholder), so
        // time watched and Wrapped count real minutes. Re-runs when online and the library changes;
        // the repository tries each title once per session.
        viewModelScope.launch {
            combine(connectivityMonitor.isOnline, trackedMedia.map { it.size }) { online, _ -> online }
                .debounce(5_000)
                .filter { it }
                .collect {
                    runCatching { repository.backfillTrackedRuntimes(getActiveTmdbApiKey()) }
                        .onFailure { if (it is CancellationException) throw it }
                }
        }

        // The app rows and the badges below, from the phone, before Home is first seen.
        viewModelScope.launch {
            awaitSavedPreferences()
            kotlinx.coroutines.yield() // the rest of this class must exist first
            val prefs = getApplication<Application>().getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE)
            val apps = monetizationState.value.subscribedProviders
            if (prefs.getString("badges_scope", null) == badgesScope(regionOf(userPreferences.value), apps)) {
                nowPlayingAppBadges.value = prefs.getString("badges", null).orEmpty().lines()
                    .mapNotNull { line -> line.split(" ", limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
            }
            hasCompletedOnboarding.first { it }
            loadHomeProviderRows()
        }

        // Which app each "In cinemas" title also streams on, in the user's country, shown as a logo
        // badge like the "On your apps" row. Only the titles on screen (first 20) are looked up.
        viewModelScope.launch {
            combine(
                nowPlayingHomeItems.map { list -> list.take(20).map { it.id } }.distinctUntilChanged(),
                effectiveRegionCode,
                monetizationState.map { it.subscribedProviders }.distinctUntilChanged(),
                connectivityMonitor.isOnline
            ) { ids, region, apps, online -> if (online) Triple(ids, region, apps) else null }
                .filter { it != null }
                .distinctUntilChanged()
                .debounce(1_000)
                .collectLatest { req ->
                    val (ids, region, apps) = req ?: return@collectLatest
                    if (ids.isEmpty()) { nowPlayingAppBadges.value = emptyMap(); return@collectLatest }
                    runCatching { repository.fetchStreamingBadges(ids, region, getActiveTmdbApiKey(), apps) }
                        .onSuccess {
                            nowPlayingAppBadges.value = it
                            if (it.isNotEmpty()) getApplication<Application>().getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE).edit()
                                .putString("badges_scope", badgesScope(region, apps))
                                .putString("badges", it.entries.joinToString("\n") { (id, logo) -> "$id $logo" })
                                .apply()
                        }
                        .onFailure { if (it is CancellationException) throw it }
                }
        }

        // Saved titles with no availability stored for the user's country (for example saved from
        // search before their page loaded) are looked up, so Money saver and "My apps" work from
        // real data. Money saver gives no pause advice until this is done.
        viewModelScope.launch {
            combine(
                trackedMedia.map { list ->
                    list.filter { it.getWatchStatusEnum() != WatchStatus.NONE || it.isFavorite || !it.customWatchlist.isNullOrBlank() }
                },
                effectiveRegionCode,
                connectivityMonitor.isOnline
            ) { items, region, online ->
                if (!online) null
                else region to items.filter { OttMoneySaverCalculator.needsAvailabilityCheck(it, region) }
            }
                .filter { it != null && it.second.isNotEmpty() }
                .map { req -> req!!.first to req.second.map { it.id }.sorted() }
                .distinctUntilChanged()
                .debounce(1_500)
                .collectLatest { (region, ids) ->
                    // One try per title and country per session, so a failed lookup is not retried in a loop.
                    val todo = ids.filter { availabilityChecked.add("$region|$it") }
                    if (todo.isEmpty()) return@collectLatest
                    runCatching { repository.fillMissingAvailability(todo, region, getActiveTmdbApiKey()) }
                        .onFailure {
                            todo.forEach { id -> availabilityChecked.remove("$region|$id") }
                            if (it is CancellationException) throw it
                        }
                }
        }

        // Live onboarding people search debounce
        viewModelScope.launch {
            onboardingPersonQuery
                .debounce(350)
                .map { it.trim() }
                .distinctUntilChanged()
                .collect { query ->
                    searchOnboardingPeople(query)
                }
        }

        // Live onboarding title search debounce
        viewModelScope.launch {
            onboardingTitleQuery
                .debounce(350)
                .map { it.trim() }
                .distinctUntilChanged()
                .collect { query ->
                    searchOnboardingTitles(query)
                }
        }

        // The last top picks show at once; a fresh list replaces them when it arrives.
        restoreTopPicksJob = viewModelScope.launch { restoreTopPicks() }

        // Keep "Top Picks For You" on Home synchronized with taste genres, tracked titles & favorite people
        viewModelScope.launch {
            combine(
                hasCompletedOnboarding,
                trackedMedia,
                favoritePeople,
                onboardingSelectedGenres,
                effectiveRegionCode
            ) { completed, tracked, people, genres, region ->
                val tasteFingerprint = buildString {
                    append(completed)
                    append('|')
                    append(region)
                    append('|')
                    append(genres.sorted().joinToString(","))
                    append('|')
                    append(people.joinToString(",") { it.id })
                    append('|')
                    append(tracked.take(15).joinToString(",") { "${it.id}:${it.status}:${it.isFavorite}:${it.userRating}" })
                }
                completed to tasteFingerprint
            }
                .distinctUntilChanged()
                .debounce(350)
                .collect { (completed, _) ->
                    if (completed) {
                        refreshPickedForYou()
                    }
                }
        }

        // Refresh Home's lists when the region or the catalog language changes. It waits for the saved
        // preferences: fetching with the defaults first loaded everything twice, and with "Only show my
        // languages" on, most of the first load was then hidden, leaving a row of one or two.
        viewModelScope.launch {
            awaitSavedPreferences()
            combine(effectiveRegionCode, userPreferences) { region, prefs ->
                Triple(region, prefs.languageCode, prefs.filterCatalogByLanguage)
            }
                .distinctUntilChanged()
                .collect {
                    synchronized(sectionOrderedIdsCache) {
                        sectionOrderedIdsCache.clear()
                    }
                    sectionPageStateMap.value = emptyMap()
                    fetchPopularMedia()
                    fetchTrendingNow(reuseSaved = true)
                    fetchTrailers()
                    homeContentLoadedAt = System.currentTimeMillis()
                    if (!_hasCompletedOnboarding.value) {
                        loadOnboardingCatalog()
                    }
                }
        }

        // Prefetch page 1 per media type when switching top filter chips so Movies/TV tabs are rich for all 3 lists
        viewModelScope.launch {
            awaitSavedPreferences()
            selectedTypeFilter.collect { typeFilter ->
                val key = getActiveTmdbApiKey()
                if (key.isNotBlank() && key != "YOUR_TMDB_API_KEY") {
                    val lang = userPreferences.value.languageCode
                    val reg = effectiveRegionCode.value
                    listOf(
                        HomeCatalogSection.POPULAR,
                        HomeCatalogSection.NOW_PLAYING,
                        HomeCatalogSection.UPCOMING
                    ).forEach { section ->
                        val currentList = when (section) {
                            HomeCatalogSection.POPULAR -> popularHomeItems.value
                            HomeCatalogSection.NOW_PLAYING -> nowPlayingHomeItems.value
                            HomeCatalogSection.UPCOMING -> upcomingHomeItems.value
                            HomeCatalogSection.POPULAR_PEOPLE -> emptyList()
                        }
                        if (currentList.size < 12) {
                            launch {
                                try {
                                    repository.fetchHomeCatalogPage(section, key, typeFilter, lang, reg, page = 1)
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    e.printStackTrace()
                                }
                            }
                        }
                    }
                    // Page 1 alone can leave a row with one or two titles once filtered; fill it up like a refresh does.
                    launchHomeTopUp(key, lang, reg, typeFilter)
                    if (popularPeopleHomeItems.value.size < 12) {
                        launch {
                            try {
                                repository.fetchPopularPeoplePage(key, lang, page = 1, region = reg)
                                if (popularPeopleHomeItems.value.size < 12) {
                                    repository.fetchPopularPeoplePage(key, lang, page = 2)
                                }
                                fetchMissingCountryStars()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }
                    }
                }
            }
        }

        // Reset section pagination availability whenever genre filter changes so clearing a narrow genre re-enables infinite scroll
        viewModelScope.launch {
            selectedGenreFilter.collect { genre ->
                if (sectionPageStateMap.value.isNotEmpty()) {
                    sectionPageStateMap.value = sectionPageStateMap.value.mapValues { (_, state) ->
                        state.copy(visibleLimit = 24, hasMore = true)
                    }
                }
                // A genre chip on Home narrows every row; fetch more pages so rows don't drop to a title or two.
                if (genre != null && activeHomeCatalogSection.value == null) {
                    launchHomeTopUp(
                        getActiveTmdbApiKey(),
                        userPreferences.value.languageCode,
                        effectiveRegionCode.value,
                        selectedTypeFilter.value
                    )
                }
            }
        }

        // Track home/section filter selections after initial launch
        viewModelScope.launch {
            combine(selectedTypeFilter, selectedGenreFilter) { typeFilter, genreFilter ->
                typeFilter to genreFilter
            }
                .distinctUntilChanged()
                .drop(1)
                .collect { (typeFilter, genreFilter) ->
                    val surface = if (activeHomeCatalogSection.value != null) "section_grid" else "home"
                    AnalyticsTracker.logCatalogFilterChanged(typeFilter, genreFilter, surface)
                }
        }

        // Keep auth mode & region user properties synced for Firebase Analytics segmentation
        viewModelScope.launch {
            currentUser.collect { user ->
                AnalyticsTracker.setAuthModeUserProperty(user != null)
            }
        }
        viewModelScope.launch {
            effectiveRegionCode.collect { region ->
                AnalyticsTracker.setRegionUserProperty(region)
            }
        }
        viewModelScope.launch {
            repository.userPreferences.filterNotNull().map { prefs ->
                val region = if (prefs.autoDetect || prefs.regionCode.equals("AUTO", ignoreCase = true)) {
                    RegionalDefaults.detectDeviceRegion().code
                } else prefs.regionCode
                com.example.util.LanguageSelection.analyticsValue(
                    prefs.languageCode,
                    com.example.util.RegionLanguageDefaults.defaultsFor(region, RegionalDefaults.deviceLocale().language)
                )
            }.distinctUntilChanged().collect { AnalyticsTracker.setLanguagesUserProperty(it) }
        }

        // Live TMDB Search Debounce
        viewModelScope.launch {
            searchQuery
                .debounce(500)
                .map { it.trim() }
                .distinctUntilChanged()
                .filter { it.length >= 2 }
                .collect { query ->
                    val key = getActiveTmdbApiKey()
                    if (key.isNotBlank() && key != "YOUR_TMDB_API_KEY") {
                        isSearchingTmdb.value = true
                        try {
                            repository.searchTmdb(
                                query = query,
                                apiKey = key,
                                language = userPreferences.value.languageCode,
                                region = null
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            e.printStackTrace()
                        } finally {
                            isSearchingTmdb.value = false
                        }
                    }
                }
        }

        // Live TMDB /search/multi Debounce
        viewModelScope.launch {
            multiSearchQuery
                .debounce(350)
                .map { it.trim() }
                .distinctUntilChanged()
                .collect { query ->
                    performMultiSearch(query)
                }
        }

        viewModelScope.launch {
            combine(currentUser, allMedia) { user, media -> if (user != null && media.isNotEmpty()) media else null }
                .filterNotNull()
                .first()
                .let { autoEnableAlertsForWatchingShowsOnce(it) }
        }

        // Home's Today strip follows the library (debounced), the person's apps and new-season alerts.
        viewModelScope.launch {
            combine(
                trackedMedia,
                monetizationState.map { it.subscribedProviders }.distinctUntilChanged(),
                _watchAlerts
            ) { m, _, alerts ->
                m.filter { it.getWatchStatusEnum() == WatchStatus.WATCHING || it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH }.map { it.id to it.status } to alerts
            }
                .distinctUntilChanged()
                .debounce(800)
                .collect { refreshToday() }
        }

        // Run the daily background check while Pro alerts or any episode alert is on.
        viewModelScope.launch {
            combine(monetizationState, _episodeAlertShows) { mon, shows ->
                (mon.isPro && mon.proAlertsEnabled) || shows.isNotEmpty()
            }
                .distinctUntilChanged()
                .collect { WatchAlertsWorker.setScheduled(getApplication(), it) }
        }

        // How many people get as far as tracking a few titles.
        viewModelScope.launch {
            repository.allMedia
                .map { list -> list.count { it.getWatchStatusEnum() != WatchStatus.NONE } }
                .distinctUntilChanged()
                .collect { AnalyticsTracker.trackLibrarySize(getApplication(), it) }
        }

        // Fetch Top 10 rated lists upon startup
        viewModelScope.launch {
            fetchTopRated()
        }
    }

    fun setTopRatedTab(tab: TopRatedTab) {
        selectedTopRatedTab.value = tab
    }

    fun fetchTopRated() {
        viewModelScope.launch {
            isTopRatedLoading.value = true
            try {
                val key = getActiveTmdbApiKey()
                val lang = userPreferences.value.languageCode
                val reg = effectiveRegionCode.value
                val movies = repository.getTopRatedMovies(key, lang, reg)
                val tv = repository.getTopRatedTv(key, lang)
                topRatedMovies.value = movies
                topRatedTv.value = tv
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isTopRatedLoading.value = false
            }
        }
    }

    private var homeTopUpJob: kotlinx.coroutines.Job? = null

    /**
     * Home rows are filtered by type, genre, language and region after loading, so page 1 alone can leave a row
     * with one or two titles while its See all page (which keeps paging) shows many. Keep fetching further pages,
     * up to page 10, until each row has at least 12 titles or TMDB runs out. A new run replaces an older one.
     */
    private fun launchHomeTopUp(key: String, lang: String, reg: String, type: MediaType?) {
        if (key.isBlank() || key == "YOUR_TMDB_API_KEY") return
        homeTopUpJob?.cancel()
        homeTopUpJob = viewModelScope.launch { topUpHomeSections(key, lang, reg, type) }
    }

    private suspend fun topUpHomeSections(key: String, lang: String, reg: String, type: MediaType?) = coroutineScope {
        fun count(section: HomeCatalogSection) = when (section) {
            HomeCatalogSection.POPULAR -> popularHomeItems.value.size
            HomeCatalogSection.NOW_PLAYING -> nowPlayingHomeItems.value.size
            HomeCatalogSection.UPCOMING -> upcomingHomeItems.value.size
            HomeCatalogSection.POPULAR_PEOPLE -> Int.MAX_VALUE
        }
        listOf(HomeCatalogSection.POPULAR, HomeCatalogSection.NOW_PLAYING, HomeCatalogSection.UPCOMING).forEach { section ->
            launch {
                delay(400) // let the first page settle into the database and the row lists
                var page = 2
                while (page <= 10 && count(section) < 12) {
                    val fetched = try {
                        repository.fetchHomeCatalogPage(section, key, type, lang, reg, page = page)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        break
                    }
                    if (fetched.isEmpty()) break
                    delay(300)
                    page++
                }
            }
        }
    }

    /** Returns once [userPreferences] holds what is saved, not its defaults (none are saved on a first run). */
    private suspend fun awaitSavedPreferences() {
        // A failed read must not leave Home without lists.
        withTimeoutOrNull(3_000L) {
            val saved = repository.userPreferences.first() ?: return@withTimeoutOrNull
            userPreferences.first { it == saved }
        }
    }

    private var countryStarsJob: Job? = null

    /** The country's stars didn't all come with the lists: ask again quietly, and add them when they arrive. */
    private fun fetchMissingCountryStars() {
        countryStarsJob?.cancel()
        countryStarsJob = viewModelScope.launch {
            val region = effectiveRegionCode.value
            if (repository.hasCountryStars(region)) return@launch
            val stars = repository.awaitCountryStars(getActiveTmdbApiKey(), userPreferences.value.languageCode, region)
            if (stars.isEmpty() || onboardingPopularPeople.value.isEmpty()) return@launch
            val onScreen = !hasCompletedOnboarding.value && onboardingStep.value == STEP_TASTE
            onboardingPopularPeople.value = com.example.util.OnboardingRegionalPolicy.withLateStars(onboardingPopularPeople.value, stars, onScreen)
        }
    }

    private var homeCatalogFetchJob: Job? = null

    fun fetchPopularMedia() {
        // A newer fetch (new region or language) replaces an older one, so a slow stale fetch can't
        // finish last and start the row top-up with the old region or language.
        homeCatalogFetchJob?.cancel()
        homeCatalogFetchJob = viewModelScope.launch {
            isHomeCatalogRefreshing.value = true
            try {
                val key = getActiveTmdbApiKey()
                val lang = userPreferences.value.languageCode
                val reg = effectiveRegionCode.value
                coroutineScope {
                    if (key.isNotBlank() && key != "YOUR_TMDB_API_KEY") {
                        launch {
                            repository.fetchPopularMediaFromTmdb(
                                apiKey = key,
                                language = lang,
                                region = reg
                            )
                            // The fetch swallows cancellation; don't let a replaced fetch restart the top-up.
                            if (isActive) launchHomeTopUp(key, lang, reg, selectedTypeFilter.value)
                        }
                    }
                    launch {
                        // Only people known for recent titles are kept (PeopleQuality), so one page can
                        // leave a short row: read on until there are enough.
                        var people = repository.fetchPopularPeoplePage(apiKey = key, language = lang, page = 1, region = reg).size
                        var page = 2
                        while (people < 12 && page <= 4 && isActive) {
                            val more = repository.fetchPopularPeoplePage(apiKey = key, language = lang, page = page).size
                            if (more == 0) break
                            people += more
                            page++
                        }
                        if (isActive) fetchMissingCountryStars()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                // A cancelled fetch was replaced by a newer one, which owns the spinner now.
                if (isActive) isHomeCatalogRefreshing.value = false
            }
        }
    }

    // Home's own Type/Genre, put back when the See all page closes so changes made there stay local to it
    private var homeTypeBeforeSeeAll: MediaType? = null
    private var homeGenreBeforeSeeAll: String? = null

    fun openHomeCatalogSection(section: HomeCatalogSection) {
        sectionLoadMoreJob?.cancel()
        if (activeHomeCatalogSection.value == null) {
            homeTypeBeforeSeeAll = selectedTypeFilter.value
            homeGenreBeforeSeeAll = selectedGenreFilter.value
        }
        val typeFilter = selectedTypeFilter.value
        val genreFilter = selectedGenreFilter.value
        // Home's Type/Genre carry over as the starting selection, but stay changeable on the See all page
        isHomeSectionFilterLocked.value = false
        isHomeSectionGenreLocked.value = false
        activeHomeCatalogSection.value = section
        val stateKey = sectionStateKey(section, typeFilter, genreFilter)
        val existing = sectionPageStateMap.value[stateKey]
        if (existing == null) {
            sectionPageStateMap.value = sectionPageStateMap.value + (stateKey to HomeSectionPaginationState())
        } else {
            sectionPageStateMap.value = sectionPageStateMap.value + (
                stateKey to existing.copy(
                    visibleLimit = maxOf(24, existing.visibleLimit),
                    isLoadingMore = false,
                    hasMore = true
                )
            )
        }
        val currentCount = when (section) {
            HomeCatalogSection.POPULAR -> popularHomeItems.value.size
            HomeCatalogSection.NOW_PLAYING -> nowPlayingHomeItems.value.size
            HomeCatalogSection.UPCOMING -> upcomingHomeItems.value.size
            HomeCatalogSection.POPULAR_PEOPLE -> popularPeopleHomeItems.value.size
        }
        if (currentCount < 18) {
            loadMoreForHomeSection(section)
        }
    }

    fun closeHomeCatalogSection() {
        sectionLoadMoreJob?.cancel()
        sectionLoadMoreJob = null
        val wasOpen = activeHomeCatalogSection.value != null
        activeHomeCatalogSection.value = null
        isHomeSectionFilterLocked.value = false
        isHomeSectionGenreLocked.value = false
        selectedLanguageFilter.value = null
        // See all starts from Home's Type/Genre but edits there don't leak back to Home
        if (wasOpen) {
            selectedTypeFilter.value = homeTypeBeforeSeeAll
            selectedGenreFilter.value = homeGenreBeforeSeeAll
        }
        synchronized(sectionOrderedIdsCache) {
            sectionOrderedIdsCache.clear()
        }
        if (sectionPageStateMap.value.isNotEmpty()) {
            sectionPageStateMap.value = sectionPageStateMap.value.mapValues { (_, state) ->
                state.copy(visibleLimit = 24, isLoadingMore = false)
            }
        }
    }

    fun loadMoreForHomeSection(section: HomeCatalogSection) {
        val typeFilter = selectedTypeFilter.value
        val genreFilter = selectedGenreFilter.value
        val stateKey = sectionStateKey(section, typeFilter, genreFilter)
        val current = sectionPageStateMap.value[stateKey] ?: HomeSectionPaginationState()
        if (current.isLoadingMore || !current.hasMore) return

        val initialPoolSize = when (section) {
            HomeCatalogSection.POPULAR -> popularHomeItems.value.size
            HomeCatalogSection.NOW_PLAYING -> nowPlayingHomeItems.value.size
            HomeCatalogSection.UPCOMING -> upcomingHomeItems.value.size
            HomeCatalogSection.POPULAR_PEOPLE -> popularPeopleHomeItems.value.size
        }

        // Fast-path: expand already-cached DB/in-memory items immediately without flashing a spinner
        if (initialPoolSize > current.visibleLimit) {
            val expandedLimit = minOf(current.visibleLimit + 24, initialPoolSize)
            sectionPageStateMap.value = sectionPageStateMap.value + (
                stateKey to current.copy(
                    visibleLimit = expandedLimit,
                    isLoadingMore = false,
                    hasMore = section == HomeCatalogSection.POPULAR_PEOPLE ||
                        expandedLimit < initialPoolSize || current.lastTmdbPage < 15
                )
            )
            // Quietly prefetch next TMDB page in background only if buffer is getting low
            // (people load when the cached ones run out; their pages follow what is stored)
            if (section != HomeCatalogSection.POPULAR_PEOPLE &&
                initialPoolSize - expandedLimit <= 12 && current.lastTmdbPage < 15
            ) {
                viewModelScope.launch {
                    val tmdbKey = getActiveTmdbApiKey()
                    val lang = userPreferences.value.languageCode
                    val region = effectiveRegionCode.value
                    withTimeoutOrNull(10_000L) {
                        repository.fetchHomeCatalogPage(section, tmdbKey, typeFilter, lang, region, page = current.lastTmdbPage + 1)
                    }
                    val latest = sectionPageStateMap.value[stateKey]
                    if (latest != null) {
                        sectionPageStateMap.value = sectionPageStateMap.value + (
                            stateKey to latest.copy(lastTmdbPage = current.lastTmdbPage + 1)
                        )
                    }
                }
            }
            return
        }

        sectionPageStateMap.value = sectionPageStateMap.value + (stateKey to current.copy(isLoadingMore = true))

        sectionLoadMoreJob = viewModelScope.launch {
            var updatedState: HomeSectionPaginationState? = null
            try {
                val tmdbKey = getActiveTmdbApiKey()
                val lang = userPreferences.value.languageCode
                val region = effectiveRegionCode.value
                val newVisibleLimit = current.visibleLimit + 24
                var nextPage = current.lastTmdbPage
                var newlyFetchedCount = 0

                if (section == HomeCatalogSection.POPULAR_PEOPLE) {
                    val more = repository.loadMorePopularPeople(tmdbKey, lang, typeFilter)
                    updatedState = current.copy(
                        visibleLimit = newVisibleLimit,
                        isLoadingMore = false,
                        hasMore = more
                    )
                    // Let Room emit the new rows before the spinner goes
                    delay(80L)
                    return@launch
                } else {
                    val beforeIds = when (section) {
                        HomeCatalogSection.POPULAR -> popularHomeItems.value.mapTo(HashSet()) { it.id }
                        HomeCatalogSection.NOW_PLAYING -> nowPlayingHomeItems.value.mapTo(HashSet()) { it.id }
                        HomeCatalogSection.UPCOMING -> upcomingHomeItems.value.mapTo(HashSet()) { it.id }
                        HomeCatalogSection.POPULAR_PEOPLE -> emptySet()
                    }
                    nextPage = current.lastTmdbPage + 1
                    val fetched = withTimeoutOrNull(10_000L) {
                        repository.fetchHomeCatalogPage(
                            section = section,
                            apiKey = tmdbKey,
                            mediaType = typeFilter,
                            language = lang,
                            region = region,
                            page = nextPage
                        )
                    } ?: emptyList()
                    newlyFetchedCount = fetched.size
                    var addedUnseenForFilter = fetched.count { item ->
                        item.id !in beforeIds &&
                            (typeFilter == null || item.getMediaTypeEnum() == typeFilter) &&
                            (genreFilter == null || item.getGenreList().any { g -> g.equals(genreFilter, ignoreCase = true) })
                    }

                    // If page yielded results but none matched current filter or all were duplicates, pull 1 more page
                    if (fetched.isNotEmpty() && addedUnseenForFilter == 0 && nextPage < 15) {
                        nextPage += 1
                        val extra = withTimeoutOrNull(8_000L) {
                            repository.fetchHomeCatalogPage(
                                section = section,
                                apiKey = tmdbKey,
                                mediaType = typeFilter,
                                language = lang,
                                region = region,
                                page = nextPage
                            )
                        } ?: emptyList()
                        newlyFetchedCount += extra.size
                        addedUnseenForFilter += extra.count { item ->
                            item.id !in beforeIds &&
                                (typeFilter == null || item.getMediaTypeEnum() == typeFilter) &&
                                (genreFilter == null || item.getGenreList().any { g -> g.equals(genreFilter, ignoreCase = true) })
                        }
                    }

                    if (newlyFetchedCount == 0) {
                        val dbMore = repository.getPagedHomeCatalogFromDb(
                            section = section,
                            mediaType = typeFilter,
                            genreFilter = genreFilter,
                            languageFilter = if (userPreferences.value.filterCatalogByLanguage) lang else null,
                            limit = 24,
                            offset = initialPoolSize
                        )
                        if (dbMore.isNotEmpty() && section == HomeCatalogSection.POPULAR) {
                            repository.upsertWithFeedTag(dbMore, section.feedTag)
                            newlyFetchedCount = dbMore.size
                        }
                    }
                }

                // Allow Room Flow one quick cycle to emit newly inserted rows before hiding the spinner
                if (newlyFetchedCount > 0) {
                    delay(80L)
                }

                val updatedPoolSize = when (section) {
                    HomeCatalogSection.POPULAR -> popularHomeItems.value.size
                    HomeCatalogSection.NOW_PLAYING -> nowPlayingHomeItems.value.size
                    HomeCatalogSection.UPCOMING -> upcomingHomeItems.value.size
                    HomeCatalogSection.POPULAR_PEOPLE -> popularPeopleHomeItems.value.size
                }

                val effectiveVisibleLimit = if (updatedPoolSize > 0) {
                    maxOf(current.visibleLimit, minOf(newVisibleLimit, maxOf(24, updatedPoolSize)))
                } else {
                    newVisibleLimit
                }
                val reachedPageCap = nextPage >= 15
                val canStillLoadMore = !reachedPageCap && (
                    updatedPoolSize > effectiveVisibleLimit ||
                        (newlyFetchedCount > 0 && updatedPoolSize > initialPoolSize)
                    )
                updatedState = HomeSectionPaginationState(
                    visibleLimit = effectiveVisibleLimit,
                    lastTmdbPage = nextPage,
                    isLoadingMore = false,
                    hasMore = canStillLoadMore
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                val finalState = updatedState ?: (sectionPageStateMap.value[stateKey] ?: current).copy(isLoadingMore = false)
                sectionPageStateMap.value = sectionPageStateMap.value + (stateKey to finalState.copy(isLoadingMore = false))
            }
        }
    }

    fun setTrailerCategory(category: TrailerCategory) {
        trailerCategoryFilter.value = category
    }

    fun fetchTrailers() {
        trailersJob?.cancel()
        val reqId = ++trailersRequestSeq
        trailersJob = viewModelScope.launch {
            isTrailersLoading.value = true
            try {
                val key = getActiveTmdbApiKey()
                val list = repository.fetchTrailers(
                    apiKey = key,
                    region = effectiveRegionCode.value,
                    language = userPreferences.value.languageCode
                )
                if (reqId == trailersRequestSeq && list.isNotEmpty()) {
                    _trailers.value = list
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (reqId == trailersRequestSeq) {
                    isTrailersLoading.value = false
                }
            }
        }
    }

    fun setTrendingCategory(category: TrendingFilterCategory) {
        trendingCategoryFilter.value = category
    }

    fun setTrendingTimeWindow(window: String) {
        trendingTimeWindow.value = window
        fetchTrendingNow(window)
    }

    /** Country and languages of the Trending list on screen. */
    private var trendingShownScope = ""

    private fun trendingScope(): String = userPreferences.value.let { "${regionOf(it)}|${it.languageCode}" }

    /** Shows the Trending list saved for this country and language. True when it is recent enough to keep. */
    private suspend fun restoreTrending(): Boolean {
        val prefs = getApplication<Application>().getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE)
        if (prefs.getString("trending_scope", null) != trendingScope()) return false
        val ids = prefs.getString("trending_ids", null)?.split("\n")?.filter { it.isNotBlank() }.orEmpty()
        val items = repository.getMediaInOrder(ids).filter { it.getWatchStatusEnum() != WatchStatus.COMPLETED }
        if (items.isEmpty()) return false
        trendingItems.value = items
        trendingShownScope = trendingScope()
        trendingReady.value = true
        return !com.example.util.HomeFreshness.isStale(prefs.getLong("trending_at", 0L), System.currentTimeMillis())
    }

    /** [reuseSaved]: when the app opens, a recent saved list is enough. */
    fun fetchTrendingNow(timeWindow: String = trendingTimeWindow.value, reuseSaved: Boolean = false) {
        viewModelScope.launch {
            val recent = reuseSaved && timeWindow == "day" && trendingItems.value.isEmpty() && restoreTrending()
            savedTrendingRead.value = true
            if (recent) return@launch
            isTrendingLoading.value = true
            trendingError.value = null
            try {
                val key = getActiveTmdbApiKey()
                val scope = trendingScope()
                val items = repository.getTrendingNow(
                    apiKey = key,
                    language = userPreferences.value.languageCode,
                    region = effectiveRegionCode.value,
                    timeWindow = timeWindow
                )
                // Empty means the fetch failed: the list on screen stays, unless it is another country's.
                if (items.isEmpty()) {
                    if (trendingShownScope != scope) trendingItems.value = emptyList()
                } else {
                    trendingItems.value = items
                    trendingShownScope = scope
                    trendingTimeWindow.value = timeWindow
                    if (timeWindow == "day") {
                        getApplication<Application>().getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE).edit()
                            .putString("trending_scope", scope)
                            .putString("trending_ids", items.joinToString("\n") { it.id })
                            .putLong("trending_at", System.currentTimeMillis())
                            .apply()
                    }
                }
            } catch (e: Exception) {
                trendingError.value = e.message ?: "Failed to fetch trending"
            } finally {
                isTrendingLoading.value = false
                trendingReady.value = true
            }
        }
    }

    private var multiSearchJob: Job? = null
    private var onboardingPeopleSearchJob: Job? = null
    private var onboardingTitleSearchJob: Job? = null

    fun performMultiSearch(query: String) {
        val trimmed = query.trim()
        // Only the newest query may publish results.
        multiSearchJob?.cancel()
        if (trimmed.isBlank()) {
            isMultiSearching.value = false
            if (selectedSearchGenre.value == null) {
                multiSearchResults.value = emptyList()
            }
            return
        }
        multiSearchJob = viewModelScope.launch {
            isMultiSearching.value = true
            try {
                val key = getActiveTmdbApiKey()
                val results = repository.searchMultiTmdb(
                    query = trimmed,
                    apiKey = key,
                    language = userPreferences.value.languageCode,
                    region = null // Pass null for unrestricted global multi-search
                )
                ensureActive()
                multiSearchResults.value = results
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
                val offlineResults = repository.searchLocalAndSample(trimmed)
                multiSearchResults.value = offlineResults
            } finally {
                // A cancelled search leaves the spinner to its replacement.
                if (isActive) isMultiSearching.value = false
            }
        }
    }

    /** Opens a search result; one found by typing is remembered under Recent searches. */
    fun openSearchResult(media: MediaEntity) {
        if (multiSearchQuery.value.isNotBlank()) rememberOpened(SearchHistoryEntity.from(media), "results")
        openMediaFromSearch(media)
    }

    fun openSearchResult(person: TmdbSearchResultItem.Person) {
        if (multiSearchQuery.value.isNotBlank()) rememberOpened(SearchHistoryEntity.from(person), "results")
        selectPersonForDetail(person)
    }

    /** Opens the title or person itself, without searching again, and moves it to the top of the list. */
    fun openRecentSearch(entry: SearchHistoryEntity) {
        rememberOpened(entry.copy(openedAt = System.currentTimeMillis()), "recent")
        when {
            !entry.isPerson -> selectMedia(entry.mediaId)
            entry.personId > 0L -> selectPersonForDetail(entry.toPerson())
            else -> openPersonByName(entry.name)
        }
    }

    private fun rememberOpened(entry: SearchHistoryEntity, source: String) {
        AnalyticsTracker.logSearchOpened(type = entry.type, source = source)
        viewModelScope.launch { repository.recordOpenedFromSearch(entry) }
    }

    fun submitMultiSearch(query: String = multiSearchQuery.value) {
        val trimmed = query.trim()
        multiSearchQuery.value = trimmed
        if (trimmed.isNotBlank()) {
            selectedSearchGenre.value = null
            AnalyticsTracker.logSearch(
                query = trimmed,
                category = selectedSearchCategory.value.name
            )
            performMultiSearch(trimmed)
        } else if (selectedSearchGenre.value == null) {
            multiSearchResults.value = emptyList()
        }
    }

    fun selectSearchGenre(genre: String) {
        val trimmed = genre.trim()
        if (trimmed.isBlank()) return
        selectedSearchGenre.value = trimmed
        multiSearchQuery.value = ""
        selectedSearchCategory.value = MultiSearchCategory.ALL
        AnalyticsTracker.logSearch(
            query = "",
            category = "genre",
            genre = trimmed
        )
        viewModelScope.launch {
            isMultiSearching.value = true
            try {
                val key = getActiveTmdbApiKey()
                val results = repository.discoverByGenreTmdb(
                    genre = trimmed,
                    apiKey = key,
                    language = userPreferences.value.languageCode,
                    region = effectiveRegionCode.value
                )
                multiSearchResults.value = results
            } catch (e: Exception) {
                e.printStackTrace()
                multiSearchResults.value = repository.discoverLocalByGenre(trimmed)
            } finally {
                isMultiSearching.value = false
            }
        }
    }

    fun clearSearchGenre() {
        selectedSearchGenre.value = null
        if (multiSearchQuery.value.isBlank()) {
            multiSearchResults.value = emptyList()
        } else {
            performMultiSearch(multiSearchQuery.value)
        }
    }

    fun deleteRecentSearch(entry: SearchHistoryEntity) {
        viewModelScope.launch {
            repository.removeFromSearchHistory(entry.key)
        }
    }

    fun clearAllSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
        }
    }

    fun setMultiSearchCategory(category: MultiSearchCategory) {
        selectedSearchCategory.value = category
    }

    fun setMultiSearchQuery(query: String) {
        if (com.example.util.SearchRanking.startsNewSearch(multiSearchQuery.value, query)) {
            selectedSearchCategory.value = MultiSearchCategory.ALL
        }
        multiSearchQuery.value = query
        val trimmed = query.trim()
        if (trimmed.isNotBlank()) {
            selectedSearchGenre.value = null
        } else if (selectedSearchGenre.value == null) {
            multiSearchResults.value = emptyList()
        }
    }

    fun selectPersonForDetail(person: TmdbSearchResultItem.Person?) {
        personDetailJob?.cancel()
        selectedPersonForDetail.value = person
        personDetailData.value = null
        if (person != null) {
            AnalyticsTracker.logPersonOpened(person.id, person.name)
        }
        if (person != null && person.id > 0L) {
            personDetailJob = viewModelScope.launch {
                isLoadingPersonDetail.value = true
                try {
                    val key = getActiveTmdbApiKey()
                    personDetailData.value = repository.fetchPersonDetails(person.id, key)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    isLoadingPersonDetail.value = false
                }
            }
        } else {
            isLoadingPersonDetail.value = false
        }
    }

    fun openPersonByName(actorName: String) {
        val trimmed = actorName.trim()
        if (trimmed.isBlank()) return
        personDetailJob?.cancel()
        selectedPersonForDetail.value = TmdbSearchResultItem.Person(
            id = 0L,
            name = trimmed,
            profileUrl = null,
            department = "Acting",
            knownFor = emptyList(),
            popularity = 0.0
        )
        personDetailData.value = null
        personDetailJob = viewModelScope.launch {
            isLoadingPersonDetail.value = true
            try {
                val key = getActiveTmdbApiKey()
                val matched = repository.searchPersonByName(
                    name = trimmed,
                    apiKey = key,
                    language = userPreferences.value.languageCode
                )
                if (matched != null) {
                    selectedPersonForDetail.value = matched
                    if (matched.id > 0L) {
                        personDetailData.value = repository.fetchPersonDetails(matched.id, key)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoadingPersonDetail.value = false
            }
        }
    }

    fun openCastMember(member: CastMemberItem) {
        if (member.id > 0L) {
            selectPersonForDetail(
                TmdbSearchResultItem.Person(
                    id = member.id,
                    name = member.name,
                    profileUrl = member.profileUrl,
                    department = "Acting",
                    knownFor = emptyList()
                )
            )
        } else {
            openPersonByName(member.name)
        }
    }

    /** Public reviews and "More like this" for the open title page, loaded once per title. */
    val titleReviews = MutableStateFlow<Map<String, List<com.example.data.model.TitleReview>>>(emptyMap())
    val similarTitles = MutableStateFlow<Map<String, List<MediaEntity>>>(emptyMap())

    val titleImages = MutableStateFlow<Map<String, com.example.data.model.TitleImages>>(emptyMap())

    fun loadTitleImages(media: MediaEntity) {
        if (titleImages.value.containsKey(media.id)) return
        viewModelScope.launch {
            val images = repository.fetchTitleImages(media.id, getActiveTmdbApiKey())
            titleImages.update { it + (media.id to images) }
        }
    }

    fun loadTitleExtras(media: MediaEntity) {
        if (titleReviews.value.containsKey(media.id) && similarTitles.value.containsKey(media.id)) return
        viewModelScope.launch {
            val key = getActiveTmdbApiKey()
            val language = userPreferences.value.languageCode
            val reviews = async { repository.fetchTitleReviews(media.id, key) }
            val similar = async { repository.fetchSimilarTitles(media.id, key, language) }
            titleReviews.update { it + (media.id to reviews.await()) }
            similarTitles.update { it + (media.id to similar.await()) }
        }
    }

    fun openMediaFromSearch(entity: MediaEntity) {
        viewModelScope.launch {
            try {
                repository.ensureMediaCached(entity)
                selectMedia(entity.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun triggerOfflineHydrationIfOnline(mediaId: String) {
        if (isOffline.value) return
        viewModelScope.launch {
            repository.hydrateWatchlistItemForOffline(
                mediaId = mediaId,
                apiKey = getActiveTmdbApiKey(),
                regionCode = effectiveRegionCode.value
            )
        }
    }

    fun toggleWatchlistQuick(entity: MediaEntity) {
        noteGuestSave()
        viewModelScope.launch {
            val existing = allMedia.value.find { it.id == entity.id } ?: entity
            val nextStatus = if (existing.getWatchStatusEnum() == WatchStatus.NONE) {
                WatchStatus.PLAN_TO_WATCH
            } else {
                WatchStatus.NONE
            }
            AnalyticsTracker.logWatchStatusChanged(
                mediaId = entity.id,
                mediaType = entity.getMediaTypeEnum(),
                status = nextStatus,
                source = "quick_toggle"
            )
            val undoToken = rememberForUndo(entity.id)
            val wasEmpty = libraryIsEmpty()
            repository.toggleWatchlistForEntity(entity)
            noteFirstTitle(wasEmpty, entity.id, "quick_add")
            announceStatus(nextStatus, entity.id, offerAlerts = false, undoToken = undoToken, previous = existing.getWatchStatusEnum())
            if (nextStatus != WatchStatus.NONE) {
                triggerOfflineHydrationIfOnline(entity.id)
            }
        }
    }

    fun toggleWatchlistQuick(mediaId: String) {
        noteGuestSave()
        viewModelScope.launch {
            val current = allMedia.value.find { it.id == mediaId }
            if (current != null) {
                val currentStatus = current.getWatchStatusEnum()
                val nextStatus = if (currentStatus == WatchStatus.NONE) {
                    TrackingRules.statusWhenReAdded(current)
                } else {
                    WatchStatus.NONE
                }
                AnalyticsTracker.logWatchStatusChanged(
                    mediaId = mediaId,
                    mediaType = current.getMediaTypeEnum(),
                    status = nextStatus,
                    source = "quick_toggle"
                )
                val undoToken = rememberForUndo(mediaId)
                val wasEmpty = libraryIsEmpty()
                repository.updateStatus(mediaId, nextStatus)
                noteFirstTitle(wasEmpty, mediaId, "quick_add")
                announceStatus(nextStatus, mediaId, offerAlerts = false, undoToken = undoToken, previous = currentStatus)
                if (nextStatus != WatchStatus.NONE) {
                    triggerOfflineHydrationIfOnline(mediaId)
                }
            }
        }
    }

    fun getActiveTmdbApiKey(): String {
        val customKey = userPreferences.value.customTmdbApiKey.trim()
        if (customKey.isNotBlank()) return customKey
        val buildKey = try {
            BuildConfig.TMDB_API_KEY.trim()
        } catch (_: Exception) {
            ""
        }
        if (buildKey.isNotBlank() && buildKey != "YOUR_TMDB_API_KEY") {
            return buildKey
        }
        return ""
    }

    // Set only when a cloud sync actually ran (not when it was skipped as "not due")
    private var lastRealSyncUid: String? = null
    private var lastRealSyncAtMs = 0L

    fun syncWithCloud(force: Boolean = true) {
        val uid = currentUser.value?.uid ?: return
        if (syncJob?.isActive == true && activeSyncUid == uid) return

        syncJob?.cancel()
        activeSyncUid = uid
        syncJob = viewModelScope.launch {
            isSyncingCloud.value = true
            try {
                // Ensure any pending sign-out cleanup completes before pulling/pushing for the new user
                signOutJob?.join()
                if (!force && !repository.isAutoCloudSyncDue(uid)) return@launch
                val cloudEntitlement = repository.syncWithCloud(uid)
                if (cloudEntitlement != null) {
                    monetizationManager.mergeCloudPreferences(
                        cloudProvidersCsv = cloudEntitlement.subscribedProviders,
                        cloudStreamOnMyAppsOnly = cloudEntitlement.streamOnMyAppsOnly
                    )
                    adoptCloudAlertChoices(cloudEntitlement)
                }
                // Favourite genres: a new device takes the cloud copy, otherwise the local choice is saved
                val cloudGenres = firestoreSyncManager.pullGenres(uid)
                val localGenres = _onboardingSelectedGenres.value
                if (cloudGenres != null) {
                    if (localGenres.isEmpty() && cloudGenres.isNotEmpty()) {
                        _onboardingSelectedGenres.value = cloudGenres
                        OnboardingPreferences.setSelectedGenres(getApplication(), cloudGenres)
                    } else if (localGenres.isNotEmpty() && localGenres != cloudGenres) {
                        firestoreSyncManager.uploadGenres(uid, localGenres)
                    }
                }
                val localState = monetizationState.value
                if (CloudSyncPolicy.needsEntitlementUpload(
                        localState.subscribedProviders,
                        localState.streamOnMyAppsOnly,
                        cloudEntitlement
                    )
                ) {
                    firestoreSyncManager.uploadMonetizationEntitlement(uid, localState)
                }
                lastRealSyncUid = uid
                lastRealSyncAtMs = System.currentTimeMillis()
                syncStatusMessage.value = "Synced with cloud successfully"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                syncStatusMessage.value = "Cloud sync error: ${e.message}"
            } finally {
                if (activeSyncUid == uid) {
                    isSyncingCloud.value = false
                }
            }
        }
    }

    fun continueAsGuest() {
        FirebaseAuthHelper.continueAsGuest()
    }

    // =========================================================================
    // Guests browse; saving needs an account
    // =========================================================================

    /** Set when a guest tries to save something: the sign-in dialog shows this line. Null hides it. */
    val signInPrompt = MutableStateFlow<String?>(null)

    fun requestSignIn(reason: String) {
        signInPrompt.value = reason
    }

    fun dismissSignInPrompt() {
        signInPrompt.value = null
    }

    /** Read before a save: true when the next saved title would be this person's first. */
    private suspend fun libraryIsEmpty(): Boolean =
        trackedMedia.value.isEmpty() && repository.trackedMedia.first().isEmpty()

    /** Call after a save, with what [libraryIsEmpty] said before it. Counts only if [id] really is in the library now. */
    private suspend fun noteFirstTitle(wasEmpty: Boolean, id: String, surface: String) {
        if (!wasEmpty) return
        val saved = repository.trackedMedia.first().firstOrNull { it.id == id } ?: return
        AnalyticsTracker.logFirstTitleAddedOnce(
            context = getApplication(),
            status = saved.getWatchStatusEnum(),
            surface = surface,
            isGuest = currentUser.value == null,
            installMs = com.example.util.AdPolicy.firstInstallMs(getApplication())
        )
    }

    private val setupStepCounter = com.example.util.SetupStepCounter()
    private var setupPagesJustClosed = false

    private fun setupMissing(library: List<MediaEntity>) = com.example.util.SetupChecklist.progress(
        isSignedIn = currentUser.value != null,
        hasApps = monetizationState.value.subscribedProviders.isNotEmpty(),
        pickedGenresOrPeople = _onboardingSelectedGenres.value.isNotEmpty() || favoritePeople.value.isNotEmpty(),
        titlesAdded = OnboardingTitleGoal.addedCount(library)
    ).missing

    /** Home reports what is still missing; [homeStayedOpen] is false for its first report after it was away. */
    fun noteSetupProgress(missing: List<com.example.util.SetupChecklist.Step>, homeStayedOpen: Boolean) {
        val surface = when {
            setupPagesJustClosed -> "setup"
            homeStayedOpen -> "home"
            else -> "app"
        }
        setupPagesJustClosed = false
        logSetupStepsDone(missing, surface)
    }

    private fun logSetupStepsDone(missing: List<com.example.util.SetupChecklist.Step>, surface: String) {
        val signedIn = currentUser.value != null
        setupStepCounter.update(missing, signedIn).forEach {
            AnalyticsTracker.logSetupStepDone(it.name.lowercase(), surface, isGuest = !signedIn)
        }
    }

    /** First setup after signing in: what a cloud restore already filled in is not a step done here. */
    private suspend fun startCountingSetupSteps() {
        setupStepCounter.update(setupMissing(repository.trackedMedia.first()), currentUser.value != null)
    }

    /**
     * Guests keep a library on this phone: watchlist and status, episode progress, ratings,
     * reviews and favourites. Once they have saved a few titles we ask, once per milestone, to
     * sign in and back them up. Signing in keeps the local library and syncs it.
     */
    private fun noteGuestSave() {
        if (currentUser.value != null) return
        viewModelScope.launch {
            delay(600) // let the save reach the library first
            val count = trackedMedia.value.size
            // One question per visit: asked with the next save of another visit instead.
            if (askedThisVisit) return@launch
            val milestone = guestBackupMilestone(count) ?: return@launch
            askedThisVisit = true
            getApplication<Application>().getSharedPreferences("watchpilot_guest", Context.MODE_PRIVATE)
                .edit().putInt("backup_asked_at", milestone).apply()
            AnalyticsTracker.logEvent("guest_backup_prompt")
            requestSignIn(com.example.util.GuestBackupRules.message(count))
        }
    }

    /** The library size a guest should now be asked to back up, or null. */
    private fun guestBackupMilestone(count: Int): Int? {
        if (currentUser.value != null) return null
        val asked = getApplication<Application>().getSharedPreferences("watchpilot_guest", Context.MODE_PRIVATE)
            .getInt("backup_asked_at", 0)
        return com.example.util.GuestBackupRules.milestoneToAsk(count, asked)
    }

    /**
     * Other personal features (alerts, apps, lists, rooms, Tonight) need an account. Returns false, and asks the
     * guest to sign in, when there is no account. Screens call it before opening a form that only
     * leads to a save (e.g. the rating form), so a guest is not stopped after typing.
     */
    fun requireAccount(reason: String): Boolean {
        if (currentUser.value != null) return true
        requestSignIn(reason)
        return false
    }

    fun signInWithGoogle(
        activity: Activity,
        onSuccess: (FirebaseUser) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        FirebaseAuthHelper.signInWithGoogle(
            activity = activity,
            scope = viewModelScope,
            onSuccess = { user ->
                AnalyticsTracker.logSignInChoice(method = "google", isOnboarding = false)
                AnalyticsTracker.setAuthModeUserProperty(true)
                syncWithCloud(force = false)
                onSuccess(user)
            },
            onError = onError
        )
    }

    // =========================================================================
    // New-User Onboarding & Home Personalization Actions
    // =========================================================================

    /** The languages and country the offered titles were loaded for. */
    private var seenTitlesFor: String? = null

    private fun seenTitlesKey() = "${userPreferences.value.languageCode}|${effectiveRegionCode.value}"

    /** Nothing loaded yet, or the languages or country changed since. */
    private fun seenTitlesOutdated() = onboardingPopularTitles.value.isEmpty() || seenTitlesFor != seenTitlesKey()

    private suspend fun loadSeenTitles() {
        isLoadingOnboardingTitles.value = true
        try {
            val key = seenTitlesKey()
            // Titles for other languages would only change under the finger a moment later.
            if (seenTitlesFor != key) onboardingPopularTitles.value = emptyList()
            seenTitlesFor = key
            onboardingPopularTitles.value = repository.fetchOnboardingPopularTitles(
                getActiveTmdbApiKey(), userPreferences.value.languageCode, effectiveRegionCode.value
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            isLoadingOnboardingTitles.value = false
        }
    }

    fun loadOnboardingCatalog() {
        onboardingCatalogJob?.cancel()
        onboardingCatalogJob = viewModelScope.launch {
            val key = getActiveTmdbApiKey()
            val lang = userPreferences.value.languageCode
            val reg = effectiveRegionCode.value
            val peopleJob = async {
                isLoadingOnboardingPeople.value = true
                try {
                    onboardingPopularPeople.value = repository.fetchPopularPeople(
                        apiKey = key,
                        language = lang,
                        region = reg
                    )
                    fetchMissingCountryStars()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    isLoadingOnboardingPeople.value = false
                }
            }
            val titlesJob = async {
                loadSeenTitles()
            }
            peopleJob.await()
            titlesJob.await()
        }
    }

    fun signInWithGoogleDuringOnboarding(activity: Activity) {
        if (onboardingAuthLoading.value) return
        onboardingAuthLoading.value = true
        onboardingAuthError.value = null
        FirebaseAuthHelper.signInWithGoogle(
            activity = activity,
            scope = viewModelScope,
            onSuccess = { user ->
                AnalyticsTracker.logSignInChoice(method = "google", isOnboarding = true)
                AnalyticsTracker.setAuthModeUserProperty(true)
                viewModelScope.launch {
                    try {
                        signOutJob?.join()
                        // Signing in also starts the automatic sync. Wait for it instead of pulling and
                        // pushing the whole library a second time; only sync here if it didn't really run.
                        kotlinx.coroutines.yield()
                        syncJob?.takeIf { activeSyncUid == user.uid }?.join()
                        val justSynced = lastRealSyncUid == user.uid &&
                            System.currentTimeMillis() - lastRealSyncAtMs < 60_000L
                        if (!justSynced) {
                            val cloudEntitlement = repository.syncWithCloud(user.uid)
                            if (cloudEntitlement != null) {
                                monetizationManager.mergeCloudPreferences(
                                    cloudProvidersCsv = cloudEntitlement.subscribedProviders,
                                    cloudStreamOnMyAppsOnly = cloudEntitlement.streamOnMyAppsOnly
                                )
                                adoptCloudAlertChoices(cloudEntitlement)
                            }
                            uploadAlertChoices(user.uid)
                        }
                        startCountingSetupSteps()
                        continueSignedInSetup()
                    } catch (e: Exception) {
                        // Signed in, but the library couldn't be fetched yet; the app syncs again later.
                        onboardingAuthError.value = e.localizedMessage ?: "Sync delayed — continuing setup"
                        onboardingStep.value = STEP_APPS
                    } finally {
                        onboardingAuthLoading.value = false
                    }
                }
            },
            onError = { err ->
                onboardingAuthLoading.value = false
                onboardingAuthError.value = err
            },
            onCancelled = {
                onboardingAuthLoading.value = false
            }
        )
    }

    /** "Find something to watch" on Welcome: no account, one question (apps), then picks. */
    fun startWatching() {
        continueAsGuest()
        AnalyticsTracker.logEvent("onboarding_start")
        AnalyticsTracker.logSignInChoice(method = "guest", isOnboarding = true)
        AnalyticsTracker.setAuthModeUserProperty(false)
        onboardingAuthError.value = null
        viewModelScope.launch { startCountingSetupSteps() }
        onboardingStep.value = STEP_APPS
    }

    /** Already signed in on Welcome (setup was left half way). */
    fun advanceFromOnboardingWelcome() {
        onboardingAuthError.value = null
        viewModelScope.launch {
            startCountingSetupSteps()
            continueSignedInSetup()
        }
    }

    /**
     * After signing in: the apps question, unless the apps are known already. Then people whose library
     * came back go to Home, and new people (apps picked before signing in, or before closing the app)
     * to Tonight. See [com.example.util.SetupEndRules].
     */
    private suspend fun continueSignedInSetup() {
        // The library decides, so a sync still bringing it back has to finish first.
        syncJob?.join()
        val hasApps = withTimeoutOrNull(500) { monetizationState.first { it.subscribedProviders.isNotEmpty() } } != null
        // Asked of the database: trackedMedia can still be a moment behind what the sync just saved.
        val libraryEmpty = repository.trackedMedia.first().isEmpty()
        when (com.example.util.SetupEndRules.afterSignIn(hasApps, libraryEmpty)) {
            com.example.util.SetupEndRules.Next.ASK_APPS -> onboardingStep.value = STEP_APPS
            com.example.util.SetupEndRules.Next.TONIGHT -> finishAppsQuestion()
            com.example.util.SetupEndRules.Next.HOME -> completeOnboarding()
        }
    }

    /**
     * Languages picked on the apps page, null while untouched. Saved when the page is left: every saved
     * change loads all of Home again.
     */
    val onboardingLanguages = MutableStateFlow<List<String>?>(null)
    private var finishingAppsQuestion = false

    init {
        // While apps are being chosen, find picks for the answers so far. A short pause first, so
        // choosing three apps in a row starts one search, not three.
        viewModelScope.launch {
            combine(
                onboardingStep, hasCompletedOnboarding,
                monetizationState.map { it.subscribedProviders }.distinctUntilChanged(), onboardingLanguages
            ) { step, done, apps, languages -> Triple(step == STEP_APPS && !done && apps.isNotEmpty(), apps, languages) }
                .distinctUntilChanged()
                .collectLatest { (choosing, _, _) ->
                    if (!choosing) return@collectLatest dropSetupPicks()
                    delay(SETUP_SEARCH_PAUSE_MS)
                    prepareSetupPicks()
                }
        }
    }

    /** The apps question is answered: setup is over and Tonight opens on their apps and languages. */
    fun finishAppsQuestion() {
        if (finishingAppsQuestion) return
        finishingAppsQuestion = true
        val prefs = userPreferences.value
        val languages = onboardingLanguages.value?.let { LanguageSelection.join(it) }
        val filter = !LanguageSelection.isAll(languages)
        val changed = languages != null && (languages != prefs.languageCode || filter != prefs.filterCatalogByLanguage)
        val apps = monetizationState.value.subscribedProviders.size
        AnalyticsTracker.logEvent(
            "onboarding_apps",
            mapOf(
                "answer" to if (apps == 0) "none" else "picked", "apps" to apps.toString(),
                "languages" to LanguageSelection.parse(languages ?: prefs.languageCode).size.toString(),
                "languages_changed" to changed.toString()
            )
        )
        viewModelScope.launch {
            try {
                if (changed && languages != null) {
                    updatePreferences(prefs.copy(languageCode = languages, filterCatalogByLanguage = filter))
                    // The picks read the saved setting, so wait until it is there.
                    withTimeoutOrNull(3_000) { userPreferences.first { it.languageCode == languages && it.filterCatalogByLanguage == filter } }
                }
                onboardingLanguages.value = null
                // Tonight first, so Home doesn't flash by before it.
                openTonightPicker(watchlistOnly = false, firstOpening = true)
                completeOnboarding()
            } finally {
                finishingAppsQuestion = false
            }
        }
    }

    fun setOnboardingStep(step: Int) {
        onboardingStep.value = step.coerceIn(0, 3)
    }

    fun updateOnboardingPersonQuery(query: String) {
        onboardingPersonQuery.value = query
        if (query.isBlank()) {
            onboardingPersonSearchResults.value = emptyList()
        }
    }

    private fun searchOnboardingPeople(query: String) {
        onboardingPeopleSearchJob?.cancel()
        if (query.isBlank()) {
            isLoadingOnboardingPeople.value = false
            onboardingPersonSearchResults.value = emptyList()
            return
        }
        onboardingPeopleSearchJob = viewModelScope.launch {
            isLoadingOnboardingPeople.value = true
            try {
                onboardingPersonSearchResults.value = repository.searchPeopleTmdb(
                    query = query,
                    apiKey = getActiveTmdbApiKey(),
                    language = userPreferences.value.languageCode,
                    region = effectiveRegionCode.value
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (isActive) isLoadingOnboardingPeople.value = false
            }
        }
    }

    fun toggleOnboardingPerson(person: TmdbSearchResultItem.Person) {
        toggleFavoritePerson(person, null)
    }

    fun updateOnboardingTitleQuery(query: String) {
        onboardingTitleQuery.value = query
        if (query.isBlank()) {
            onboardingTitleSearchResults.value = emptyList()
        }
    }

    private fun searchOnboardingTitles(query: String) {
        onboardingTitleSearchJob?.cancel()
        if (query.isBlank()) {
            isLoadingOnboardingTitles.value = false
            onboardingTitleSearchResults.value = emptyList()
            return
        }
        onboardingTitleSearchJob = viewModelScope.launch {
            isLoadingOnboardingTitles.value = true
            try {
                onboardingTitleSearchResults.value = repository.searchTmdb(
                    query = query,
                    apiKey = getActiveTmdbApiKey(),
                    language = userPreferences.value.languageCode,
                    region = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (isActive) isLoadingOnboardingTitles.value = false
            }
        }
    }

    private val enjoyedLock = kotlinx.coroutines.sync.Mutex()
    /** Series ticked on the titles page since it opened, latest first. */
    private var showsTicked = emptyList<MediaEntity>()

    /** A tap on "Tap a few you've enjoyed": the heart on, or off again. A status the title already has stays. */
    fun toggleOnboardingTitleFavorite(media: MediaEntity) {
        viewModelScope.launch {
            // One at a time, so two quick taps on a poster are a tick and an untick.
            enjoyedLock.withLock {
                val enjoyed = repository.getMediaByIdDirect(media.id)?.isFavorite != true
                setEnjoyed(media, enjoyed, surface = "setup")
                showsTicked = showsTicked.filter { it.id != media.id }
                if (enjoyed && media.getMediaTypeEnum() == MediaType.TV_SHOW) showsTicked = listOf(media) + showsTicked
            }
        }
    }

    /**
     * Saved as a favourite, and a movie also as Completed (see [com.example.util.EnjoyedTitle]). It
     * counts as added, teaches the taste, and Tonight doesn't offer it.
     */
    private suspend fun setEnjoyed(media: MediaEntity, enjoyed: Boolean, surface: String) {
        repository.ensureMediaCached(media)
        if ((repository.getMediaByIdDirect(media.id)?.isFavorite == true) == enjoyed) return
        val wasEmpty = libraryIsEmpty()
        repository.setEnjoyed(media.id, enjoyed)
        noteFirstTitle(wasEmpty, media.id, surface)
    }

    /** "Add 3 titles you watch" on Home: the poster page from setup, on its own. */
    fun reopenTitlesStep() {
        reopenTastePersonalization()
        onboardingTitlesOnly.value = true
        onboardingStep.value = STEP_TITLES
    }

    fun reopenTastePersonalization() {
        logSetupStepsDone(setupMissing(trackedMedia.value), surface = "app") // done before these pages opened
        onboardingTitlesOnly.value = false
        onboardingIsRetune.value = true
        onboardingAuthError.value = null
        showsTicked = emptyList()
        // Guests and signed-in users retune from the same first step (stars).
        onboardingStep.value = STEP_TASTE
        OnboardingPreferences.setCompletedOnboarding(getApplication(), false)
        _hasCompletedOnboarding.value = false
        if (onboardingPopularPeople.value.isEmpty() || seenTitlesOutdated()) {
            loadOnboardingCatalog()
        }
    }

    fun completeOnboarding() {
        val wasRetune = onboardingIsRetune.value
        onboardingIsRetune.value = false
        onboardingTitlesOnly.value = false
        setupPagesJustClosed = true
        OnboardingPreferences.setCompletedOnboarding(getApplication(), true)
        _hasCompletedOnboarding.value = true
        val currentTracked = trackedMedia.value.ifEmpty {
            allMedia.value.filter {
                it.getWatchStatusEnum() != WatchStatus.NONE || it.isFavorite || it.userRating > 0f
            }
        }
        val currentPeople = favoritePeople.value
        val currentGenres = _onboardingSelectedGenres.value
        AnalyticsTracker.logOnboardingComplete(
            genresCount = currentGenres.size,
            starsCount = currentPeople.size,
            authMode = if (currentUser.value != null) "google" else "guest"
        )
        val libraryNow = allMedia.value
        AnalyticsTracker.logOnboardingTitlesAdded(
            addedCount = OnboardingTitleGoal.addedCount(libraryNow),
            watchingCount = libraryNow.count { it.getWatchStatusEnum() == WatchStatus.WATCHING },
            watchlistCount = libraryNow.count { it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH },
            isRetune = wasRetune
        )
        if (tonightPickerWatchlistOnly.value == null) {
            askAboutEpisodesOnHome(
                showsTicked + if (wasRetune) emptyList() else currentTracked.filter { it.getWatchStatusEnum() == WatchStatus.WATCHING }
            )
        }
        showsTicked = emptyList()
        val region = effectiveRegionCode.value
        if (currentTracked.isNotEmpty() || currentPeople.isNotEmpty() || currentGenres.isNotEmpty()) {
            viewModelScope.launch {
                try {
                    val instant = repository.computeInstantRecommendations(
                        favoritePeople = currentPeople,
                        trackedMedia = currentTracked,
                        region = region,
                        preferredGenres = currentGenres
                    )
                    if (instant.isNotEmpty()) {
                        pickedForYouItems.value = instant
                    }
                    refreshPickedForYou()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        } else {
            pickedForYouItems.value = emptyList()
        }
    }


    private fun badgesScope(region: String, apps: Set<String>) = "${region.uppercase()}|${apps.sorted().joinToString(",")}"

    private fun regionOf(prefs: UserPreferencesEntity): String =
        if (prefs.autoDetect || prefs.regionCode.equals("AUTO", ignoreCase = true)) {
            RegionalDefaults.detectDeviceRegion().code
        } else {
            prefs.regionCode
        }

    /** Saved picks belong to one country and language choice. */
    private fun topPicksScope(): String {
        val prefs = userPreferences.value
        return "${regionOf(prefs)}|${prefs.languageCode}|${prefs.filterCatalogByLanguage}"
    }

    private fun savedTopPicksScope(): String? =
        getApplication<Application>().getSharedPreferences(TOP_PICKS_PREFS, Context.MODE_PRIVATE).getString("scope", null)

    private fun saveTopPicks(scope: String, items: List<MediaEntity>) {
        getApplication<Application>().getSharedPreferences(TOP_PICKS_PREFS, Context.MODE_PRIVATE).edit()
            .putString("scope", scope)
            .putString("ids", items.joinToString("\n") { it.id })
            .apply()
    }

    private suspend fun restoreTopPicks() {
        try {
            val prefs = getApplication<Application>().getSharedPreferences(TOP_PICKS_PREFS, Context.MODE_PRIVATE)
            val ids = prefs.getString("ids", null)?.split("\n")?.filter { it.isNotBlank() }.orEmpty()
            if (ids.isEmpty()) return
            awaitSavedPreferences()
            if (savedTopPicksScope() != topPicksScope()) return
            // Anything saved to the library since then is no longer a suggestion.
            val inLibrary = repository.trackedMedia.first().map { it.id }.toSet()
            val items = repository.getMediaInOrder(ids).filter { it.id !in inLibrary }
            if (pickedForYouItems.value.isEmpty()) pickedForYouItems.value = items
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun refreshPickedForYou() {
        pickedForYouJob?.cancel()
        pickedForYouJob = viewModelScope.launch {
            restoreTopPicksJob?.join()
            // Right after the app opens these can still be empty while the database is read.
            val currentTracked = trackedMedia.value.ifEmpty { repository.trackedMedia.first() }
            val currentPeople = favoritePeople.value.ifEmpty { repository.favoritePeople.first() }
            val currentGenres = _onboardingSelectedGenres.value
            if (currentTracked.isEmpty() && currentPeople.isEmpty() && currentGenres.isEmpty()) {
                pickedForYouItems.value = emptyList()
                return@launch
            }
            // Only the first load for a country and language shows a spinner; later ones update quietly.
            isLoadingPickedForYou.value = savedTopPicksScope() != topPicksScope()
            try {
                if (pickedForYouItems.value.isEmpty()) {
                    val instant = repository.computeInstantRecommendations(
                        favoritePeople = currentPeople,
                        trackedMedia = currentTracked,
                        region = effectiveRegionCode.value,
                        preferredGenres = currentGenres
                    )
                    if (instant.isNotEmpty()) {
                        pickedForYouItems.value = instant
                    }
                }
                val scope = topPicksScope()
                val items = repository.fetchPersonalizedRecommendations(
                    favoritePeople = currentPeople,
                    trackedMedia = currentTracked,
                    apiKey = getActiveTmdbApiKey(),
                    region = effectiveRegionCode.value,
                    language = userPreferences.value.languageCode,
                    preferredGenres = currentGenres
                )
                if (items != null) {
                    pickedForYouItems.value = items
                    saveTopPicks(scope, items)
                } else {
                    val inLibrary = currentTracked.map { it.id }.toSet()
                    pickedForYouItems.value = pickedForYouItems.value.filter { it.id !in inLibrary }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoadingPickedForYou.value = false
            }
        }
    }

    fun signOut(context: Context) {
        syncJob?.cancel()
        matchRoomObserverJob?.cancel()
        _matchRoomState.value = MatchRoomUiState.Idle
        activeSyncUid = null
        isSyncingCloud.value = false
        selectedCollectionFilter.value = null
        detailBackStack.clear()
        selectedMediaId.value = null
        monetizationManager.resetOnSignOut()
        FirebaseAuthHelper.signOut(context, viewModelScope) {
            syncStatusMessage.value = "Signed out — device library cleared"
        }
        signOutJob = viewModelScope.launch {
            clearAllUserData()
        }
    }

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount

    /** Local data is removed only after the cloud data and the account are really gone. */
    fun deleteAccountAndCloudData(context: Context, onComplete: (Boolean, String?) -> Unit) {
        val uid = currentUser.value?.uid
        val activity = generateSequence(context) { (it as? android.content.ContextWrapper)?.baseContext }
            .filterIsInstance<Activity>()
            .firstOrNull()

        fun finish(success: Boolean, message: String) {
            _isDeletingAccount.value = false
            syncStatusMessage.value = message
            onComplete(success, message)
        }

        viewModelScope.launch {
            if (uid.isNullOrBlank() || activity == null) {
                finish(false, "Sign in to delete your account.")
                return@launch
            }
            if (!FirebaseAuthHelper.reauthenticate(activity)) {
                finish(false, "Account not deleted. Confirm with the same Google account to continue.")
                return@launch
            }
            _isDeletingAccount.value = true
            syncJob?.cancel()
            if (!firestoreSyncManager.deleteUserCloudData(uid)) {
                finish(false, "Couldn't delete your cloud data. Check your connection and try again.")
                return@launch
            }
            FirebaseAuthHelper.deleteAccount(context, viewModelScope) { success, error ->
                if (!success) {
                    finish(false, "Cloud data deleted, but the account remains. Please try again. ($error)")
                    return@deleteAccount
                }
                viewModelScope.launch {
                    clearAllUserData()
                    monetizationManager.resetOnSignOut()
                    finish(true, "Account and cloud data deleted")
                }
            }
        }
    }

    fun resetLocalLibrary(onComplete: () -> Unit) {
        viewModelScope.launch {
            clearAllUserData()
            syncStatusMessage.value = "Local data cleared"
            onComplete()
        }
    }

    /** Clears the library plus device-only state derived from it (Today's arrival tracking). */
    private suspend fun clearAllUserData() {
        repository.clearAllUserData()
        getApplication<Application>().getSharedPreferences(TODAY_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        pickedForYouJob?.cancel()
        pickedForYouItems.value = emptyList()
        getApplication<Application>().getSharedPreferences(TOP_PICKS_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        getApplication<Application>().getSharedPreferences(HOME_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        homeRowsJob?.cancel() // or it could save its rows again after this
        withContext(Dispatchers.IO) { com.example.util.HomeSnapshot.clear(homeSnapshotDir()) }
        todayJob?.cancel()
        todayEpisodes = emptyList()
        todayEpisodesDay = ""
        _todayItems.value = emptyList()
    }

    private fun findKnownMedia(id: String): MediaEntity? {
        return allMedia.value.find { it.id == id }
            ?: popularHomeItems.value.find { it.id == id }
            ?: nowPlayingHomeItems.value.find { it.id == id }
            ?: upcomingHomeItems.value.find { it.id == id }
            ?: trendingItems.value.find { it.id == id }
            ?: currentTopRatedList.value.find { it.id == id }
            ?: pickedForYouItems.value.find { it.id == id }
            ?: onboardingPopularTitles.value.find { it.id == id }
            ?: onboardingTitleSearchResults.value.find { it.id == id }
            // Tonight's picks come from live lists and are often on no other page: without this
            // "Add to watchlist" said "Added" and saved nothing.
            ?: _tonightUi.value.picks?.firstOrNull { it.media.id == id }?.media
    }

    private suspend fun ensureMediaInDb(id: String) {
        if (repository.getMediaByIdDirect(id) == null) {
            findKnownMedia(id)?.let { repository.ensureMediaCached(it) }
        }
    }

    private suspend fun refreshActiveTvSeasonsIfSelected(id: String) {
        if (selectedMediaId.value != id) return
        val media = repository.getMediaByIdDirect(id) ?: findKnownMedia(id) ?: return
        if (media.getMediaTypeEnum() != MediaType.TV_SHOW) return
        val apiKey = getActiveTmdbApiKey()
        val seasons = repository.getSeasonsForTvShow(media, apiKey)
        if (selectedMediaId.value == id) {
            currentTvSeasons.value = seasons
            selectedSeasonForDetail.value?.let { openSeason ->
                selectedSeasonForDetail.value = seasons.find { it.seasonNumber == openSeason.seasonNumber }
                currentSeasonEpisodes.value = repository.getEpisodesForSeason(media, openSeason.seasonNumber, apiKey)
            }
        }
    }

    /** A title or person page that another detail page was opened from, so Back returns to it. */
    private data class DetailBackEntry(
        val mediaId: String?,
        val person: TmdbSearchResultItem.Person?,
        val personDetail: TmdbPersonDetailDto?
    )

    private val detailBackStack = mutableListOf<DetailBackEntry>()

    /** Opens a title from a person page or "More like this", remembering the page it came from. */
    fun openMediaFromDetail(entity: MediaEntity) {
        val from = DetailBackEntry(selectedMediaId.value, selectedPersonForDetail.value, personDetailData.value)
        viewModelScope.launch {
            try {
                repository.ensureMediaCached(entity)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
            if (from.mediaId != null || from.person != null) {
                detailBackStack.add(from)
                if (detailBackStack.size > 30) detailBackStack.removeAt(0)
            }
            if (from.person != null) {
                personDetailJob?.cancel()
                selectedPersonForDetail.value = null
                personDetailData.value = null
                isLoadingPersonDetail.value = false
            }
            showMedia(entity.id)
        }
    }

    /** Back from a title page: returns to the title or person page it was opened from, if any. */
    fun closeMediaDetail() {
        val previous = detailBackStack.removeLastOrNull()
        if (previous == null) {
            selectMedia(null)
            return
        }
        showMedia(previous.mediaId)
        val person = previous.person ?: return
        if (previous.personDetail != null) {
            personDetailJob?.cancel()
            selectedPersonForDetail.value = person
            personDetailData.value = previous.personDetail
            isLoadingPersonDetail.value = false
        } else {
            selectPersonForDetail(person)
        }
    }

    fun selectMedia(id: String?) {
        detailBackStack.clear()
        showMedia(id)
    }

    private fun showMedia(id: String?) {
        selectedMediaId.value = id
        if (id == null) swipeMatchBehindTitle.value = false
        activeWatchProviders.value = null
        currentMediaCast.value = emptyList()
        castLoadJob?.cancel()
        titleTrailerJob?.cancel()
        currentTitleTrailer.value = null
        selectedSeasonForDetail.value = null
        selectedEpisodeDetail.value = null
        currentTvSeasons.value = emptyList()
        currentSeasonEpisodes.value = emptyList()
        if (id != null) {
            val media = findKnownMedia(id)
            if (media != null) {
                AnalyticsTracker.logTitleOpened(media.id, media.title, media.getMediaTypeEnum())
            } else {
                val inferredType = if (id.startsWith("tmdb_tv_")) MediaType.TV_SHOW else MediaType.MOVIE
                AnalyticsTracker.logTitleOpened(id, id, inferredType)
            }
            val region = effectiveRegionCode.value
            val initialNames = media?.getCastList().orEmpty()
            if (media != null) {
                viewModelScope.launch {
                    repository.ensureMediaCached(media)
                }
                if (initialNames.isNotEmpty()) {
                    currentMediaCast.value = initialNames.map { CastMemberItem(name = it) }
                }
                activeWatchProviders.value = media.getWatchProvidersInfo(region)
                if (media.getMediaTypeEnum() == MediaType.TV_SHOW) {
                    loadSeasonsForMedia(media)
                }
            }
            val key = getActiveTmdbApiKey()
            val lang = userPreferences.value.languageCode
            if (id.startsWith("tmdb_m_") || id.startsWith("tmdb_tv_")) {
                titleTrailerJob = viewModelScope.launch {
                    val trailer = repository.fetchTitleTrailer(id, key, lang, media?.originalLanguage)
                    if (selectedMediaId.value == id) currentTitleTrailer.value = trailer
                }
                castLoadJob = viewModelScope.launch {
                    if (media != null) {
                        repository.ensureMediaCached(media)
                    }
                    if (key.isNotBlank() && key != "YOUR_TMDB_API_KEY") {
                        val creditsCast = repository.fetchDetailsFromTmdb(id, key)
                        if (selectedMediaId.value == id && creditsCast.isNotEmpty()) {
                            currentMediaCast.value = creditsCast
                        } else if (selectedMediaId.value == id && initialNames.isNotEmpty()) {
                            val resolved = repository.resolveCastMembers(initialNames, key, lang)
                            if (selectedMediaId.value == id && resolved.isNotEmpty()) {
                                currentMediaCast.value = resolved
                            }
                        }
                        isLoadingWatchProviders.value = true
                        val liveProviders = repository.fetchLiveWatchProviders(id, region, key)
                        if (liveProviders != null && !liveProviders.isEmpty) {
                            activeWatchProviders.value = liveProviders
                        }
                        isLoadingWatchProviders.value = false
                        (repository.getMediaByIdDirect(id) ?: findKnownMedia(id))?.let { updated ->
                            if (selectedMediaId.value == id && updated.getMediaTypeEnum() == MediaType.TV_SHOW) {
                                loadSeasonsForMedia(updated)
                            }
                        }
                    }
                }
            } else if (initialNames.isNotEmpty()) {
                castLoadJob = viewModelScope.launch {
                    val resolved = repository.resolveCastMembers(initialNames, key, lang)
                    if (selectedMediaId.value == id && resolved.isNotEmpty()) {
                        currentMediaCast.value = resolved
                    }
                }
            }
        }
    }

    fun loadSeasonsForMedia(media: MediaEntity) {
        if (media.getMediaTypeEnum() != MediaType.TV_SHOW) return
        viewModelScope.launch {
            isLoadingSeasons.value = true
            try {
                val apiKey = getActiveTmdbApiKey()
                val seasons = repository.getSeasonsForTvShow(media, apiKey)
                currentTvSeasons.value = seasons
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoadingSeasons.value = false
            }
        }
    }

    fun openSeasonDetail(media: MediaEntity, season: SeasonItem) {
        selectedSeasonForDetail.value = season
        loadEpisodesForSeason(media, season.seasonNumber)
    }

    fun closeSeasonDetail() {
        selectedSeasonForDetail.value = null
        currentSeasonEpisodes.value = emptyList()
    }

    fun loadEpisodesForSeason(media: MediaEntity, seasonNumber: Int) {
        viewModelScope.launch {
            isLoadingEpisodes.value = true
            try {
                val apiKey = getActiveTmdbApiKey()
                val episodes = repository.getEpisodesForSeason(media, seasonNumber, apiKey)
                currentSeasonEpisodes.value = episodes
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoadingEpisodes.value = false
            }
        }
    }

    fun openEpisodeDetail(episode: EpisodeItem) {
        selectedEpisodeDetail.value = episode
    }

    fun closeEpisodeDetail() {
        selectedEpisodeDetail.value = null
    }

    fun setSeasonWatchStatus(media: MediaEntity, seasonNumber: Int, status: TvWatchStatus) {
        noteGuestSave()
        viewModelScope.launch {
            val watchedBefore = currentTvSeasons.value
                .find { it.seasonNumber == seasonNumber }
                ?.watchedEpisodesCount ?: 0
            val apiKey = getActiveTmdbApiKey()
            val wasEmpty = libraryIsEmpty()
            if (!repository.setSeasonWatchStatus(media, seasonNumber, status, apiKey)) {
                Toast.makeText(getApplication(), R.string.season_not_aired, Toast.LENGTH_SHORT).show()
                return@launch
            }
            noteFirstTitle(wasEmpty, media.id, "episodes")
            val seasons = repository.getSeasonsForTvShow(media, apiKey)
            currentTvSeasons.value = seasons
            selectedSeasonForDetail.value?.let { current ->
                if (current.seasonNumber == seasonNumber) {
                    selectedSeasonForDetail.value = seasons.find { it.seasonNumber == seasonNumber }
                    loadEpisodesForSeason(media, seasonNumber)
                }
            }
            val newlyWatched =
                (seasons.find { it.seasonNumber == seasonNumber }?.watchedEpisodesCount ?: 0) - watchedBefore
            if (status == TvWatchStatus.WATCHED && newlyWatched > 0) {
                AnalyticsTracker.logEpisodeLogged(
                    mediaId = media.id,
                    seasonNumber = seasonNumber,
                    episodeNumber = 0,
                    watched = true,
                    source = "season",
                    count = newlyWatched
                )
                recordWatchedMilestone(newlyWatched)
            }
        }
    }

    fun setEpisodeWatchStatus(media: MediaEntity, seasonNumber: Int, episodeNumber: Int, status: TvWatchStatus) {
        noteGuestSave()
        val wasAlreadyWatched = currentSeasonEpisodes.value.any {
            it.seasonNumber == seasonNumber &&
                it.episodeNumber == episodeNumber &&
                it.watchStatus == TvWatchStatus.WATCHED
        }
        AnalyticsTracker.logEpisodeLogged(
            mediaId = media.id,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            watched = status == TvWatchStatus.WATCHED
        )
        viewModelScope.launch {
            val wasEmpty = libraryIsEmpty()
            repository.setEpisodeWatchStatus(media, seasonNumber, episodeNumber, status)
            noteFirstTitle(wasEmpty, media.id, "episodes")
            val apiKey = getActiveTmdbApiKey()
            val episodes = repository.getEpisodesForSeason(media, seasonNumber, apiKey)
            currentSeasonEpisodes.value = episodes
            selectedEpisodeDetail.value?.let { curr ->
                if (curr.seasonNumber == seasonNumber && curr.episodeNumber == episodeNumber) {
                    selectedEpisodeDetail.value = episodes.find { it.episodeNumber == episodeNumber }
                }
            }
            val seasons = repository.getSeasonsForTvShow(media, apiKey)
            currentTvSeasons.value = seasons
            selectedSeasonForDetail.value?.let { current ->
                if (current.seasonNumber == seasonNumber) {
                    selectedSeasonForDetail.value = seasons.find { it.seasonNumber == seasonNumber }
                }
            }
            if (status == TvWatchStatus.WATCHED && !wasAlreadyWatched) {
                recordWatchedMilestone(1)
            }
        }
    }

    /** Long-press on an episode: tick everything aired up to and including it, with undo. */
    fun markEpisodesWatchedUpTo(media: MediaEntity, seasonNumber: Int, episodeNumber: Int) {
        noteGuestSave()
        viewModelScope.launch {
            ensureMediaInDb(media.id)
            val undoToken = rememberForUndo(media.id)
            val wasEmpty = libraryIsEmpty()
            val count = repository.markEpisodesWatchedUpTo(media, seasonNumber, episodeNumber, getActiveTmdbApiKey())
            noteFirstTitle(wasEmpty, media.id, "episodes")
            refreshActiveTvSeasonsIfSelected(media.id)
            if (count == 0) {
                if (pendingUndo?.token == undoToken) pendingUndo = null
                Toast.makeText(getApplication(), R.string.episodes_already_watched, Toast.LENGTH_SHORT).show()
                return@launch
            }
            AnalyticsTracker.logEpisodeLogged(
                mediaId = media.id,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                watched = true,
                source = "mark_up_to",
                count = count
            )
            recordWatchedMilestone(count)
            val tab = repository.getMediaByIdDirect(media.id)?.getWatchStatusEnum()?.let(::libraryTabFor)
                ?: LibraryTab.WATCHING
            _libraryNotices.tryEmit(LibraryNotice.EpisodesMarked(count, seasonNumber, episodeNumber, tab, undoToken))
        }
    }

    fun refreshWatchProviders(mediaId: String) {
        val region = effectiveRegionCode.value
        val media = allMedia.value.find { it.id == mediaId }
        if (media != null) {
            activeWatchProviders.value = media.getWatchProvidersInfo(region)
        }
        if (mediaId.startsWith("tmdb_m_") || mediaId.startsWith("tmdb_tv_")) {
            viewModelScope.launch {
                val key = getActiveTmdbApiKey()
                if (key.isNotBlank() && key != "YOUR_TMDB_API_KEY") {
                    isLoadingWatchProviders.value = true
                    val liveProviders = repository.fetchLiveWatchProviders(mediaId, region, key)
                    if (liveProviders != null && !liveProviders.isEmpty) {
                        activeWatchProviders.value = liveProviders
                    }
                    isLoadingWatchProviders.value = false
                }
            }
        }
    }

    fun syncTrendingFromTmdb() {
        viewModelScope.launch {
            val key = getActiveTmdbApiKey()
            if (key.isNotBlank() && key != "YOUR_TMDB_API_KEY") {
                repository.fetchTrendingFromTmdb(
                    apiKey = key,
                    language = userPreferences.value.languageCode,
                    region = effectiveRegionCode.value
                )
            }
            fetchTrendingNow(trendingTimeWindow.value)
            fetchTrailers()
        }
    }

    fun updateStatus(id: String, status: WatchStatus) {
        noteGuestSave()
        viewModelScope.launch {
            val existingBeforeDb = findKnownMedia(id)
            ensureMediaInDb(id)
            val prevStatus = existingBeforeDb?.getWatchStatusEnum() ?: WatchStatus.NONE
            val resolvedType = existingBeforeDb?.getMediaTypeEnum()
                ?: if (id.startsWith("tmdb_tv_")) MediaType.TV_SHOW else MediaType.MOVIE
            AnalyticsTracker.logWatchStatusChanged(
                mediaId = id,
                mediaType = resolvedType,
                status = status,
                source = "status_action"
            )
            val undoToken = rememberForUndo(id)
            val wasEmpty = libraryIsEmpty()
            repository.updateStatus(id, status, getActiveTmdbApiKey())
            noteFirstTitle(wasEmpty, id, "status")
            // Never say "Added" for a title that isn't in the library.
            if (repository.getMediaByIdDirect(id)?.getWatchStatusEnum() != status) return@launch
            if (status != prevStatus) announceStatus(status, id, offerAlerts = true, undoToken = undoToken, previous = prevStatus)
            if (status != WatchStatus.NONE) {
                triggerOfflineHydrationIfOnline(id)
            }
            refreshActiveTvSeasonsIfSelected(id)
            if (status == WatchStatus.COMPLETED && prevStatus != WatchStatus.COMPLETED) {
                recordWatchedMilestone(1)
            }
        }
    }

    fun incrementEpisode(id: String) {
        noteGuestSave()
        viewModelScope.launch {
            val prevMedia = findKnownMedia(id)
            ensureMediaInDb(id)
            val wasEmpty = libraryIsEmpty()
            if (!repository.incrementEpisode(id, getActiveTmdbApiKey())) {
                Toast.makeText(getApplication(), R.string.next_episode_not_aired, Toast.LENGTH_SHORT).show()
                return@launch
            }
            noteFirstTitle(wasEmpty, id, "episodes")
            refreshActiveTvSeasonsIfSelected(id)
            val canAdvance = prevMedia == null ||
                prevMedia.totalEpisodes <= 0 ||
                prevMedia.watchedEpisodes < prevMedia.totalEpisodes
            if (canAdvance) {
                AnalyticsTracker.logEpisodeLogged(
                    mediaId = id,
                    seasonNumber = 0,
                    episodeNumber = (prevMedia?.watchedEpisodes ?: 0) + 1,
                    watched = true,
                    source = "plus_one"
                )
                recordWatchedMilestone(1)
            }
        }
    }

    fun setWatchedEpisodes(id: String, episodes: Int) {
        noteGuestSave()
        viewModelScope.launch {
            val prevWatched = findKnownMedia(id)?.watchedEpisodes ?: 0
            ensureMediaInDb(id)
            val wasEmpty = libraryIsEmpty()
            repository.updateWatchedEpisodes(id, episodes, getActiveTmdbApiKey())
            noteFirstTitle(wasEmpty, id, "episodes")
            refreshActiveTvSeasonsIfSelected(id)
            val delta = episodes - prevWatched
            if (delta > 0) {
                recordWatchedMilestone(delta)
            }
        }
    }

    fun updateRatingAndReview(id: String, rating: Float, review: String) {
        noteGuestSave()
        viewModelScope.launch {
            ensureMediaInDb(id)
            val wasEmpty = libraryIsEmpty()
            repository.updateRatingAndReview(id, rating, review)
            noteFirstTitle(wasEmpty, id, "rating")
        }
    }

    fun toggleFavorite(id: String, current: Boolean) {
        noteGuestSave()
        viewModelScope.launch {
            ensureMediaInDb(id)
            val resolvedType = findKnownMedia(id)?.getMediaTypeEnum()
                ?: if (id.startsWith("tmdb_tv_")) MediaType.TV_SHOW else MediaType.MOVIE
            AnalyticsTracker.logFavoriteToggled(
                mediaId = id,
                mediaType = resolvedType,
                isFavorite = !current
            )
            val wasEmpty = libraryIsEmpty()
            repository.toggleFavorite(id, current)
            noteFirstTitle(wasEmpty, id, "favorite")
            if (!current) {
                _libraryNotices.tryEmit(LibraryNotice.FavoriteTitle)
                triggerOfflineHydrationIfOnline(id)
            }
        }
    }

    fun toggleFavoritePerson(
        person: TmdbSearchResultItem.Person,
        detailDto: TmdbPersonDetailDto? = null
    ) {
        val resolvedName = detailDto?.name?.takeIf { it.isNotBlank() } ?: person.name
        val resolvedId = if (detailDto != null && detailDto.id > 0L) detailDto.id else person.id
        val profileUrl = detailDto?.profilePath?.let { "https://image.tmdb.org/t/p/w500$it" }
            ?: person.profileUrl.orEmpty()
        val department = (detailDto?.knownForDepartment ?: person.department).ifBlank { "Acting" }
        val storageId = FavoritePersonEntity.buildStorageId(resolvedId, resolvedName)

        viewModelScope.launch {
            val added = repository.toggleFavoritePerson(
                FavoritePersonEntity(
                    id = storageId,
                    personId = resolvedId,
                    name = resolvedName,
                    profileUrl = profileUrl,
                    department = department,
                    birthday = detailDto?.birthday.orEmpty(),
                    placeOfBirth = detailDto?.placeOfBirth.orEmpty()
                )
            )
            if (added) _libraryNotices.tryEmit(LibraryNotice.FavoritePerson(resolvedName))
        }
    }

    fun removeFavoritePerson(fav: FavoritePersonEntity) {
        viewModelScope.launch {
            repository.toggleFavoritePerson(fav)
        }
    }

    fun openFavoritePerson(fav: FavoritePersonEntity) {
        if (fav.personId > 0L) {
            selectPersonForDetail(
                TmdbSearchResultItem.Person(
                    id = fav.personId,
                    name = fav.name,
                    profileUrl = fav.profileUrl.ifBlank { null },
                    department = fav.department.ifBlank { "Acting" },
                    knownFor = emptyList(),
                    popularity = 0.0
                )
            )
        } else {
            openPersonByName(fav.name)
        }
    }

    fun setCustomWatchlist(id: String, watchlist: String?) {
        if (!requireAccount("Sign in to save your lists.")) return
        viewModelScope.launch {
            if (!watchlist.isNullOrBlank()) {
                repository.createCustomCollection(watchlist)
            }
            val wasEmpty = libraryIsEmpty()
            repository.updateCustomWatchlist(id, watchlist)
            noteFirstTitle(wasEmpty, id, "list")
            if (!watchlist.isNullOrBlank()) {
                triggerOfflineHydrationIfOnline(id)
            }
        }
    }

    fun createCustomCollection(name: String, description: String = "") {
        val clean = name.trim()
        if (clean.isBlank()) return
        val existingList = customCollections.value
        val starterDefaults = setOf("Weekend Binge", "Mind-Bending Sci-Fi", "Must-Watch Classics", "Date Night", "Award Winners")
        val userCreatedCount = existingList.count { it !in starterDefaults }
        if (!monetizationState.value.isPro &&
            !existingList.any { it.equals(clean, ignoreCase = true) } &&
            userCreatedCount >= MonetizationState.FREE_CUSTOM_COLLECTIONS_LIMIT
        ) {
            openPaywall("Free tier includes ${MonetizationState.FREE_CUSTOM_COLLECTIONS_LIMIT} custom collections. Get WatchPilot Pro for unlimited collections & CSV/JSON backup!")
            return
        }
        viewModelScope.launch {
            repository.createCustomCollection(clean, description)
        }
    }

    fun deleteCustomCollection(name: String) {
        viewModelScope.launch {
            if (selectedCollectionFilter.value == name) selectedCollectionFilter.value = null
            repository.deleteCustomCollection(name)
        }
    }

    fun renameCustomCollection(oldName: String, newName: String) {
        viewModelScope.launch {
            repository.renameCustomCollection(oldName, newName)
            if (selectedCollectionFilter.value == oldName && newName.isNotBlank()) {
                selectedCollectionFilter.value = newName.trim()
            }
        }
    }

    fun deleteMedia(id: String) {
        viewModelScope.launch {
            repository.deleteMedia(id)
            if (selectedMediaId.value == id) {
                detailBackStack.clear()
                selectedMediaId.value = null
            }
        }
    }

    /**
     * Saves everything from the Region & language dialog in one write. Separate writes each
     * started from the same old preferences and could overwrite one another.
     */
    fun saveLocalization(
        regionCode: String,
        autoDetect: Boolean,
        languageCode: String,
        filterByLanguage: Boolean,
        tmdbApiKey: String
    ) = updatePreferences(
        userPreferences.value.copy(
            regionCode = regionCode,
            autoDetect = autoDetect,
            languageCode = languageCode,
            filterCatalogByLanguage = filterByLanguage,
            customTmdbApiKey = tmdbApiKey.trim()
        )
    )

    fun toggleStreamingProviders(enabled: Boolean) {
        viewModelScope.launch {
            val current = userPreferences.value
            repository.updatePreferences(
                current.copy(showStreamingProviders = enabled)
            )
        }
    }

    fun setAnalyticsEnabled(enabled: Boolean) {
        AnalyticsTracker.setCollectionEnabled(getApplication(), enabled)
        _analyticsEnabled.value = enabled
    }

    fun setThemeMode(mode: ThemeMode) {
        OnboardingPreferences.setThemeMode(getApplication(), mode)
        _themeMode.value = mode
    }

    fun updatePreferences(prefs: UserPreferencesEntity) {
        viewModelScope.launch {
            repository.updatePreferences(prefs)
            syncTrendingFromTmdb()
        }
    }

    fun addCustomMedia(
        title: String,
        mediaType: MediaType,
        releaseYear: Int,
        genres: String,
        runtimeMinutes: Int,
        totalSeasons: Int,
        totalEpisodes: Int,
        overview: String,
        director: String,
        cast: String,
        status: WatchStatus,
        initialRating: Float,
        posterUrl: String,
        language: String = "en",
        originCountry: String = "US"
    ) {
        if (!requireAccount("Sign in to add titles to your library.")) return
        viewModelScope.launch {
            val id = "custom_" + UUID.randomUUID().toString().take(8)
            val fallbackPoster = if (posterUrl.isNotBlank()) posterUrl else {
                "https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?w=600&auto=format&fit=crop&q=80"
            }
            val item = MediaEntity(
                id = id,
                title = title,
                mediaType = mediaType.name,
                releaseYear = releaseYear,
                genres = genres,
                posterUrl = fallbackPoster,
                backdropUrl = fallbackPoster,
                overview = overview,
                directorOrCreator = director,
                cast = cast,
                communityRating = 8.0f,
                runtimeMinutes = runtimeMinutes,
                totalSeasons = totalSeasons,
                totalEpisodes = if (mediaType == MediaType.MOVIE) 1 else totalEpisodes,
                networkOrStudio = "Custom Entry",
                status = status.name,
                userRating = initialRating / 2f, // stored in half stars
                userReview = "",
                isFavorite = false,
                lastWatchedDate = if (status != WatchStatus.NONE) System.currentTimeMillis() else null,
                completedOn = if (status == WatchStatus.COMPLETED) System.currentTimeMillis() else null,
                watchedEpisodes = if (status == WatchStatus.COMPLETED) (if (mediaType == MediaType.MOVIE) 1 else totalEpisodes) else 0,
                isCustom = true,
                originalLanguage = language,
                originCountry = originCountry
            )
            val wasEmpty = libraryIsEmpty()
            repository.saveMedia(item)
            noteFirstTitle(wasEmpty, id, "custom")
            if (status == WatchStatus.COMPLETED) {
                val delta = if (mediaType == MediaType.TV_SHOW) totalEpisodes.coerceAtLeast(1) else 1
                recordWatchedMilestone(delta)
            }
        }
    }

    private fun recordWatchedMilestone(delta: Int) {
        val currentState = OnboardingPreferences.getRateAppPromptState(getApplication())
        val (updatedState, shouldPrompt) = RateAppEngagementPolicy.recordWatched(
            state = currentState,
            delta = delta,
            alreadyPromptedThisSession = rateAppPromptShownThisSession || askedThisVisit
        )
        OnboardingPreferences.saveRateAppPromptState(getApplication(), updatedState)
        if (shouldPrompt) {
            rateAppPromptShownThisSession = true
            askedThisVisit = true
            reviewRequested.value = true
        }
    }

    /** Whether finishing one more title brings up the Play review card. */
    private fun reviewCardDue(): Boolean = RateAppEngagementPolicy.recordWatched(
        state = OnboardingPreferences.getRateAppPromptState(getApplication()),
        delta = 1,
        alreadyPromptedThisSession = rateAppPromptShownThisSession || askedThisVisit
    ).second

    /**
     * Called once the review card has been requested. Play does not report the outcome,
     * so each request counts as a snooze, which caps how often we ask.
     */
    fun onReviewRequestLaunched() {
        reviewRequested.value = false
        OnboardingPreferences.saveRateAppPromptState(
            getApplication(),
            RateAppEngagementPolicy.onMaybeLater(
                OnboardingPreferences.getRateAppPromptState(getApplication())
            )
        )
    }

    fun rateWatchPilotApp(context: Context) {
        OnboardingPreferences.saveRateAppPromptState(
            getApplication(),
            RateAppEngagementPolicy.onRateNow(
                OnboardingPreferences.getRateAppPromptState(getApplication())
            )
        )
        AppStoreActions.openPlayStoreForRating(context)
    }

    fun reportProblem(context: Context) {
        AppStoreActions.reportProblem(context)
    }

    fun shareWatchPilotApp(context: Context) {
        AppStoreActions.shareWatchPilotApp(context)
    }

    // =========================================================================
    // WatchPilot 5.1.0: Paywall, Billing, Rewarded Trial Passes, OTT Alerts & AI
    // =========================================================================

    fun openPaywall(reason: String? = null) {
        // Pro is free for everyone for now, so there is nothing to sell (see ProAccess).
        if (ProAccess.FREE_FOR_EVERYONE) return
        monetizationManager.refreshQuotasIfRolledOver()
        RewardedTrialAdManager.preload(getApplication(), monetizationState.value.isPro)
        AnalyticsTracker.logPaywallViewed(reason)
        paywallTriggerReason.value = reason
        showPaywallSheet.value = true
    }

    fun dismissPaywall() {
        showPaywallSheet.value = false
        paywallTriggerReason.value = null
        monetizationManager.clearBillingMessage()
    }

    fun onPaywallPlanSelected(productId: String) {
        AnalyticsTracker.logPaywallPlanSelected(productId, paywallTriggerReason.value)
    }

    // ---- 5.7 Upcoming calendar: next episodes and releases for library titles ----

    data class UpcomingCalendarState(
        val loading: Boolean = false,
        val loaded: Boolean = false,
        val today: String = "",
        val days: List<UpcomingCalendarRules.Day> = emptyList()
    )

    val upcomingCalendarOpen = MutableStateFlow(false)
    private val _upcomingCalendar = MutableStateFlow(UpcomingCalendarState())
    val upcomingCalendar: StateFlow<UpcomingCalendarState> = _upcomingCalendar.asStateFlow()
    private var upcomingCalendarJob: Job? = null

    fun openUpcomingCalendar(source: String) {
        closeOverlays()
        selectPersonForDetail(null)
        selectMedia(null)
        upcomingCalendarOpen.value = true
        loadUpcomingCalendar(force = false) { count ->
            AnalyticsTracker.logCalendarOpened(source, count)
        }
    }

    fun closeUpcomingCalendar() {
        upcomingCalendarOpen.value = false
    }

    /** Loads the calendar (also used by the Home card). Results are reused for 30 minutes. */
    fun loadUpcomingCalendar(force: Boolean = false, onLoaded: ((Int) -> Unit)? = null) {
        val today = UpcomingCalendarRules.todayString()
        val current = _upcomingCalendar.value
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        // A title added or moved since the last load must show up now, not after the 30-minute reuse window.
        val titlesKey = UpcomingCalendarRules.candidates(allMedia.value, year).map { it.id to it.status }
        if (!force && current.loaded && current.today == today && titlesKey == upcomingCalendarTitlesKey &&
            System.currentTimeMillis() - upcomingCalendarLoadedAt < 30L * 60 * 1000
        ) {
            onLoaded?.invoke(current.days.sumOf { it.entries.size })
            return
        }
        if (upcomingCalendarJob?.isActive == true) {
            if (onLoaded != null) {
                upcomingCalendarJob?.invokeOnCompletion {
                    onLoaded(_upcomingCalendar.value.days.sumOf { it.entries.size })
                }
            }
            return
        }
        _upcomingCalendar.value = current.copy(loading = true)
        upcomingCalendarJob = viewModelScope.launch {
            val titles = UpcomingCalendarRules.candidates(allMedia.value, year)
            val entries = runCatching {
                repository.upcomingCalendarEntries(getActiveTmdbApiKey(), titles, today)
            }.getOrElse { if (it is CancellationException) throw it else emptyList() }
            val days = UpcomingCalendarRules.group(entries, today)
            upcomingCalendarLoadedAt = System.currentTimeMillis()
            upcomingCalendarTitlesKey = titles.map { it.id to it.status }
            _upcomingCalendar.value = UpcomingCalendarState(loading = false, loaded = true, today = today, days = days)
            onLoaded?.invoke(days.sumOf { it.entries.size })
        }
    }

    private var upcomingCalendarLoadedAt = 0L
    private var upcomingCalendarTitlesKey: List<Pair<String, String>> = emptyList()

    fun openSwipeMatch() {
        if (!requireAccount("Sign in to swipe and match with friends.")) return
        monetizationManager.refreshQuotasIfRolledOver()
        RewardedTrialAdManager.preload(getApplication(), monetizationState.value.isPro)
        swipeMatchBehindTitle.value = false
        showSwipeMatchSheet.value = true
    }

    /** True while a title opened from the room is on screen: the room comes back when it is closed. */
    val swipeMatchBehindTitle = MutableStateFlow(false)

    fun closeSwipeMatch() {
        showSwipeMatchSheet.value = false
        // Someone who closed the sign-in card never saw the code; keep the invite for their next launch.
        if (currentUser.value != null) clearPendingMatchInvite()
    }

    fun reportMatchRoomAuthError(message: String) {
        _matchRoomState.value = MatchRoomUiState.Error(message)
    }

    /** App logos for the Money saver, kept for a week. */
    val providerLogos = MutableStateFlow<Map<String, String>>(emptyMap())

    /** The country's apps saved on the phone, so the picker is local before (or without) a fetch. */
    private fun restoreRegionalApps(region: String) {
        if (region == "IN" || com.example.util.RegionalApps.forRegion(region) != null) return
        val prefs = getApplication<Application>().getSharedPreferences("watchpilot_provider_logos", Context.MODE_PRIVATE)
        com.example.util.RegionalApps.set(region, com.example.util.RegionalApps.decode(prefs.getString("apps_$region", null)))
        com.example.util.RegionalApps.markCounted(region, prefs.getLong("apps_at_$region", 0L))
    }

    private fun saveRegionalApps(region: String) {
        val apps = com.example.util.RegionalApps.forRegion(region) ?: return
        getApplication<Application>().getSharedPreferences("watchpilot_provider_logos", Context.MODE_PRIVATE)
            .edit()
            .putString("apps_$region", com.example.util.RegionalApps.encode(apps))
            .putLong("apps_at_$region", com.example.util.RegionalApps.countedAt(region))
            .apply()
    }

    /** Logos and apps for the question in first setup, quickly; Home completes them later. */
    fun loadSetupApps() {
        viewModelScope.launch {
            val logos = repository.fetchSetupApps(effectiveRegionCode.value, getActiveTmdbApiKey())
            if (logos.isNotEmpty() && providerLogos.value.isEmpty()) providerLogos.value = logos
        }
    }

    fun loadProviderLogos() {
        val prefs = getApplication<Application>().getSharedPreferences("watchpilot_provider_logos", Context.MODE_PRIVATE)
        viewModelScope.launch {
            val region = effectiveRegionCode.value.uppercase()
            restoreRegionalApps(region)
            val saved = prefs.getString("logos_$region", "").orEmpty()
                .split(";").mapNotNull { e -> e.split("=", limit = 2).takeIf { it.size == 2 && it[1].isNotBlank() }?.let { it[0] to it[1] } }
                .toMap()
            if (saved.isNotEmpty()) providerLogos.value = saved
            val fresh = System.currentTimeMillis() - prefs.getLong("at_$region", 0L) < 7L * 24 * 60 * 60 * 1000
            val appsSaved = region == "IN" || com.example.util.RegionalApps.isFresh(region)
            if (fresh && saved.isNotEmpty() && appsSaved) return@launch
            val fetched = repository.fetchProviderLogos(region, getActiveTmdbApiKey())
            saveRegionalApps(region)
            if (fetched.isNotEmpty()) {
                providerLogos.value = fetched
                prefs.edit()
                    .putString("logos_$region", fetched.entries.joinToString(";") { "${it.key}=${it.value}" })
                    .putLong("at_$region", System.currentTimeMillis())
                    .apply()
            }
        }
    }

    /** One Home row: recent titles streaming on a single app. */
    data class HomeProviderRow(
        val canonicalName: String,
        val displayName: String,
        val logoUrl: String?,
        val items: List<MediaEntity>,
        /** True when the app had few titles in the user's languages and others were added after them. */
        val includesOtherLanguages: Boolean = false
    )

    /** Everything on the user's own apps, merged, plus the per-app lists behind the "See all" grid. */
    data class HomeMyApps(
        val merged: List<MediaEntity>,
        val byApp: Map<String, List<MediaEntity>>,
        val appNames: Map<String, String>,
        val logos: Map<String, String?>,
        val badgeById: Map<String, String>,
        /** True when one of the user's apps had few titles in their languages; see [HomeProviderRow]. */
        val includesOtherLanguages: Boolean = false
    )

    data class HomeCollectionApp(val id: String, val label: String, val iconUrl: String?)

    /** A Home row opened as a full "See all" page. Titles are already loaded, so it filters locally. */
    data class HomeCollection(
        val id: String,
        val title: String,
        val logoUrl: String?,
        val items: List<MediaEntity>,
        val appOptions: List<HomeCollectionApp> = emptyList(),
        val appsByItem: Map<String, Set<String>> = emptyMap(),
        val badgeLogoById: Map<String, String> = emptyMap(),
        val hiddenAppCount: Int = 0
    )

    val activeHomeCollection = MutableStateFlow<HomeCollection?>(null)
    val selectedLanguageFilter = MutableStateFlow<String?>(null)

    fun openMyAppsCollection(title: String) {
        val data = homeMyApps.value ?: return
        val appsByItem = HashMap<String, MutableSet<String>>()
        data.byApp.forEach { (app, list) -> list.forEach { appsByItem.getOrPut(it.id) { mutableSetOf() }.add(app) } }
        val picked = monetizationState.value.subscribedProviders
        val inRegion = OttMoneySaverCalculator.servicesForRegion(effectiveRegionCode.value.uppercase())
            .count { it.canonicalName in picked }
        activeHomeCollection.value = HomeCollection(
            id = "my_apps",
            hiddenAppCount = (inRegion - data.byApp.size).coerceAtLeast(0),
            title = title,
            logoUrl = null,
            items = data.merged,
            appOptions = data.byApp.keys.map { HomeCollectionApp(it, data.appNames[it] ?: it, data.logos[it]) },
            appsByItem = appsByItem,
            badgeLogoById = data.badgeById.mapNotNull { (id, app) -> data.logos[app]?.let { id to it } }.toMap()
        )
    }

    fun openProviderCollection(row: HomeProviderRow, title: String) {
        activeHomeCollection.value = HomeCollection(
            id = "provider_${row.canonicalName}",
            title = title,
            logoUrl = row.logoUrl,
            items = row.items
        )
    }

    fun closeHomeCollection() {
        activeHomeCollection.value = null
    }

    val homeProviderRows = MutableStateFlow<List<HomeProviderRow>>(emptyList())
    val homeMyApps = MutableStateFlow<HomeMyApps?>(null)
    /** False while app rows that aren't on the phone yet are fetched: Home keeps their place. */
    val homeRowsReady = MutableStateFlow(false)
    private var homeRowsByApp: Map<String, HomeProviderRow> = emptyMap()
    private var homeRowsLoadingKey = ""
    private var homeRowsKey = ""
    private var homeRowsLoadedAt = 0L
    private var homeRowsJob: Job? = null

    /** When Home's lists were last fetched; 0 until the first load. */
    @Volatile private var homeContentLoadedAt = 0L

    /**
     * Called when the app comes back to the front. If Home's lists are more than 6 hours old
     * (the phone sat in the background overnight), fetch them again so Home is never stale.
     */
    fun refreshHomeIfStale(nowMs: Long = System.currentTimeMillis()) {
        if (!com.example.util.HomeFreshness.isStale(homeContentLoadedAt, nowMs)) return
        homeContentLoadedAt = nowMs
        synchronized(sectionOrderedIdsCache) { sectionOrderedIdsCache.clear() }
        sectionPageStateMap.value = emptyMap()
        fetchPopularMedia()
        fetchTrendingNow()
        fetchTrailers()
        homeRowsLoadedAt = 0L
        loadHomeProviderRows()
        refreshToday()
    }

    /**
     * "On your apps" from the user's own apps, plus rows for the region's three most popular apps
     * (whether or not the user has them). Kept on the phone and fetched again after 12 hours.
     */
    fun loadHomeProviderRows() {
        val asked = homeRowsKeyNow()
        if (asked == homeRowsKey && homeRowsFresh() && (homeProviderRows.value.isNotEmpty() || homeMyApps.value != null)) return
        // Already on its way: Home asks again whenever it is drawn.
        if (asked == homeRowsLoadingKey && homeRowsJob?.isActive == true) return
        homeRowsJob?.cancel()
        homeRowsLoadingKey = asked
        homeRowsJob = viewModelScope.launch {
            awaitSavedPreferences()
            val key = homeRowsKeyNow()
            homeRowsLoadingKey = key
            val region = regionOf(userPreferences.value).uppercase()
            val apiKey = getActiveTmdbApiKey()
            try {
                restoreRegionalApps(region)
                if (key != homeRowsKey) {
                    val saved = withContext(Dispatchers.IO) { com.example.util.HomeSnapshot.read(homeSnapshotDir()) }
                    if (saved != null && saved.key == key) showHomeRows(saved) else homeRowsReady.value = false
                }
                savedHomeRowsRead.value = true
                if (key != homeRowsKey || !homeRowsFresh()) fetchHomeRows(key, region, apiKey)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace()
            }
            homeRowsReady.value = true
            savedHomeRowsRead.value = true
            homeRowsLoadingKey = ""
            if (key == homeRowsKey) warmTonightChecks(homeMyApps.value?.merged.orEmpty(), region, apiKey)
        }
    }

    private fun homeRowsKeyNow(): String {
        val prefs = userPreferences.value
        val language = if (prefs.filterCatalogByLanguage && !LanguageSelection.isAll(prefs.languageCode)) prefs.languageCode else null
        return "${regionOf(prefs).uppercase()}|$language|${monetizationState.value.subscribedProviders.sorted().joinToString(",")}"
    }

    private fun homeRowsFresh() = System.currentTimeMillis() - homeRowsLoadedAt < 12L * 60 * 60 * 1000

    private fun homeSnapshotDir() = getApplication<Application>().noBackupFilesDir

    private suspend fun fetchHomeRows(key: String, region: String, apiKey: String) = coroutineScope {
        val prefs = userPreferences.value
        val language = if (prefs.filterCatalogByLanguage && !LanguageSelection.isAll(prefs.languageCode)) prefs.languageCode else null
        val selected = monetizationState.value.subscribedProviders
        val catalog = repository.fetchProviderCatalog(region, apiKey)
        saveRegionalApps(region)
        if (catalog.isEmpty()) return@coroutineScope
        if (providerLogos.value.isEmpty()) {
            providerLogos.value = catalog.mapNotNull { (n, v) -> v.second?.let { n to it } }.toMap()
        }
        val services = OttMoneySaverCalculator.servicesForRegion(region).associateBy { it.canonicalName }
        // The catalog comes ordered by how popular each app is in the region.
        val ranked = catalog.keys.filter { it in services }
        val mine = ranked.filter { it in selected }.take(6)
        // The per-app rows are always the region's most popular apps, whether or not the user has them;
        // a couple of extra candidates cover an app with too few recent titles to fill a row.
        val top = ranked.take(5)
        val fetched = (mine + top).distinct().map { name ->
            async {
                val (id, logo) = catalog.getValue(name)
                val titles = repository.fetchTitlesOnProvider(id, region, apiKey, language)
                HomeProviderRow(
                    canonicalName = name,
                    displayName = OttMoneySaverCalculator.displayLabelForRegion(services.getValue(name), region),
                    logoUrl = logo,
                    items = titles.items,
                    includesOtherLanguages = titles.includesOtherLanguages
                )
            }
        }.awaitAll().associateBy { it.canonicalName }
        // The connection went after the list of apps: what is on screen stays.
        if (fetched.values.all { it.items.isEmpty() }) return@coroutineScope
        val apps = com.example.util.HomeSnapshot.merge(fetched, if (key == homeRowsKey) homeRowsByApp else emptyMap())
        val rows = com.example.util.HomeSnapshot.Rows(key, System.currentTimeMillis(), mine, top, apps)
        showHomeRows(rows)
        withContext(Dispatchers.IO) { runCatching { com.example.util.HomeSnapshot.write(homeSnapshotDir(), rows) } }
    }

    private fun showHomeRows(saved: com.example.util.HomeSnapshot.Rows) {
        val myRows = saved.mine.mapNotNull { saved.apps[it] }
        // Round-robin across the user's apps so one busy app doesn't crowd out the rest
        val merged = buildList {
            val seen = HashSet<String>()
            val longest = myRows.maxOfOrNull { it.items.size } ?: 0
            for (i in 0 until longest) myRows.forEach { r -> r.items.getOrNull(i)?.let { if (seen.add(it.id)) add(it) } }
        }
        val badges = HashMap<String, String>()
        myRows.forEach { r -> r.items.forEach { badges.putIfAbsent(it.id, r.canonicalName) } }
        homeMyApps.value = if (merged.size >= 6) HomeMyApps(
            merged = merged,
            byApp = myRows.associate { it.canonicalName to it.items },
            appNames = myRows.associate { it.canonicalName to it.displayName },
            logos = myRows.associate { it.canonicalName to it.logoUrl },
            badgeById = badges,
            includesOtherLanguages = myRows.any { it.includesOtherLanguages }
        ) else null
        homeProviderRows.value = saved.top.mapNotNull { saved.apps[it] }.filter { it.items.size >= 6 }.take(3)
        homeRowsByApp = saved.apps
        homeRowsKey = saved.key
        homeRowsLoadedAt = saved.savedAt
        homeRowsReady.value = true
    }

    /**
     * Checks runtime and streaming for the user's own app titles in the background, in small
     * batches, so the Tonight picker opens with them already confirmed. Only for people who can open the picker:
     * signed-in users and guests with free sessions left.
     */
    private suspend fun warmTonightChecks(titles: List<MediaEntity>, region: String, apiKey: String) {
        val canPick = com.example.util.GuestTonightTrial.canOpen(currentUser.value != null, guestTonightSessionsUsed.value)
        if (titles.isEmpty() || !canPick) return
        titles.take(40).chunked(10).forEach { batch ->
            runCatching { repository.verifyForTonight(batch, region, apiKey, limit = 10) }
            kotlinx.coroutines.delay(400)
        }
    }

    fun openOttMoneySaver() {
        showOttMoneySaverSheet.value = true
        refreshOttAuditProviders()
        loadProviderLogos()
        refreshCaughtUp()
        refreshAutopilotPace()
        AnalyticsTracker.logEvent("autopilot_viewed", mapOf("pro" to monetizationState.value.isPro.toString()))
    }

    fun closeOttMoneySaver() {
        showOttMoneySaverSheet.value = false
    }

    /** Just the apps grid (setup step, Tonight): no prices or advice for someone who only has apps to pick. */
    fun openStreamingApps(source: String) {
        streamingAppsSource = source
        showStreamingAppsSheet.value = true
        loadProviderLogos()
        AnalyticsTracker.logEvent("apps_picker_viewed", mapOf("source" to source))
    }

    fun closeStreamingApps(done: Boolean) {
        showStreamingAppsSheet.value = false
        AnalyticsTracker.logEvent(
            "apps_picker_closed",
            mapOf(
                "source" to streamingAppsSource,
                "done" to done.toString(),
                "apps" to monetizationState.value.subscribedProviders.size.toString()
            )
        )
        if (monetizationState.value.subscribedProviders.isNotEmpty()) refreshOttAuditProviders()
        // Apps added from Tonight: pick again from the new apps, once Home's rows for them are in.
        if (tonightPickerWatchlistOnly.value != null && monetizationState.value.subscribedProviders != _tonightUi.value.apps) {
            loadHomeProviderRows()
            loadTonightPicks(afterHomeRows = true)
        }
    }

    fun openLegalCompliance() {
        showLegalComplianceDialog.value = true
    }

    fun closeLegalCompliance() {
        showLegalComplianceDialog.value = false
    }

    fun purchasePro(activity: Activity, productId: String) {
        AnalyticsTracker.logBeginCheckout(productId)
        monetizationManager.launchPurchaseFlow(activity, productId)
    }

    fun restorePurchases() {
        monetizationManager.restorePurchases()
    }

    fun activateSandboxPro() {
        monetizationManager.activateSandboxPro()
    }

    fun deactivateSandboxPro() {
        monetizationManager.deactivateSandboxPro()
    }

    fun grantRewardedTrialPass(source: String = "sheet"): Boolean {
        val granted = monetizationManager.grantRewardedTrialPass()
        if (granted) {
            AnalyticsTracker.logRewardedTrialEarned(source)
        }
        return granted
    }

    fun reportBillingOrAdNotice(message: String) {
        monetizationManager.clearBillingMessage()
        syncStatusMessage.value = message
    }

    /** Takes the alert switches from the account when they were changed more recently than on this device. */
    private fun adoptCloudAlertChoices(cloud: FirestoreSyncManager.CloudEntitlement) {
        val app = getApplication<Application>()
        val ignoreOff = AlertChoices.takeCloudOffIsOldDefault(app)
        if (AlertChoices.shouldAdoptCloud(AlertChoices.changedAt(app), cloud.updatedAtMs)) {
            // The evening pick was always on by default, so its "off" is a choice.
            cloud.proAlertsEnabled?.takeIf { it || !ignoreOff }?.let { monetizationManager.setProAlertsEnabled(it) }
            AlertChoices.adopt(
                app,
                AlertChoices.Cloud(cloud.weeklySummaryEnabled?.takeIf { it || !ignoreOff }, cloud.tonightNudgeEnabled, cloud.updatedAtMs)
            )
        }
        if (ignoreOff) currentUser.value?.uid?.let { uploadAlertChoices(it) }
    }

    private fun uploadAlertChoices(uid: String) {
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            firestoreSyncManager.uploadMonetizationEntitlement(
                uid, monetizationState.value,
                weeklySummary = WeeklySummaryWorker.isEnabled(app),
                tonightNudge = TonightNudgeWorker.isEnabled(app)
            )
        }
    }

    fun setProAlertsEnabled(enabled: Boolean) {
        if (enabled && !monetizationState.value.isPro) {
            openPaywall("Streaming Availability & New-Season Alerts are a WatchPilot Pro feature.")
            return
        }
        AlertChoices.markChangedNow(getApplication())
        monetizationManager.setProAlertsEnabled(enabled)
        if (enabled) {
            refreshWatchAlertsNow()
        }
    }

    // ---- Home "Today" strip ----

    private val _todayItems = MutableStateFlow<List<TodayItem>>(emptyList())
    val todayItems: StateFlow<List<TodayItem>> = _todayItems.asStateFlow()

    /** Fresh episodes found today; looked up once a day. */
    private var todayEpisodes: List<TodayItem> = emptyList()
    private var todayEpisodesDay: String = ""
    private var todayJob: kotlinx.coroutines.Job? = null

    /** Episodes already looked up today, so the strip is there when Home opens. */
    private fun restoreTodayEpisodes(cacheKey: String) {
        val prefs = getApplication<Application>().getSharedPreferences(TODAY_PREFS, Context.MODE_PRIVATE)
        if (prefs.getString("episodes_key", null) != cacheKey) return
        todayEpisodes = TodayRules.decodeEpisodes(prefs.getString("episodes", null)) ?: return
        todayEpisodesDay = cacheKey
    }

    /** Rebuilds the strip. Episode lookups run once a day; arrivals are recomputed each time. */
    fun refreshToday() {
        todayJob?.cancel()
        todayJob = viewModelScope.launch {
            val media = trackedMedia.value
            val now = System.currentTimeMillis()
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            val today = fmt.format(java.util.Date(now))
            val yesterday = fmt.format(java.util.Date(now - 24L * 60 * 60 * 1000))
            val shows = media.filter {
                it.getWatchStatusEnum() == WatchStatus.WATCHING && EpisodeAlerts.supports(it.id)
            }.sortedByDescending { it.lastWatchedDate ?: 0L }.take(10)
            // Looked up again on a new day or when the shows being watched change.
            val cacheKey = today + "|" + shows.joinToString(",") { it.id }
            if (todayEpisodesDay != cacheKey) restoreTodayEpisodes(cacheKey)
            if (todayEpisodesDay != cacheKey) {
                val apiKey = getActiveTmdbApiKey()
                var failed = false
                todayEpisodes = withContext(Dispatchers.IO) {
                    shows.mapNotNull { show ->
                        val id = show.id.removePrefix(EpisodeAlerts.SHOW_ID_PREFIX).toLongOrNull() ?: return@mapNotNull null
                        val details = runCatching { com.example.data.remote.tmdb.TmdbClient.api.getTvDetails(id, apiKey) }
                            .getOrNull()
                        if (details == null) failed = true
                        val latest = details?.lastEpisodeToAir ?: return@mapNotNull null
                        if (!TodayRules.isFreshEpisode(latest.airDate.orEmpty(), today, yesterday)) return@mapNotNull null
                        TodayItem(show.id, show.title, show.posterUrl, TodayItem.Kind.NEW_EPISODE,
                            "S${latest.seasonNumber} E${latest.episodeNumber}")
                    }
                }
                // A failed lookup (offline, no key) is tried again on the next refresh, not cached for the day.
                todayEpisodesDay = if (failed) "" else cacheKey
                if (!failed) getApplication<Application>().getSharedPreferences(TODAY_PREFS, Context.MODE_PRIVATE).edit()
                    .putString("episodes_key", cacheKey)
                    .putString("episodes", TodayRules.encodeEpisodes(todayEpisodes))
                    .apply()
            }

            // Watchlist titles that showed up on the person's apps this week.
            val region = effectiveRegionCode.value
            val apps = monetizationState.value.subscribedProviders
                .map { OttMoneySaverCalculator.canonicalizeProvider(it) }.filter { it.isNotBlank() }.toSet()
            val arrivals = if (apps.isEmpty()) emptyList() else {
                val prefs = getApplication<Application>().getSharedPreferences(TODAY_PREFS, Context.MODE_PRIVATE)
                val raw = prefs.getString("arrivals", null)
                val seen = raw.orEmpty().split(",").filter { it.contains("=") }
                    .associate { it.substringBefore("=") to (it.substringAfter("=").toLongOrNull() ?: 0L) }
                val appsKey = apps.sorted().joinToString(",")
                val savedAppsKey = prefs.getString("arrivals_apps", null)
                val onApps = TodayRules.watchlistOnApps(
                    media,
                    isKnown = { it.hasAvailabilityFor(region) || it.getProvidersForRegion(region).isNotEmpty() }
                ) {
                    OttMoneySaverCalculator.matchesAnySubscribedApp(it, region, apps)
                }
                val updated = TodayRules.updateArrivals(
                    seen, onApps, now, appsChanged = savedAppsKey != null && savedAppsKey != appsKey
                )
                prefs.edit()
                    .putString("arrivals", updated.entries.joinToString(",") { "${it.key}=${it.value}" })
                    .putString("arrivals_apps", appsKey)
                    .apply()
                val byId = media.associateBy { it.id }
                TodayRules.recentArrivals(updated, now).mapNotNull { id ->
                    val m = byId[id] ?: return@mapNotNull null
                    val app = m.getProvidersForRegion(region)
                        .firstOrNull { OttMoneySaverCalculator.canonicalizeProvider(it) in apps }.orEmpty()
                    TodayItem(m.id, m.title, m.posterUrl, TodayItem.Kind.ON_MY_APPS, app)
                }
            }

            // Pro: new seasons spotted this week.
            val seasons = _watchAlerts.value.filter {
                it.alertType == WatchAlertType.NEW_SEASON && now - it.detectedAtMs <= 7L * 24 * 60 * 60 * 1000
            }.map {
                TodayItem(it.mediaId, it.title, it.posterUrl, TodayItem.Kind.NEW_SEASON,
                    if (it.seasonNumber > 0) "Season ${it.seasonNumber}" else "")
            }
            _todayItems.value = TodayRules.merge(todayEpisodes, arrivals, seasons)
        }
    }

    fun refreshWatchAlertsNow() {
        val mon = monetizationState.value
        if (!mon.isPro) return
        viewModelScope.launch {
            _watchAlerts.value = WatchAlertsManager.checkNow(
                context = getApplication(),
                repository = repository,
                subscribedProviders = mon.subscribedProviders,
                regionCode = effectiveRegionCode.value,
                apiKey = getActiveTmdbApiKey(),
                episodeAlertShows = EpisodeAlertRules.showsToCheck(
                    selected = _episodeAlertShows.value,
                    watching = allMedia.value.filter { it.getWatchStatusEnum() == WatchStatus.WATCHING }.map { it.id },
                    isPro = true,
                    proAlertsOn = mon.proAlertsEnabled
                ).toSet()
            )
        }
    }

    /** For guests too: the alerts, like a guest's library, are kept and checked on this phone. */
    fun toggleEpisodeAlert(showId: String) {
        val (next, result) = EpisodeAlertRules.toggle(
            _episodeAlertShows.value,
            showId,
            monetizationState.value.isPro
        )
        if (result == EpisodeAlertRules.ToggleResult.LIMIT_REACHED) {
            openPaywall("Free covers new episode alerts for 3 shows. WatchPilot Pro covers all your shows.")
            return
        }
        EpisodeAlerts.save(getApplication(), next)
        _episodeAlertShows.value = next
        val added = result == EpisodeAlertRules.ToggleResult.ADDED
        if (added) AnalyticsTracker.logEvent("episode_alert_enabled")
        Toast.makeText(
            getApplication<Application>(),
            getApplication<Application>().getString(if (added) R.string.toast_episode_alerts_on else R.string.toast_episode_alerts_off),
            Toast.LENGTH_SHORT
        ).show()
        if (added) {
            // Record the latest aired episode now, so the next one is recognised as new.
            viewModelScope.launch {
                EpisodeAlerts.check(getApplication(), listOf(showId), getActiveTmdbApiKey())
            }
        }
    }

    fun dismissWatchAlert(alertId: String) {
        _watchAlerts.value = WatchAlertsManager.dismissAlert(getApplication(), alertId)
    }

    fun setSubscriptionPrice(providerName: String, price: Float?, billingMonths: Int = 1) {
        monetizationManager.setSubscriptionPrice(effectiveRegionCode.value, providerName, price, billingMonths)
    }

    fun toggleSubscribedProvider(providerName: String) {
        monetizationManager.toggleSubscribedProvider(providerName)
        refreshOttAuditProviders()
    }

    /** Free for everyone since 5.7; Pro keeps the full Money saver advice. */
    fun setStreamOnMyAppsOnly(enabled: Boolean) {
        if (enabled && monetizationState.value.subscribedProviders.isEmpty()) {
            openOttMoneySaver()
            return
        }
        monetizationManager.setStreamOnMyAppsOnly(enabled)
        if (enabled) {
            refreshOttAuditProviders()
        }
    }

    fun refreshOttAuditProviders() {
        viewModelScope.launch {
            val key = getActiveTmdbApiKey()
            val region = effectiveRegionCode.value
            repository.refreshWatchlistProvidersForAudit(region, key)
        }
    }

    fun createMatchRoom(selectedProviders: List<String>) {
        monetizationManager.refreshQuotasIfRolledOver()
        if (currentUser.value == null) {
            _matchRoomState.value = MatchRoomUiState.Error("Sign in with Google first to host a live Swipe-to-Match room.")
            return
        }
        if (!monetizationState.value.canHostMatchRoom) {
            showSwipeMatchSheet.value = false
            openPaywall("Free tier includes ${MonetizationState.FREE_MATCH_ROOMS_LIMIT} hosted room this month (joining a friend's code is always free!). Get Pro or watch 1 short ad for a trial pass.")
            return
        }

        viewModelScope.launch {
            _matchRoomState.value = MatchRoomUiState.Loading
            skippedMatchCandidateIds.value = emptySet()
            val region = effectiveRegionCode.value
            val canonicalSelected = selectedProviders.map { OttMoneySaverCalculator.canonicalizeProvider(it) }.filter { it.isNotBlank() }.toSet()

            val pool = (watchlistMedia.value + trendingItems.value + topRatedMovies.value + allMedia.value)
                .distinctBy { it.id }
                // Nobody wants to be offered something the host has finished or dropped.
                .filter { it.getWatchStatusEnum() != WatchStatus.COMPLETED && it.getWatchStatusEnum() != WatchStatus.DROPPED }
                .filter { it.posterUrl.isNotBlank() }

            val filteredPool = if (canonicalSelected.isNotEmpty()) {
                val matching = pool.filter { OttMoneySaverCalculator.matchesAnySubscribedApp(it, region, canonicalSelected) }
                if (matching.size >= 6) matching else (matching + pool).distinctBy { it.id }
            } else {
                pool
            }

            val candidates = filteredPool.take(15).map { item ->
                val provs = item.getProvidersForRegion(region).take(2).joinToString(" • ").ifBlank { "Suggested" }
                MatchCandidateCard(
                    id = item.id,
                    title = item.title,
                    releaseYear = item.releaseYear,
                    mediaType = item.mediaType,
                    genres = item.getGenreList().take(2).joinToString(" • "),
                    rating = item.communityRating,
                    posterUrl = item.posterUrl,
                    providersLabel = provs
                )
            }

            if (candidates.isEmpty()) {
                _matchRoomState.value = MatchRoomUiState.Error("Catalog is still loading — wait a moment and try creating the room again.")
                return@launch
            }

            val hostName = currentUser.value?.displayName?.takeIf { it.isNotBlank() } ?: "WatchPilot Host"
            // Charge before creating so leaving the screen mid-request cannot give a free room; refunded on failure.
            val charge = monetizationManager.recordMatchRoomHosted()
            val res = matchRoomRepo.createRoom(
                hostName = hostName,
                regionCode = region,
                selectedProviders = canonicalSelected.toList(),
                candidates = candidates
            )
            res.fold(
                onSuccess = { room ->
                    AnalyticsTracker.logMatchRoomCreated(providersCount = canonicalSelected.size)
                    _matchRoomState.value = MatchRoomUiState.Active(room)
                    startObservingMatchRoom(room.roomCode)
                },
                onFailure = { err ->
                    monetizationManager.refundMatchRoomHost(charge)
                    _matchRoomState.value = MatchRoomUiState.Error(
                        err.localizedMessage ?: "Could not create room."
                    )
                }
            )
        }
    }

    /** [via]: how the code got there: invite_install (Play referrer), pasted or typed. */
    fun joinMatchRoom(rawCode: String, via: String = "typed") {
        if (currentUser.value == null) {
            _matchRoomState.value = MatchRoomUiState.Error("Sign in with Google first to join a live Swipe-to-Match room.")
            return
        }
        viewModelScope.launch {
            _matchRoomState.value = MatchRoomUiState.Loading
            skippedMatchCandidateIds.value = emptySet()
            val res = matchRoomRepo.joinRoom(rawCode)
            res.fold(
                onSuccess = { room ->
                    clearPendingMatchInvite()
                    AnalyticsTracker.logMatchRoomJoined(via = via, roomSize = room.participantUids.size)
                    _matchRoomState.value = MatchRoomUiState.Active(room)
                    startObservingMatchRoom(room.roomCode)
                },
                onFailure = { err ->
                    _matchRoomState.value = MatchRoomUiState.Error(
                        err.localizedMessage ?: "Failed to join room."
                    )
                }
            )
        }
    }

    private fun startObservingMatchRoom(roomCode: String) {
        matchRoomObserverJob?.cancel()
        matchRoomObserverJob = viewModelScope.launch {
            matchRoomRepo.observeRoom(roomCode)
                .retry(3) { e ->
                    // A dropped connection should not end the room: wait and listen again.
                    if (e is CancellationException) false else { delay(2_000); true }
                }
                .catch { e ->
                    if (e is CancellationException && e.cause == null) throw e
                    _matchRoomState.value = MatchRoomUiState.Error(
                        e.cause?.localizedMessage ?: e.localizedMessage ?: "Lost connection to room."
                    )
                }
                .collect { room ->
                    if (room != null) {
                        _matchRoomState.value = MatchRoomUiState.Active(room)
                    }
                }
        }
    }

    fun swipeMatchCard(candidate: MatchCandidateCard, liked: Boolean) {
        val active = (_matchRoomState.value as? MatchRoomUiState.Active)?.room ?: return
        if (!liked) {
            skippedMatchCandidateIds.value = skippedMatchCandidateIds.value + candidate.id
            AnalyticsTracker.logMatchCardSwiped(
                mediaId = candidate.id,
                mediaType = candidate.mediaType,
                liked = false,
                isMutualMatch = false
            )
            return
        }
        // Move on to the next card at once (the swiped card has already flown off screen);
        // if saving fails it is put back below.
        skippedMatchCandidateIds.value = skippedMatchCandidateIds.value + candidate.id
        viewModelScope.launch {
            matchRoomRepo.recordRightSwipe(active.roomCode, candidate).fold(
                onSuccess = { updatedRoom ->
                    val isMutual = updatedRoom.matchedMediaId == candidate.id
                    AnalyticsTracker.logMatchCardSwiped(
                        mediaId = candidate.id,
                        mediaType = candidate.mediaType,
                        liked = true,
                        isMutualMatch = isMutual
                    )
                    _matchRoomState.value = MatchRoomUiState.Active(updatedRoom)
                },
                onFailure = { err ->
                    // Stay in the room. The card was not saved, so it comes back to be swiped again.
                    skippedMatchCandidateIds.value = skippedMatchCandidateIds.value - candidate.id
                    val app = getApplication<Application>()
                    val message = (err as? MatchRoomException)?.message ?: app.getString(R.string.swipe_not_saved)
                    Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    fun leaveOrCloseMatchRoom() {
        val active = (_matchRoomState.value as? MatchRoomUiState.Active)?.room
        matchRoomObserverJob?.cancel()
        skippedMatchCandidateIds.value = emptySet()
        _matchRoomState.value = MatchRoomUiState.Idle
        if (active != null && active.hostUid == currentUser.value?.uid && active.status == "OPEN") {
            viewModelScope.launch {
                matchRoomRepo.closeRoom(active.roomCode)
            }
        }
    }

    fun openMatchedMediaFromRoom(mediaId: String, title: String, year: Int, mediaTypeStr: String) {
        viewModelScope.launch {
            resolveMatchMedia(mediaId, title, year, mediaTypeStr)?.let {
                selectMedia(it.id)
                swipeMatchBehindTitle.value = true
            }
        }
    }

    private suspend fun resolveMatchMedia(mediaId: String, title: String, year: Int, mediaTypeStr: String): MediaEntity? {
        val existing = findKnownMedia(mediaId) ?: repository.getMediaByIdDirect(mediaId)
        if (existing != null) {
            repository.ensureMediaCached(existing)
            return existing
        }
        return repository.resolveTitleToMediaEntity(
            rawTitle = title,
            releaseYear = year,
            preferredType = if (mediaTypeStr.equals("TV_SHOW", ignoreCase = true)) MediaType.TV_SHOW else MediaType.MOVIE,
            apiKey = getActiveTmdbApiKey(),
            regionCode = effectiveRegionCode.value
        )
    }

    /** Saves the room's result to the watchlist without leaving the room. Returns false if it could not be found. */
    suspend fun addMatchedTitleToWatchlist(mediaId: String, title: String, year: Int, mediaTypeStr: String): Boolean {
        val app = getApplication<Application>()
        val entity = resolveMatchMedia(mediaId, title, year, mediaTypeStr)
        if (entity == null) {
            Toast.makeText(app, R.string.match_add_failed, Toast.LENGTH_SHORT).show()
            return false
        }
        val saved = allMedia.value.find { it.id == entity.id }
        if (saved != null && saved.getWatchStatusEnum() != WatchStatus.NONE) {
            Toast.makeText(app, R.string.match_already_in_library, Toast.LENGTH_SHORT).show()
            return true
        }
        toggleWatchlistQuick(saved ?: entity)
        AnalyticsTracker.logEvent("match_result_watchlisted")
        Toast.makeText(app, app.getString(R.string.match_added_to_watchlist, entity.title), Toast.LENGTH_SHORT).show()
        return true
    }

    /** The host settles on one of the room's most-liked titles when the deck ran out without a match. */
    fun pickMatchRoomResult(candidateId: String) {
        val active = (_matchRoomState.value as? MatchRoomUiState.Active)?.room ?: return
        viewModelScope.launch {
            matchRoomRepo.pickResult(active.roomCode, candidateId).fold(
                onSuccess = { room ->
                    AnalyticsTracker.logEvent("match_host_pick")
                    _matchRoomState.value = MatchRoomUiState.Active(room)
                },
                onFailure = { err ->
                    val app = getApplication<Application>()
                    val message = (err as? MatchRoomException)?.message ?: app.getString(R.string.match_pick_failed)
                    Toast.makeText(app, message, Toast.LENGTH_SHORT).show()
                }
            )
        }
    }

    /** A guest liked Swipe Match and wants to host their own rooms. */
    fun onMatchGuestUpgradeTap() {
        AnalyticsTracker.logEvent("match_guest_upgrade_tap")
        showSwipeMatchSheet.value = false
        openPaywall("Host unlimited Swipe Match rooms for your own movie nights with WatchPilot Pro.")
    }

    /** A room code from the Play Store invite link this app was installed from, until it is used or dismissed. */
    val pendingMatchInviteCode = MutableStateFlow(InstallReferrerReader.pendingCode(getApplication()))

    init {
        readMatchInviteFromInstallReferrer()
    }

    private fun readMatchInviteFromInstallReferrer() {
        if (InstallReferrerReader.wasChecked(getApplication())) return
        InstallReferrerReader.readOnce(getApplication()) { code ->
            if (code != null) pendingMatchInviteCode.value = code
        }
    }

    /** Opens Swipe Match with the invite code filled in. Signed-out people see the sign-in card first. */
    fun openMatchInvite() {
        if (pendingMatchInviteCode.value == null) return
        AnalyticsTracker.logEvent("match_invite_opened")
        monetizationManager.refreshQuotasIfRolledOver()
        swipeMatchBehindTitle.value = false
        showSwipeMatchSheet.value = true
    }

    fun clearPendingMatchInvite() {
        if (pendingMatchInviteCode.value == null) return
        pendingMatchInviteCode.value = null
        InstallReferrerReader.clearPendingCode(getApplication())
    }

    fun importLibraryFromUri(context: Context, uri: Uri) {
        if (!requireAccount("Sign in to import your library.")) return
        viewModelScope.launch {
            isImportingCsv.value = true
            csvImportMessage.value = null
            try {
                val csvText = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                }
                if (csvText.isNullOrBlank()) {
                    csvImportMessage.value = "Selected file is empty or unreadable."
                    return@launch
                }
                val res = repository.importCsvLibrary(
                    csvContent = csvText,
                    apiKey = getActiveTmdbApiKey(),
                    regionCode = effectiveRegionCode.value
                )
                csvImportMessage.value = res.message
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                csvImportMessage.value = "CSV import error: ${e.localizedMessage ?: "Invalid CSV format"}"
            } finally {
                isImportingCsv.value = false
            }
        }
    }

    fun clearCsvImportMessage() {
        csvImportMessage.value = null
    }

    fun exportLibrary(
        context: Context,
        asJson: Boolean,
        onShareIntentReady: (Intent) -> Unit
    ) {
        if (!monetizationState.value.isPro) {
            openPaywall("Portable CSV & JSON backup export is included with WatchPilot Pro.")
            return
        }
        viewModelScope.launch {
            val tracked = trackedMedia.value
            if (tracked.isEmpty()) {
                csvImportMessage.value = "Track at least 1 movie or TV show before exporting a backup."
                return@launch
            }
            val intentRes = withContext(Dispatchers.IO) {
                CsvLibraryPorter.shareExportFile(context, tracked, asJson)
            }
            intentRes.fold(
                onSuccess = { intent -> onShareIntentReady(intent) },
                onFailure = { err -> csvImportMessage.value = "Export failed: ${err.localizedMessage}" }
            )
        }
    }

    fun shareWrappedCard(
        context: Context,
        onShareIntentReady: (Intent) -> Unit
    ) {
        viewModelScope.launch {
            val userName = currentUser.value?.displayName?.takeIf { it.isNotBlank() } ?: "Cinephile"
            val year = YearWrapped.wrappedYear()
            val items = trackedMedia.value
            val res = withContext(Dispatchers.IO) {
                val yearStats = YearWrapped.statsFor(year, items, repository.allTvProgress())
                if (!YearWrapped.hasActivity(yearStats)) return@withContext null
                WrappedCardExporter.createShareableWrappedIntent(context, userName, yearStats, year)
            }
            if (res == null) {
                Toast.makeText(context, context.getString(R.string.toast_wrapped_empty, year), Toast.LENGTH_LONG).show()
                return@launch
            }
            res.fold(
                onSuccess = { intent ->
                    AnalyticsTracker.logShare("wrapped")
                    onShareIntentReady(intent)
                },
                onFailure = { err -> syncStatusMessage.value = "Could not create Wrapped card: ${err.localizedMessage}" }
            )
        }
    }

    override fun onCleared() {
        connectivityMonitor.stop()
        matchRoomObserverJob?.cancel()
        monetizationManager.destroy()
        super.onCleared()
    }
}
