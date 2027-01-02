package com.example.web

import com.example.data.catalog.StreamingCatalog
import com.example.data.catalog.TitleCatalog
import com.example.data.local.MediaEntity
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.*
import com.example.data.remote.tmdb.TmdbApi
import com.example.data.remote.tmdb.TmdbMapping
import com.example.data.remote.tmdb.TmdbVideoDto
import com.example.data.remote.tmdb.TmdbWatchProvidersResponse
import com.example.ui.screens.SearchModel
import com.example.ui.screens.TitlePageModel
import com.example.ui.screens.TopRatedTab
import com.example.util.FirstPicks
import com.example.util.LanguageSelection
import com.example.util.SearchRanking
import com.example.util.TonightAsk
import com.example.util.TonightFinder
import com.example.util.TonightUiState
import kotlinx.browser.window
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The proxy adds the real key; the shared code only needs to see that there is one. */
private const val KEY_AT_PROXY = "proxy"

/** Everything the web pages show. A visitor is always a guest: there is no library and nothing to sign in to. */
class WebModel(
    private val api: TmdbApi,
    private val store: VisitorStore,
    private val scope: CoroutineScope = MainScope()
) : SearchModel, TitlePageModel {
    private val titles = TitleCatalog(api, isPlayable = { true })
    private val streaming = StreamingCatalog(api, api)

    // ---- where we are
    private val _page = MutableStateFlow<Page>(Page.Tonight)
    val page: StateFlow<Page> = _page
    /** Titles seen in any list, so their page opens at once. */
    private val known = mutableMapOf<String, MediaEntity>()
    private val _title = MutableStateFlow<MediaEntity?>(null)
    val title: StateFlow<MediaEntity?> = _title
    val titleFailed = MutableStateFlow(false)

    fun go(page: Page) { window.location.hash = page.hash }
    fun back() { if (window.history.length > 1) window.history.back() else go(Page.Tonight) }

    fun show(hash: String) {
        val next = Page.of(hash)
        _page.value = next
        when (next) {
            is Page.Title -> if (_title.value?.id != next.id) loadTitle(next.id)
            Page.Search -> loadTopRated()
            Page.Tonight -> if (_tonight.value.picks == null && tonightJob == null) loadPicks()
            Page.About -> Unit
        }
    }

    private fun open(media: MediaEntity) {
        known[media.id] = media
        go(Page.Title(media.id))
    }

    // ---- the visitor's choices
    override val userPreferences = MutableStateFlow(store.preferences())
    override val effectiveRegionCode: StateFlow<String> =
        userPreferences.map(::regionOf).stateIn(scope, SharingStarted.Eagerly, regionOf(userPreferences.value))
    override val monetizationState = MutableStateFlow(MonetizationState(isPro = true, subscribedProviders = store.apps()))
    val choosingApps = MutableStateFlow(false)
    val appLogos = MutableStateFlow<Map<String, String>>(emptyMap())

    private fun regionOf(preferences: UserPreferencesEntity): String {
        val region = if (preferences.autoDetect) RegionalDefaults.detectDeviceRegion().code else preferences.regionCode
        return region.takeIf { RegionalDefaults.isSupportedRegion(it) } ?: RegionalDefaults.supportedRegions.first().code
    }

    override fun saveLocalization(regionCode: String, autoDetect: Boolean, languageCode: String, filterOnly: Boolean, tmdbKey: String) {
        val region = effectiveRegionCode.value
        save(userPreferences.value.copy(regionCode = regionCode, autoDetect = autoDetect, languageCode = languageCode, filterCatalogByLanguage = filterOnly))
        // Apps are a country's own: the old country's would find nothing in the new one.
        if (regionOf(userPreferences.value) != region) setApps(emptySet())
        appLogos.value = emptyMap()
        loadPicks()
    }

    fun setTonightLanguages(codes: List<String>) {
        save(userPreferences.value.copy(languageCode = LanguageSelection.join(codes), filterCatalogByLanguage = true))
        loadPicks()
    }

    private fun save(preferences: UserPreferencesEntity) {
        userPreferences.value = preferences
        store.savePreferences(preferences)
    }

    override fun openStreamingApps(source: String) {
        choosingApps.value = true
        if (appLogos.value.isEmpty()) scope.launch {
            appLogos.value = runCatching { streaming.appLogos(effectiveRegionCode.value, KEY_AT_PROXY) }.getOrDefault(emptyMap())
        }
    }

    fun toggleApp(name: String) = monetizationState.value.subscribedProviders.let { setApps(if (name in it) it - name else it + name) }

    private fun setApps(apps: Set<String>) {
        monetizationState.update { it.copy(subscribedProviders = apps) }
        store.saveApps(apps)
    }

    fun closeApps() {
        choosingApps.value = false
        if (monetizationState.value.subscribedProviders != _tonight.value.apps) loadPicks()
    }

    // ---- Tonight
    private val finder = TonightFinder(streaming, apiKey = { KEY_AT_PROXY })
    private val _tonight = MutableStateFlow(TonightUiState())
    val tonight: StateFlow<TonightUiState> = _tonight
    private var tonightJob: Job? = null
    /** Another visit, other picks, as on the phone. */
    private val seed = com.example.platform.nowMs() / 3_600_000L

    fun setTonightOptions(mood: String, time: String, audience: String) {
        _tonight.update { it.copy(mood = mood, time = time, audience = audience) }
        loadPicks()
    }

    fun setTonightPage(page: Int) = _tonight.update { it.copy(page = page) }

    private fun loadPicks() {
        tonightJob?.cancel()
        val apps = monetizationState.value.subscribedProviders
        _tonight.update { it.copy(page = 0, picks = null, stillLooking = false, apps = apps) }
        val asked = _tonight.value
        val preferences = userPreferences.value
        val ask = TonightAsk(
            asked.mood, asked.time, asked.audience, watchlistOnly = false, apps = apps,
            language = preferences.languageCode.takeIf { preferences.filterCatalogByLanguage && !LanguageSelection.isAll(it) },
            region = effectiveRegionCode.value
        )
        tonightJob = scope.launch {
            val confirmed = MutableStateFlow(emptyList<com.example.util.TonightPick>())
            val early = launch {
                delay(FirstPicks.TOGETHER_MS)
                confirmed.collect { found ->
                    val before = _tonight.value.picks.orEmpty()
                    val now = FirstPicks.next(before, found)
                    if (now.size > before.size) _tonight.update { it.copy(picks = now, stillLooking = true) }
                }
            }
            val ranked = try {
                finder.find(ask, seed, seenBefore = emptySet()) { confirmed.value = it }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("Tonight: ${e.message}")
                emptyList()
            } finally {
                early.cancel()
            }
            _tonight.update { it.copy(picks = FirstPicks.finish(it.picks.orEmpty(), ranked), stillLooking = false) }
        }
    }

    fun openPick(media: MediaEntity) = open(media)
    fun logoFor(provider: String): String? = streaming.logoForProvider(provider)

    // ---- search
    override val multiSearchQuery = MutableStateFlow("")
    override val selectedSearchGenre = MutableStateFlow<String?>(null)
    override val selectedSearchCategory = MutableStateFlow(MultiSearchCategory.ALL)
    private val results = MutableStateFlow<List<TmdbSearchResultItem>>(emptyList())
    override val filteredMultiSearchResults: StateFlow<List<TmdbSearchResultItem>> =
        combine(results, selectedSearchCategory, SearchRanking::inCategory).stateIn(scope, SharingStarted.Eagerly, emptyList())
    override val searchCounts: StateFlow<SearchCounts> = results.map(SearchRanking::counts).stateIn(scope, SharingStarted.Eagerly, SearchCounts())
    override val searchChipOrder: StateFlow<List<MultiSearchCategory>> =
        results.map { SearchRanking.chipOrder(it) }.stateIn(scope, SharingStarted.Eagerly, MultiSearchCategory.entries)
    override val isMultiSearching = MutableStateFlow(false)
    override val searchHistory = MutableStateFlow<List<SearchHistoryEntity>>(emptyList())
    override val isOffline = MutableStateFlow(false)
    override val isTmdbConfigured = MutableStateFlow(true)
    override val allMedia = MutableStateFlow<List<MediaEntity>>(emptyList())
    private var searchJob: Job? = null

    override fun setMultiSearchQuery(query: String) {
        if (SearchRanking.startsNewSearch(multiSearchQuery.value, query)) selectedSearchCategory.value = MultiSearchCategory.ALL
        multiSearchQuery.value = query
        val wanted = query.trim()
        if (wanted.isNotBlank()) selectedSearchGenre.value = null
        else if (selectedSearchGenre.value != null) return
        search(wait = TYPING_PAUSE_MS) { if (wanted.isBlank()) emptyList() else titles.search(wanted, KEY_AT_PROXY, languages(), null) }
    }

    override fun submitMultiSearch(query: String) {
        multiSearchQuery.value = query.trim()
        if (query.isNotBlank()) search { titles.search(query, KEY_AT_PROXY, languages(), null) }
    }

    override fun selectSearchGenre(genre: String) {
        selectedSearchGenre.value = genre
        multiSearchQuery.value = ""
        selectedSearchCategory.value = MultiSearchCategory.ALL
        search { titles.ofGenre(genre, KEY_AT_PROXY, languages(), effectiveRegionCode.value) }
    }

    override fun clearSearchGenre() {
        selectedSearchGenre.value = null
        submitMultiSearch(multiSearchQuery.value)
        if (multiSearchQuery.value.isBlank()) results.value = emptyList()
    }

    private fun search(wait: Long = 0, ask: suspend () -> List<TmdbSearchResultItem>) {
        searchJob?.cancel()
        searchJob = scope.launch {
            delay(wait)
            isMultiSearching.value = true
            try {
                results.value = ask()
                isOffline.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("Search: ${e.message}")
                results.value = emptyList()
                isOffline.value = !window.navigator.onLine
            }
            isMultiSearching.value = false
        }
    }

    override fun setMultiSearchCategory(category: MultiSearchCategory) { selectedSearchCategory.value = category }
    override fun openMediaFromSearch(entity: MediaEntity) = open(entity)
    override fun openSearchResult(media: MediaEntity) {
        if (multiSearchQuery.value.isNotBlank()) remember(SearchHistoryEntity.from(media))
        open(media)
    }

    /** There is no page for a person yet; searching their name shows what they are known for. */
    override fun openSearchResult(person: TmdbSearchResultItem.Person) = submitMultiSearch(person.name)
    override fun openCastMember(member: CastMemberItem) {
        submitMultiSearch(member.name)
        go(Page.Search)
    }

    override fun openRecentSearch(entry: SearchHistoryEntity) {
        if (entry.isPerson) submitMultiSearch(entry.name) else known[entry.mediaId]?.let { open(it) } ?: go(Page.Title(entry.mediaId))
    }

    private fun remember(entry: SearchHistoryEntity) = searchHistory.update { old -> (listOf(entry) + old.filter { it.key != entry.key }).take(8) }
    override fun deleteRecentSearch(entry: SearchHistoryEntity) = searchHistory.update { old -> old.filter { it.key != entry.key } }
    override fun clearAllSearchHistory() { searchHistory.value = emptyList() }

    // ---- best rated, under the search field
    override val selectedTopRatedTab = MutableStateFlow(TopRatedTab.MOVIES)
    private val topRated = MutableStateFlow<Map<TopRatedTab, List<MediaEntity>>>(emptyMap())
    override val currentTopRatedList: StateFlow<List<MediaEntity>> =
        combine(selectedTopRatedTab, topRated) { tab, lists -> lists[tab].orEmpty() }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    override val isTopRatedLoading = MutableStateFlow(false)
    override fun setTopRatedTab(tab: TopRatedTab) {
        selectedTopRatedTab.value = tab
        loadTopRated()
    }

    private fun loadTopRated() {
        val tab = selectedTopRatedTab.value
        if (!topRated.value[tab].isNullOrEmpty() || isTopRatedLoading.value) return
        scope.launch {
            isTopRatedLoading.value = true
            val list = runCatching { titles.bestRated(tab == TopRatedTab.MOVIES, KEY_AT_PROXY, languages()) }.getOrDefault(emptyList())
            topRated.update { it + (tab to list) }
            isTopRatedLoading.value = false
        }
    }

    // ---- a title's page
    override val activeWatchProviders = MutableStateFlow<WatchProvidersInfo?>(null)
    override val isLoadingWatchProviders = MutableStateFlow(false)
    override val currentMediaCast = MutableStateFlow<List<CastMemberItem>>(emptyList())
    override val currentTitleTrailer = MutableStateFlow<TmdbVideoDto?>(null)
    override val currentTvSeasons = MutableStateFlow<List<SeasonItem>>(emptyList())
    override val isLoadingSeasons = MutableStateFlow(false)
    override val titleReviews = MutableStateFlow<Map<String, List<TitleReview>>>(emptyMap())
    override val similarTitles = MutableStateFlow<Map<String, List<MediaEntity>>>(emptyMap())
    override val titleImages = MutableStateFlow<Map<String, TitleImages>>(emptyMap())
    private var titleJob: Job? = null

    private fun loadTitle(id: String) {
        titleJob?.cancel()
        _title.value = known[id]
        titleFailed.value = false
        activeWatchProviders.value = null
        currentMediaCast.value = emptyList()
        currentTitleTrailer.value = null
        val region = effectiveRegionCode.value
        titleJob = scope.launch {
            isLoadingWatchProviders.value = true
            try {
                val number = id.substringAfterLast('_').toLong()
                val providers: TmdbWatchProvidersResponse?
                if (id.startsWith("tmdb_m_")) {
                    val detail = api.getMovieDetails(number, KEY_AT_PROXY)
                    _title.value = TmdbMapping.movieDetailToEntity(detail, known[id])
                    currentMediaCast.value = titles.cast(detail.credits)
                    providers = detail.watchProviders
                } else {
                    val detail = api.getTvDetails(number, KEY_AT_PROXY)
                    _title.value = TmdbMapping.tvDetailToEntity(detail, known[id])
                    currentMediaCast.value = titles.cast(detail.credits)
                    providers = detail.watchProviders
                }
                _title.value?.let { known[id] = it }
                activeWatchProviders.value = providers?.results?.get(region)?.let { titles.providersInfo(it, region) }
                isLoadingWatchProviders.value = false
                currentTitleTrailer.value = titles.fetchTitleTrailer(id, KEY_AT_PROXY, userPreferences.value.languageCode, _title.value?.originalLanguage)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("Title: ${e.message}")
                isLoadingWatchProviders.value = false
                titleFailed.value = _title.value == null
            }
        }
    }

    fun retryTitle() { (_page.value as? Page.Title)?.let { loadTitle(it.id) } }

    override fun openMediaFromDetail(entity: MediaEntity) = open(entity)

    override fun loadTitleExtras(media: MediaEntity) {
        if (media.id in titleReviews.value) return
        scope.launch {
            val reviews = async { titles.fetchTitleReviews(media.id, KEY_AT_PROXY) }
            val similar = async { titles.fetchSimilarTitles(media.id, KEY_AT_PROXY, languages()) }
            titleReviews.update { it + (media.id to reviews.await()) }
            similarTitles.update { it + (media.id to similar.await()) }
        }
    }

    override fun loadTitleImages(media: MediaEntity) {
        if (media.id in titleImages.value) return
        scope.launch {
            val images = titles.fetchTitleImages(media.id, KEY_AT_PROXY)
            titleImages.update { it + (media.id to images) }
        }
    }

    private fun languages(): String = userPreferences.value.languageCode

    // ---- a library is for signed-in people, which the web version doesn't have yet; its pages offer none of this
    override fun toggleWatchlistQuick(entity: MediaEntity) = Unit
    override fun updateStatus(id: String, status: WatchStatus) = Unit
    override fun toggleFavorite(id: String, current: Boolean) = Unit
    override fun updateRatingAndReview(id: String, rating: Float, review: String) = Unit
    override fun setCustomWatchlist(id: String, watchlist: String?) = Unit
    override fun setWatchedEpisodes(id: String, episodes: Int) = Unit
    override fun incrementEpisode(id: String) = Unit
    override fun setSeasonWatchStatus(media: MediaEntity, seasonNumber: Int, status: TvWatchStatus) = Unit
    override fun loadSeasonsForMedia(media: MediaEntity) = Unit
    override fun openSeasonDetail(media: MediaEntity, season: SeasonItem) = Unit
    override fun requireAccount(reason: String): Boolean = false

    private companion object {
        /** Long enough that a word isn't searched letter by letter. */
        const val TYPING_PAUSE_MS = 400L
    }
}
