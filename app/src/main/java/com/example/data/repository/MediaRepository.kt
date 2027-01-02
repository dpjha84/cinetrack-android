package com.example.data.repository

import com.example.util.OttAdviceRules
import com.example.util.OttMoneySaverCalculator
import java.text.SimpleDateFormat
import java.util.Locale
import com.example.data.local.CachedPersonDao
import com.example.data.local.CachedPersonEntity
import com.example.data.local.CachedSearchDao
import com.example.data.local.CachedSearchResultEntity
import com.example.data.local.CachedTvEpisodeEntity
import com.example.data.local.CustomCollectionDao
import com.example.data.local.CustomCollectionEntity
import com.example.data.local.FavoritePersonDao
import com.example.data.local.FavoritePersonEntity
import com.example.data.local.MediaDao
import com.example.data.local.HomeFeedEntryEntity
import com.example.data.local.MediaEntity
import com.example.data.local.PopularPersonDao
import com.example.data.local.PopularPersonEntity
import com.example.data.local.PreferencesDao
import com.example.data.local.SampleMediaData
import com.example.data.local.SampleTrailerData
import com.example.data.local.SearchHistoryDao
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.TvEpisodeCacheDao
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.CastMemberItem
import com.example.data.model.HomeCatalogSection
import com.example.data.model.MediaType
import com.example.data.model.RegionalDefaults
import com.example.data.model.TmdbSearchResultItem
import com.example.data.model.TrailerItem
import com.example.data.model.WatchProviderItem
import com.example.data.model.WatchProviderType
import com.example.data.model.WatchProvidersInfo
import com.example.data.model.WatchStatus
import com.example.data.remote.firebase.CloudSyncPolicy
import com.example.data.remote.firebase.FirestoreSyncManager
import com.example.data.remote.firebase.FirestoreSyncManager.SyncedKind
import com.example.data.remote.tmdb.TmdbClient
import com.example.data.remote.tmdb.TmdbMediaDto
import com.example.data.remote.tmdb.qualityFirst
import com.example.data.remote.tmdb.rankedByQuality
import com.example.data.remote.tmdb.TmdbPersonDetailDto
import com.example.data.remote.tmdb.TmdbVideoDto
import com.example.data.remote.tmdb.TmdbWatchProvidersResponse
import com.example.data.local.SampleTvEpisodeData
import com.example.data.local.TvProgressDao
import com.example.data.local.TvProgressEntity
import com.example.data.model.CsvImportResult
import com.example.data.model.EpisodeItem
import com.example.data.model.SeasonItem
import com.example.data.model.TvWatchStatus
import com.example.util.CsvLibraryPorter
import com.example.util.OfflineCachePolicy
import com.example.util.OnboardingRegionalPolicy
import com.example.util.PersonalizationEngine
import com.example.util.SearchRanking
import com.example.util.TrendingRankPolicy
import com.example.util.TrendingRotationPolicy
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

/** After TMDB fails for a show, how long its saved seasons are used before it is asked again. */
private const val SEASONS_RETRY_MS = 5_000L

private val STARTER_LISTS = listOf("Must Watch", "Weekend Binge", "Masterpieces", "Comfort Movies", "Oscar Winners")

class MediaRepository(
    private val mediaDao: MediaDao,
    private val preferencesDao: PreferencesDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val collectionDao: CustomCollectionDao,
    private val tvProgressDao: TvProgressDao,
    private val favoritePersonDao: FavoritePersonDao,
    private val firestoreSyncManager: FirestoreSyncManager? = null,
    private val popularPersonDao: PopularPersonDao? = null,
    private val tvEpisodeCacheDao: TvEpisodeCacheDao? = null,
    private val cachedPersonDao: CachedPersonDao? = null,
    private val cachedSearchDao: CachedSearchDao? = null,
    private val earlierStatusStore: EarlierStatusStore? = null,
    private val homeFeedDao: com.example.data.local.HomeFeedDao? = null
) {

    private val syncMutex = Mutex()
    private val baseSeasonsCache = ConcurrentHashMap<String, List<SeasonItem>>()
    /** When TMDB last failed for a show; its saved seasons are used for a moment before asking again. */
    private val seasonsFailedAt = ConcurrentHashMap<String, Long>()

    val allMedia: Flow<List<MediaEntity>> = mediaDao.getAllMedia()
    val trackedMedia: Flow<List<MediaEntity>> = mediaDao.getTrackedMedia()
    val continueWatching: Flow<List<MediaEntity>> = mediaDao.getContinueWatching()
    val favorites: Flow<List<MediaEntity>> = mediaDao.getFavorites()
    val favoritePeople: Flow<List<FavoritePersonEntity>> = favoritePersonDao.getAllFavoritePeople()
    /** What is in Home's "In cinemas" and "Upcoming" lists now. */
    val homeFeed: Flow<List<HomeFeedEntryEntity>> = homeFeedDao?.observeAll() ?: flowOf(emptyList())
    val popularPeople: Flow<List<PopularPersonEntity>> = popularPersonDao?.getAllPopularPeople() ?: flowOf(emptyList())
    val watchlistMedia: Flow<List<MediaEntity>> = mediaDao.getWatchlistMedia()
    val userPreferences: Flow<UserPreferencesEntity?> = preferencesDao.getPreferences()
    val searchHistory: Flow<List<SearchHistoryEntity>> = searchHistoryDao.getRecent()
    val savedCollections: Flow<List<CustomCollectionEntity>> = collectionDao.getAllCollections()

    private fun currentAuthenticatedUserId(): String? {
        if (firestoreSyncManager == null) return null
        return try {
            Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun isMediaTracked(item: MediaEntity): Boolean {
        return item.status != "NONE" ||
            item.isFavorite ||
            item.userRating > 0f ||
            !item.customWatchlist.isNullOrBlank() ||
            item.watchedEpisodes > 0
    }

    suspend fun mergeCloudMedia(cloudMedia: List<MediaEntity>) {
        cloudMedia.forEach { cloudItem ->
            val localItem = mediaDao.getMediaByIdDirect(cloudItem.id)
            when {
                localItem == null -> mediaDao.insertOrUpdate(cloudItem)
                !isMediaTracked(localItem) -> mediaDao.insertOrUpdate(cloudItem)
                else -> {
                    val cloudTs = cloudItem.lastWatchedDate ?: 0L
                    val localTs = localItem.lastWatchedDate ?: 0L
                    if (cloudTs > localTs) {
                        mediaDao.insertOrUpdate(
                            cloudItem.copy(
                                posterUrl = cloudItem.posterUrl.ifBlank { localItem.posterUrl },
                                backdropUrl = cloudItem.backdropUrl.ifBlank { localItem.backdropUrl },
                                completedOn = cloudItem.completedOn ?: localItem.completedOn.takeIf {
                                    cloudItem.status == WatchStatus.COMPLETED.name &&
                                        localItem.status == WatchStatus.COMPLETED.name
                                }
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun mergeCloudTvProgress(cloudProgress: List<TvProgressEntity>) {
        // In one go: one by one, a library with 9,500 watched episodes took 19 seconds after signing in.
        val newer = CloudSyncPolicy.newerInCloud(cloudProgress, tvProgressDao.getAllProgressList())
        if (newer.isNotEmpty()) tvProgressDao.insertAll(newer)
    }

    suspend fun allTvProgress(): List<TvProgressEntity> = tvProgressDao.getAllProgressList()

    fun isAutoCloudSyncDue(userId: String): Boolean =
        firestoreSyncManager?.isAutoSyncDue(userId) ?: false

    suspend fun syncWithCloud(userId: String): FirestoreSyncManager.CloudEntitlement? = withContext(Dispatchers.IO) {
        val sync = firestoreSyncManager ?: return@withContext null
        if (userId.isBlank()) return@withContext null

        syncMutex.withLock {
            // Prevent cross-account contamination if previous local data belonged to a different user
            val previousUid = sync.getLastSyncedUserId()
            if (previousUid != null && previousUid != userId) {
                clearLocalUserDataLocked()
            }
            sync.setLastSyncedUserId(userId)

            // 1. Pull cloud data and smart-merge into Room local database
            // Read before the pull: a list made and uploaded while it runs would otherwise look deleted.
            val listsSeen = sync.seenInCloud(SyncedKind.LIST)
            val peopleSeen = sync.seenInCloud(SyncedKind.PERSON)
            val cloudData = sync.pullCloudData(userId)
            if (cloudData != null) {
                if (cloudData.media.isNotEmpty()) {
                    mergeCloudMedia(cloudData.media)
                }
                if (cloudData.tvProgress.isNotEmpty()) {
                    mergeCloudTvProgress(cloudData.tvProgress)
                }
                mergeCloudLists(sync, userId, cloudData, listsSeen)
                if (cloudData.preferences != null) {
                    val existingPrefs = preferencesDao.getPreferencesDirect()
                    preferencesDao.savePreferences(
                        cloudData.preferences.copy(
                            customTmdbApiKey = existingPrefs?.customTmdbApiKey.orEmpty()
                        )
                    )
                }
                mergeCloudPeople(sync, userId, cloudData, peopleSeen)
            }

            // 2. Push local tracked content and newer progress to cloud
            val localTracked = try {
                mediaDao.getAllMediaList().filter { isMediaTracked(it) }
            } catch (_: Exception) {
                emptyList()
            }
            val cloudMediaMap = cloudData?.media?.associateBy { it.id }.orEmpty()
            localTracked.forEach { localItem ->
                if (CloudSyncPolicy.needsUpload(localItem, cloudMediaMap[localItem.id])) {
                    sync.uploadTrackedMedia(userId, localItem)
                }
            }

            val localTvProgress = try {
                tvProgressDao.getAllProgressList()
            } catch (_: Exception) {
                emptyList()
            }
            val cloudProgressMap = cloudData?.tvProgress?.associateBy {
                "${it.mediaId}_${it.seasonNumber}_${it.episodeNumber}"
            }.orEmpty()
            val progressToPush = localTvProgress.filter { localProg ->
                val key = "${localProg.mediaId}_${localProg.seasonNumber}_${localProg.episodeNumber}"
                val cloudProg = cloudProgressMap[key]
                cloudProg == null || localProg.updatedAt > cloudProg.updatedAt
            }
            sync.uploadTvProgressList(userId, progressToPush)

            val listsInCloud = cloudData?.collections.orEmpty().mapTo(mutableSetOf()) { it.name }
            val peopleInCloud = cloudData?.favoritePeople.orEmpty().mapTo(mutableSetOf()) { it.id }
            val localCollections = collectionDao.getAllCollections().firstOrNull() ?: emptyList()
            val cloudCollections = cloudData?.collections?.associateBy { it.name }.orEmpty()
            localCollections
                .filter { CloudSyncPolicy.needsUpload(it, cloudCollections[it.name]) }
                .forEach { if (sync.uploadCollection(userId, it)) listsInCloud += it.name }

            val localFavoritePeople = try {
                favoritePersonDao.getAllFavoritePeopleList()
            } catch (_: Exception) {
                emptyList()
            }
            val cloudPeople = cloudData?.favoritePeople?.associateBy { it.id }.orEmpty()
            localFavoritePeople
                .filter { CloudSyncPolicy.needsUpload(it, cloudPeople[it.id]) }
                .forEach { if (sync.uploadFavoritePerson(userId, it)) peopleInCloud += it.id }

            val localPrefs = preferencesDao.getPreferencesDirect()
            if (localPrefs != null && CloudSyncPolicy.needsUpload(localPrefs, cloudData?.preferences)) {
                sync.uploadPreferences(userId, localPrefs)
            }

            // A failed pull is retried at the next app start rather than waiting out the interval.
            // So is one that only reached Firestore's copy on this device.
            if (cloudData?.fromServer == true) {
                sync.setSeenInCloud(SyncedKind.LIST, listsInCloud - sync.deletedHere(SyncedKind.LIST))
                sync.setSeenInCloud(SyncedKind.PERSON, peopleInCloud - sync.deletedHere(SyncedKind.PERSON))
                sync.markSynced(userId)
            }

            cloudData?.entitlement
        }
    }

    private suspend fun mergeCloudLists(
        sync: FirestoreSyncManager,
        userId: String,
        cloud: FirestoreSyncManager.CloudDataPackage,
        seen: Set<String>?
    ) {
        // Deleted here while the cloud couldn't be reached: finish that instead of bringing them back.
        val deletedHere = sync.deletedHere(SyncedKind.LIST)
        val (deleted, kept) = cloud.collections.partition { it.name in deletedHere }
        if (cloud.fromServer) deleted.forEach { sync.deleteCollection(userId, it.name) }
        if (kept.isNotEmpty()) collectionDao.insertAll(kept)
        if (!cloud.fromServer) return

        val inCloud = cloud.collections.mapTo(mutableSetOf()) { it.name }
        val local = collectionDao.getAllCollections().first()
        val gone = CloudSyncPolicy.deletedElsewhere(local.mapTo(mutableSetOf()) { it.name }, inCloud, seen).toMutableSet()
        if (seen == null && (cloud.collections.isNotEmpty() || cloud.media.isNotEmpty())) {
            // An account with its own library: this device's untouched starter lists aren't added to it.
            val used = mediaDao.getAllMediaList().mapNotNullTo(mutableSetOf()) { it.customWatchlist }
            local.filter { it.name in STARTER_LISTS && it.description.isBlank() && it.name !in inCloud && it.name !in used }
                .mapTo(gone) { it.name }
            sync.starterListsDone = true
        }
        if (gone.isEmpty()) return
        val cloudTitles = cloud.media.associateBy { it.id }
        mediaDao.getAllMediaList().filter { it.customWatchlist in gone }.forEach { item ->
            // Apps before 5.10 moved titles without a new change time, so the cloud's list is taken as it is.
            val target = cloudTitles[item.id]?.customWatchlist?.takeIf { it !in gone }
            mediaDao.insertOrUpdate(item.copy(customWatchlist = target, lastWatchedDate = justAfter(item.lastWatchedDate)))
        }
        gone.forEach { collectionDao.deleteByName(it) }
    }

    private suspend fun mergeCloudPeople(
        sync: FirestoreSyncManager,
        userId: String,
        cloud: FirestoreSyncManager.CloudDataPackage,
        seen: Set<String>?
    ) {
        val deletedHere = sync.deletedHere(SyncedKind.PERSON)
        val (deleted, kept) = cloud.favoritePeople.partition { it.id in deletedHere }
        if (cloud.fromServer) deleted.forEach { sync.deleteFavoritePerson(userId, it.id) }
        if (kept.isNotEmpty()) favoritePersonDao.insertAll(kept)
        if (!cloud.fromServer) return
        CloudSyncPolicy.deletedElsewhere(
            local = favoritePersonDao.getAllFavoritePeopleList().mapTo(mutableSetOf()) { it.id },
            cloud = cloud.favoritePeople.mapTo(mutableSetOf()) { it.id },
            seenInCloud = seen
        ).forEach { favoritePersonDao.deleteById(it) }
    }

    /** Newer than the copy other devices have, without moving the title in lists sorted by date. */
    private fun justAfter(changedAt: Long?): Long = changedAt?.plus(1) ?: System.currentTimeMillis()

    suspend fun createCustomCollection(name: String, description: String = "") = withContext(Dispatchers.IO) {
        val clean = name.trim()
        if (clean.isNotBlank()) {
            val entity = CustomCollectionEntity(name = clean, description = description)
            collectionDao.insert(entity)
            val uid = currentAuthenticatedUserId()
            if (!uid.isNullOrBlank()) {
                firestoreSyncManager?.uploadCollection(uid, entity)
            }
        }
    }

    suspend fun deleteCustomCollection(name: String) = withContext(Dispatchers.IO) {
        val clean = name.trim()
        moveCollectionTitles(from = clean, to = null)
        collectionDao.deleteByName(clean)
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.deleteCollection(uid, clean)
        }
    }

    suspend fun renameCustomCollection(oldName: String, newName: String) = withContext(Dispatchers.IO) {
        val from = oldName.trim()
        val to = newName.trim()
        if (to.isBlank() || from == to) return@withContext
        createCustomCollection(to)
        moveCollectionTitles(from = from, to = to)
        collectionDao.deleteByName(from)
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.deleteCollection(uid, from)
        }
    }

    /** Titles keep their tracking; only the list they belong to changes. */
    private suspend fun moveCollectionTitles(from: String, to: String?) {
        val uid = currentAuthenticatedUserId()
        mediaDao.getAllMediaList()
            .filter { it.customWatchlist == from }
            .forEach { item ->
                val updated = item.copy(customWatchlist = to, lastWatchedDate = justAfter(item.lastWatchedDate))
                mediaDao.insertOrUpdate(updated)
                if (!uid.isNullOrBlank()) {
                    firestoreSyncManager?.uploadTrackedMedia(uid, updated)
                }
            }
    }

    fun getMediaById(id: String): Flow<MediaEntity?> = mediaDao.getMediaById(id)

    /** Remembers a title or person opened from search. */
    suspend fun recordOpenedFromSearch(entry: SearchHistoryEntity) = withContext(Dispatchers.IO) {
        if (entry.name.isBlank()) return@withContext
        searchHistoryDao.insertOrUpdate(entry)
        searchHistoryDao.trimTo()
    }

    suspend fun removeFromSearchHistory(key: String) = withContext(Dispatchers.IO) {
        searchHistoryDao.delete(key)
    }

    suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        searchHistoryDao.clearAll()
        cachedSearchDao?.clearAll()
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.clearSearchHistory(uid)
        }
    }

    private suspend fun clearLocalUserDataLocked() {
        mediaDao.resetAllTrackingData()
        mediaDao.deleteCustomMedia()
        tvProgressDao.clearAll()
        searchHistoryDao.clearAll()
        cachedSearchDao?.clearAll()
        collectionDao.clearAll()
        favoritePersonDao.clearAll()
        baseSeasonsCache.clear()
    }

    suspend fun clearAllUserData(): Unit = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            clearLocalUserDataLocked()
            earlierStatusStore?.clear()
            firestoreSyncManager?.setLastSyncedUserId(null)
        }
    }

    suspend fun seedIfEmpty() = withContext(Dispatchers.IO) {
        val sampleUpcomingIds = setOf("m_ramayana", "m_moana_two", "tv_house_of_dragon", "tv_squid_game")
        val sampleNowPlayingIds = setOf(
            "m_gladiator_two", "m_wicked", "m_moana_two", "m_singham_again",
            "m_bb3", "m_pushpa_2", "m_wild_robot", "tv_the_penguin",
            "tv_shogun", "tv_fallout", "tv_the_bear", "tv_queen_of_tears", "tv_severance"
        )
        val initialCatalog = SampleMediaData.getInitialCatalog().map { item ->
            val tags = buildList {
                add(HomeCatalogSection.POPULAR.feedTag)
                if (item.id in sampleNowPlayingIds) add(HomeCatalogSection.NOW_PLAYING.feedTag)
                if (item.id in sampleUpcomingIds) add(HomeCatalogSection.UPCOMING.feedTag)
            }.joinToString(",")
            item.copy(feedTags = mergeFeedTagString(item.feedTags, tags))
        }
        // Older versions seeded a bundled sample catalog tagged as Popular / Now playing / Upcoming.
        // Those labels were never true for the user's country, so untouched sample titles are removed and
        // any the user did save lose the list tags. Real lists come from TMDB only.
        val sampleIds = initialCatalog.map { it.id }
        sampleIds.chunked(500).forEach { mediaDao.deleteUntouchedByIds(it) }
        mediaDao.getByIds(sampleIds).filter { it.feedTags.isNotBlank() }.forEach { mediaDao.updateFeedTags(it.id, "") }
        if (preferencesDao.getPreferencesDirect() == null) {
            // A fresh install: start from the languages people in this country usually watch.
            val regionLanguages = com.example.util.RegionLanguageDefaults.defaultsFor(
                regionCode = com.example.data.model.RegionalDefaults.detectDeviceRegion().code,
                deviceLanguage = com.example.data.model.RegionalDefaults.deviceLocale().language
            )
            preferencesDao.savePreferences(
                UserPreferencesEntity(
                    id = 1,
                    regionCode = "AUTO",
                    languageCode = com.example.util.LanguageSelection.join(regionLanguages),
                    autoDetect = true,
                    filterCatalogByLanguage = true,
                    showStreamingProviders = true,
                    customTmdbApiKey = ""
                )
            )
        }
        if (collectionDao.count() == 0 && firestoreSyncManager?.starterListsDone != true) {
            collectionDao.insertAll(STARTER_LISTS.map { CustomCollectionEntity(name = it) })
        }
    }

    suspend fun updatePreferences(prefs: UserPreferencesEntity) = withContext(Dispatchers.IO) {
        preferencesDao.savePreferences(prefs)
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.uploadPreferences(uid, prefs)
        }
    }

    private fun mergeFeedTagString(existingTags: String, newTags: String): String {
        val parts = (existingTags.split(",") + newTags.split(","))
            .map { it.trim().uppercase() }
            .filter { it.isNotBlank() }
            .distinct()
        return parts.joinToString(",")
    }

    /** Home's lists are about what's current, so films from before 2023 are left out of most of them. */
    private fun isTooOldForHome(item: MediaEntity): Boolean = item.releaseYear < 2023 && !item.isCustom

    suspend fun upsertWithFeedTag(items: List<MediaEntity>, feedTag: String) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val cleanTag = feedTag.trim().uppercase()
        val uniqueItems = items.distinctBy { it.id }
        val existingMap = uniqueItems.map { it.id }
            .chunked(400)
            .flatMap { chunk -> mediaDao.getByIds(chunk) }
            .associateBy { it.id }

        val toInsert = mutableListOf<MediaEntity>()
        val toUpdateTags = mutableListOf<Pair<String, String>>()

        uniqueItems.forEach { item ->
            val existing = existingMap[item.id]
            if (existing == null) {
                toInsert.add(item.copy(feedTags = mergeFeedTagString(item.feedTags, cleanTag)))
            } else if (!existing.hasFeedTag(cleanTag)) {
                toUpdateTags.add(existing.id to mergeFeedTagString(existing.feedTags, cleanTag))
            }
        }

        if (toInsert.isNotEmpty()) {
            mediaDao.insertAll(toInsert)
        }
        toUpdateTags.forEach { (id, merged) ->
            mediaDao.updateFeedTags(id, merged)
        }
    }

    suspend fun getPagedHomeCatalogFromDb(
        section: HomeCatalogSection,
        mediaType: MediaType?,
        genreFilter: String?,
        languageFilter: String?,
        limit: Int,
        offset: Int
    ): List<MediaEntity> = withContext(Dispatchers.IO) {
        val typeStr = mediaType?.name
        val safeGenre = genreFilter?.takeIf { it.isNotBlank() }
        val safeLang = languageFilter?.takeIf { it.isNotBlank() && !it.equals("all", ignoreCase = true) }
        val feedItems = mediaDao.getPagedMediaByFeed(
            feedTag = section.feedTag,
            mediaType = typeStr,
            genreFilter = safeGenre,
            languageFilter = safeLang,
            limit = limit,
            offset = offset
        )
        if (feedItems.isNotEmpty() || section != HomeCatalogSection.POPULAR) {
            feedItems
        } else {
            mediaDao.getPagedAllCatalogMedia(
                mediaType = typeStr,
                genreFilter = safeGenre,
                languageFilter = safeLang,
                limit = limit,
                offset = offset
            )
        }
    }

    suspend fun fetchHomeCatalogPage(
        section: HomeCatalogSection,
        apiKey: String,
        mediaType: MediaType?,
        language: String?,
        region: String?,
        page: Int
    ): List<MediaEntity> = withContext(Dispatchers.IO) {
        if (section == HomeCatalogSection.POPULAR_PEOPLE) return@withContext emptyList()
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
        val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true) && language.isNotBlank()) language else null
        val safeRegion = if (!region.isNullOrBlank() && !region.equals("AUTO", ignoreCase = true) && !region.equals("GLOBAL", ignoreCase = true)) {
            region.uppercase()
        } else null

        // With the strict language filter on, ask TMDB for titles in those languages instead of
        // fetching worldwide lists and hiding most of them afterwards (which left rows nearly empty).
        val strictLanguage = if (preferencesDao.getPreferencesDirect()?.filterCatalogByLanguage == true) safeLanguage else null

        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayStr = dateFmt.format(Calendar.getInstance().time)
        val tomorrowStr = dateFmt.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }.time)

        val wantMovies = mediaType == null || mediaType == MediaType.MOVIE
        val wantTv = mediaType == null || mediaType == MediaType.TV_SHOW

        // What TMDB said about each title listed here: Home orders "In cinemas" and "Upcoming" by it.
        val scope = "${safeRegion.orEmpty()}|${safeLanguage.orEmpty()}|${strictLanguage != null}"
        val listedAt = System.currentTimeMillis()
        val entries = java.util.concurrent.ConcurrentHashMap<String, HomeFeedEntryEntity>()
        fun listed(dto: com.example.data.remote.tmdb.TmdbMediaDto): MediaEntity = TmdbClient.toMediaEntity(dto).also { m ->
            entries[m.id] = HomeFeedEntryEntity(
                section = section.feedTag,
                mediaId = m.id,
                scope = scope,
                date = (dto.releaseDate ?: dto.firstAirDate).orEmpty(),
                popularity = dto.popularity ?: 0.0,
                rating = dto.voteAverage ?: 0.0,
                votes = dto.voteCount ?: 0,
                seenAt = listedAt
            )
        }

        try {
            val (movieEntities, tvEntities) = coroutineScope {
                val moviesDeferred = async {
                    if (!wantMovies) return@async emptyList()
                    when (section) {
                        HomeCatalogSection.POPULAR -> {
                            val list = mutableListOf<MediaEntity>()
                            if (safeRegion == "IN" && page <= 3) {
                                runCatching {
                                    (TmdbClient.api.discoverMovies(
                                        apiKey = apiKey,
                                        language = safeLanguage,
                                        region = "IN",
                                        watchRegion = "IN",
                                        withOriginCountry = "IN",
                                        sortBy = "popularity.desc",
                                        voteCountGte = com.example.util.CatalogQuality.MIN_VOTES, voteAverageGte = com.example.util.CatalogQuality.MIN_RATING,
                                        page = page
                                    ).results + TmdbClient.api.discoverMovies(
                                        apiKey = apiKey,
                                        language = safeLanguage,
                                        region = "IN",
                                        watchRegion = "IN",
                                        withOriginCountry = "IN",
                                        sortBy = "popularity.desc",
                                        page = page
                                    ).results.rankedByQuality()).distinctBy { it.id }.map { TmdbClient.toMediaEntity(it).copy(originCountry = "IN") }
                                }.getOrNull()?.let { list.addAll(it) }
                            }
                            runCatching {
                                TmdbClient.api.getPopularMovies(
                                    apiKey = apiKey,
                                    region = safeRegion,
                                    language = safeLanguage,
                                    page = page
                                ).results.rankedByQuality().map { TmdbClient.toMediaEntity(it) }
                            }.getOrNull()?.let { list.addAll(it) }
                            list.filter { !isTooOldForHome(it) }
                                .distinctBy { it.id }
                        }

                        HomeCatalogSection.NOW_PLAYING -> {
                            val list = mutableListOf<MediaEntity>()
                            runCatching {
                                TmdbClient.api.getNowPlayingMovies(
                                    apiKey = apiKey,
                                    region = safeRegion,
                                    language = safeLanguage,
                                    page = page
                                ).results.rankedByQuality().map { listed(it) }
                            }.getOrNull()?.let { list.addAll(it) }
                            // With a region chosen, only films actually in that country's cinemas are listed.
                            if (safeRegion == null && list.size < 10) {
                                runCatching {
                                    TmdbClient.api.getNowPlayingMovies(
                                        apiKey = apiKey,
                                        region = null,
                                        language = safeLanguage,
                                        page = page
                                    ).results.rankedByQuality().map { listed(it) }
                                }.getOrNull()?.let { list.addAll(it) }
                            }
                            // Now-playing lists ignore the strict language filter, so with it on most titles were
                            // hidden and the row could show a single film. Ask for recent releases in those languages too.
                            if (strictLanguage != null) {
                                val recentStart = dateFmt.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -45) }.time)
                                runCatching {
                                    TmdbClient.api.discoverMovies(
                                        apiKey = apiKey,
                                        language = safeLanguage,
                                        region = safeRegion,
                                        withLanguage = strictLanguage,
                                        primaryReleaseDateGte = recentStart,
                                        primaryReleaseDateLte = todayStr,
                                        sortBy = "popularity.desc",
                                        page = page
                                    ).results.rankedByQuality().map { listed(it) }
                                }.getOrNull()?.let { list.addAll(it) }
                            }
                            list.distinctBy { it.id }
                        }

                        HomeCatalogSection.UPCOMING -> {
                            val list = mutableListOf<MediaEntity>()
                            runCatching {
                                TmdbClient.api.getUpcomingMovies(
                                    apiKey = apiKey,
                                    region = safeRegion,
                                    language = safeLanguage,
                                    page = page
                                ).results.filter { it.releaseDate.isNullOrBlank() || it.releaseDate >= tomorrowStr }.map { listed(it) }
                            }.getOrNull()?.let { list.addAll(it) }
                            // The upcoming list ignores the language filter, so with it on, also ask for
                            // upcoming films in those languages; otherwise the row is nearly empty.
                            if (list.size < 12 || page > 1 || strictLanguage != null) {
                                runCatching {
                                    TmdbClient.api.discoverMovies(
                                        apiKey = apiKey,
                                        language = safeLanguage,
                                        region = safeRegion,
                                        withLanguage = strictLanguage,
                                        primaryReleaseDateGte = tomorrowStr,
                                        sortBy = "popularity.desc",
                                        page = page
                                    ).results.map { listed(it) }
                                }.getOrNull()?.let { list.addAll(it) }
                            }
                            list.filter { !isTooOldForHome(it) }
                                .distinctBy { it.id }
                        }

                        HomeCatalogSection.POPULAR_PEOPLE -> emptyList()
                    }
                }

                val tvDeferred = async {
                    if (!wantTv) return@async emptyList()
                    when (section) {
                        HomeCatalogSection.POPULAR -> {
                            val list = mutableListOf<MediaEntity>()
                            if (safeRegion == "IN" && page <= 3) {
                                runCatching {
                                    (TmdbClient.api.discoverTv(
                                        apiKey = apiKey,
                                        language = safeLanguage,
                                        region = "IN",
                                        withOriginCountry = "IN",
                                        sortBy = "popularity.desc",
                                        voteCountGte = com.example.util.CatalogQuality.MIN_VOTES, voteAverageGte = com.example.util.CatalogQuality.MIN_RATING,
                                        page = page
                                    ).results + TmdbClient.api.discoverTv(
                                        apiKey = apiKey,
                                        language = safeLanguage,
                                        region = "IN",
                                        withOriginCountry = "IN",
                                        sortBy = "popularity.desc",
                                        page = page
                                    ).results.rankedByQuality()).distinctBy { it.id }.map { TmdbClient.toMediaEntity(it).copy(originCountry = "IN") }
                                }.getOrNull()?.let { list.addAll(it) }
                            }
                            runCatching {
                                if (safeRegion != null) {
                                    // Popular among series that can actually be streamed in this country.
                                    TmdbClient.api.discoverTv(
                                        apiKey = apiKey,
                                        language = safeLanguage,
                                        region = safeRegion,
                                        withLanguage = strictLanguage,
                                        withMonetizationTypes = "flatrate|ads",
                                        voteCountGte = 30,
                                        page = page
                                    ).results.rankedByQuality().map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
                                } else {
                                    TmdbClient.api.getPopularTv(
                                        apiKey = apiKey,
                                        language = safeLanguage,
                                        page = page
                                    ).results.rankedByQuality().map { TmdbClient.toMediaEntity(it) }
                                }
                            }.getOrNull()?.let { list.addAll(it) }
                            list.distinctBy { it.id }
                        }

                        HomeCatalogSection.NOW_PLAYING -> {
                            val list = mutableListOf<MediaEntity>()
                            if (safeRegion != null) {
                                // Series that aired an episode in the last three weeks and can be streamed in this country.
                                val twoWeeksAgo = dateFmt.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -21) }.time)
                                runCatching {
                                    TmdbClient.api.discoverTv(
                                        apiKey = apiKey,
                                        language = safeLanguage,
                                        region = safeRegion,
                                        withLanguage = strictLanguage,
                                        withMonetizationTypes = "flatrate|ads",
                                        airDateGte = twoWeeksAgo,
                                        airDateLte = todayStr,
                                        voteCountGte = 3,
                                        page = page
                                    ).results.rankedByQuality().map { listed(it.copy(mediaType = "tv")) }
                                }.getOrNull()?.let { list.addAll(it) }
                            } else runCatching {
                                TmdbClient.api.getOnTheAirTv(
                                    apiKey = apiKey,
                                    language = safeLanguage,
                                    page = page
                                ).results.rankedByQuality().map { listed(it) }
                            }.getOrNull()?.let { list.addAll(it) }
                            if (page == 1 && safeRegion == null) {
                                runCatching {
                                    TmdbClient.api.getAiringTodayTv(
                                        apiKey = apiKey,
                                        language = safeLanguage,
                                        page = 1
                                    ).results.rankedByQuality().map { listed(it) }
                                }.getOrNull()?.let { list.addAll(it) }
                            }
                            list.distinctBy { it.id }
                        }

                        HomeCatalogSection.UPCOMING -> {
                            val list = mutableListOf<MediaEntity>()
                            // Brand-new series that have not started, plus series whose next episode is coming
                            // (new seasons of shows that are currently off air).
                            runCatching {
                                TmdbClient.api.discoverTv(
                                    apiKey = apiKey,
                                    language = safeLanguage,
                                    withLanguage = strictLanguage,
                                    firstAirDateGte = todayStr,
                                    sortBy = "popularity.desc",
                                    page = page
                                ).results.map { listed(it) }
                            }.getOrNull()?.let { list.addAll(it) }
                            val windowEnd = dateFmt.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, com.example.util.SeriesFreshness.UPCOMING_WINDOW_DAYS) }.time)
                            runCatching {
                                val candidates = TmdbClient.api.discoverTv(
                                    apiKey = apiKey,
                                    language = safeLanguage,
                                    withLanguage = strictLanguage,
                                    airDateGte = tomorrowStr,
                                    airDateLte = windowEnd,
                                    voteCountGte = 3,
                                    sortBy = "popularity.desc",
                                    page = page
                                ).results.map { listed(it.copy(mediaType = "tv")) }
                                // A returning series is "coming" on its next episode, not the day it first aired.
                                keepUpcomingSeries(apiKey, candidates).map { (item, nextDate) ->
                                    entries.computeIfPresent(item.id) { _, entry -> entry.copy(date = nextDate) }
                                    item
                                }
                            }.getOrNull()?.let { list.addAll(it) }
                            list.distinctBy { it.id }
                        }

                        HomeCatalogSection.POPULAR_PEOPLE -> emptyList()
                    }
                }

                moviesDeferred.await() to tvDeferred.await()
            }

            // Interleave movies and TV evenly when All Media is selected
            val combined = buildList {
                val maxLen = maxOf(movieEntities.size, tvEntities.size)
                for (i in 0 until maxLen) {
                    if (i < movieEntities.size) add(movieEntities[i])
                    if (i < tvEntities.size) add(tvEntities[i])
                }
            }.distinctBy { it.id }
                .map { it.copy(feedTags = mergeFeedTagString(it.feedTags, section.feedTag)) }

            if (combined.isNotEmpty()) {
                upsertWithFeedTag(combined, section.feedTag)
                // A fetch replaced by one for a new country or language must not overwrite it.
                currentCoroutineContext().ensureActive()
                val current = combined.mapNotNull { entries[it.id] }
                if (current.isNotEmpty()) {
                    homeFeedDao?.savePage(
                        entries = current,
                        section = section.feedTag,
                        scope = scope,
                        before = listedAt - com.example.util.HomeFeedRules.LEAVES_AFTER_MS,
                        // Only the first page can tell that a title has left.
                        idPrefixes = if (page != 1) emptyList() else listOfNotNull(
                            "tmdb_m_".takeIf { movieEntities.isNotEmpty() },
                            "tmdb_tv_".takeIf { tvEntities.isNotEmpty() }
                        )
                    )
                }
            }
            combined
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    suspend fun fetchPopularMediaFromTmdb(apiKey: String, language: String?, region: String?) = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext
        try {
            coroutineScope {
                async { fetchHomeCatalogPage(HomeCatalogSection.POPULAR, apiKey, null, language, region, page = 1) }
                async { fetchHomeCatalogPage(HomeCatalogSection.NOW_PLAYING, apiKey, null, language, region, page = 1) }
                async { fetchHomeCatalogPage(HomeCatalogSection.UPCOMING, apiKey, null, language, region, page = 1) }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun fetchTrendingFromTmdb(apiKey: String, language: String?, region: String?) = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext
        try {
            val response = TmdbClient.api.getTrendingAllDay(
                apiKey = apiKey,
                language = if (language != null && !language.equals("all", ignoreCase = true)) language else null
            )
            val entities = response.results.qualityFirst().map { TmdbClient.toMediaEntity(it) }.filter { item ->
                val titleLower = item.title.lowercase().trim()
                !titleLower.contains("panchayat") &&
                titleLower != "rrr" &&
                titleLower != "inception" &&
                titleLower != "fight club" &&
                titleLower != "parasite" &&
                item.releaseYear >= 2023
            }
            if (entities.isNotEmpty()) {
                mediaDao.insertAll(entities)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun getTrendingNow(
        apiKey: String,
        language: String?,
        region: String = "US",
        timeWindow: String = "day"
    ): List<MediaEntity> = withContext(Dispatchers.IO) {
        val watchedIds = runCatching {
            mediaDao.getAllMediaList()
                .asSequence()
                .filter { it.status == WatchStatus.COMPLETED.name }
                .map { it.id }
                .toHashSet()
        }.getOrDefault(emptySet())

        // Used only when the network call below fails and the bundled catalog is shown.
        val isEligibleTrending: (MediaEntity) -> Boolean = {
            val titleLower = it.title.lowercase().trim()
            titleLower != "rrr" &&
                titleLower != "inception" &&
                titleLower != "fight club" &&
                titleLower != "parasite" &&
                it.releaseYear >= 2023
        }
        // Live results are already current, so only drop movies that are clearly old. A series'
        // year is its first season, so it must not be judged by it.
        val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val isEligibleLive: (MediaEntity) -> Boolean = {
            it.title.isNotBlank() && !it.posterUrl.isNullOrBlank() &&
                (it.getMediaTypeEnum() != com.example.data.model.MediaType.MOVIE || it.releaseYear >= currentYear - 2)
        }

        if (apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY") {
            try {
                val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true)) language else null
                val safeRegion = if (!region.equals("AUTO", ignoreCase = true) && !region.equals("GLOBAL", ignoreCase = true)) region.uppercase() else null

                // TMDB has no "trending in <country>", so the closest honest signal is what is
                // popular among titles streaming in that country, plus films in its cinemas.
                // Titles with very few votes are left out: they are the ones nobody has heard of.
                val regionalEntities: List<MediaEntity> = if (safeRegion != null) coroutineScope {
                    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                    fun daysAgo(d: Int): String = fmt.format(java.util.Date(System.currentTimeMillis() - d * 86_400_000L))
                    val movieSince = daysAgo(120)
                    val seriesAiredSince = daysAgo(120)
                    // India also gets a pass for Indian productions, so local series are not buried
                    val origins: List<String?> = if (safeRegion == "IN") listOf(null, "IN") else listOf(null)
                    val movieJobs = origins.map { origin ->
                        async {
                            runCatching {
                                TmdbClient.api.discoverMovies(
                                    apiKey = apiKey, language = safeLanguage, watchRegion = safeRegion,
                                    withOriginCountry = origin, withLanguage = safeLanguage,
                                    primaryReleaseDateGte = movieSince, withMonetizationTypes = "flatrate|ads",
                                    voteCountGte = 30
                                ).results.qualityFirst().map { TmdbClient.toMediaEntity(it.copy(mediaType = "movie")) }
                            }.getOrDefault(emptyList())
                        }
                    }
                    val tvJobs = origins.map { origin ->
                        async {
                            runCatching {
                                TmdbClient.api.discoverTv(
                                    apiKey = apiKey, language = safeLanguage, region = safeRegion,
                                    withOriginCountry = origin, withLanguage = safeLanguage,
                                    withMonetizationTypes = "flatrate|ads",
                                    airDateGte = seriesAiredSince, voteCountGte = 30
                                ).results.qualityFirst().map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
                            }.getOrDefault(emptyList())
                        }
                    }
                    val nowPlaying = async {
                        runCatching {
                            TmdbClient.api.getNowPlayingMovies(
                                apiKey = apiKey, region = safeRegion, language = safeLanguage
                            ).results.qualityFirst().map { TmdbClient.toMediaEntity(it) }
                        }.getOrDefault(emptyList())
                    }
                    val freshSeries = keepNewSeries(
                        apiKey,
                        TrendingRankPolicy.interleave(tvJobs.map { it.await() })
                    )
                    TrendingRankPolicy.interleave(
                        listOf(freshSeries) + movieJobs.map { it.await() } + listOf(nowPlaying.await())
                    )
                } else {
                    emptyList()
                }

                val trendingResponse = if (timeWindow.equals("week", ignoreCase = true)) {
                    TmdbClient.api.getTrendingAllWeek(apiKey = apiKey, language = safeLanguage)
                } else {
                    TmdbClient.api.getTrendingAllDay(apiKey = apiKey, language = safeLanguage)
                }

                // TMDB's worldwide trending cannot be narrowed by language, so apply the chosen languages here.
                val globalTrending = trendingResponse.results.qualityFirst()
                    .filter { it.mediaType != "person" }
                    .map { TmdbClient.toMediaEntity(it) }
                    .filter { com.example.util.LanguageSelection.matches(safeLanguage, it.originalLanguage) }

                val ranked = TrendingRankPolicy.blend(
                    regional = regionalEntities.filter(isEligibleLive),
                    global = globalTrending.filter(isEligibleLive),
                    watchedIds = watchedIds
                )

                if (ranked.isNotEmpty()) {
                    mediaDao.insertAll(ranked)
                    return@withContext ranked
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        // Fallback to initial catalog sorted for this region (excluding legacy titles)
        val sortedFallback = emptyList<MediaEntity>()
            .filter(isEligibleTrending)
            .sortedWith(
                compareByDescending<MediaEntity> {
                    if (it.originCountry.equals(region, ignoreCase = true)) 1 else 0
                }.thenByDescending { it.releaseYear }
                    .thenByDescending { it.communityRating }
            )
        return@withContext TrendingRotationPolicy.rotateTrendingForWindow(
            regionalHits = sortedFallback.filter { it.originCountry.equals(region, ignoreCase = true) },
            globalHits = sortedFallback.filterNot { it.originCountry.equals(region, ignoreCase = true) },
            watchedIds = watchedIds,
            region = region,
            timeWindow = timeWindow
        )
    }

    private val calendarCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, com.example.util.UpcomingCalendarRules.Entry?>>()

    /**
     * The next episode (shows) or release date (movies) for each library title, from TMDB. Each
     * answer is cached for 6 hours; a few lookups run at a time. Titles that fail are skipped.
     */
    suspend fun upcomingCalendarEntries(
        apiKey: String,
        titles: List<MediaEntity>,
        today: String
    ): List<com.example.util.UpcomingCalendarRules.Entry> = coroutineScope {
        if (apiKey.isBlank()) return@coroutineScope emptyList()
        val now = System.currentTimeMillis()
        val gate = kotlinx.coroutines.sync.Semaphore(6)
        titles.map { item ->
            async(Dispatchers.IO) {
                val cached = calendarCache[item.id]
                if (cached != null && now - cached.first < 6L * 60 * 60 * 1000) return@async cached.second
                val entry = gate.withPermit {
                    runCatching {
                        when {
                            item.id.startsWith("tmdb_tv_") -> {
                                val airing = fetchAiring(apiKey, item) ?: return@runCatching null
                                val nextDate = airing.nextAirDate?.takeIf { it.isNotBlank() } ?: return@runCatching null
                                com.example.util.UpcomingCalendarRules.Entry(
                                    mediaId = item.id,
                                    title = item.title,
                                    posterUrl = item.posterUrl,
                                    airDate = nextDate,
                                    isMovie = false,
                                    season = airing.nextSeason,
                                    episode = airing.nextEpisode,
                                    episodeName = airing.nextEpisodeName
                                )
                            }
                            item.id.startsWith("tmdb_m_") -> {
                                val id = item.id.removePrefix("tmdb_m_").toLongOrNull() ?: return@runCatching null
                                val date = TmdbClient.api.getMovieDetails(id, apiKey, appendToResponse = "").releaseDate.orEmpty()
                                if (date < today) return@runCatching null
                                com.example.util.UpcomingCalendarRules.Entry(
                                    mediaId = item.id,
                                    title = item.title,
                                    posterUrl = item.posterUrl,
                                    airDate = date,
                                    isMovie = true
                                )
                            }
                            else -> null
                        }
                    }
                }
                // Network failures are not cached, so the next visit tries again.
                if (entry.isSuccess) calendarCache[item.id] = now to entry.getOrNull()
                entry.getOrNull()
            }
        }.mapNotNull { it.await() }
    }

    private val airingCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, com.example.util.CaughtUpRules.Airing>>()

    /** Latest and next episode of a TMDB series, cached for 6 hours. Throws on network failure (not cached). */
    private suspend fun fetchAiring(apiKey: String, item: MediaEntity): com.example.util.CaughtUpRules.Airing? {
        val now = System.currentTimeMillis()
        airingCache[item.id]?.let { (at, airing) -> if (now - at < 6L * 60 * 60 * 1000) return airing }
        val id = item.id.removePrefix("tmdb_tv_").toLongOrNull() ?: return null
        val d = TmdbClient.api.getTvDetails(id, apiKey, appendToResponse = "")
        val next = d.nextEpisodeToAir
        val airing = com.example.util.CaughtUpRules.Airing(
            lastSeason = d.lastEpisodeToAir?.seasonNumber ?: 0,
            lastEpisode = d.lastEpisodeToAir?.episodeNumber ?: 0,
            nextAirDate = next?.airDate,
            nextSeason = next?.seasonNumber,
            nextEpisode = next?.episodeNumber,
            nextEpisodeName = next?.name
        )
        airingCache[item.id] = now to airing
        return airing
    }

    /** Airing info for TMDB series, a few lookups at a time. Titles that fail are left out. */
    suspend fun airingFor(
        apiKey: String,
        shows: List<MediaEntity>
    ): Map<String, com.example.util.CaughtUpRules.Airing> = coroutineScope {
        if (apiKey.isBlank()) return@coroutineScope emptyMap()
        val gate = kotlinx.coroutines.sync.Semaphore(6)
        shows.filter { it.id.startsWith("tmdb_tv_") }.take(60).map { show ->
            async(Dispatchers.IO) {
                gate.withPermit { runCatching { fetchAiring(apiKey, show) }.getOrNull() }?.let { show.id to it }
            }
        }.mapNotNull { it.await() }.toMap()
    }

    private val upcomingSeriesCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, String?>>()

    /** Keeps series whose next episode is ahead and that are not already airing weekly. Cached 12 hours. */
    private suspend fun keepUpcomingSeries(apiKey: String, series: List<MediaEntity>, limit: Int = 20): List<Pair<MediaEntity, String>> =
        coroutineScope {
            val now = System.currentTimeMillis()
            series.take(limit).map { item ->
                async {
                    val cached = upcomingSeriesCache[item.id]
                    if (cached != null && now - cached.first < 12L * 60 * 60 * 1000) return@async item to cached.second
                    val tvId = item.id.removePrefix("tmdb_tv_").toLongOrNull() ?: return@async item to null
                    val details = runCatching { TmdbClient.api.getTvDetails(tvId, apiKey, appendToResponse = "") }.getOrNull()
                        ?: return@async item to null
                    // The next episode's date, or null when the series isn't "upcoming".
                    val next = details.nextEpisodeToAir?.airDate?.takeIf {
                        com.example.util.SeriesFreshness.isUpcoming(it, details.lastEpisodeToAir?.airDate, now)
                    }
                    upcomingSeriesCache[item.id] = now to next
                    item to next
                }
            }.mapNotNull { job -> job.await().let { (item, next) -> next?.let { item to it } } }
        }

    private val freshSeriesCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, Boolean>>()

    /**
     * Keeps series that are really new: first aired, or a season premiered, recently. Checks the top
     * candidates only, and remembers each answer for 12 hours so reloading Trending stays cheap.
     */
    private suspend fun keepNewSeries(apiKey: String, series: List<MediaEntity>, limit: Int = 24): List<MediaEntity> =
        coroutineScope {
            val now = System.currentTimeMillis()
            series.filter { it.getMediaTypeEnum() == MediaType.TV_SHOW }.take(limit).map { item ->
                async {
                    val cached = freshSeriesCache[item.id]
                    if (cached != null && now - cached.first < 12L * 60 * 60 * 1000) return@async item to cached.second
                    val tvId = item.id.removePrefix("tmdb_tv_").toLongOrNull() ?: return@async item to false
                    val fresh = runCatching {
                        val d = TmdbClient.api.getTvDetails(tvId, apiKey, appendToResponse = "")
                        com.example.util.SeriesFreshness.isFresh(
                            d.firstAirDate,
                            d.seasons.orEmpty().map { com.example.util.SeriesFreshness.SeasonStart(it.seasonNumber ?: 0, it.airDate) },
                            now
                        )
                    }.getOrNull()
                    if (fresh == null) return@async item to false
                    freshSeriesCache[item.id] = now to fresh
                    item to fresh
                }
            }.map { it.await() }.filter { it.second }.map { it.first }
        }

    private val tonightCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, MediaEntity?>>()

    /** Votes and age rating of the titles checked by [verifyForTonight], by id. */
    val tonightFacts = java.util.concurrent.ConcurrentHashMap<String, com.example.util.TonightFacts>()

    private fun tonightFactsOf(votes: Int?, certificates: List<Pair<String, String?>>, region: String) =
        com.example.util.TonightFacts(
            votes = votes ?: 0,
            minAge = com.example.util.AgeRating.forRegion(certificates, region),
            forSmallChildren = com.example.util.AgeRating.isForSmallChildren(certificates)
        )

    private fun castNames(credits: com.example.data.remote.tmdb.TmdbCreditsDto?): String? =
        credits?.cast?.take(12)?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() }

    /**
     * Titles for Tonight straight from TMDB's catalog, of any year, so picks don't depend on the library
     * or on what Home has loaded: rated well by enough people and streaming in the region, on
     * [providerIds] when the user chose apps. [languages] is the stored selection ("hi|en"), null for all.
     */
    suspend fun fetchTonightCatalog(
        regionCode: String,
        apiKey: String,
        languages: String?,
        genres: String?,
        movies: Boolean,
        providerIds: List<Int>,
        page: Int,
        runtimeLte: Int? = null,
        miniseries: Boolean = false,
        /** Series only: TMDB keyword id for a mood that has no TV genre. */
        keywords: String? = null
    ): List<MediaEntity> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
        val region = regionCode.uppercase()
        val providers = providerIds.takeIf { it.isNotEmpty() }?.joinToString("|")
        val picker = com.example.util.TonightPicker
        runCatching {
            if (movies) TmdbClient.waitingApi.discoverMovies(
                apiKey = apiKey, watchRegion = region, withLanguage = languages, withGenres = genres, page = page,
                withWatchProviders = providers, withMonetizationTypes = "flatrate|free|ads", runtimeLte = runtimeLte,
                voteCountGte = picker.MIN_VOTES, voteAverageGte = picker.MIN_RATING.toDouble()
            ).results.map { TmdbClient.toMediaEntity(it.copy(mediaType = "movie")) }
            else TmdbClient.waitingApi.discoverTv(
                apiKey = apiKey, region = region, withLanguage = languages, withGenres = genres, page = page,
                withWatchProviders = providers, withMonetizationTypes = "flatrate|free|ads", runtimeLte = runtimeLte,
                voteCountGte = picker.MIN_VOTES, voteAverageGte = picker.MIN_RATING.toDouble(),
                withoutGenres = "10763,10766,10767", withKeywords = keywords, withType = if (miniseries) "2" else null
            ).results.map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
        }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())
    }

    /** What TMDB recommends to people who liked [seed]; same kind (film or series) as the seed. */
    suspend fun fetchTonightSimilar(seed: MediaEntity, apiKey: String): List<MediaEntity> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
        runCatching {
            val movieId = seed.id.removePrefix("tmdb_m_").toLongOrNull()
            val tvId = seed.id.removePrefix("tmdb_tv_").toLongOrNull()
            when {
                movieId != null -> TmdbClient.waitingApi.getMovieRecommendations(movieId, apiKey).results
                    .map { TmdbClient.toMediaEntity(it.copy(mediaType = "movie")) }
                tvId != null -> TmdbClient.waitingApi.getTvRecommendations(tvId, apiKey).results
                    .map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
                else -> emptyList()
            }
        }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())
    }

    /**
     * Checks candidates against TMDB before the Tonight picker may show them. A title survives only if
     * its real runtime is known and it streams (subscription or free) in [region]. The returned copy
     * carries the verified runtime, episode count and providers; anything that cannot be confirmed
     * is dropped rather than guessed.
     */
    suspend fun verifyForTonight(
        candidates: List<MediaEntity>,
        region: String,
        apiKey: String,
        limit: Int = 20,
        /** Each confirmed title as soon as its own answer is in; called from several threads. */
        onVerified: (MediaEntity) -> Unit = {}
    ): List<MediaEntity> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
        val now = System.currentTimeMillis()
        coroutineScope {
            candidates.take(limit).map { item ->
                async {
                    val key = item.id + "|" + region
                    val cached = tonightCache[key]
                    if (cached != null && now - cached.first < 12L * 60 * 60 * 1000) return@async cached.second?.also(onVerified)
                    val attempt = runCatching<MediaEntity?> {
                        if (item.id.startsWith("tmdb_m_")) {
                            val id = item.id.removePrefix("tmdb_m_").toLongOrNull() ?: return@runCatching null
                            val d = TmdbClient.waitingApi.getMovieDetails(id, apiKey, appendToResponse = "credits,release_dates,watch/providers")
                            val runtime = d.runtime?.takeIf { it > 0 } ?: return@runCatching null
                            if (!com.example.util.TonightPicker.hasEnoughVotes(d.voteCount)) return@runCatching null
                            tonightFacts[item.id] = tonightFactsOf(d.voteCount, d.releaseDates?.certificates().orEmpty(), region)
                            val names = streamingNames(d.watchProviders?.results?.get(region.uppercase()))
                            if (names.isEmpty()) null
                            else item.copy(
                                cast = castNames(d.credits) ?: item.cast,
                                directorOrCreator = d.credits?.crew?.filter { it.job == "Director" }?.joinToString(", ") { it.name }
                                    ?.takeIf { it.isNotBlank() } ?: item.directorOrCreator,
                                runtimeMinutes = runtime,
                                communityRating = (d.voteAverage ?: 0.0).toFloat(),
                                genres = d.genres?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() } ?: item.genres,
                                streamingProviders = "${region.uppercase()}:${names.joinToString(",")}"
                            )
                        } else if (item.id.startsWith("tmdb_tv_")) {
                            val id = item.id.removePrefix("tmdb_tv_").toLongOrNull() ?: return@runCatching null
                            val d = TmdbClient.waitingApi.getTvDetails(id, apiKey, appendToResponse = "credits,content_ratings,watch/providers")
                            if (!com.example.util.TonightPicker.hasEnoughVotes(d.voteCount)) return@runCatching null
                            tonightFacts[item.id] = tonightFactsOf(d.voteCount, d.contentRatings?.certificates().orEmpty(), region)
                            val names = streamingNames(d.watchProviders?.results?.get(region.uppercase()))
                            if (names.isEmpty()) null
                            else item.copy(
                                cast = castNames(d.credits) ?: item.cast,
                                communityRating = (d.voteAverage ?: 0.0).toFloat(),
                                genres = d.genres?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() } ?: item.genres,
                                runtimeMinutes = d.episodeRunTime?.firstOrNull { it > 0 }
                                    ?: d.lastEpisodeToAir?.runtime?.takeIf { it > 0 } ?: 0,
                                totalEpisodes = d.numberOfEpisodes ?: 0,
                                totalSeasons = d.numberOfSeasons ?: 0,
                                streamingProviders = "${region.uppercase()}:${names.joinToString(",")}"
                            )
                        } else null
                    }
                    val verified = attempt.getOrNull()
                    // A network failure says nothing about the title, so it is not remembered.
                    if (attempt.isSuccess) tonightCache[key] = now to verified
                    verified?.also(onVerified)
                }
            }.awaitAll().filterNotNull()
        }
    }

    private val runtimeBackfillTried = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())

    /**
     * Replaces unknown or placeholder runtimes of tracked titles with the real ones from TMDB, so time
     * watched and Wrapped count real minutes. Only runtimeMinutes changes; lastWatchedDate is untouched,
     * so cloud merges are unaffected. Each title is tried at most once per app session.
     * Returns how many titles were updated.
     */
    suspend fun backfillTrackedRuntimes(apiKey: String, limit: Int = 40): Int = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext 0
        val tracked = mediaDao.getAllMediaList().filter { isMediaTracked(it) }
        val todo = com.example.util.RuntimeBackfill.candidates(tracked, runtimeBackfillTried, limit)
        runtimeBackfillTried += todo.map { it.id }
        coroutineScope {
            todo.map { item ->
                async {
                    // runtime, seasons, episodes (seasons/episodes only known for series)
                    val facts = runCatching {
                        if (item.id.startsWith("tmdb_m_")) {
                            val id = item.id.removePrefix("tmdb_m_").toLongOrNull() ?: return@runCatching null
                            Triple(TmdbClient.api.getMovieDetails(id, apiKey).runtime?.takeIf { it > 0 } ?: 0, 0, 0)
                        } else {
                            val id = item.id.removePrefix("tmdb_tv_").toLongOrNull() ?: return@runCatching null
                            val d = TmdbClient.api.getTvDetails(id, apiKey)
                            Triple(
                                com.example.util.RuntimeBackfill.seriesRuntime(d.episodeRunTime, d.lastEpisodeToAir?.runtime),
                                d.numberOfSeasons ?: 0,
                                d.numberOfEpisodes ?: 0
                            )
                        }
                    }.getOrNull() ?: return@async false
                    val (runtime, seasons, episodes) = facts
                    if (runtime <= 0 && seasons <= 0 && episodes <= 0) return@async false
                    // Re-read so a change made while the request was in flight is not overwritten.
                    val latest = mediaDao.getMediaByIdDirect(item.id) ?: return@async false
                    val updated = latest.copy(
                        runtimeMinutes = if (runtime > 0) runtime else latest.runtimeMinutes,
                        totalSeasons = if (seasons > 0) seasons else latest.totalSeasons,
                        totalEpisodes = if (episodes > 0) episodes else latest.totalEpisodes
                    )
                    if (updated == latest) return@async false
                    mediaDao.update(updated)
                    true
                }
            }.awaitAll().count { it }
        }
    }

    /** Logo URL per provider name, kept from live provider lookups (e.g. for Tonight's "Watch on" line). */
    private val providerLogoByName = java.util.concurrent.ConcurrentHashMap<String, String>()

    fun logoForProvider(name: String): String? = providerLogoByName[name]

    private fun streamingNames(c: com.example.data.remote.tmdb.TmdbCountryProvidersDto?): List<String> {
        val all = c?.flatrate.orEmpty() + c?.free.orEmpty() + c?.ads.orEmpty()
        all.forEach { p -> p.logoPath?.let { providerLogoByName[p.providerName] = "https://image.tmdb.org/t/p/w154$it" } }
        return all.map { it.providerName }.distinct()
    }

    /** Public reviews for a title, longest first so the most useful ones lead. */
    suspend fun fetchTitleReviews(mediaId: String, apiKey: String): List<com.example.data.model.TitleReview> =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
            runCatching {
                val response = when {
                    mediaId.startsWith("tmdb_m_") ->
                        mediaId.removePrefix("tmdb_m_").toLongOrNull()?.let { TmdbClient.api.getMovieReviews(it, apiKey) }
                    mediaId.startsWith("tmdb_tv_") ->
                        mediaId.removePrefix("tmdb_tv_").toLongOrNull()?.let { TmdbClient.api.getTvReviews(it, apiKey) }
                    else -> null
                } ?: return@runCatching emptyList()
                val cleaned = response.results
                    .mapNotNull { dto ->
                        val text = com.example.util.ReviewText.clean(dto.content.orEmpty())
                        if (text.length < 40) return@mapNotNull null
                        com.example.data.model.TitleReview(
                            author = dto.author?.takeIf { it.isNotBlank() } ?: "Anonymous",
                            rating = dto.authorDetails?.rating?.toFloat(),
                            text = text,
                            date = dto.createdAt?.take(10).orEmpty()
                        )
                    }
                com.example.util.ReviewText.order(cleaned).take(10)
            }.getOrDefault(emptyList())
        }

    /** Posters and backdrops for a title, best-rated first, as full-size image URLs. */
    suspend fun fetchTitleImages(mediaId: String, apiKey: String): com.example.data.model.TitleImages =
        withContext(Dispatchers.IO) {
            val empty = com.example.data.model.TitleImages(emptyList(), emptyList())
            if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext empty
            runCatching {
                val r = when {
                    mediaId.startsWith("tmdb_m_") ->
                        mediaId.removePrefix("tmdb_m_").toLongOrNull()?.let { TmdbClient.api.getMovieImages(it, apiKey) }
                    mediaId.startsWith("tmdb_tv_") ->
                        mediaId.removePrefix("tmdb_tv_").toLongOrNull()?.let { TmdbClient.api.getTvImages(it, apiKey) }
                    else -> null
                } ?: return@runCatching empty
                fun List<com.example.data.remote.tmdb.TmdbImageDto>?.urls(limit: Int) = orEmpty()
                    .filter { !it.filePath.isNullOrBlank() }
                    .sortedByDescending { it.voteAverage ?: 0.0 }
                    .take(limit)
                    .map { "https://image.tmdb.org/t/p/original${it.filePath}" }
                com.example.data.model.TitleImages(r.posters.urls(20), r.backdrops.urls(30))
            }.getOrDefault(empty)
        }

    /** "More like this" for a title page, from TMDB's recommendations. */
    suspend fun fetchSimilarTitles(mediaId: String, apiKey: String, language: String?): List<MediaEntity> =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
            val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true)) language else null
            runCatching {
                when {
                    mediaId.startsWith("tmdb_m_") ->
                        mediaId.removePrefix("tmdb_m_").toLongOrNull()?.let { id ->
                            TmdbClient.api.getMovieRecommendations(id, apiKey, safeLanguage).results
                                .map { TmdbClient.toMediaEntity(it.copy(mediaType = "movie")) }
                        }
                    mediaId.startsWith("tmdb_tv_") ->
                        mediaId.removePrefix("tmdb_tv_").toLongOrNull()?.let { id ->
                            TmdbClient.api.getTvRecommendations(id, apiKey, safeLanguage).results
                                .map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
                        }
                    else -> null
                }.orEmpty()
                    .filter { it.id != mediaId && !it.posterUrl.isNullOrBlank() }
                    .distinctBy { it.id }
                    .take(15)
            }.getOrDefault(emptyList())
        }

    suspend fun searchTmdb(query: String, apiKey: String, language: String?, region: String?): List<MediaEntity> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true) && language.isNotBlank()) language else null
        val safeRegion = if (region != null && region.length == 2 && !region.equals("AUTO", ignoreCase = true) && !region.equals("GLOBAL", ignoreCase = true)) region.uppercase() else null

        if (apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY") {
            try {
                val response = TmdbClient.api.searchMulti(
                    apiKey = apiKey,
                    query = trimmed,
                    language = safeLanguage,
                    region = safeRegion
                )
                val entities = response.results.filter { it.mediaType != "person" }.map { TmdbClient.toMediaEntity(it) }
                if (entities.isNotEmpty()) {
                    mediaDao.insertAll(entities)
                    return@withContext entities
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        // Fallback to local Room database + sample data
        searchLocalMediaOnly(trimmed)
    }

    /**
     * The 10 best-rated movies of all time on TMDB (worldwide, not tied to a country), requiring plenty of
     * votes so obscure titles with a handful of 10s do not rank. Everything shown comes from TMDB.
     */
    suspend fun getTopRatedMovies(apiKey: String, language: String?, region: String?): List<MediaEntity> = withContext(Dispatchers.IO) {
        fetchAllTimeTop(apiKey, language, isMovie = true, tag = "TOP_RATED_MOVIE")
    }

    suspend fun getTopRatedTv(apiKey: String, language: String?): List<MediaEntity> = withContext(Dispatchers.IO) {
        fetchAllTimeTop(apiKey, language, isMovie = false, tag = "TOP_RATED_TV")
    }

    private suspend fun fetchAllTimeTop(apiKey: String, language: String?, isMovie: Boolean, tag: String): List<MediaEntity> {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") {
            // Offline: only what an earlier successful load saved, never a bundled list.
            return runCatching { mediaDao.getAllMediaList().filter { tag in it.feedTags.split(",") } }
                .getOrDefault(emptyList())
                .sortedByDescending { it.communityRating }.take(10)
        }
        val textLanguage = language?.takeIf { it.isNotBlank() && !it.equals("all", ignoreCase = true) }
        val fresh = runCatching {
            val results = if (isMovie) {
                TmdbClient.api.discoverMovies(
                    apiKey = apiKey, language = textLanguage,
                    sortBy = "vote_average.desc", voteCountGte = 5000
                ).results
            } else {
                TmdbClient.api.discoverTv(
                    apiKey = apiKey, language = textLanguage,
                    sortBy = "vote_average.desc", voteCountGte = 2000
                ).results
            }
            results.take(10).map { TmdbClient.toMediaEntity(it.copy(mediaType = if (isMovie) "movie" else "tv")) }
        }.getOrNull().orEmpty()
        if (fresh.isEmpty()) {
            return runCatching { mediaDao.getAllMediaList().filter { tag in it.feedTags.split(",") } }
                .getOrDefault(emptyList())
                .sortedByDescending { it.communityRating }.take(10)
        }
        upsertWithFeedTag(fresh, tag)
        return fresh
    }

    private suspend fun cacheSearchResultsInRoom(
        cacheKey: String,
        results: List<TmdbSearchResultItem>,
        entitiesToCache: List<MediaEntity>
    ) {
        if (entitiesToCache.isNotEmpty()) {
            mediaDao.insertAll(entitiesToCache.distinctBy { it.id })
        }
        val people = results.filterIsInstance<TmdbSearchResultItem.Person>().filter { it.id > 0L }
        if (people.isNotEmpty()) {
            cachedPersonDao?.insertAll(people.map { CachedPersonEntity.fromPerson(it) })
        }
        val dao = cachedSearchDao ?: return
        val normalized = OfflineCachePolicy.normalizeSearchQuery(cacheKey)
        if (normalized.isBlank()) return
        val now = System.currentTimeMillis()
        dao.deleteForQuery(normalized)
        val entries = results.mapIndexedNotNull { idx, item ->
            when (item) {
                is TmdbSearchResultItem.Media -> CachedSearchResultEntity(
                    normalizedQuery = normalized,
                    resultKey = "m_${item.entity.id}",
                    resultType = "MEDIA",
                    mediaId = item.entity.id,
                    position = idx,
                    updatedAt = now
                )
                is TmdbSearchResultItem.Person -> CachedSearchResultEntity(
                    normalizedQuery = normalized,
                    resultKey = "p_${item.id}",
                    resultType = "PERSON",
                    personId = item.id,
                    position = idx,
                    updatedAt = now
                )
            }
        }
        if (entries.isNotEmpty()) {
            dao.insertAll(entries)
        }
    }

    private suspend fun loadCachedSearchResultsFromRoom(cacheKey: String): List<TmdbSearchResultItem> {
        val dao = cachedSearchDao ?: return emptyList()
        val normalized = OfflineCachePolicy.normalizeSearchQuery(cacheKey)
        if (normalized.isBlank()) return emptyList()
        val rows = dao.getResultsForQuery(normalized)
        if (rows.isEmpty()) return emptyList()

        val mediaIds = rows.filter { it.resultType == "MEDIA" && it.mediaId.isNotBlank() }.map { it.mediaId }.distinct()
        val mediaMap = if (mediaIds.isNotEmpty()) {
            mediaIds.chunked(400).flatMap { mediaDao.getByIds(it) }.associateBy { it.id }
        } else emptyMap()

        val personIds = rows.filter { it.resultType == "PERSON" && it.personId > 0L }.map { it.personId }.distinct()
        val personEntities = if (personIds.isNotEmpty()) {
            cachedPersonDao?.getByIds(personIds).orEmpty()
        } else emptyList()
        val knownForIds = personEntities.flatMap { p ->
            p.knownForIds.split(",").map { it.trim() }.filter { it.isNotBlank() }
        }.distinct()
        val allMediaForPeople = if (knownForIds.isNotEmpty()) {
            mediaMap + knownForIds.chunked(400).flatMap { mediaDao.getByIds(it) }.associateBy { it.id }
        } else mediaMap
        val personMap = personEntities.associate { it.personId to it.toPersonItem(allMediaForPeople) }

        return rows.mapNotNull { row ->
            when (row.resultType) {
                "MEDIA" -> mediaMap[row.mediaId]?.let { entity ->
                    TmdbSearchResultItem.Media(
                        entity = entity,
                        isMovie = entity.getMediaTypeEnum() == MediaType.MOVIE
                    )
                }
                "PERSON" -> personMap[row.personId]
                else -> null
            }
        }
    }

    suspend fun searchMultiTmdb(
        query: String,
        apiKey: String,
        language: String?,
        region: String?
    ): List<TmdbSearchResultItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true) && language.isNotBlank()) language else null
        val safeRegion = if (region != null && region.length == 2 && !region.equals("AUTO", ignoreCase = true) && !region.equals("GLOBAL", ignoreCase = true)) region.uppercase() else null

        if (apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY") {
            try {
                val response = TmdbClient.api.searchMulti(
                    apiKey = apiKey,
                    query = trimmed,
                    language = safeLanguage,
                    region = safeRegion
                )

                val hits = mutableListOf<SearchRanking.Hit<TmdbSearchResultItem>>()
                val entitiesToCache = mutableListOf<MediaEntity>()

                response.results.forEach { dto ->
                    if (dto.mediaType == "person") {
                        val profile = dto.profilePath?.let { "https://image.tmdb.org/t/p/w500$it" }
                        val knownForEntities = dto.knownFor?.map { TmdbClient.knownForToEntity(it) } ?: emptyList()
                        entitiesToCache.addAll(knownForEntities)
                        val person = TmdbSearchResultItem.Person(
                            id = dto.id,
                            name = dto.name ?: "Unknown Person",
                            profileUrl = profile,
                            department = dto.knownForDepartment ?: "Acting",
                            knownFor = knownForEntities,
                            popularity = dto.popularity ?: 0.0
                        )
                        hits.add(SearchRanking.Hit(person, person.name, isPerson = true, popularity = person.popularity, votes = 0))
                    } else {
                        val isMovie = dto.mediaType == "movie" || dto.title != null
                        val entity = TmdbClient.toMediaEntity(dto)
                        entitiesToCache.add(entity)
                        hits.add(
                            SearchRanking.Hit(
                                TmdbSearchResultItem.Media(entity = entity, isMovie = isMovie),
                                entity.title,
                                isPerson = false,
                                popularity = dto.popularity ?: 0.0,
                                votes = dto.voteCount ?: 0
                            )
                        )
                    }
                }

                val results = SearchRanking.order(trimmed, hits)
                if (results.isNotEmpty()) {
                    cacheSearchResultsInRoom(trimmed, results, entitiesToCache)
                    return@withContext results
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return@withContext searchLocalAndSample(trimmed)
    }

    suspend fun discoverByGenreTmdb(
        genre: String,
        apiKey: String,
        language: String?,
        region: String?
    ): List<TmdbSearchResultItem> = withContext(Dispatchers.IO) {
        val normalized = genre.trim()
        if (normalized.isBlank()) return@withContext emptyList()

        val (movieGenreId, tvGenreId) = when (normalized.lowercase()) {
            "action" -> "28" to "10759"
            "adventure" -> "12" to "10759"
            "animation" -> "16" to "16"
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
            "sci-fi", "science fiction" -> "878" to "10765"
            "thriller" -> "53" to "80|9648"
            "war" -> "10752" to "10768"
            "western" -> "37" to "37"
            else -> null to null
        }

        val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true) && language.isNotBlank()) language else null
        val safeRegion = if (region != null && region.length == 2 && !region.equals("AUTO", ignoreCase = true) && !region.equals("GLOBAL", ignoreCase = true)) region.uppercase() else null

        if (apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY" && (movieGenreId != null || tvGenreId != null)) {
            try {
                val (movieResults, tvResults) = coroutineScope {
                    val moviesDeferred = async {
                        if (movieGenreId != null) {
                            try {
                                TmdbClient.api.discoverMovies(
                                    apiKey = apiKey,
                                    language = safeLanguage,
                                    region = safeRegion,
                                    withGenres = movieGenreId,
                                    sortBy = "popularity.desc"
                                ).results.map { dto ->
                                    TmdbClient.toMediaEntity(dto.copy(mediaType = "movie"))
                                }
                            } catch (_: Exception) {
                                emptyList()
                            }
                        } else emptyList()
                    }
                    val tvDeferred = async {
                        if (tvGenreId != null) {
                            try {
                                TmdbClient.api.discoverTv(
                                    apiKey = apiKey,
                                    language = safeLanguage,
                                    region = safeRegion,
                                    withGenres = tvGenreId,
                                    sortBy = "popularity.desc"
                                ).results.map { dto ->
                                    TmdbClient.toMediaEntity(dto.copy(mediaType = "tv"))
                                }
                            } catch (_: Exception) {
                                emptyList()
                            }
                        } else emptyList()
                    }
                    moviesDeferred.await() to tvDeferred.await()
                }

                // Interleave Movies and TV Series so both appear cleanly in the "All" tab
                val combined = mutableListOf<TmdbSearchResultItem>()
                val entitiesToCache = mutableListOf<MediaEntity>()
                val maxSize = maxOf(movieResults.size, tvResults.size)
                for (i in 0 until maxSize) {
                    if (i < movieResults.size) {
                        val m = movieResults[i]
                        entitiesToCache.add(m)
                        combined.add(TmdbSearchResultItem.Media(entity = m, isMovie = true))
                    }
                    if (i < tvResults.size) {
                        val tv = tvResults[i]
                        entitiesToCache.add(tv)
                        combined.add(TmdbSearchResultItem.Media(entity = tv, isMovie = false))
                    }
                }

                val deduped = combined.distinctBy {
                    (it as TmdbSearchResultItem.Media).entity.id
                }
                if (deduped.isNotEmpty()) {
                    cacheSearchResultsInRoom("genre:${normalized.lowercase()}", deduped, entitiesToCache)
                    return@withContext deduped
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        return@withContext discoverLocalByGenre(normalized)
    }

    suspend fun discoverLocalByGenre(genre: String): List<TmdbSearchResultItem> = withContext(Dispatchers.IO) {
        val cachedGenre = runCatching {
            loadCachedSearchResultsFromRoom("genre:${genre.trim().lowercase()}")
        }.getOrDefault(emptyList())
        val allLocal = try {
            mediaDao.getAllMediaList().distinctBy { it.id }
        } catch (_: Exception) {
            emptyList()
        }
        val localMatches = allLocal.filter { item ->
            item.getGenreList().any { g ->
                g.equals(genre, ignoreCase = true) ||
                    g.contains(genre, ignoreCase = true) ||
                    (genre.equals("Sci-Fi", ignoreCase = true) && g.contains("Science Fiction", ignoreCase = true))
            }
        }.sortedWith(
            compareByDescending<MediaEntity> { if (it.isInWatchlist()) 1 else 0 }
                .thenByDescending { it.communityRating }
        ).map { entity ->
            TmdbSearchResultItem.Media(
                entity = entity,
                isMovie = entity.getMediaTypeEnum() == MediaType.MOVIE
            )
        }
        (cachedGenre + localMatches).distinctBy {
            when (it) {
                is TmdbSearchResultItem.Media -> "m_${it.entity.id}"
                is TmdbSearchResultItem.Person -> "p_${it.id}"
            }
        }
    }

    private suspend fun searchLocalMediaOnly(query: String): List<MediaEntity> = withContext(Dispatchers.IO) {
        val sqlMatches = runCatching { mediaDao.searchMediaOffline(query) }.getOrDefault(emptyList())
        val allLocal = try {
            (sqlMatches + mediaDao.getAllMediaList()).distinctBy { it.id }
        } catch (_: Exception) {
            emptyList()
        }
        OfflineCachePolicy.rankOfflineMediaMatches(allLocal, query)
    }

    suspend fun searchLocalAndSample(query: String): List<TmdbSearchResultItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<TmdbSearchResultItem>()
        val seenKeys = HashSet<String>()

        // 1. Exact cached multi-search replay from Room (the same search made again offline)
        val cachedReplay = runCatching { loadCachedSearchResultsFromRoom(query) }.getOrDefault(emptyList())
        cachedReplay.forEach { item ->
            val key = when (item) {
                is TmdbSearchResultItem.Media -> "m_${item.entity.id}"
                is TmdbSearchResultItem.Person -> "p_${item.id}"
            }
            if (seenKeys.add(key)) {
                results.add(item)
            }
        }

        // 2. Local Room media_items (prioritizing saved watchlist items) + baseline catalog
        val sqlMatches = runCatching { mediaDao.searchMediaOffline(query) }.getOrDefault(emptyList())
        val fallbackPool = try {
            (sqlMatches + mediaDao.getWatchlistMediaDirect() + mediaDao.getAllMediaList())
                .distinctBy { it.id }
        } catch (_: Exception) {
            emptyList()
        }
        val rankedMedia = OfflineCachePolicy.rankOfflineMediaMatches(fallbackPool, query)
        rankedMedia.forEach { entity ->
            if (seenKeys.add("m_${entity.id}")) {
                results.add(
                    TmdbSearchResultItem.Media(
                        entity = entity,
                        isMovie = entity.getMediaTypeEnum() == MediaType.MOVIE
                    )
                )
            }
        }

        // 3. Cached people + favorite people + popular people + sample people
        val cachedPeopleRows = runCatching { cachedPersonDao?.searchByQuery(query).orEmpty() }.getOrDefault(emptyList())
        val cachedKnownForIds = cachedPeopleRows.flatMap { row ->
            row.knownForIds.split(",").map { it.trim() }.filter { it.isNotBlank() }
        }.distinct()
        val cachedKnownForMap = if (cachedKnownForIds.isNotEmpty()) {
            runCatching {
                cachedKnownForIds.chunked(400).flatMap { mediaDao.getByIds(it) }.associateBy { it.id }
            }.getOrDefault(emptyMap())
        } else emptyMap()
        val cachedPeople = cachedPeopleRows.map { it.toPersonItem(cachedKnownForMap) }

        val favPeople = runCatching { favoritePersonDao.getAllFavoritePeopleList() }.getOrDefault(emptyList())
            .map { fav ->
                TmdbSearchResultItem.Person(
                    id = fav.personId,
                    name = fav.name,
                    profileUrl = fav.profileUrl.ifBlank { null },
                    department = fav.department.ifBlank { "Acting" },
                    knownFor = emptyList(),
                    popularity = 50.0
                )
            }

        val matchingPeople = OfflineCachePolicy.rankOfflinePeopleMatches(
            people = cachedPeople + favPeople + SampleMediaData.getSamplePeople(),
            query = query
        )
        matchingPeople.forEach { person ->
            val key = if (person.id > 0L) "p_${person.id}" else "p_${person.name.lowercase()}"
            if (seenKeys.add(key)) {
                results.add(person)
            }
        }

        results
    }

    suspend fun searchPersonByName(
        name: String,
        apiKey: String,
        language: String? = null
    ): TmdbSearchResultItem.Person? = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return@withContext null

        val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true) && language.isNotBlank()) {
            language
        } else {
            null
        }

        if (apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY") {
            try {
                val response = TmdbClient.api.searchPerson(
                    apiKey = apiKey,
                    query = trimmed,
                    language = safeLanguage
                )
                val bestDto = response.results.firstOrNull {
                    (it.name ?: "").equals(trimmed, ignoreCase = true)
                } ?: response.results.firstOrNull()

                if (bestDto != null) {
                    val profile = bestDto.profilePath?.let { "https://image.tmdb.org/t/p/w500$it" }
                    val knownForEntities = bestDto.knownFor?.map { TmdbClient.knownForToEntity(it) } ?: emptyList()
                    if (knownForEntities.isNotEmpty()) {
                        mediaDao.insertAll(knownForEntities)
                    }
                    return@withContext TmdbSearchResultItem.Person(
                        id = bestDto.id,
                        name = bestDto.name ?: trimmed,
                        profileUrl = profile,
                        department = bestDto.knownForDepartment ?: "Acting",
                        knownFor = knownForEntities,
                        popularity = bestDto.popularity ?: 0.0
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        SampleMediaData.getSamplePeople().find {
            it.name.equals(trimmed, ignoreCase = true)
        } ?: SampleMediaData.getSamplePeople().find {
            it.name.contains(trimmed, ignoreCase = true)
        }
    }

    suspend fun fetchPersonDetails(personId: Long, apiKey: String): TmdbPersonDetailDto? = withContext(Dispatchers.IO) {
        if (personId <= 0L || apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext null
        try {
            TmdbClient.api.getPersonDetails(personId, apiKey)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun resolveCastMembers(
        names: List<String>,
        apiKey: String,
        language: String? = null
    ): List<CastMemberItem> = withContext(Dispatchers.IO) {
        val samplePeople = SampleMediaData.getSamplePeople()
        val limited = names.map { it.trim() }.filter { it.isNotBlank() }.take(8)
        if (limited.isEmpty()) return@withContext emptyList()

        coroutineScope {
            limited.map { actorName ->
                async {
                    val sampleMatch = samplePeople.find { it.name.equals(actorName, ignoreCase = true) }
                    if (sampleMatch != null && !sampleMatch.profileUrl.isNullOrBlank()) {
                        CastMemberItem(
                            id = sampleMatch.id,
                            name = sampleMatch.name,
                            profileUrl = sampleMatch.profileUrl
                        )
                    } else if (apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY") {
                        val resolved = searchPersonByName(actorName, apiKey, language)
                        CastMemberItem(
                            id = resolved?.id ?: 0L,
                            name = actorName,
                            profileUrl = resolved?.profileUrl ?: sampleMatch?.profileUrl
                        )
                    } else {
                        CastMemberItem(
                            id = sampleMatch?.id ?: 0L,
                            name = actorName,
                            profileUrl = sampleMatch?.profileUrl
                        )
                    }
                }
            }.awaitAll()
        }
    }

    /** Watch providers from the last details fetch per title, used when the providers endpoint lags. */
    private val detailProviders = java.util.concurrent.ConcurrentHashMap<String, TmdbWatchProvidersResponse>()

    suspend fun fetchDetailsFromTmdb(id: String, apiKey: String): List<CastMemberItem> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
        try {
            if (id.startsWith("tmdb_m_")) {
                val tmdbId = id.removePrefix("tmdb_m_").toLongOrNull() ?: return@withContext emptyList()
                val detail = TmdbClient.api.getMovieDetails(tmdbId, apiKey)
                detail.watchProviders?.let { detailProviders[id] = it }
                val latestExisting = mediaDao.getMediaByIdDirect(id)
                val updated = TmdbClient.movieDetailToEntity(detail, latestExisting)
                mediaDao.insertOrUpdate(updated)
                return@withContext detail.credits?.cast?.take(12)?.map { dto ->
                    CastMemberItem(
                        id = dto.id ?: 0L,
                        name = dto.name,
                        character = dto.character?.takeIf { it.isNotBlank() },
                        profileUrl = dto.profilePath?.let { "${TmdbClient.IMAGE_BASE_URL}$it" }
                    )
                }.orEmpty()
            } else if (id.startsWith("tmdb_tv_")) {
                val tmdbId = id.removePrefix("tmdb_tv_").toLongOrNull() ?: return@withContext emptyList()
                val detail = TmdbClient.api.getTvDetails(tmdbId, apiKey)
                detail.watchProviders?.let { detailProviders[id] = it }
                val latestExisting = mediaDao.getMediaByIdDirect(id)
                val updated = TmdbClient.tvDetailToEntity(detail, latestExisting)
                mediaDao.insertOrUpdate(updated)
                detail.seasons?.filter { (it.seasonNumber ?: 0) > 0 }?.takeIf { it.isNotEmpty() }?.let { tmdbSeasons ->
                    baseSeasonsCache["${id}_true"] = tmdbSeasons.map { s ->
                        val sNum = s.seasonNumber ?: 1
                        val poster = s.posterPath?.let { "${TmdbClient.IMAGE_BASE_URL}$it" } ?: updated.posterUrl
                        SeasonItem(
                            seriesId = id,
                            seriesTitle = updated.title,
                            seasonNumber = sNum,
                            name = s.name ?: "Season $sNum",
                            overview = s.overview.orEmpty().ifBlank { updated.overview },
                            posterUrl = poster,
                            backdropUrl = updated.backdropUrl,
                            // Unknown season details stay empty; nothing is filled in from the series.
                            episodeCount = (s.episodeCount ?: 0).coerceAtLeast(0),
                            releaseYear = s.airDate.orEmpty().take(4).toIntOrNull() ?: 0,
                            airDate = s.airDate.orEmpty(),
                            rating = (s.voteAverage?.toFloat() ?: updated.communityRating)
                        )
                    }
                }
                return@withContext detail.credits?.cast?.take(12)?.map { dto ->
                    CastMemberItem(
                        id = dto.id ?: 0L,
                        name = dto.name,
                        character = dto.character?.takeIf { it.isNotBlank() },
                        profileUrl = dto.profilePath?.let { "${TmdbClient.IMAGE_BASE_URL}$it" }
                    )
                }.orEmpty()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        emptyList()
    }

    suspend fun fetchLiveWatchProviders(
        mediaId: String,
        regionCode: String,
        apiKey: String
    ): WatchProvidersInfo? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext null
        try {
            val isMovie = mediaId.startsWith("tmdb_m_")
            val existing = mediaDao.getMediaByIdDirect(mediaId)
            val response = if (isMovie) {
                val movieId = mediaId.removePrefix("tmdb_m_").toLongOrNull() ?: return@withContext null
                TmdbClient.api.getMovieWatchProviders(movieId, apiKey)
            } else if (mediaId.startsWith("tmdb_tv_")) {
                val tvId = mediaId.removePrefix("tmdb_tv_").toLongOrNull() ?: return@withContext null
                TmdbClient.api.getTvWatchProviders(tvId, apiKey)
            } else {
                return@withContext null
            }

            // Only the person's own region. Showing another country's apps as if they were
            // available here sends people to services they cannot use.
            // TMDB caches this endpoint apart from the title's details, and it can lag by hours
            // (an empty result while the details already list the app). Fall back to the details' copy.
            val regionData = response.results?.get(regionCode.uppercase())
                ?.takeIf { it.flatrate.orEmpty().isNotEmpty() || it.free.orEmpty().isNotEmpty() || it.ads.orEmpty().isNotEmpty() }
                ?: detailProviders[mediaId]?.results?.get(regionCode.uppercase())
                ?: response.results?.get(regionCode.uppercase())
                ?: return@withContext null

            val regionLabel = RegionalDefaults.getRegionLabel(regionCode)
            val streamItems = (regionData.flatrate.orEmpty()).mapIndexed { idx, p ->
                WatchProviderItem(
                    id = p.providerId ?: (idx + 1),
                    name = p.providerName,
                    logoUrl = p.logoPath?.let { "https://image.tmdb.org/t/p/w154$it" },
                    type = WatchProviderType.STREAM,
                    webLink = regionData.link
                )
            }
            val freeItems = (regionData.free.orEmpty() + regionData.ads.orEmpty()).mapIndexed { idx, p ->
                WatchProviderItem(
                    id = p.providerId ?: (idx + 100),
                    name = p.providerName,
                    logoUrl = p.logoPath?.let { "https://image.tmdb.org/t/p/w154$it" },
                    type = WatchProviderType.FREE,
                    webLink = regionData.link
                )
            }
            val rentItems = regionData.rent.orEmpty().mapIndexed { idx, p ->
                WatchProviderItem(
                    id = p.providerId ?: (idx + 200),
                    name = p.providerName,
                    logoUrl = p.logoPath?.let { "https://image.tmdb.org/t/p/w154$it" },
                    type = WatchProviderType.RENT,
                    webLink = regionData.link
                )
            }
            val buyItems = regionData.buy.orEmpty().mapIndexed { idx, p ->
                WatchProviderItem(
                    id = p.providerId ?: (idx + 300),
                    name = p.providerName,
                    logoUrl = p.logoPath?.let { "https://image.tmdb.org/t/p/w154$it" },
                    type = WatchProviderType.BUY,
                    webLink = regionData.link
                )
            }

            val info = WatchProvidersInfo(
                regionCode = regionCode,
                regionLabel = regionLabel,
                stream = streamItems,
                free = freeItems,
                rent = rentItems,
                buy = buyItems,
                justWatchLink = regionData.link
            )

            // Replace/upsert regional streaming providers tag cleanly without duplicating blocks
            val includedItems = (streamItems + freeItems).distinctBy { it.name }
            if (existing != null && includedItems.isNotEmpty()) {
                val upperReg = regionCode.uppercase()
                val newProviderNames = includedItems.joinToString(",") { it.name }
                val otherBlocks = existing.streamingProviders
                    .split("|")
                    .filter { it.isNotBlank() && !it.startsWith("$upperReg:", ignoreCase = true) }
                val updatedProviders = (otherBlocks + "$upperReg:$newProviderNames")
                    .joinToString("|")
                    .take(1900)
                mediaDao.updateStreamingProviders(mediaId, updatedProviders)
            }

            info
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * TMDB ids and logos of the streaming apps we know, keyed by canonical name, for one region.
     * Ordered by how popular each app is in that region (TMDB/JustWatch display priority).
     */
    suspend fun fetchProviderCatalog(regionCode: String, apiKey: String): Map<String, Pair<Int, String?>> =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyMap()
            val region = regionCode.uppercase()
            val movie = runCatching { TmdbClient.api.getMovieProviderList(region, apiKey).results }.getOrDefault(emptyList())
            val tv = runCatching { TmdbClient.api.getTvProviderList(region, apiKey).results }.getOrDefault(emptyList())
            val all = movie + tv
            registerRegionalApps(region, all, apiKey)
            val ids = OttAdviceRules.pickBest(all.mapNotNull { p -> p.providerId?.let { p.providerName to it } })
            val logos = OttAdviceRules.pickLogos(all.mapNotNull { p -> p.logoPath?.let { p.providerName to it } })
            val order = OttAdviceRules.rankByPopularity(
                priorities = all.mapNotNull { p ->
                    (p.displayPriorities?.get(region) ?: p.displayPriority)?.let { p.providerName to it }
                },
                fallbackOrder = OttMoneySaverCalculator.servicesForRegion(region).map { it.canonicalName }
            )
            val ranked = LinkedHashMap<String, Pair<Int, String?>>()
            (order + ids.keys).forEach { canonical ->
                val id = ids[canonical] ?: return@forEach
                if (canonical !in ranked) ranked[canonical] = id to logos[canonical]?.let { "https://image.tmdb.org/t/p/w154$it" }
            }
            ranked
        }

    /**
     * Titles of a mood's genres in [language] streaming on one app, any year, most popular first,
     * with at least [minVotes] votes. For Tonight moods that recent titles in the language don't cover.
     */
    suspend fun fetchMoodTitlesOnProvider(
        providerId: Int,
        regionCode: String,
        apiKey: String,
        language: String,
        movieGenres: String?,
        tvGenres: String?,
        minVotes: Int,
        /** Someone is looking at the screen this is for: don't stand behind Home's requests. */
        waiting: Boolean = false
    ): List<MediaEntity> = withContext(Dispatchers.IO) {
        val region = regionCode.uppercase()
        val api = if (waiting) TmdbClient.waitingApi else TmdbClient.api
        coroutineScope {
            val movies = movieGenres?.let { genres ->
                async {
                    runCatching {
                        api.discoverMovies(
                            apiKey = apiKey, watchRegion = region, withLanguage = language, withGenres = genres,
                            withWatchProviders = providerId.toString(), withMonetizationTypes = "flatrate", voteCountGte = minVotes
                        ).results.map { TmdbClient.toMediaEntity(it.copy(mediaType = "movie")) }
                    }.getOrDefault(emptyList())
                }
            }
            val tv = tvGenres?.let { genres ->
                async {
                    runCatching {
                        api.discoverTv(
                            apiKey = apiKey, region = region, withLanguage = language, withGenres = genres,
                            withWatchProviders = providerId.toString(), withMonetizationTypes = "flatrate", voteCountGte = minVotes
                        ).results.map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
                    }.getOrDefault(emptyList())
                }
            }
            movies?.await().orEmpty() + tv?.await().orEmpty()
        }
    }

    /** Recent titles streaming on one app in a region, newest and most popular first. */
    suspend fun fetchTitlesOnProvider(
        providerId: Int,
        regionCode: String,
        apiKey: String,
        originalLanguage: String?,
        /** Someone is looking at the screen this is for: don't stand behind Home's requests. */
        waiting: Boolean = false
    ): com.example.util.LanguageFallbackRules.Mix = withContext(Dispatchers.IO) {
        val region = regionCode.uppercase()
        val api = if (waiting) TmdbClient.waitingApi else TmdbClient.api
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        fun daysAgo(d: Int): String = fmt.format(java.util.Date(System.currentTimeMillis() - d * 86_400_000L))
        // Titles that are on the app and recent: movies released in the last year, series with an
        // episode aired in the last year. (Filtering series by their first air date hid returning
        // hits such as Panchayat, whose first season was years ago.)
        val movieSince = daysAgo(365)
        val tvSince = daysAgo(365)
        suspend fun load(language: String?): List<MediaEntity> = coroutineScope {
            val movies = async {
                (1..2).map { page ->
                    async {
                        runCatching {
                            api.discoverMovies(
                                apiKey = apiKey, watchRegion = region, withLanguage = language,
                                primaryReleaseDateGte = movieSince, withWatchProviders = providerId.toString(),
                                withMonetizationTypes = "flatrate", page = page
                            ).results.rankedByQuality().map { TmdbClient.toMediaEntity(it.copy(mediaType = "movie")) }
                        }.getOrDefault(emptyList())
                    }
                }.flatMap { it.await() }
            }
            val tv = async {
                (1..2).map { page ->
                    async {
                        runCatching {
                            api.discoverTv(
                                apiKey = apiKey, region = region, withLanguage = language,
                                airDateGte = tvSince, airDateLte = daysAgo(0), withWatchProviders = providerId.toString(),
                                withMonetizationTypes = "flatrate", page = page
                            ).results.rankedByQuality().map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
                        }.getOrDefault(emptyList())
                    }
                }.flatMap { it.await() }
            }
            val m = movies.await(); val t = tv.await()
            // Interleave so a row is not all movies or all series
            buildList { for (i in 0 until maxOf(m.size, t.size)) { m.getOrNull(i)?.let(::add); t.getOrNull(i)?.let(::add) } }
        }
        // A language filter can leave an app nearly empty: keep its titles first, then add other
        // languages and say so (see LanguageFallbackRules), rather than hide the row.
        if (originalLanguage == null) {
            val all = load(null)
            com.example.util.LanguageFallbackRules.mix(null) { all }
        } else {
            val inLanguage = load(originalLanguage)
            val others = if (inLanguage.size < com.example.util.LanguageFallbackRules.MIN_IN_LANGUAGE) load(null) else emptyList()
            com.example.util.LanguageFallbackRules.mix(inLanguage) { others }
        }
    }

    private val providerListLock = kotlinx.coroutines.sync.Mutex()
    private val providerLists = mutableMapOf<String, List<com.example.data.remote.tmdb.TmdbProviderDto>>()

    /** The country's streaming apps as TMDB lists them, for screens someone is waiting on; asked once per app run. */
    private suspend fun providerList(region: String, apiKey: String) = providerListLock.withLock {
        providerLists[region] ?: coroutineScope {
            val movie = async { runCatching { TmdbClient.waitingApi.getMovieProviderList(region, apiKey).results } }
            val tv = async { runCatching { TmdbClient.waitingApi.getTvProviderList(region, apiKey).results } }
            val (m, t) = movie.await() to tv.await()
            // Half an answer is used but not kept, so the other half is asked for again next time.
            (m.getOrDefault(emptyList()) + t.getOrDefault(emptyList()))
                .also { if (m.isSuccess && t.isSuccess && it.isNotEmpty()) providerLists[region] = it }
        }
    }

    /**
     * TMDB ids of the streaming apps we know, by canonical name: the ids of [fetchProviderCatalog],
     * without its wait behind Home's requests and, outside India, for the count of every app's titles.
     */
    suspend fun fetchProviderIds(regionCode: String, apiKey: String): Map<String, Int> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyMap()
        OttAdviceRules.pickBest(providerList(regionCode.uppercase(), apiKey).mapNotNull { p -> p.providerId?.let { p.providerName to it } })
    }

    /** Logo URLs for the streaming apps the Money saver knows, keyed by canonical name. */
    /**
     * Outside India, the country's own apps from TMDB's list (see [com.example.util.RegionalApps]),
     * ranked by their subscription titles in the country. Counted once per country per app run; the
     * phone keeps the result (MediaViewModel).
     */
    private suspend fun registerRegionalApps(region: String, providers: List<com.example.data.remote.tmdb.TmdbProviderDto>, apiKey: String) {
        if (region == "IN" || providers.isEmpty()) return
        if (com.example.util.RegionalApps.isFresh(region)) return
        // Home, logos and Tonight all ask at launch: count once, not once per caller.
        regionalAppsLock.withLock { countRegionalApps(region, providers, apiKey) }
    }

    private val regionalAppsLock = kotlinx.coroutines.sync.Mutex()

    private suspend fun countRegionalApps(region: String, providers: List<com.example.data.remote.tmdb.TmdbProviderDto>, apiKey: String) {
        if (com.example.util.RegionalApps.isFresh(region)) return
        // Every country TMDB lists each app in: apps found nearly everywhere aren't local.
        val worldwide = runCatching {
            val movie = TmdbClient.api.getMovieProviderList(null, apiKey).results
            val tv = TmdbClient.api.getTvProviderList(null, apiKey).results
            com.example.util.RegionalApps.countriesByName(
                (movie + tv).map { p -> p.providerName to p.displayPriorities.orEmpty().keys }
            )
        }.getOrDefault(emptyMap())
        val candidates = com.example.util.RegionalApps.candidates(
            providers.map { p -> Triple(p.providerName, p.displayPriorities?.get(region) ?: p.displayPriority ?: Int.MAX_VALUE, p.providerId) },
            worldwide
        ).take(com.example.util.RegionalApps.MAX_COUNTED)
        val counts = coroutineScope {
            candidates.chunked(8).flatMap { chunk ->
                chunk.map { c ->
                    async {
                        val ids = c.ids.joinToString("|").ifBlank { return@async null }
                        val movies = runCatching {
                            TmdbClient.api.discoverMovies(apiKey = apiKey, watchRegion = region, withWatchProviders = ids, withMonetizationTypes = "flatrate").totalResults
                        }.getOrNull()
                        val tv = runCatching {
                            TmdbClient.api.discoverTv(apiKey = apiKey, region = region, withWatchProviders = ids, withMonetizationTypes = "flatrate").totalResults
                        }.getOrNull()
                        if (movies == null && tv == null) null else c.item.canonicalName to ((movies ?: 0) + (tv ?: 0))
                    }
                }.awaitAll().filterNotNull()
            }.toMap()
        }
        com.example.util.RegionalApps.set(region, com.example.util.RegionalApps.rank(candidates, counts))
        if (counts.isNotEmpty()) com.example.util.RegionalApps.markCounted(region)
    }

    /**
     * For the apps question in first setup: logos and the country's apps in TMDB's order, in four
     * requests at once. Counting each app's titles takes 80 more and comes later, with Home.
     */
    suspend fun fetchSetupApps(regionCode: String, apiKey: String): Map<String, String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyMap()
        val region = regionCode.uppercase()
        val rules = com.example.util.RegionalApps
        val (local, world) = coroutineScope {
            fun ask(country: String?) = listOf(
                async { runCatching { TmdbClient.waitingApi.getMovieProviderList(country, apiKey).results }.getOrDefault(emptyList()) },
                async { runCatching { TmdbClient.waitingApi.getTvProviderList(country, apiKey).results }.getOrDefault(emptyList()) }
            )
            val here = async { listOf(providerList(region, apiKey)) }
            val everywhere = if (region == "IN") emptyList() else ask(null)
            here.await().flatten() to everywhere.awaitAll().flatten()
        }
        if (region != "IN" && local.isNotEmpty() && rules.forRegion(region) == null) {
            val candidates = rules.candidates(
                local.map { p -> Triple(p.providerName, p.displayPriorities?.get(region) ?: p.displayPriority ?: Int.MAX_VALUE, p.providerId) },
                rules.countriesByName(world.map { p -> p.providerName to p.displayPriorities.orEmpty().keys })
            )
            rules.set(region, rules.rank(candidates, emptyMap()))
        }
        OttAdviceRules.pickLogos(local.mapNotNull { p -> p.logoPath?.let { p.providerName to it } })
            .mapValues { "https://image.tmdb.org/t/p/w154${it.value}" }
    }

    suspend fun fetchProviderLogos(regionCode: String, apiKey: String): Map<String, String> =
        withContext(Dispatchers.IO) {
            if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyMap()
            val region = regionCode.uppercase()
            val movie = runCatching { TmdbClient.api.getMovieProviderList(region, apiKey).results }.getOrDefault(emptyList())
            val tv = runCatching { TmdbClient.api.getTvProviderList(region, apiKey).results }.getOrDefault(emptyList())
            registerRegionalApps(region, movie + tv, apiKey)
            val pairs = (movie + tv).mapNotNull { p -> p.logoPath?.let { p.providerName to it } }
            OttAdviceRules.pickLogos(pairs).mapValues { "https://image.tmdb.org/t/p/w154${it.value}" }
        }

    /**
     * For each title, the logo of an app it streams on in [regionCode] (see [com.example.util.StreamingBadge]).
     * Titles on no app are left out. Read only: nothing is saved, so home lists don't re-emit.
     */
    suspend fun fetchStreamingBadges(
        mediaIds: List<String>,
        regionCode: String,
        apiKey: String,
        userApps: Set<String>
    ): Map<String, String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyMap()
        val region = regionCode.uppercase()
        fun logo(path: String?) = path?.let { "https://image.tmdb.org/t/p/w154$it" }
        mediaIds.distinct().map { id ->
            async {
                val response = runCatching {
                    when {
                        id.startsWith("tmdb_m_") -> id.removePrefix("tmdb_m_").toLongOrNull()
                            ?.let { TmdbClient.api.getMovieWatchProviders(it, apiKey) }
                        id.startsWith("tmdb_tv_") -> id.removePrefix("tmdb_tv_").toLongOrNull()
                            ?.let { TmdbClient.api.getTvWatchProviders(it, apiKey) }
                        else -> null
                    }
                }.getOrNull()
                val data = response?.results?.get(region) ?: return@async null
                com.example.util.StreamingBadge.pick(
                    subscription = data.flatrate.orEmpty().map { it.providerName to logo(it.logoPath) },
                    freeOrAds = (data.free.orEmpty() + data.ads.orEmpty()).map { it.providerName to logo(it.logoPath) },
                    userApps = userApps
                )?.let { id to it }
            }
        }.awaitAll().filterNotNull().toMap()
    }

    suspend fun refreshWatchlistProvidersForAudit(
        regionCode: String,
        apiKey: String
    ) = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext
        val upperReg = regionCode.uppercase()
        val tracked = runCatching { mediaDao.getAllMediaList() }.getOrDefault(emptyList())
            .filter { item ->
                val st = item.getWatchStatusEnum()
                (st == WatchStatus.PLAN_TO_WATCH || st == WatchStatus.WATCHING || item.isFavorite) &&
                    (item.id.startsWith("tmdb_m_") || item.id.startsWith("tmdb_tv_")) &&
                    item.getProvidersForRegion(upperReg).isEmpty()
            }
            .take(60)

        if (tracked.isEmpty()) return@withContext
        val sem = Semaphore(6)
        coroutineScope {
            tracked.map { item ->
                async {
                    sem.withPermit {
                        fetchLiveWatchProviders(item.id, upperReg, apiKey)
                    }
                }
            }.awaitAll()
        }
    }

    /**
     * Fetches current availability (and aired season count for shows) for titles that can raise an
     * alert. Returns only titles that were fetched successfully, so a network failure never looks
     * like a change. Checks at most [limit] titles, starting at [startIndex] and wrapping around.
     */
    suspend fun fetchFreshAlertCandidates(
        regionCode: String,
        apiKey: String,
        startIndex: Int = 0,
        limit: Int = 60
    ): List<MediaEntity> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
        val upperReg = regionCode.uppercase()
        val candidates = mediaDao.getAllMediaList()
            .filter { TrackingRules.canRaiseAlert(it) }
            .filter { it.id.startsWith("tmdb_m_") || it.id.startsWith("tmdb_tv_") }
            .sortedBy { it.id }
        if (candidates.isEmpty()) return@withContext emptyList()
        val start = startIndex.mod(candidates.size)
        val batch = (candidates.drop(start) + candidates.take(start)).take(limit)
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val sem = Semaphore(4)
        coroutineScope {
            batch.map { item ->
                async { sem.withPermit { fetchFreshAlertCandidate(item, upperReg, apiKey, today) } }
            }.awaitAll()
        }.filterNotNull()
    }

    /**
     * Looks up where [mediaIds] stream in [regionCode] and stores it, including an empty "IN:" block
     * when nothing streams there, so "not looked up" and "not available" are never confused.
     * Returns how many titles were stored.
     */
    suspend fun fillMissingAvailability(mediaIds: List<String>, regionCode: String, apiKey: String): Int =
        withContext(Dispatchers.IO) {
            val upperReg = regionCode.trim().uppercase()
            if (upperReg.isBlank() || apiKey.isBlank()) return@withContext 0
            val sem = Semaphore(4)
            coroutineScope {
                mediaIds.map { id ->
                    async {
                        sem.withPermit {
                            try {
                                val response = when {
                                    id.startsWith("tmdb_m_") ->
                                        TmdbClient.api.getMovieWatchProviders(id.removePrefix("tmdb_m_").toLong(), apiKey)
                                    id.startsWith("tmdb_tv_") ->
                                        TmdbClient.api.getTvWatchProviders(id.removePrefix("tmdb_tv_").toLong(), apiKey)
                                    else -> return@withPermit false
                                }
                                val regionData = response.results?.get(upperReg)
                                val names = (regionData?.flatrate.orEmpty() + regionData?.free.orEmpty() + regionData?.ads.orEmpty())
                                    .map { it.providerName }
                                    .distinct()
                                    .joinToString(",")
                                // Re-read so a write made meanwhile (another region, the details page) is kept.
                                val current = mediaDao.getMediaByIdDirect(id) ?: return@withPermit false
                                if (current.hasAvailabilityFor(upperReg)) return@withPermit true
                                val otherBlocks = current.streamingProviders.split("|")
                                    .filter { it.isNotBlank() && !it.startsWith("$upperReg:", ignoreCase = true) }
                                mediaDao.updateStreamingProviders(
                                    id,
                                    (listOf("$upperReg:$names") + otherBlocks).joinToString("|").take(1900)
                                )
                                true
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                e.printStackTrace()
                                false
                            }
                        }
                    }
                }.awaitAll()
            }.count { it }
        }

    private suspend fun fetchFreshAlertCandidate(
        item: MediaEntity,
        upperReg: String,
        apiKey: String,
        today: String
    ): MediaEntity? = try {
        var seasons = item.totalSeasons
        var episodes = item.totalEpisodes
        val providers = if (item.id.startsWith("tmdb_tv_")) {
            val details = TmdbClient.api.getTvDetails(item.id.removePrefix("tmdb_tv_").toLong(), apiKey)
            seasons = TrackingRules.airedSeasonCount(
                details.seasons.orEmpty().map { (it.seasonNumber ?: 0) to it.airDate },
                today
            )
            episodes = details.numberOfEpisodes ?: episodes
            details.watchProviders
        } else {
            TmdbClient.api.getMovieWatchProviders(item.id.removePrefix("tmdb_m_").toLong(), apiKey)
        }
        // Only the user's own region counts: availability elsewhere is not an arrival.
        val regionData = providers?.results?.get(upperReg)
        val names = (regionData?.flatrate.orEmpty() + regionData?.free.orEmpty() + regionData?.ads.orEmpty())
            .map { it.providerName }
            .distinct()
            .joinToString(",")
        val otherBlocks = item.streamingProviders.split("|")
            .filter { it.isNotBlank() && !it.startsWith("$upperReg:", ignoreCase = true) }
        val updatedProviders = (listOf("$upperReg:$names") + otherBlocks).joinToString("|").take(1900)
        if (providers != null && updatedProviders != item.streamingProviders) {
            mediaDao.updateStreamingProviders(item.id, updatedProviders)
        }
        if (providers == null) null else item.copy(
            streamingProviders = updatedProviders,
            totalSeasons = seasons,
            totalEpisodes = episodes
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }

    suspend fun resolveTitleToMediaEntity(
        rawTitle: String,
        releaseYear: Int?,
        preferredType: MediaType,
        apiKey: String,
        regionCode: String
    ): MediaEntity? = withContext(Dispatchers.IO) {
        val clean = rawTitle.trim()
        if (clean.isBlank()) return@withContext null

        if (apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY") {
            try {
                val results = TmdbClient.api.searchMulti(
                    apiKey = apiKey,
                    query = clean,
                    language = null,
                    region = null
                ).results.filter { it.mediaType == "movie" || it.mediaType == "tv" }

                val bestDto = results.maxByOrNull { dto ->
                    val dtoTitle = (dto.title ?: dto.name).orEmpty().trim()
                    val dtoYear = (dto.releaseDate ?: dto.firstAirDate).orEmpty().take(4).toIntOrNull()
                    val dtoIsMovie = dto.mediaType == "movie" || dto.title != null
                    var score = 0
                    if (dtoTitle.equals(clean, ignoreCase = true)) score += 50
                    else if (dtoTitle.contains(clean, ignoreCase = true) || clean.contains(dtoTitle, ignoreCase = true)) score += 20
                    if (releaseYear != null && dtoYear != null && kotlin.math.abs(dtoYear - releaseYear) <= 1) score += 25
                    if ((preferredType == MediaType.MOVIE && dtoIsMovie) || (preferredType == MediaType.TV_SHOW && !dtoIsMovie)) score += 15
                    score + ((dto.popularity ?: 0.0).coerceAtMost(20.0).toInt())
                }

                if (bestDto != null) {
                    val baseEntity = TmdbClient.toMediaEntity(bestDto)
                    val existing = mediaDao.getMediaByIdDirect(baseEntity.id)
                    val toSave = existing ?: baseEntity
                    if (existing == null) {
                        mediaDao.insertAll(listOf(baseEntity))
                    }
                    if (toSave.getProvidersForRegion(regionCode).isEmpty()) {
                        fetchLiveWatchProviders(toSave.id, regionCode, apiKey)
                    }
                    return@withContext mediaDao.getMediaByIdDirect(baseEntity.id) ?: toSave
                }
            } catch (_: Exception) {
            }
        }

        searchLocalMediaOnly(clean).firstOrNull()
    }

    suspend fun importCsvLibrary(
        csvContent: String,
        apiKey: String,
        regionCode: String
    ): CsvImportResult = withContext(Dispatchers.IO) {
        val parsed = CsvLibraryPorter.parseUniversalCsv(csvContent)
        if (parsed.rows.isEmpty()) {
            return@withContext CsvImportResult(
                importedCount = 0,
                enrichedCount = 0,
                detectedFormat = parsed.formatName,
                message = "No valid movie or TV rows found in ${parsed.formatName} file."
            )
        }

        val uid = currentAuthenticatedUserId()
        var imported = 0
        var enriched = 0
        val sem = Semaphore(6)
        val rowsToProcess = parsed.rows.take(150)

        val resolvedItems = coroutineScope {
            rowsToProcess.map { row ->
                async {
                    sem.withPermit {
                        var baseEntity: MediaEntity? = null
                        if (row.tmdbId != null && apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY") {
                            baseEntity = runCatching {
                                if (row.mediaType == MediaType.TV_SHOW) {
                                    val tv = TmdbClient.api.getTvDetails(row.tmdbId, apiKey)
                                    TmdbClient.tvDetailToEntity(tv, mediaDao.getMediaByIdDirect("tmdb_tv_${row.tmdbId}"))
                                } else {
                                    val mov = TmdbClient.api.getMovieDetails(row.tmdbId, apiKey)
                                    TmdbClient.movieDetailToEntity(mov, mediaDao.getMediaByIdDirect("tmdb_m_${row.tmdbId}"))
                                }
                            }.getOrNull()
                        }

                        if (baseEntity == null) {
                            baseEntity = resolveTitleToMediaEntity(
                                rawTitle = row.title,
                                releaseYear = row.releaseYear,
                                preferredType = row.mediaType,
                                apiKey = apiKey,
                                regionCode = regionCode
                            )
                        }

                        val now = System.currentTimeMillis()
                        if (baseEntity != null) {
                            baseEntity.copy(
                                status = row.status.name,
                                userRating = if (row.userRatingOutOf5 > 0f) row.userRatingOutOf5 else baseEntity.userRating,
                                isFavorite = row.isFavorite || baseEntity.isFavorite,
                                customWatchlist = row.collectionName ?: baseEntity.customWatchlist,
                                watchedEpisodes = if (row.status == WatchStatus.COMPLETED && baseEntity.getMediaTypeEnum() == MediaType.MOVIE) 1 else baseEntity.watchedEpisodes,
                                lastWatchedDate = now
                            ) to true
                        } else {
                            val fallbackId = "import_" + row.title.lowercase().replace(Regex("[^a-z0-9]"), "_").take(24) + "_${row.releaseYear ?: 0}"
                            MediaEntity(
                                id = fallbackId,
                                title = row.title,
                                mediaType = row.mediaType.name,
                                releaseYear = row.releaseYear ?: 0,
                                genres = "Imported",
                                posterUrl = "",
                                backdropUrl = "",
                                overview = "Imported from ${parsed.formatName}",
                                directorOrCreator = "",
                                cast = "",
                                communityRating = 0f,
                                // TMDB doesn't know this title, so its length and episodes stay unknown.
                                runtimeMinutes = 0,
                                totalSeasons = if (row.mediaType == MediaType.TV_SHOW) 1 else 0,
                                totalEpisodes = if (row.mediaType == MediaType.MOVIE) 1 else 0,
                                status = row.status.name,
                                userRating = row.userRatingOutOf5,
                                isFavorite = row.isFavorite,
                                customWatchlist = row.collectionName,
                                isCustom = true,
                                lastWatchedDate = now
                            ) to false
                        }
                    }
                }
            }.awaitAll()
        }

        val collectionsAdded = HashSet<String>()
        for ((entity, wasEnriched) in resolvedItems) {
            mediaDao.insertOrUpdate(entity)
            imported++
            if (wasEnriched) enriched++
            entity.customWatchlist?.takeIf { it.isNotBlank() && collectionsAdded.add(it) }?.let { collName ->
                val coll = CustomCollectionEntity(name = collName)
                collectionDao.insert(coll)
                if (!uid.isNullOrBlank()) {
                    firestoreSyncManager?.uploadCollection(uid, coll)
                }
            }
            if (!uid.isNullOrBlank()) {
                firestoreSyncManager?.uploadTrackedMedia(uid, entity)
            }
        }

        CsvImportResult(
            importedCount = imported,
            enrichedCount = enriched,
            detectedFormat = parsed.formatName,
            message = "Imported $imported titles from ${parsed.formatName} ($enriched matched with live TMDB posters & metadata)."
        )
    }

    suspend fun getMediaByIdDirect(id: String): MediaEntity? = withContext(Dispatchers.IO) {
        mediaDao.getMediaByIdDirect(id)
    }

    suspend fun updateStatus(id: String, status: WatchStatus, apiKey: String = "") = withContext(Dispatchers.IO) {
        val existing = mediaDao.getMediaByIdDirect(id) ?: return@withContext
        val now = System.currentTimeMillis()
        val isTv = existing.getMediaTypeEnum() == MediaType.TV_SHOW
        val progressToUpload = mutableListOf<TvProgressEntity>()

        val newEpisodes = if (isTv) {
            when (status) {
                WatchStatus.COMPLETED -> {
                    val baseSeasons = fetchBaseSeasons(existing, apiKey).sortedBy { it.seasonNumber }
                    val entities = mutableListOf<TvProgressEntity>()
                    baseSeasons.forEach { s ->
                        entities.add(TvProgressEntity(id, s.seasonNumber, 0, "WATCHED", now))
                        for (ep in 1..s.episodeCount) {
                            entities.add(TvProgressEntity(id, s.seasonNumber, ep, "WATCHED", now))
                        }
                    }
                    if (entities.isNotEmpty()) {
                        tvProgressDao.insertAll(entities)
                        progressToUpload.addAll(entities)
                    }
                    val catalogTotal = baseSeasons.sumOf { it.episodeCount }
                    if (catalogTotal > 0) catalogTotal else existing.totalEpisodes
                }
                // Moving a show back to the watchlist must never erase what was already watched.
                WatchStatus.PLAN_TO_WATCH -> if (
                    TrackingRules.hasTvProgress(existing, tvProgressDao.getProgressForMediaDirect(id))
                ) {
                    existing.watchedEpisodes
                } else {
                    val baseSeasons = fetchBaseSeasons(existing, apiKey).sortedBy { it.seasonNumber }
                    val entities = mutableListOf<TvProgressEntity>()
                    baseSeasons.forEach { s ->
                        entities.add(TvProgressEntity(id, s.seasonNumber, 0, "PLAN_TO_WATCH", now))
                        for (ep in 1..s.episodeCount) {
                            entities.add(TvProgressEntity(id, s.seasonNumber, ep, "UNWATCHED", now))
                        }
                    }
                    if (entities.isNotEmpty()) {
                        tvProgressDao.insertAll(entities)
                        progressToUpload.addAll(entities)
                    }
                    0
                }
                else -> existing.watchedEpisodes
            }
        } else {
            when (status) {
                WatchStatus.COMPLETED -> existing.totalEpisodes
                WatchStatus.PLAN_TO_WATCH -> 0
                else -> existing.watchedEpisodes
            }
        }

        val updated = existing.copy(
            status = status.name,
            watchedEpisodes = newEpisodes,
            totalEpisodes = maxOf(existing.totalEpisodes, newEpisodes),
            lastWatchedDate = now
        ).let { com.example.util.CompletionDate.apply(existing, it, System.currentTimeMillis()) }
        mediaDao.insertOrUpdate(updated)
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.uploadTrackedMedia(uid, updated)
            if (progressToUpload.isNotEmpty()) {
                firestoreSyncManager?.uploadTvProgressList(uid, progressToUpload)
            }
        }
    }

    /** Returns false when the next episode has not aired yet, and nothing was changed. */
    suspend fun incrementEpisode(id: String, apiKey: String = ""): Boolean = withContext(Dispatchers.IO) {
        val existing = mediaDao.getMediaByIdDirect(id) ?: return@withContext true
        if (existing.getMediaTypeEnum() == MediaType.TV_SHOW) {
            val now = System.currentTimeMillis()
            val baseSeasons = fetchBaseSeasons(existing, apiKey).sortedBy { it.seasonNumber }
            val progressList = tvProgressDao.getProgressForMediaDirect(id)
            val progressMap = progressList.associate { "${it.seasonNumber}_${it.episodeNumber}" to it.status }
            val watchedSet = resolveEffectiveWatchedEpisodesSet(existing, baseSeasons, progressList).toMutableSet()

            // Find the first unwatched (season, episode) in sequential order
            var nextTarget: Pair<Int, Int>? = null
            for (season in baseSeasons) {
                for (ep in 1..season.episodeCount) {
                    val key = season.seasonNumber to ep
                    if (key !in watchedSet) {
                        nextTarget = key
                        break
                    }
                }
                if (nextTarget != null) break
            }

            if (nextTarget != null) {
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(now))
                val nextAirDate = getEpisodesForSeason(existing, nextTarget.first, apiKey)
                    .firstOrNull { it.episodeNumber == nextTarget.second }?.airDate.orEmpty()
                if (!SeasonProgressRules.hasAired(nextAirDate, today)) return@withContext false
                watchedSet.add(nextTarget)
            }

            val entitiesToSave = buildSyncedTvProgressEntities(id, baseSeasons, watchedSet, progressMap, now)
            if (entitiesToSave.isNotEmpty()) {
                tvProgressDao.insertAll(entitiesToSave)
            }

            val catalogTotal = baseSeasons.sumOf { it.episodeCount }
            val effectiveTotal = if (catalogTotal > 0) catalogTotal else knownTotalEpisodes(existing)
            val nextEpisodeCount = if (catalogTotal > 0) {
                watchedSet.size
            } else {
                (existing.watchedEpisodes + 1).let { if (effectiveTotal > 0) it.coerceAtMost(effectiveTotal) else it }
            }

            val newStatus = if (nextEpisodeCount >= effectiveTotal && effectiveTotal > 0) {
                WatchStatus.COMPLETED.name
            } else {
                WatchStatus.WATCHING.name
            }
            val updated = existing.copy(
                watchedEpisodes = nextEpisodeCount,
                totalEpisodes = if (catalogTotal > 0) catalogTotal else existing.totalEpisodes,
                totalSeasons = maxOf(existing.totalSeasons, baseSeasons.size),
                status = newStatus,
                lastWatchedDate = now
            ).let { com.example.util.CompletionDate.apply(existing, it, System.currentTimeMillis()) }
            mediaDao.insertOrUpdate(updated)
            val uid = currentAuthenticatedUserId()
            if (!uid.isNullOrBlank()) {
                firestoreSyncManager?.uploadTrackedMedia(uid, updated)
                if (entitiesToSave.isNotEmpty()) {
                    firestoreSyncManager?.uploadTvProgressList(uid, entitiesToSave)
                }
            }
        }
        true
    }

    suspend fun updateWatchedEpisodes(id: String, episodes: Int, apiKey: String = "") = withContext(Dispatchers.IO) {
        val existing = mediaDao.getMediaByIdDirect(id) ?: return@withContext
        val now = System.currentTimeMillis()
        if (existing.getMediaTypeEnum() == MediaType.TV_SHOW) {
            val baseSeasons = fetchBaseSeasons(existing, apiKey).sortedBy { it.seasonNumber }
            val catalogTotal = baseSeasons.sumOf { it.episodeCount }
            val effectiveTotal = if (catalogTotal > 0) catalogTotal else knownTotalEpisodes(existing)
            val safeEpisodes = if (effectiveTotal > 0) episodes.coerceIn(0, effectiveTotal) else episodes.coerceAtLeast(0)

            val progressList = tvProgressDao.getProgressForMediaDirect(id)
            val progressMap = progressList.associate { "${it.seasonNumber}_${it.episodeNumber}" to it.status }
            val currentOrderedWatched = resolveEffectiveWatchedEpisodesSet(existing, baseSeasons, progressList).toMutableList()

            if (safeEpisodes < currentOrderedWatched.size) {
                // Undo / step backward from the latest watched episodes
                val toRemove = currentOrderedWatched.size - safeEpisodes
                repeat(toRemove) {
                    if (currentOrderedWatched.isNotEmpty()) {
                        currentOrderedWatched.removeAt(currentOrderedWatched.lastIndex)
                    }
                }
            } else if (safeEpisodes > currentOrderedWatched.size) {
                var toAdd = safeEpisodes - currentOrderedWatched.size
                val existingSet = currentOrderedWatched.toHashSet()
                for (season in baseSeasons) {
                    for (ep in 1..season.episodeCount) {
                        if (toAdd <= 0) break
                        val key = season.seasonNumber to ep
                        if (key !in existingSet) {
                            currentOrderedWatched.add(key)
                            existingSet.add(key)
                            toAdd--
                        }
                    }
                    if (toAdd <= 0) break
                }
            }

            val updatedWatchedSet = currentOrderedWatched.toSet()
            val entitiesToSave = buildSyncedTvProgressEntities(id, baseSeasons, updatedWatchedSet, progressMap, now)
            if (entitiesToSave.isNotEmpty()) {
                tvProgressDao.insertAll(entitiesToSave)
            }

            val newStatus = when {
                safeEpisodes >= effectiveTotal && effectiveTotal > 0 -> WatchStatus.COMPLETED.name
                safeEpisodes > 0 -> WatchStatus.WATCHING.name
                existing.status == WatchStatus.WATCHING.name || existing.status == WatchStatus.COMPLETED.name -> WatchStatus.NONE.name
                else -> existing.status
            }
            val updated = existing.copy(
                watchedEpisodes = safeEpisodes,
                totalEpisodes = if (catalogTotal > 0) catalogTotal else existing.totalEpisodes,
                totalSeasons = maxOf(existing.totalSeasons, baseSeasons.size),
                status = newStatus,
                lastWatchedDate = now
            ).let { com.example.util.CompletionDate.apply(existing, it, System.currentTimeMillis()) }
            mediaDao.insertOrUpdate(updated)
            val uid = currentAuthenticatedUserId()
            if (!uid.isNullOrBlank()) {
                firestoreSyncManager?.uploadTrackedMedia(uid, updated)
                if (entitiesToSave.isNotEmpty()) {
                    firestoreSyncManager?.uploadTvProgressList(uid, entitiesToSave)
                }
            }
        } else {
            val safeEpisodes = episodes.coerceIn(0, existing.totalEpisodes)
            val newStatus = if (safeEpisodes >= existing.totalEpisodes && existing.totalEpisodes > 0) {
                WatchStatus.COMPLETED.name
            } else if (safeEpisodes > 0) {
                WatchStatus.WATCHING.name
            } else {
                existing.status
            }
            val updated = existing.copy(
                watchedEpisodes = safeEpisodes,
                status = newStatus,
                lastWatchedDate = now
            ).let { com.example.util.CompletionDate.apply(existing, it, System.currentTimeMillis()) }
            mediaDao.insertOrUpdate(updated)
            val uid = currentAuthenticatedUserId()
            if (!uid.isNullOrBlank()) {
                firestoreSyncManager?.uploadTrackedMedia(uid, updated)
            }
        }
    }

    suspend fun updateRatingAndReview(id: String, rating: Float, review: String) = withContext(Dispatchers.IO) {
        val existing = mediaDao.getMediaByIdDirect(id) ?: return@withContext
        val updated = existing.copy(
            userRating = rating,
            userReview = review,
            lastWatchedDate = System.currentTimeMillis()
        )
        mediaDao.insertOrUpdate(updated)
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.uploadTrackedMedia(uid, updated)
        }
    }

    suspend fun toggleFavorite(id: String, current: Boolean) = withContext(Dispatchers.IO) {
        val existing = mediaDao.getMediaByIdDirect(id) ?: return@withContext
        val updated = existing.copy(
            isFavorite = !current,
            lastWatchedDate = System.currentTimeMillis()
        )
        mediaDao.insertOrUpdate(updated)
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.uploadTrackedMedia(uid, updated)
        }
    }

    /**
     * A title ticked as enjoyed, or unticked. A movie someone enjoyed is a movie they have seen, so it
     * becomes Completed, without today's date. A series stays without a status: enjoying it doesn't mean
     * every episode was watched. A status the title already has is never changed.
     */
    suspend fun setEnjoyed(id: String, enjoyed: Boolean) = withContext(Dispatchers.IO) {
        val existing = mediaDao.getMediaByIdDirect(id) ?: return@withContext
        val updated = com.example.util.EnjoyedTitle.apply(existing, enjoyed).copy(lastWatchedDate = System.currentTimeMillis())
        mediaDao.insertOrUpdate(updated)
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.uploadTrackedMedia(uid, updated)
        }
    }

    /** Returns true when the person was added, false when removed. */
    suspend fun toggleFavoritePerson(person: FavoritePersonEntity): Boolean = withContext(Dispatchers.IO) {
        val allExisting = favoritePersonDao.getAllFavoritePeopleList()
        val matching = allExisting.filter {
            it.id == person.id ||
                (person.personId > 0L && it.personId == person.personId) ||
                it.name.equals(person.name, ignoreCase = true)
        }
        val uid = currentAuthenticatedUserId()
        if (matching.isNotEmpty()) {
            matching.forEach { match ->
                favoritePersonDao.deleteById(match.id)
                if (!uid.isNullOrBlank()) {
                    firestoreSyncManager?.deleteFavoritePerson(uid, match.id)
                }
            }
        } else {
            favoritePersonDao.insert(person)
            if (!uid.isNullOrBlank()) {
                firestoreSyncManager?.uploadFavoritePerson(uid, person)
            }
        }
        matching.isEmpty()
    }

    suspend fun updateCustomWatchlist(id: String, watchlist: String?) = withContext(Dispatchers.IO) {
        val existing = mediaDao.getMediaByIdDirect(id) ?: return@withContext
        val updated = existing.copy(
            customWatchlist = watchlist,
            lastWatchedDate = System.currentTimeMillis()
        )
        mediaDao.insertOrUpdate(updated)
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.uploadTrackedMedia(uid, updated)
        }
    }

    suspend fun ensureMediaCached(item: MediaEntity) = withContext(Dispatchers.IO) {
        val existing = mediaDao.getMediaByIdDirect(item.id)
        if (existing == null) {
            mediaDao.insertAll(listOf(item))
        } else {
            val merged = OfflineCachePolicy.mergeCatalogMetadataPreservingUserTracking(existing, item)
            if (merged != existing) {
                mediaDao.update(merged)
            }
        }
    }

    suspend fun hydrateWatchlistItemForOffline(
        mediaId: String,
        apiKey: String,
        regionCode: String
    ) = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext
        if (!mediaId.startsWith("tmdb_m_") && !mediaId.startsWith("tmdb_tv_")) return@withContext
        runCatching {
            fetchDetailsFromTmdb(mediaId, apiKey)
            fetchLiveWatchProviders(mediaId, regionCode, apiKey)
            val refreshed = mediaDao.getMediaByIdDirect(mediaId)
            if (refreshed != null && refreshed.getMediaTypeEnum() == MediaType.TV_SHOW) {
                getSeasonsForTvShow(refreshed, apiKey)
                getEpisodesForSeason(refreshed, 1, apiKey)
            }
        }
    }

    suspend fun toggleWatchlistForEntity(item: MediaEntity) = withContext(Dispatchers.IO) {
        val existing = mediaDao.getMediaByIdDirect(item.id)
        if (existing == null) {
            val added = item.copy(
                status = WatchStatus.PLAN_TO_WATCH.name,
                lastWatchedDate = System.currentTimeMillis()
            )
            mediaDao.insertOrUpdate(added)
            val uid = currentAuthenticatedUserId()
            if (!uid.isNullOrBlank()) {
                firestoreSyncManager?.uploadTrackedMedia(uid, added)
            }
        } else {
            val enriched = OfflineCachePolicy.mergeCatalogMetadataPreservingUserTracking(existing, item)
            if (enriched != existing) {
                mediaDao.update(enriched)
            }
            val currentStatus = enriched.getWatchStatusEnum()
            val nextStatus = if (currentStatus == WatchStatus.NONE) {
                TrackingRules.statusWhenReAdded(enriched)
            } else {
                WatchStatus.NONE
            }
            updateStatus(enriched.id, nextStatus)
        }
    }

    suspend fun saveMedia(item: MediaEntity) = withContext(Dispatchers.IO) {
        mediaDao.insertOrUpdate(item)
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.uploadTrackedMedia(uid, item)
        }
    }

    suspend fun deleteMedia(id: String) = withContext(Dispatchers.IO) {
        mediaDao.deleteById(id)
        tvProgressDao.deleteAllForMedia(id)
        tvEpisodeCacheDao?.deleteForMedia(id)
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            firestoreSyncManager?.deleteTrackedMedia(uid, id)
        }
    }

    /** A title and its episode ticks as they were, so a change can be undone. */
    data class UndoSnapshot(val id: String, val media: MediaEntity?, val progress: List<TvProgressEntity>)

    suspend fun snapshotForUndo(id: String): UndoSnapshot = withContext(Dispatchers.IO) {
        UndoSnapshot(id, mediaDao.getMediaByIdDirect(id), tvProgressDao.getProgressForMediaDirect(id))
    }

    /**
     * Puts a title back the way [snapshot] saw it. Every row written gets a fresh timestamp so the
     * next cloud sync keeps the restored state instead of bringing the change back.
     */
    suspend fun restoreUndoSnapshot(snapshot: UndoSnapshot) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val id = snapshot.id
        val keep = snapshot.progress.map { it.seasonNumber to it.episodeNumber }.toSet()
        // Ticks added by the change can't simply be deleted: the cloud copy would come back on sync.
        val cleared = tvProgressDao.getProgressForMediaDirect(id)
            .filter { (it.seasonNumber to it.episodeNumber) !in keep }
            .map { it.copy(status = TvWatchStatus.UNWATCHED.name, updatedAt = now) }
        val restoredProgress = snapshot.progress.map { it.copy(updatedAt = now) }
        tvProgressDao.insertAll(cleared + restoredProgress)

        val before = snapshot.media
        val wasTracked = before != null && isMediaTracked(before)
        val uid = currentAuthenticatedUserId()
        if (before == null) {
            mediaDao.deleteById(id)
        } else {
            mediaDao.insertOrUpdate(if (wasTracked) before.copy(lastWatchedDate = now) else before)
        }
        if (!uid.isNullOrBlank()) {
            if (wasTracked) {
                mediaDao.getMediaByIdDirect(id)?.let { firestoreSyncManager?.uploadTrackedMedia(uid, it) }
            } else {
                firestoreSyncManager?.deleteTrackedMedia(uid, id)
            }
            firestoreSyncManager?.uploadTvProgressList(uid, cleared + restoredProgress)
        }
    }

    fun getTvProgress(mediaId: String): Flow<List<TvProgressEntity>> = tvProgressDao.getProgressForMedia(mediaId)

    private suspend fun fetchBaseSeasons(media: MediaEntity, apiKey: String): List<SeasonItem> {
        val hasLiveKey = media.id.startsWith("tmdb_tv_") && apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY"
        val liveKeyId = "${media.id}_true"
        val cacheKey = "${media.id}_$hasLiveKey"

        baseSeasonsCache[liveKeyId]?.let { return it }
        if (!hasLiveKey) {
            baseSeasonsCache[cacheKey]?.let { return it }
        }

        val askNow = hasLiveKey && System.currentTimeMillis() - (seasonsFailedAt[media.id] ?: 0L) !in 0 until SEASONS_RETRY_MS
        val fetchedFromTmdb = if (askNow) {
            try {
                val tmdbId = media.id.removePrefix("tmdb_tv_").toLongOrNull()
                if (tmdbId != null) {
                    val tvDetails = TmdbClient.api.getTvDetails(tmdbId, apiKey)
                    tvDetails.seasons?.filter { (it.seasonNumber ?: 0) > 0 }?.takeIf { it.isNotEmpty() }?.map { s ->
                        val sNum = s.seasonNumber ?: 1
                        val poster = s.posterPath?.let { "${TmdbClient.IMAGE_BASE_URL}$it" } ?: media.posterUrl
                        SeasonItem(
                            seriesId = media.id,
                            seriesTitle = media.title,
                            seasonNumber = sNum,
                            name = s.name ?: "Season $sNum",
                            overview = s.overview.orEmpty().ifBlank { media.overview },
                            posterUrl = poster,
                            backdropUrl = media.backdropUrl,
                            // Unknown season details stay empty; nothing is filled in from the series.
                            episodeCount = (s.episodeCount ?: 0).coerceAtLeast(0),
                            releaseYear = s.airDate.orEmpty().take(4).toIntOrNull() ?: 0,
                            airDate = s.airDate.orEmpty(),
                            rating = s.voteAverage?.toFloat() ?: 0f
                        )
                    }
                } else null
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        if (!fetchedFromTmdb.isNullOrEmpty()) {
            tvEpisodeCacheDao?.insertAll(fetchedFromTmdb.map { CachedTvEpisodeEntity.fromSeason(it) })
            baseSeasonsCache[cacheKey] = fetchedFromTmdb
            seasonsFailedAt.remove(media.id)
            return fetchedFromTmdb
        }
        if (askNow) seasonsFailedAt[media.id] = System.currentTimeMillis()

        val roomCachedSeasons = runCatching {
            tvEpisodeCacheDao?.getCachedSeasons(media.id).orEmpty()
        }.getOrDefault(emptyList())
        if (roomCachedSeasons.isNotEmpty()) {
            val restored = roomCachedSeasons.map {
                it.toSeasonItem(seriesTitle = media.title, fallbackBackdropUrl = media.backdropUrl)
            }
            // Never kept as the live answer: TMDB is asked again once the connection is back.
            if (!hasLiveKey) baseSeasonsCache[cacheKey] = restored
            return restored
        }

        return SampleTvEpisodeData.getCuratedSeasons(media)
    }

    /** A show saved from a list carries 0 or 1 until its details are read: too few to call it finished. */
    private fun knownTotalEpisodes(show: MediaEntity): Int = show.totalEpisodes.takeIf { it > 1 } ?: 0

    /**
     * Saves a row for each episode that so far was only counted: ones watched offline, before the show's
     * seasons were known. Without it the next tick would count the rows alone and lose the earlier ones.
     */
    private suspend fun saveCountedEpisodes(show: MediaEntity, apiKey: String, now: Long): List<TvProgressEntity> {
        val progress = tvProgressDao.getProgressForMediaDirect(show.id)
        if (show.watchedEpisodes <= progress.count { it.episodeNumber > 0 && it.status == "WATCHED" }) return emptyList()
        val seasons = fetchBaseSeasons(show, apiKey)
        if (seasons.isEmpty()) return emptyList()
        val rows = buildSyncedTvProgressEntities(
            mediaId = show.id,
            baseSeasons = seasons,
            watchedSet = resolveEffectiveWatchedEpisodesSet(show, seasons, progress),
            progressMap = progress.associate { "${it.seasonNumber}_${it.episodeNumber}" to it.status },
            now = now
        )
        if (rows.isNotEmpty()) tvProgressDao.insertAll(rows)
        return rows
    }

    private fun resolveEffectiveWatchedEpisodesSet(
        media: MediaEntity,
        baseSeasons: List<SeasonItem>,
        progressList: List<TvProgressEntity>
    ): LinkedHashSet<Pair<Int, Int>> {
        val orderedSeasons = baseSeasons.sortedBy { it.seasonNumber }
        val progressMap = progressList.associate { "${it.seasonNumber}_${it.episodeNumber}" to it.status }
        val watchedSet = LinkedHashSet<Pair<Int, Int>>()

        for (season in orderedSeasons) {
            val seasonWholeWatched = progressMap["${season.seasonNumber}_0"] == "WATCHED"
            for (ep in 1..season.episodeCount) {
                val epStatus = progressMap["${season.seasonNumber}_$ep"]
                if (epStatus == "WATCHED" || (epStatus == null && seasonWholeWatched)) {
                    watchedSet.add(season.seasonNumber to ep)
                }
            }
        }

        if (media.watchedEpisodes > watchedSet.size) {
            var remaining = media.watchedEpisodes - watchedSet.size
            for (season in orderedSeasons) {
                for (ep in 1..season.episodeCount) {
                    if (remaining <= 0) break
                    val key = season.seasonNumber to ep
                    if (key !in watchedSet && progressMap["${season.seasonNumber}_$ep"] != "UNWATCHED") {
                        watchedSet.add(key)
                        remaining--
                    }
                }
                if (remaining <= 0) break
            }
            if (remaining > 0) {
                for (season in orderedSeasons) {
                    for (ep in 1..season.episodeCount) {
                        if (remaining <= 0) break
                        val key = season.seasonNumber to ep
                        if (key !in watchedSet) {
                            watchedSet.add(key)
                            remaining--
                        }
                    }
                    if (remaining <= 0) break
                }
            }
        }

        val sortedWatched = LinkedHashSet<Pair<Int, Int>>()
        for (season in orderedSeasons) {
            for (ep in 1..season.episodeCount) {
                val key = season.seasonNumber to ep
                if (key in watchedSet) {
                    sortedWatched.add(key)
                }
            }
        }
        return sortedWatched
    }

    private fun buildSyncedTvProgressEntities(
        mediaId: String,
        baseSeasons: List<SeasonItem>,
        watchedSet: Set<Pair<Int, Int>>,
        progressMap: Map<String, String>,
        now: Long
    ): List<TvProgressEntity> {
        val entities = mutableListOf<TvProgressEntity>()
        for (season in baseSeasons) {
            val sNum = season.seasonNumber
            var seasonWatchedCount = 0
            for (ep in 1..season.episodeCount) {
                val isWatched = (sNum to ep) in watchedSet
                if (isWatched) seasonWatchedCount++
                val existingStatus = progressMap["${sNum}_$ep"]
                if (isWatched && existingStatus != "WATCHED") {
                    entities.add(TvProgressEntity(mediaId, sNum, ep, "WATCHED", now))
                } else if (!isWatched && (existingStatus == "WATCHED" || progressMap["${sNum}_0"] == "WATCHED")) {
                    entities.add(TvProgressEntity(mediaId, sNum, ep, "UNWATCHED", now))
                }
            }

            val existingSeasonStatus = progressMap["${sNum}_0"]
            val desiredSeasonStatus = when {
                seasonWatchedCount >= season.episodeCount && season.episodeCount > 0 -> "WATCHED"
                seasonWatchedCount > 0 -> "WATCHING"
                existingSeasonStatus == "WATCHED" || existingSeasonStatus == "WATCHING" -> "UNWATCHED"
                else -> null
            }
            if (desiredSeasonStatus != null && existingSeasonStatus != desiredSeasonStatus) {
                entities.add(TvProgressEntity(mediaId, sNum, 0, desiredSeasonStatus, now))
            }
        }
        return entities
    }

    suspend fun getSeasonsForTvShow(media: MediaEntity, apiKey: String): List<SeasonItem> = withContext(Dispatchers.IO) {
        val latestMedia = mediaDao.getMediaByIdDirect(media.id) ?: media
        val baseSeasons = fetchBaseSeasons(latestMedia, apiKey)

        // Merge saved progress from Room + reconciled watchedEpisodes
        val progressList = tvProgressDao.getProgressForMediaDirect(latestMedia.id)
        val progressMap = progressList.associate { "${it.seasonNumber}_${it.episodeNumber}" to it.status }
        val watchedSet = resolveEffectiveWatchedEpisodesSet(latestMedia, baseSeasons, progressList)

        baseSeasons.map { season ->
            val seasonStatusStr = progressMap["${season.seasonNumber}_0"]
            val seasonStatus = when (seasonStatusStr) {
                "WATCHED" -> TvWatchStatus.WATCHED
                "WATCHING" -> TvWatchStatus.WATCHING
                "PLAN_TO_WATCH" -> TvWatchStatus.PLAN_TO_WATCH
                else -> TvWatchStatus.UNWATCHED
            }

            val watchedEpsCount = (1..season.episodeCount).count { epNum ->
                (season.seasonNumber to epNum) in watchedSet
            }

            val effectiveStatus =
                SeasonProgressRules.seasonStatus(seasonStatus, watchedEpsCount, season.episodeCount)

            season.copy(
                watchStatus = effectiveStatus,
                watchedEpisodesCount = watchedEpsCount
            )
        }
    }

    suspend fun getEpisodesForSeason(media: MediaEntity, seasonNumber: Int, apiKey: String): List<EpisodeItem> = withContext(Dispatchers.IO) {
        val latestMedia = mediaDao.getMediaByIdDirect(media.id) ?: media
        val fetchedFromTmdb = if (latestMedia.id.startsWith("tmdb_tv_") && apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY") {
            try {
                val tmdbId = latestMedia.id.removePrefix("tmdb_tv_").toLongOrNull()
                if (tmdbId != null) {
                    val seasonDetail = TmdbClient.api.getSeasonDetails(tmdbId, seasonNumber, apiKey)
                    if (seasonDetail.episodes.isNotEmpty()) {
                        seasonDetail.episodes.map { ep ->
                            val still = ep.stillPath?.let { "https://image.tmdb.org/t/p/w780$it" } ?: latestMedia.backdropUrl
                            EpisodeItem(
                                id = "${latestMedia.id}_s${seasonNumber}_e${ep.episodeNumber}",
                                seriesId = latestMedia.id,
                                seriesTitle = latestMedia.title,
                                seasonNumber = seasonNumber,
                                episodeNumber = ep.episodeNumber,
                                title = ep.name ?: "Episode ${ep.episodeNumber}",
                                overview = ep.overview.orEmpty(),
                                stillUrl = still,
                                airDate = ep.airDate ?: "",
                                runtimeMinutes = ep.runtime ?: 0,
                                rating = ep.voteAverage?.toFloat() ?: 0f,
                                director = latestMedia.directorOrCreator,
                                writer = latestMedia.directorOrCreator
                            )
                        }
                    } else null
                } else null
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        val baseEpisodes = if (!fetchedFromTmdb.isNullOrEmpty()) {
            tvEpisodeCacheDao?.insertAll(fetchedFromTmdb.map { CachedTvEpisodeEntity.fromEpisode(it) })
            fetchedFromTmdb
        } else {
            val cachedRoomEpisodes = runCatching {
                tvEpisodeCacheDao?.getCachedEpisodes(latestMedia.id, seasonNumber).orEmpty()
            }.getOrDefault(emptyList())
            if (cachedRoomEpisodes.isNotEmpty()) {
                cachedRoomEpisodes.map {
                    it.toEpisodeItem(
                        seriesTitle = latestMedia.title,
                        director = latestMedia.directorOrCreator,
                        writer = latestMedia.directorOrCreator
                    )
                }
            } else {
                // The season's real size may be known while its episodes are not. One that hasn't started yet
                // keeps its own date, so it can't be ticked as watched.
                val season = fetchBaseSeasons(latestMedia, apiKey).firstOrNull { it.seasonNumber == seasonNumber }
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())
                val startsOn = season?.airDate.orEmpty().takeUnless { SeasonProgressRules.hasAired(it, today) }.orEmpty()
                SampleTvEpisodeData.getCuratedEpisodes(latestMedia, seasonNumber, season?.episodeCount ?: 0)
                    .map { if (it.airDate.isBlank()) it.copy(airDate = startsOn) else it }
            }
        }

        // Merge saved progress + reconciled watchedEpisodes
        val progressList = tvProgressDao.getProgressForMediaDirect(latestMedia.id)
        val progressMap = progressList.associate { "${it.seasonNumber}_${it.episodeNumber}" to it.status }
        val baseSeasons = fetchBaseSeasons(latestMedia, apiKey)
        val watchedSet = resolveEffectiveWatchedEpisodesSet(latestMedia, baseSeasons, progressList)

        baseEpisodes.map { episode ->
            val epStatusStr = progressMap["${seasonNumber}_${episode.episodeNumber}"]
            val status = when {
                (seasonNumber to episode.episodeNumber) in watchedSet -> TvWatchStatus.WATCHED
                epStatusStr == "WATCHING" -> TvWatchStatus.WATCHING
                epStatusStr == "PLAN_TO_WATCH" -> TvWatchStatus.PLAN_TO_WATCH
                else -> TvWatchStatus.UNWATCHED
            }
            episode.copy(watchStatus = status)
        }
    }

    suspend fun setSeasonWatchStatus(
        media: MediaEntity,
        seasonNumber: Int,
        status: TvWatchStatus,
        apiKey: String = ""
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val before = mediaDao.getMediaByIdDirect(media.id) ?: media
        val counted = saveCountedEpisodes(before, apiKey, now)
        val episodes = getEpisodesForSeason(media, seasonNumber, apiKey)
        // "Watched" covers only what has aired.
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(now))
        val aired = episodes.filter { SeasonProgressRules.hasAired(it.airDate, today) }
        if (status == TvWatchStatus.WATCHED && episodes.isNotEmpty() && aired.isEmpty()) return@withContext false

        val storedSeasonStatus =
            if (status == TvWatchStatus.WATCHED && aired.size < episodes.size) TvWatchStatus.WATCHING else status
        val seasonProgress = TvProgressEntity(
            mediaId = media.id,
            seasonNumber = seasonNumber,
            episodeNumber = 0,
            status = storedSeasonStatus.name,
            updatedAt = now
        )
        // Episodes already ticked keep the date they were watched on.
        val alreadyWatched = tvProgressDao.getProgressForMediaDirect(media.id)
            .filter { it.seasonNumber == seasonNumber && it.episodeNumber > 0 && it.status == "WATCHED" }
            .map { it.episodeNumber }
            .toSet()
        tvProgressDao.insertOrUpdate(seasonProgress)

        val epEntities = when (status) {
            TvWatchStatus.WATCHED -> aired.filter { it.episodeNumber !in alreadyWatched }.map {
                TvProgressEntity(media.id, seasonNumber, it.episodeNumber, "WATCHED", now)
            }
            TvWatchStatus.UNWATCHED -> episodes.map {
                TvProgressEntity(media.id, seasonNumber, it.episodeNumber, "UNWATCHED", now)
            }
            else -> emptyList()
        }
        if (epEntities.isNotEmpty()) {
            tvProgressDao.insertAll(epEntities)
        }

        // Recalculate total watched episodes across the entire series
        val allProgress = tvProgressDao.getProgressForMediaDirect(media.id)
        val watchedCount = allProgress.count { it.episodeNumber > 0 && it.status == "WATCHED" }
        mediaDao.updateWatchedEpisodes(media.id, watchedCount, now)

        val cleared = status == TvWatchStatus.UNWATCHED
        val newMediaStatus = if (watchedCount >= media.totalEpisodes && media.totalEpisodes > 0) {
            WatchStatus.COMPLETED
        } else if (cleared && (before.getWatchStatusEnum() == WatchStatus.ON_HOLD ||
                before.getWatchStatusEnum() == WatchStatus.DROPPED)
        ) {
            before.getWatchStatusEnum()
        } else if (watchedCount > 0 || status == TvWatchStatus.WATCHING) {
            WatchStatus.WATCHING
        } else if (status == TvWatchStatus.PLAN_TO_WATCH) {
            WatchStatus.PLAN_TO_WATCH
        } else {
            statusWithNothingWatched(before, cleared)
        }
        rememberEarlierStatus(before, watchedCount)
        mediaDao.updateStatus(media.id, newMediaStatus.name, now)

        // Upload to Firestore if logged in
        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            mediaDao.getMediaByIdDirect(media.id)?.let {
                firestoreSyncManager?.uploadTrackedMedia(uid, it)
            }
            firestoreSyncManager?.uploadTvProgressList(uid, counted + seasonProgress + epEntities)
        }
        true
    }

    suspend fun setEpisodeWatchStatus(media: MediaEntity, seasonNumber: Int, episodeNumber: Int, status: TvWatchStatus) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val before = mediaDao.getMediaByIdDirect(media.id) ?: media
        val counted = saveCountedEpisodes(before, "", now)
        val epProgress = TvProgressEntity(
            mediaId = media.id,
            seasonNumber = seasonNumber,
            episodeNumber = episodeNumber,
            status = status.name,
            updatedAt = now
        )
        tvProgressDao.insertOrUpdate(epProgress)

        // Check if all episodes in this season are watched
        val episodes = getEpisodesForSeason(media, seasonNumber, "")
        val allProgress = tvProgressDao.getProgressForMediaDirect(media.id)
        val progressMap = allProgress.associate { "${it.seasonNumber}_${it.episodeNumber}" to it.status }

        val allInSeasonWatched = episodes.isNotEmpty() && episodes.all { ep ->
            if (ep.episodeNumber == episodeNumber) status == TvWatchStatus.WATCHED
            else progressMap["${seasonNumber}_${ep.episodeNumber}"] == "WATCHED"
        }

        val updatedSeasonProgress = if (allInSeasonWatched) {
            TvProgressEntity(media.id, seasonNumber, 0, "WATCHED", now).also {
                tvProgressDao.insertOrUpdate(it)
            }
        } else if (status == TvWatchStatus.WATCHING) {
            TvProgressEntity(media.id, seasonNumber, 0, "WATCHING", now).also {
                tvProgressDao.insertOrUpdate(it)
            }
        } else {
            null
        }

        // Recalculate total watched episodes
        val updatedProgress = tvProgressDao.getProgressForMediaDirect(media.id)
        val watchedCount = updatedProgress.count { it.episodeNumber > 0 && it.status == "WATCHED" }
        mediaDao.updateWatchedEpisodes(media.id, watchedCount, now)

        val newMediaStatus = if (watchedCount >= media.totalEpisodes && media.totalEpisodes > 0) {
            WatchStatus.COMPLETED
        } else if (watchedCount > 0 || status == TvWatchStatus.WATCHING) {
            WatchStatus.WATCHING
        } else {
            statusWithNothingWatched(before, status == TvWatchStatus.UNWATCHED)
        }
        rememberEarlierStatus(before, watchedCount)
        mediaDao.updateStatus(media.id, newMediaStatus.name, now)

        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            mediaDao.getMediaByIdDirect(media.id)?.let {
                firestoreSyncManager?.uploadTrackedMedia(uid, it)
            }
            val progressBatch = counted + listOfNotNull(epProgress, updatedSeasonProgress)
            firestoreSyncManager?.uploadTvProgressList(uid, progressBatch)
        }
    }

    /**
     * Ticks every aired episode from the start of the show up to [seasonNumber] x [episodeNumber],
     * for people catching up on a show they have partly seen. Returns how many were newly ticked.
     */
    suspend fun markEpisodesWatchedUpTo(
        media: MediaEntity,
        seasonNumber: Int,
        episodeNumber: Int,
        apiKey: String
    ): Int = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val before = mediaDao.getMediaByIdDirect(media.id) ?: media
        val counted = saveCountedEpisodes(before, apiKey, now)
        val seasonSizes = fetchBaseSeasons(before, apiKey)
            .filter { it.seasonNumber in 1..seasonNumber }
            .associate { it.seasonNumber to it.episodeCount }
        val episodesBySeason = (seasonSizes.keys + seasonNumber).associateWith { season ->
            val known = seasonSizes[season] ?: 0
            getEpisodesForSeason(before, season, apiKey)
                // Seasons with a known size never get episodes beyond it.
                .filter { known <= 0 || it.episodeNumber <= known || (season == seasonNumber && it.episodeNumber == episodeNumber) }
                .map { SeasonProgressRules.EpisodeRef(it.episodeNumber, it.airDate) }
        }
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(now))
        val targets = SeasonProgressRules.episodesUpTo(episodesBySeason, seasonNumber, episodeNumber, today)

        val existing = tvProgressDao.getProgressForMediaDirect(media.id)
        val alreadyWatched = existing
            .filter { it.episodeNumber > 0 && it.status == TvWatchStatus.WATCHED.name }
            .map { it.seasonNumber to it.episodeNumber }
            .toSet()
        val newRows = targets.filter { it !in alreadyWatched }.map { (s, e) ->
            TvProgressEntity(media.id, s, e, TvWatchStatus.WATCHED.name, now)
        }
        if (newRows.isEmpty()) return@withContext 0
        tvProgressDao.insertAll(newRows)

        val watchedNow = alreadyWatched + newRows.map { it.seasonNumber to it.episodeNumber }
        val seasonRows = newRows.map { it.seasonNumber }.distinct().map { season ->
            val all = episodesBySeason[season].orEmpty().map { it.episodeNumber }.filter { it > 0 }
            val complete = all.isNotEmpty() && all.all { (season to it) in watchedNow }
            TvProgressEntity(
                media.id, season, 0,
                if (complete) TvWatchStatus.WATCHED.name else TvWatchStatus.WATCHING.name,
                now
            )
        }
        tvProgressDao.insertAll(seasonRows)

        val watchedCount = tvProgressDao.getProgressForMediaDirect(media.id)
            .count { it.episodeNumber > 0 && it.status == TvWatchStatus.WATCHED.name }
        mediaDao.updateWatchedEpisodes(media.id, watchedCount, now)
        val newStatus = if (before.totalEpisodes > 0 && watchedCount >= before.totalEpisodes) {
            WatchStatus.COMPLETED
        } else {
            WatchStatus.WATCHING
        }
        rememberEarlierStatus(before, watchedCount)
        mediaDao.updateStatus(media.id, newStatus.name, now)

        val uid = currentAuthenticatedUserId()
        if (!uid.isNullOrBlank()) {
            mediaDao.getMediaByIdDirect(media.id)?.let { firestoreSyncManager?.uploadTrackedMedia(uid, it) }
            firestoreSyncManager?.uploadTvProgressList(uid, counted + newRows + seasonRows)
        }
        newRows.size
    }

    /** Notes the status a show had when its first episode was ticked. */
    private fun rememberEarlierStatus(before: MediaEntity, watchedNow: Int) {
        if (before.watchedEpisodes == 0 && watchedNow > 0) {
            earlierStatusStore?.remember(before.id, before.getWatchStatusEnum())
        }
    }

    private fun statusWithNothingWatched(before: MediaEntity, cleared: Boolean): WatchStatus {
        val current = before.getWatchStatusEnum()
        // Only undo progress that was really there.
        if (!cleared || before.watchedEpisodes == 0) return current
        return SeasonProgressRules.statusAfterClearing(current, earlierStatusStore?.take(before.id))
    }

    /** Trailers already looked up for title pages, so going back to a page doesn't ask again. */
    private val titleTrailers = java.util.concurrent.ConcurrentHashMap<String, TmdbVideoDto>()

    /** The trailer (or teaser) to play from a title's page, or null when it has none. */
    suspend fun fetchTitleTrailer(
        mediaId: String,
        apiKey: String,
        language: String?,
        originalLanguage: String?
    ): TmdbVideoDto? = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext null
        val cacheKey = "$mediaId|$language"
        titleTrailers[cacheKey]?.let { return@withContext it }
        try {
            val include = com.example.util.TrailerPick.languagesToAsk(language, originalLanguage)
            val ask = include.substringBefore(',')
            val videos = when {
                mediaId.startsWith("tmdb_m_") -> mediaId.removePrefix("tmdb_m_").toLongOrNull()
                    ?.let { TmdbClient.api.getMovieVideos(it, apiKey, language = ask, includeVideoLanguage = include) }
                mediaId.startsWith("tmdb_tv_") -> mediaId.removePrefix("tmdb_tv_").toLongOrNull()
                    ?.let { TmdbClient.api.getTvVideos(it, apiKey, language = ask, includeVideoLanguage = include) }
                else -> null
            } ?: return@withContext null
            com.example.util.TrailerPick.ranked(videos.results, language, originalLanguage)
                .take(3)
                .firstOrNull { TmdbClient.isYouTubeVideoPlayable(it.key) }
                ?.also { titleTrailers[cacheKey] = it }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun normalizeTrailerTitle(title: String): String {
        return title.lowercase()
            .replace(Regex("[^a-z0-9]"), "")
            .trim()
    }

    suspend fun fetchTrailers(apiKey: String, region: String = "US", language: String = "en"): List<TrailerItem> = withContext(Dispatchers.IO) {
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStartMillis = todayCal.timeInMillis
        val sixtyDaysAgoMillis = todayStartMillis - (60L * 24 * 60 * 60 * 1000)
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val todayStr = dateFormat.format(todayCal.time)
        val sixtyDaysAgoStr = dateFormat.format(java.util.Date(sixtyDaysAgoMillis))

        val initialFallbackList = SampleTrailerData.sampleTrailers
            .filter {
                it.isWithinRelevanceWindow() &&
                !it.title.lowercase().contains("panchayat") &&
                it.title.lowercase().trim() != "rrr"
            }
            .distinctBy { normalizeTrailerTitle(it.title) to it.mediaType }

        val comparator = compareByDescending<TrailerItem> {
            var score = 0
            if (it.originCountry.equals(region, ignoreCase = true)) score += 4
            if (!language.equals("all", ignoreCase = true) && it.language.equals(language, ignoreCase = true)) score += 2
            if (it.videoType.equals("Trailer", ignoreCase = true)) score += 2
            score
        }.thenByDescending { it.releaseDate }
            .thenByDescending { it.communityRating }

        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") {
            return@withContext initialFallbackList.sortedWith(comparator)
        }

        try {
            val safeLang = if (language.equals("all", ignoreCase = true)) null else language
            val safeRegion = if (region.equals("AUTO", ignoreCase = true) || region.equals("GLOBAL", ignoreCase = true)) {
                null
            } else {
                region.uppercase()
            }

            data class CandidateSource(
                val dto: TmdbMediaDto,
                val isMovie: Boolean,
                val fallbackUpcoming: Boolean
            )

            data class TrailerCandidatePools(
                val nowPlayingRegion: List<TmdbMediaDto>,
                val upcomingRegion: List<TmdbMediaDto>,
                val discoverUpcomingMovies: List<TmdbMediaDto>,
                val nowPlayingGlobal: List<TmdbMediaDto>,
                val upcomingGlobal: List<TmdbMediaDto>,
                val onTheAirTv: List<TmdbMediaDto>,
                val airingTodayTv: List<TmdbMediaDto>,
                val discoverUpcomingTv: List<TmdbMediaDto>,
                val regionalMovies: List<TmdbMediaDto>,
                val regionalTv: List<TmdbMediaDto>
            )

            // Fetch rich candidate lists across Now Playing, Upcoming Movies, On-The-Air & Upcoming TV Series concurrently
            val pools = coroutineScope {
                val npRegDef = async {
                    val p1 = runCatching { TmdbClient.api.getNowPlayingMovies(apiKey, region = safeRegion, language = safeLang, page = 1).results }.getOrDefault(emptyList())
                    val p2 = runCatching { TmdbClient.api.getNowPlayingMovies(apiKey, region = safeRegion, language = safeLang, page = 2).results }.getOrDefault(emptyList())
                    p1 + p2
                }
                val upRegDef = async {
                    val p1 = runCatching { TmdbClient.api.getUpcomingMovies(apiKey, region = safeRegion, language = safeLang, page = 1).results }.getOrDefault(emptyList())
                    val p2 = runCatching { TmdbClient.api.getUpcomingMovies(apiKey, region = safeRegion, language = safeLang, page = 2).results }.getOrDefault(emptyList())
                    p1 + p2
                }
                val discUpMovDef = async {
                    runCatching {
                        TmdbClient.api.discoverMovies(
                            apiKey = apiKey,
                            language = safeLang,
                            region = safeRegion,
                            primaryReleaseDateGte = todayStr,
                            sortBy = "popularity.desc",
                            page = 1
                        ).results
                    }.getOrDefault(emptyList())
                }
                val npGlobDef = async {
                    if (safeRegion != null) {
                        runCatching { TmdbClient.api.getNowPlayingMovies(apiKey, region = null, language = safeLang, page = 1).results }.getOrDefault(emptyList())
                    } else emptyList()
                }
                val upGlobDef = async {
                    if (safeRegion != null) {
                        runCatching { TmdbClient.api.getUpcomingMovies(apiKey, region = null, language = safeLang, page = 1).results }.getOrDefault(emptyList())
                    } else emptyList()
                }
                val onAirDef = async {
                    val p1 = runCatching { TmdbClient.api.getOnTheAirTv(apiKey, language = safeLang, page = 1).results }.getOrDefault(emptyList())
                    val p2 = runCatching { TmdbClient.api.getOnTheAirTv(apiKey, language = safeLang, page = 2).results }.getOrDefault(emptyList())
                    p1 + p2
                }
                val airingDef = async {
                    runCatching { TmdbClient.api.getAiringTodayTv(apiKey, language = safeLang, page = 1).results }.getOrDefault(emptyList())
                }
                val discUpTvDef = async {
                    runCatching {
                        TmdbClient.api.discoverTv(
                            apiKey = apiKey,
                            language = safeLang,
                            firstAirDateGte = todayStr,
                            sortBy = "popularity.desc",
                            page = 1
                        ).results
                    }.getOrDefault(emptyList())
                }
                val regMovDef = async {
                    if (safeRegion != null && safeRegion != "US") {
                        runCatching {
                            TmdbClient.api.discoverMovies(
                                apiKey = apiKey,
                                language = safeLang,
                                withOriginCountry = safeRegion,
                                withLanguage = safeLang,
                                primaryReleaseDateGte = sixtyDaysAgoStr,
                                sortBy = "popularity.desc",
                                page = 1
                            ).results
                        }.getOrDefault(emptyList())
                    } else emptyList()
                }
                val regTvDef = async {
                    if (safeRegion != null && safeRegion != "US") {
                        runCatching {
                            TmdbClient.api.discoverTv(
                                apiKey = apiKey,
                                language = safeLang,
                                withOriginCountry = safeRegion,
                                withLanguage = safeLang,
                                airDateGte = sixtyDaysAgoStr,
                                airDateLte = todayStr,
                                voteCountGte = 3,
                                sortBy = "popularity.desc",
                                page = 1
                            ).results
                        }.getOrDefault(emptyList())
                    } else emptyList()
                }

                // Only series that are really new, or on a new season, are shown as fresh trailers.
                suspend fun onlyNewSeries(dtos: List<TmdbMediaDto>): List<TmdbMediaDto> {
                    if (dtos.isEmpty()) return dtos
                    val entities = dtos.map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
                    val keep = keepNewSeries(apiKey, entities, limit = 30).map { it.id }.toSet()
                    return dtos.filter { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")).id in keep }
                }

                TrailerCandidatePools(
                    nowPlayingRegion = npRegDef.await(),
                    upcomingRegion = upRegDef.await(),
                    discoverUpcomingMovies = discUpMovDef.await(),
                    nowPlayingGlobal = npGlobDef.await(),
                    upcomingGlobal = upGlobDef.await(),
                    onTheAirTv = onlyNewSeries(onAirDef.await()),
                    airingTodayTv = onlyNewSeries(airingDef.await()),
                    discoverUpcomingTv = discUpTvDef.await(),
                    regionalMovies = regMovDef.await(),
                    regionalTv = onlyNewSeries(regTvDef.await())
                )
            }

            // Interleave candidates evenly so Upcoming Movies, Now Playing Movies, Upcoming Series, Streaming Series, and Regional Picks are all well represented
            val orderedSources = buildList {
                pools.regionalMovies.take(12).forEach { add(CandidateSource(it, isMovie = true, fallbackUpcoming = false)) }
                pools.regionalTv.take(10).forEach { add(CandidateSource(it, isMovie = false, fallbackUpcoming = false)) }
                pools.upcomingRegion.take(16).forEach { add(CandidateSource(it, isMovie = true, fallbackUpcoming = true)) }
                pools.nowPlayingRegion.take(16).forEach { add(CandidateSource(it, isMovie = true, fallbackUpcoming = false)) }
                pools.discoverUpcomingTv.take(12).forEach { add(CandidateSource(it, isMovie = false, fallbackUpcoming = true)) }
                pools.onTheAirTv.take(14).forEach { add(CandidateSource(it, isMovie = false, fallbackUpcoming = false)) }
                pools.discoverUpcomingMovies.take(12).forEach { add(CandidateSource(it, isMovie = true, fallbackUpcoming = true)) }
                pools.airingTodayTv.take(10).forEach { add(CandidateSource(it, isMovie = false, fallbackUpcoming = false)) }
                pools.upcomingGlobal.take(10).forEach { add(CandidateSource(it, isMovie = true, fallbackUpcoming = true)) }
                pools.nowPlayingGlobal.take(10).forEach { add(CandidateSource(it, isMovie = true, fallbackUpcoming = false)) }
            }

            // Strict deduplication by TMDB (type + id) AND normalized title before fetching videos
            val seenIds = HashSet<String>()
            val seenTitles = HashSet<String>()
            val uniqueCandidates = orderedSources.filter { src ->
                val rawTitle = (src.dto.title ?: src.dto.name ?: "").trim()
                if (rawTitle.isBlank()) return@filter false
                val idKey = "${if (src.isMovie) "m" else "tv"}_${src.dto.id}"
                val titleKey = "${if (src.isMovie) "m" else "tv"}_${normalizeTrailerTitle(rawTitle)}"
                seenIds.add(idKey) && seenTitles.add(titleKey)
            }.take(65)

            // Resolve playable YouTube trailers in parallel with bounded concurrency
            val semaphore = Semaphore(10)
            val liveTrailers = coroutineScope {
                uniqueCandidates.map { candidate ->
                    async {
                        semaphore.withPermit {
                            try {
                                val media = candidate.dto
                                val isMovie = candidate.isMovie
                                val dateStr = media.releaseDate ?: media.firstAirDate ?: ""
                                var isWithinWindow = true
                                var isFuture = candidate.fallbackUpcoming

                                if (dateStr.isNotBlank()) {
                                    val parsedDate = runCatching { dateFormat.parse(dateStr) }.getOrNull()
                                    if (parsedDate != null) {
                                        if (parsedDate.time < sixtyDaysAgoMillis) {
                                            isWithinWindow = false
                                        }
                                        // Date deterministically defines Now Playing vs Upcoming (mutually exclusive)
                                        isFuture = parsedDate.time > todayStartMillis
                                    }
                                }

                                if (!isWithinWindow) return@withPermit null

                                val includeLangs = com.example.util.TrailerPick.languagesToAsk(safeLang, media.originalLanguage)

                                val videos = if (isMovie) {
                                    TmdbClient.api.getMovieVideos(
                                        movieId = media.id,
                                        apiKey = apiKey,
                                        language = safeLang,
                                        includeVideoLanguage = includeLangs
                                    )
                                } else {
                                    TmdbClient.api.getTvVideos(
                                        seriesId = media.id,
                                        apiKey = apiKey,
                                        language = safeLang,
                                        includeVideoLanguage = includeLangs
                                    )
                                }

                                val prioritizedVideos = com.example.util.TrailerPick.ranked(videos.results, safeLang, media.originalLanguage)

                                val playableVideo = prioritizedVideos.take(5).firstOrNull { video ->
                                    TmdbClient.isYouTubeVideoPlayable(video.key)
                                } ?: return@withPermit null

                                val title = media.title ?: media.name ?: "Unknown"
                                val year = dateStr.take(4).toIntOrNull() ?: todayCal.get(Calendar.YEAR)
                                val poster = media.posterPath?.let { "https://image.tmdb.org/t/p/w500$it" } ?: ""
                                val backdrop = media.backdropPath?.let { "https://image.tmdb.org/t/p/w1280$it" } ?: poster
                                val mediaOriginCountry = media.originCountry?.firstOrNull()
                                    ?: safeRegion
                                    ?: if (media.originalLanguage == "en") "US" else "GLOBAL"

                                TrailerItem(
                                    id = "live_${if (isMovie) "m" else "tv"}_${media.id}",
                                    mediaId = if (isMovie) "tmdb_m_${media.id}" else "tmdb_tv_${media.id}",
                                    title = title,
                                    videoKey = playableVideo.key,
                                    videoTitle = playableVideo.name,
                                    videoType = if (playableVideo.type.equals("Teaser", ignoreCase = true)) "Teaser" else "Trailer",
                                    mediaType = if (isMovie) MediaType.MOVIE else MediaType.TV_SHOW,
                                    releaseYear = year,
                                    genres = TmdbClient.mapGenres(media.genreIds),
                                    posterUrl = poster,
                                    backdropUrl = backdrop,
                                    communityRating = (media.voteAverage ?: 7.5).toFloat(),
                                    overview = media.overview.orEmpty(),
                                    originCountry = mediaOriginCountry,
                                    language = media.originalLanguage ?: (safeLang ?: "en"),
                                    releaseDate = dateStr,
                                    releaseStatus = if (isFuture) "UPCOMING" else "NOW_PLAYING"
                                )
                            } catch (_: Exception) {
                                null
                            }
                        }
                    }
                }.awaitAll().filterNotNull()
            }

            if (liveTrailers.isNotEmpty()) {
                // Guarantee strictly one entry per title across the entire feed (never duplicate Now Playing & Upcoming)
                val finalTrailers = liveTrailers
                    .distinctBy { it.mediaId }
                    .distinctBy { normalizeTrailerTitle(it.title) to it.mediaType }
                    .sortedWith(comparator)
                return@withContext finalTrailers
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return@withContext initialFallbackList.sortedWith(comparator)
    }

    suspend fun hasAnyUserTrackedData(): Boolean = withContext(Dispatchers.IO) {
        val tracked = runCatching { mediaDao.getAllMediaList().any { isMediaTracked(it) } }.getOrDefault(false)
        if (tracked) return@withContext true
        val favPeople = runCatching { favoritePersonDao.getAllFavoritePeopleList().isNotEmpty() }.getOrDefault(false)
        favPeople
    }

    suspend fun seedPopularPeopleIfEmpty() = withContext(Dispatchers.IO) {
        val dao = popularPersonDao ?: return@withContext
        if (dao.countPopularPeople() > 0) return@withContext
        val samplePeople = SampleMediaData.getSamplePeople()
        val entitiesToCache = samplePeople.flatMap { it.knownFor }.distinctBy { it.id }
        if (entitiesToCache.isNotEmpty()) {
            mediaDao.insertAll(entitiesToCache)
        }
        dao.insertAll(samplePeople.map { PopularPersonEntity.fromPerson(it, pageLoaded = 1) })
    }

    suspend fun cachePopularPeopleInDb(
        people: List<TmdbSearchResultItem.Person>,
        pageLoaded: Int
    ) = withContext(Dispatchers.IO) {
        val entitiesToCache = people.flatMap { it.knownFor }.distinctBy { it.id }
        if (entitiesToCache.isNotEmpty()) {
            mediaDao.insertAll(entitiesToCache)
        }
        popularPersonDao?.insertAll(
            people.map { PopularPersonEntity.fromPerson(it, pageLoaded = pageLoaded) }
        )
    }

    suspend fun getPagedPopularPeopleFromDb(
        mediaType: MediaType?,
        limit: Int,
        offset: Int
    ): List<PopularPersonEntity> = withContext(Dispatchers.IO) {
        popularPersonDao?.getPagedPopularPeople(
            mediaType = mediaType?.name,
            limit = limit,
            offset = offset
        ) ?: emptyList()
    }

    /** Reads the next pages for "See all" (see PeoplePaging). False when there is nothing more to load. */
    suspend fun loadMorePopularPeople(
        apiKey: String,
        language: String?,
        mediaType: MediaType?
    ): Boolean = withContext(Dispatchers.IO) {
        val dao = popularPersonDao ?: return@withContext false
        com.example.util.PeoplePaging.loadMore(
            storedPage = { dao.lastPageLoaded() },
            storedCount = { dao.countPopularPeople(mediaType?.name) },
            fetchPage = { page ->
                withTimeoutOrNull(10_000L) { fetchPopularPeoplePage(apiKey, language, page) }.orEmpty().isNotEmpty()
            }
        )
    }

    /** Page 1 puts the stars of [region]'s own titles before TMDB's worldwide list. */
    suspend fun fetchPopularPeoplePage(
        apiKey: String,
        language: String?,
        page: Int,
        region: String? = null
    ): List<TmdbSearchResultItem.Person> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") {
            if (page == 1) {
                seedPopularPeopleIfEmpty()
                return@withContext SampleMediaData.getSamplePeople()
            }
            return@withContext emptyList()
        }
        try {
            val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true) && language.isNotBlank()) language else null
            val safeRegion = OnboardingRegionalPolicy.normalizeRegionCode(region)
            val (localStars, response) = coroutineScope {
                val local = async {
                    if (page != 1 || safeRegion == null) emptyList()
                    else runCatching { regionalStarsForHome(apiKey, safeLanguage, safeRegion) }.getOrDefault(emptyList())
                }
                // Either list may fail without taking the other one along.
                val worldwide = runCatching { TmdbClient.api.getPopularPeople(apiKey = apiKey, language = safeLanguage, page = page) }.getOrNull()
                local.await() to worldwide
            }
            currentCoroutineContext().ensureActive()
            val entitiesToCache = mutableListOf<MediaEntity>()
            val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            val livePeople = com.example.util.PeopleQuality.keepCurrent(response?.results.orEmpty(), { it.knownFor }, currentYear).mapNotNull { dto ->
                val personName = dto.name?.trim().orEmpty()
                if (personName.isBlank()) return@mapNotNull null
                val knownForEntities = dto.knownFor?.map { TmdbClient.knownForToEntity(it) }.orEmpty()
                entitiesToCache.addAll(knownForEntities)
                TmdbSearchResultItem.Person(
                    id = dto.id,
                    name = personName,
                    profileUrl = dto.profilePath?.let { "https://image.tmdb.org/t/p/w500$it" },
                    department = dto.knownForDepartment ?: "Acting",
                    knownFor = knownForEntities,
                    popularity = dto.popularity ?: 0.0
                )
            }
            if (entitiesToCache.isNotEmpty()) {
                mediaDao.insertAll(entitiesToCache.distinctBy { it.id })
            }
            if (livePeople.isNotEmpty() || localStars.isNotEmpty()) {
                val shownLocal = if (page == 1) savePeopleFirstPage(localStars, livePeople, safeRegion) else {
                    popularPersonDao?.insertAll(livePeople.map { PopularPersonEntity.fromPerson(it, pageLoaded = page) })
                    localStars
                }
                return@withContext (shownLocal + livePeople).distinctBy { it.id }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        if (page == 1) {
            seedPopularPeopleIfEmpty()
            return@withContext SampleMediaData.getSamplePeople()
        }
        emptyList()
    }

    /** Fewer means the list was cut short; Home's row shows about three at a time. */
    private val ENOUGH_COUNTRY_STARS = 8

    private val regionalStarsCache = ConcurrentHashMap<String, Pair<Long, List<TmdbSearchResultItem.Person>>>()

    /**
     * Stores the first page of Home's Popular people: the country's stars first, then everyone else. When
     * the stars didn't arrive, the ones stored before stay, as long as they fit the country and languages.
     */
    internal suspend fun savePeopleFirstPage(
        localStars: List<TmdbSearchResultItem.Person>,
        livePeople: List<TmdbSearchResultItem.Person>,
        region: String?
    ): List<TmdbSearchResultItem.Person> {
        val dao = popularPersonDao ?: return localStars
        val local = if (localStars.size >= ENOUGH_COUNTRY_STARS || region == null) localStars
        else (localStars + storedCountryStars(region)).distinctBy { it.id }
        // A fresh first page replaces the cache, so people from an older list don't stay on Home for good.
        if (livePeople.isNotEmpty()) dao.clearAll()
        // Page 0 sorts first, and a person in both lists keeps that place.
        dao.replaceAll(local.map { PopularPersonEntity.fromPerson(it, pageLoaded = 0) })
        dao.insertAll(livePeople.map { PopularPersonEntity.fromPerson(it, pageLoaded = 1) })
        return local
    }

    private suspend fun storedCountryStars(region: String): List<TmdbSearchResultItem.Person> {
        val stored = popularPersonDao?.countryStars().orEmpty()
        if (stored.isEmpty()) return emptyList()
        val languages = strictLanguageSelection()?.split('|')
        val mediaById = mediaDao.getAllMediaList().associateBy { it.id }
        return stored.map { it.toSearchResultPerson(mediaById) }.filter { person ->
            person.knownFor.any { it.originCountry == region && (languages == null || it.originalLanguage in languages) }
        }
    }

    private val regionalStarsMutex = Mutex()
    private var regionalStarsFailedAt = 0L
    private val shortStarLists = ConcurrentHashMap<String, Int>()

    /** Replaced in tests, to fail on purpose. */
    internal var loadCountryStars: suspend (apiKey: String, language: String?, region: String, languages: String?) -> List<TmdbSearchResultItem.Person> =
        { apiKey, language, region, languages ->
            val since = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                .format(Calendar.getInstance().apply { add(Calendar.YEAR, -2) }.time)
            fetchRegionalStars(
                apiKey, language, region,
                films = 8, series = 4, limit = 24, since = since, originalLanguage = languages, wellRatedOnly = true
            )
        }

    private suspend fun countryStarsKey(region: String) = "$region|${strictLanguageSelection().orEmpty()}"

    /** False while the country's stars are missing or only partly loaded, so it's worth asking again. */
    suspend fun hasCountryStars(region: String?): Boolean {
        val safeRegion = OnboardingRegionalPolicy.normalizeRegionCode(region) ?: return true
        return regionalStarsCache.containsKey(countryStarsKey(safeRegion))
    }

    /**
     * Who stars in the country's own well-rated films and series of the last two years, for Home's
     * Popular people and "Tap a few stars you love". TMDB's popular list is worldwide only. Remembered for
     * 12 hours, but only a full list: one cut short by a slow connection is asked for again (see
     * [awaitCountryStars]).
     */
    private suspend fun regionalStarsForHome(
        apiKey: String, language: String?, region: String, again: Boolean = false
    ): List<TmdbSearchResultItem.Person> = regionalStarsMutex.withLock {
        // Home and the stars page ask at the same time at the first start: the second one gets the first one's answer.
        val languages = strictLanguageSelection()
        val key = countryStarsKey(region)
        val known = regionalStarsCache[key]
        if (known != null && System.currentTimeMillis() - known.first < 12L * 60 * 60 * 1000) return known.second
        if (!again && System.currentTimeMillis() - regionalStarsFailedAt < 2_000) return known?.second.orEmpty()
        val stars = loadCountryStars(apiKey, language, region, languages)
        when {
            // The same few twice is all there is: some languages have only a handful.
            stars.size >= ENOUGH_COUNTRY_STARS || (stars.isNotEmpty() && shortStarLists.put(key, stars.size) == stars.size) -> regionalStarsCache[key] = System.currentTimeMillis() to stars
            else -> regionalStarsFailedAt = System.currentTimeMillis()
        }
        if (stars.size < ENOUGH_COUNTRY_STARS && known != null) known.second else stars
    }

    /**
     * Asks again, with longer and longer pauses, until the country's stars are there, and puts them first
     * in Home's Popular people. Returns them, or nothing when they never came.
     */
    suspend fun awaitCountryStars(
        apiKey: String,
        language: String?,
        region: String?,
        pausesMs: List<Long> = listOf(3_000, 10_000, 30_000, 60_000, 120_000)
    ): List<TmdbSearchResultItem.Person> = withContext(Dispatchers.IO) {
        val safeRegion = OnboardingRegionalPolicy.normalizeRegionCode(region)
        if (safeRegion == null || apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
        val safeLanguage = language?.takeIf { it.isNotBlank() && !it.equals("all", ignoreCase = true) }
        pausesMs.forEach { pause ->
            kotlinx.coroutines.delay(pause)
            val stars = try {
                regionalStarsForHome(apiKey, safeLanguage, safeRegion, again = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
            if (hasCountryStars(safeRegion)) {
                popularPersonDao?.replaceAll(stars.map { PopularPersonEntity.fromPerson(it, pageLoaded = 0) })
                return@withContext stars
            }
        }
        emptyList()
    }

    private suspend fun fetchRegionalStars(
        apiKey: String,
        safeLanguage: String?,
        safeRegion: String,
        films: Int = 4,
        series: Int = 3,
        limit: Int = 18,
        /** Only titles released (films) or with an episode (series) since this "yyyy-MM-dd". */
        since: String? = null,
        originalLanguage: String? = null,
        wellRatedOnly: Boolean = false
    ): List<TmdbSearchResultItem.Person> = coroutineScope {
        val minVotes = if (wellRatedOnly) com.example.util.CatalogQuality.MIN_VOTES else null
        val minRating = if (wellRatedOnly) com.example.util.CatalogQuality.MIN_RATING else null
        val (regionalMovies, regionalTv) = run {
            val mDef = async {
                withTimeoutOrNull(10_000L) {
                    runCatching {
                        TmdbClient.starsApi.discoverMovies(
                            apiKey = apiKey,
                            language = safeLanguage,
                            region = safeRegion,
                            watchRegion = safeRegion,
                            withOriginCountry = safeRegion,
                            withLanguage = originalLanguage,
                            primaryReleaseDateGte = since,
                            voteCountGte = minVotes,
                            voteAverageGte = minRating,
                            sortBy = "popularity.desc",
                            page = 1
                        ).results.map { TmdbClient.toMediaEntity(it.copy(mediaType = "movie")).copy(originCountry = safeRegion) }
                    }.getOrDefault(emptyList())
                } ?: emptyList()
            }
            val tDef = async {
                withTimeoutOrNull(10_000L) {
                    runCatching {
                        TmdbClient.starsApi.discoverTv(
                            apiKey = apiKey,
                            language = safeLanguage,
                            region = safeRegion,
                            withOriginCountry = safeRegion,
                            withLanguage = originalLanguage,
                            airDateGte = since,
                            // Hosts of talk shows and news aren't the stars people look for.
                            withoutGenres = com.example.util.SeenTitles.WITHOUT_TV_GENRES,
                            voteCountGte = minVotes,
                            voteAverageGte = minRating,
                            sortBy = "popularity.desc",
                            page = 1
                        ).results.map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")).copy(originCountry = safeRegion) }
                    }.getOrDefault(emptyList())
                } ?: emptyList()
            }
            mDef.await() to tDef.await()
        }

        val topMovies = regionalMovies.filter { it.posterUrl.isNotBlank() || it.backdropUrl.isNotBlank() }.take(films)
        val topTv = regionalTv.filter { it.posterUrl.isNotBlank() || it.backdropUrl.isNotBlank() }.take(series)
        if (topMovies.isEmpty() && topTv.isEmpty()) return@coroutineScope emptyList()

        val allSourceMedia = (topMovies + topTv).distinctBy { it.id }
        if (allSourceMedia.isNotEmpty()) {
            runCatching { mediaDao.insertAll(allSourceMedia) }
        }

        data class AccumulatedStar(
            val id: Long,
            val name: String,
            val profileUrl: String,
            val department: String,
            val popularity: Double,
            var score: Double = 0.0,
            val knownFor: MutableList<MediaEntity> = mutableListOf()
        )

        val movieCastCalls = topMovies.map { media ->
            async {
                val numericId = media.id.removePrefix("tmdb_m_").toLongOrNull() ?: return@async null
                val detail = withTimeoutOrNull(10_000L) {
                    runCatching { TmdbClient.starsApi.getMovieDetails(numericId, apiKey) }.getOrNull()
                } ?: return@async null
                media to (detail.credits?.cast.orEmpty().take(5))
            }
        }
        val tvCastCalls = topTv.map { media ->
            async {
                val numericId = media.id.removePrefix("tmdb_tv_").toLongOrNull() ?: return@async null
                val detail = withTimeoutOrNull(10_000L) {
                    runCatching { TmdbClient.starsApi.getTvDetails(numericId, apiKey) }.getOrNull()
                } ?: return@async null
                media to (detail.credits?.cast.orEmpty().take(5))
            }
        }

        val starMap = LinkedHashMap<Long, AccumulatedStar>()
        val castResults = (movieCastCalls.awaitAll() + tvCastCalls.awaitAll()).filterNotNull()
        for ((sourceMedia, castList) in castResults) {
            castList.forEachIndexed { index, castDto ->
                val personId = castDto.id ?: return@forEachIndexed
                if (personId <= 0L) return@forEachIndexed
                val profilePath = castDto.profilePath?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                val cleanName = castDto.name.trim()
                if (cleanName.isBlank()) return@forEachIndexed
                val billingWeight = (5 - index).coerceAtLeast(1) * 15.0
                val pop = castDto.popularity ?: 0.0

                val entry = starMap.getOrPut(personId) {
                    AccumulatedStar(
                        id = personId,
                        name = cleanName,
                        profileUrl = "${TmdbClient.IMAGE_BASE_URL}$profilePath",
                        department = castDto.knownForDepartment?.takeIf { it.isNotBlank() } ?: "Acting",
                        popularity = pop
                    )
                }
                entry.score += billingWeight + pop
                if (entry.knownFor.none { it.id == sourceMedia.id }) {
                    entry.knownFor.add(sourceMedia)
                }
            }
        }

        starMap.values
            .sortedByDescending { it.score }
            .take(limit)
            .map { acc ->
                TmdbSearchResultItem.Person(
                    id = acc.id,
                    name = acc.name,
                    profileUrl = acc.profileUrl,
                    department = acc.department,
                    knownFor = acc.knownFor.toList(),
                    popularity = acc.popularity
                )
            }
    }

    private suspend fun getCachedPeopleFallback(): List<TmdbSearchResultItem.Person> {
        val allMediaMap = runCatching { mediaDao.getAllMediaList().associateBy { it.id } }.getOrDefault(emptyMap())
        val cachedEntities = runCatching { cachedPersonDao?.searchByQuery("") ?: emptyList() }.getOrDefault(emptyList())
        val popularEntities = runCatching { popularPersonDao?.getPagedPopularPeople(null, limit = 30, offset = 0) ?: emptyList() }.getOrDefault(emptyList())
        val fromCached = cachedEntities.map { it.toPersonItem(allMediaMap) }
        val fromPopular = popularEntities.map { it.toSearchResultPerson(allMediaMap) }
        return (fromCached + fromPopular).distinctBy { it.id }
    }

    suspend fun fetchPopularPeople(
        apiKey: String,
        language: String?,
        region: String? = null
    ): List<TmdbSearchResultItem.Person> = withContext(Dispatchers.IO) {
        val samplePeople = SampleMediaData.getSamplePeople()
        val safeRegion = OnboardingRegionalPolicy.normalizeRegionCode(region)
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") {
            seedPopularPeopleIfEmpty()
            return@withContext OnboardingRegionalPolicy.rankFallbackPeopleForRegion(
                samplePeople = samplePeople,
                cachedPeople = getCachedPeopleFallback(),
                regionCode = safeRegion,
                limit = 24
            )
        }
        try {
            val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true) && language.isNotBlank()) language else null
            val (regionalStars, livePeople) = coroutineScope {
                val regionalDeferred = async {
                    if (safeRegion != null) {
                        // The same stars as in Home's Popular people.
                        runCatching { regionalStarsForHome(apiKey, safeLanguage, safeRegion) }
                            .getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                }
                val globalDeferred = async {
                    runCatching {
                        val response = TmdbClient.api.getPopularPeople(apiKey = apiKey, language = safeLanguage, page = 1)
                        val entitiesToCache = mutableListOf<MediaEntity>()
                        val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                        val parsed = com.example.util.PeopleQuality.keepCurrent(response.results, { it.knownFor }, currentYear).mapNotNull { dto ->
                            val personName = dto.name?.trim().orEmpty()
                            if (personName.isBlank()) return@mapNotNull null
                            val knownForEntities = dto.knownFor?.map { TmdbClient.knownForToEntity(it) }.orEmpty()
                            entitiesToCache.addAll(knownForEntities)
                            TmdbSearchResultItem.Person(
                                id = dto.id,
                                name = personName,
                                profileUrl = dto.profilePath?.let { "https://image.tmdb.org/t/p/w500$it" },
                                department = dto.knownForDepartment ?: "Acting",
                                knownFor = knownForEntities,
                                popularity = dto.popularity ?: 0.0
                            )
                        }
                        if (entitiesToCache.isNotEmpty()) {
                            mediaDao.insertAll(entitiesToCache.distinctBy { it.id })
                        }
                        parsed
                    }.getOrDefault(emptyList())
                }
                regionalDeferred.await() to globalDeferred.await()
            }

            if (livePeople.isNotEmpty()) {
                popularPersonDao?.insertAll(
                    livePeople.map { PopularPersonEntity.fromPerson(it, pageLoaded = 1) }
                )
            }
            val merged = OnboardingRegionalPolicy.prioritizeOnboardingPeopleForRegion(
                regionalStars = regionalStars.take(15), // leaves room for stars known everywhere
                globalPopularPeople = livePeople,
                // Built-in people only stand in when nothing could be loaded.
                samplePeople = if (regionalStars.isEmpty() && livePeople.isEmpty()) samplePeople else emptyList(),
                regionCode = safeRegion,
                limit = 24
            )
            if (merged.isNotEmpty()) {
                cachedPersonDao?.insertAll(merged.map { CachedPersonEntity.fromPerson(it) })
                return@withContext merged
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        seedPopularPeopleIfEmpty()
        OnboardingRegionalPolicy.rankFallbackPeopleForRegion(
            samplePeople = samplePeople,
            cachedPeople = getCachedPeopleFallback(),
            regionCode = safeRegion,
            limit = 24
        )
    }

    suspend fun searchPeopleTmdb(
        query: String,
        apiKey: String,
        language: String?,
        region: String? = null
    ): List<TmdbSearchResultItem.Person> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext fetchPopularPeople(apiKey, language, region)
        val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true) && language.isNotBlank()) language else null

        if (apiKey.isNotBlank() && apiKey != "YOUR_TMDB_API_KEY") {
            try {
                val response = TmdbClient.api.searchPerson(
                    apiKey = apiKey,
                    query = trimmed,
                    language = safeLanguage
                )
                val entitiesToCache = mutableListOf<MediaEntity>()
                val liveResults = response.results.mapNotNull { dto ->
                    val personName = dto.name?.trim().orEmpty()
                    if (personName.isBlank()) return@mapNotNull null
                    val knownForEntities = dto.knownFor?.map { TmdbClient.knownForToEntity(it) }.orEmpty()
                    entitiesToCache.addAll(knownForEntities)
                    TmdbSearchResultItem.Person(
                        id = dto.id,
                        name = personName,
                        profileUrl = dto.profilePath?.let { "https://image.tmdb.org/t/p/w500$it" },
                        department = dto.knownForDepartment ?: "Acting",
                        knownFor = knownForEntities,
                        popularity = dto.popularity ?: 0.0
                    )
                }
                if (entitiesToCache.isNotEmpty()) {
                    mediaDao.insertAll(entitiesToCache)
                }
                if (liveResults.isNotEmpty()) {
                    cachedPersonDao?.insertAll(liveResults.take(24).map { CachedPersonEntity.fromPerson(it) })
                    return@withContext liveResults.take(24)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }

        val offlinePool = (getCachedPeopleFallback() + SampleMediaData.getSamplePeople())
            .distinctBy { it.id.takeIf { id -> id > 0L } ?: it.name.lowercase() }
        return@withContext OfflineCachePolicy.rankOfflinePeopleMatches(offlinePool, trimmed, limit = 24)
    }

    /** Whether more episodes are expected; null when TMDB can't be asked. */
    suspend fun isSeriesRunning(showId: String, apiKey: String): Boolean? = withContext(Dispatchers.IO) {
        val id = showId.removePrefix("tmdb_tv_").toLongOrNull() ?: return@withContext null
        runCatching {
            val d = TmdbClient.api.getTvDetails(id, apiKey)
            d.nextEpisodeToAir != null || d.showStatus.equals("Returning Series", ignoreCase = true)
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()
    }

    /** Titles people have probably seen, in their languages (see [com.example.util.SeenTitles]). */
    suspend fun fetchOnboardingPopularTitles(
        apiKey: String,
        language: String?,
        region: String?
    ): List<MediaEntity> = withContext(Dispatchers.IO) {
        val safeRegion = OnboardingRegionalPolicy.normalizeRegionCode(region)
        val fallbackPool = (
            runCatching { mediaDao.getAllMediaList() }.getOrDefault(emptyList())
            ).distinctBy { it.id }

        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") {
            return@withContext OnboardingRegionalPolicy.rankFallbackTitlesForRegion(
                pool = fallbackPool,
                regionCode = safeRegion,
                limit = 30
            )
        }

        // Chosen languages, or the country's when "all" is chosen; two pages each while there are few.
        val languages = com.example.util.LanguageSelection.parse(language).ifEmpty {
            com.example.util.RegionLanguageDefaults.defaultsFor(safeRegion, null)
        }.ifEmpty { listOf("en") }
        val pages = if (languages.size <= 2) listOf(1, 2) else listOf(1)
        val seen = com.example.util.SeenTitles
        val releasedBy = seen.releasedBy(System.currentTimeMillis())
        val lists = coroutineScope {
            languages.flatMap { lang ->
                listOf(
                    async {
                        pages.flatMap { page ->
                            runCatching {
                                TmdbClient.api.discoverMovies(
                                    apiKey = apiKey, withLanguage = lang, primaryReleaseDateLte = releasedBy,
                                    sortBy = "vote_count.desc", page = page,
                                    voteCountGte = seen.MIN_VOTES, voteAverageGte = seen.MIN_RATING
                                ).results.map { TmdbClient.toMediaEntity(it.copy(mediaType = "movie")) }
                            }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())
                        }
                    },
                    async {
                        pages.flatMap { page ->
                            runCatching {
                                TmdbClient.api.discoverTv(
                                    apiKey = apiKey, withLanguage = lang, firstAirDateLte = releasedBy,
                                    sortBy = "vote_count.desc", page = page,
                                    voteCountGte = seen.MIN_VOTES, voteAverageGte = seen.MIN_RATING,
                                    withoutGenres = seen.WITHOUT_TV_GENRES
                                ).results.map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
                            }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())
                        }
                    }
                )
            }.awaitAll()
        }
        val titles = seen.mix(lists)
        if (titles.isNotEmpty()) {
            mediaDao.insertAll(titles)
            return@withContext titles
        }

        OnboardingRegionalPolicy.rankFallbackTitlesForRegion(
            pool = fallbackPool,
            regionCode = safeRegion,
            limit = 30
        )
    }

    /** True when the cached title lists a streaming provider in [region]; unknown availability is excluded. */
    private fun streamsInRegion(item: MediaEntity, region: String): Boolean =
        item.streamingProviders.split("|").any { block ->
            val parts = block.split(":")
            parts.size == 2 && parts[0].equals(region, ignoreCase = true) && parts[1].isNotBlank()
        }

    /** The languages to restrict suggestions to, or null when the strict language filter is off. */
    private suspend fun strictLanguageSelection(): String? {
        val prefs = preferencesDao.getPreferencesDirect() ?: return null
        return prefs.languageCode.takeIf { prefs.filterCatalogByLanguage && !com.example.util.LanguageSelection.isAll(it) }
    }

    suspend fun computeInstantRecommendations(
        favoritePeople: List<FavoritePersonEntity>,
        trackedMedia: List<MediaEntity>,
        region: String?,
        preferredGenres: Set<String> = emptySet()
    ): List<MediaEntity> = withContext(Dispatchers.IO) {
        if (favoritePeople.isEmpty() && trackedMedia.isEmpty() && preferredGenres.isEmpty()) {
            return@withContext emptyList()
        }
        val resolvedRegion = region?.takeIf { !it.equals("AUTO", ignoreCase = true) && !it.equals("GLOBAL", ignoreCase = true) }?.uppercase() ?: "US"
        // Only titles already known to stream in the user's country (no bundled sample or hard-coded lists).
        val candidatePool = mutableListOf<MediaEntity>()
        runCatching { candidatePool.addAll(mediaDao.getAllMediaList().filter { streamsInRegion(it, resolvedRegion) }) }

        val languageSelection = strictLanguageSelection()
        PersonalizationEngine.rankAndDeduplicateRecommendations(
            candidates = if (languageSelection == null) candidatePool else candidatePool.filter {
                com.example.util.LanguageSelection.matches(languageSelection, it.originalLanguage)
            },
            trackedMedia = trackedMedia,
            favoritePeople = favoritePeople,
            regionCode = resolvedRegion,
            preferredGenres = preferredGenres,
            maxItems = 18
        )
    }

    /** Saved titles in the order of [ids]; any no longer stored are left out. */
    suspend fun getMediaInOrder(ids: List<String>): List<MediaEntity> = withContext(Dispatchers.IO) {
        val byId = mediaDao.getMediaByIds(ids).associateBy { it.id }
        ids.mapNotNull { byId[it] }
    }

    /** Null when TMDB returned nothing (offline, for example), so the picks already shown can stay. */
    suspend fun fetchPersonalizedRecommendations(
        favoritePeople: List<FavoritePersonEntity>,
        trackedMedia: List<MediaEntity>,
        apiKey: String,
        region: String?,
        language: String?,
        preferredGenres: Set<String> = emptySet()
    ): List<MediaEntity>? = withContext(Dispatchers.IO) {
        if (favoritePeople.isEmpty() && trackedMedia.isEmpty() && preferredGenres.isEmpty()) {
            return@withContext emptyList()
        }
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext null

        val resolvedRegion = region?.takeIf { !it.equals("AUTO", ignoreCase = true) && !it.equals("GLOBAL", ignoreCase = true) }?.uppercase() ?: "US"
        val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true) && language.isNotBlank()) language else null
        val safeRegion = if (!region.isNullOrBlank() && !region.equals("AUTO", ignoreCase = true) && !region.equals("GLOBAL", ignoreCase = true)) region.uppercase() else null

        val candidatePool = mutableListOf<MediaEntity>()

        // Baseline: cached titles that stream in the user's country. Fresh TMDB results below are
        // already filtered by watch region.
        runCatching {
            candidatePool.addAll(mediaDao.getAllMediaList().filter { streamsInRegion(it, resolvedRegion) })
        }

        try {
            val topGenres = PersonalizationEngine.extractTopGenres(
                trackedMedia = trackedMedia,
                preferredGenres = preferredGenres,
                limit = 3
            )
            val seedTitles = trackedMedia
                .filter { it.id.startsWith("tmdb_m_") || it.id.startsWith("tmdb_tv_") }
                .sortedWith(
                    compareByDescending<MediaEntity> { it.isFavorite }
                        .thenByDescending { it.getWatchStatusEnum() == WatchStatus.COMPLETED }
                        .thenByDescending { it.userRating }
                        .thenByDescending { it.lastWatchedDate ?: 0L }
                )
                .take(4)
            val seedPeople = favoritePeople.filter { it.personId > 0L }.take(3)

            val fetchedFromTmdb = coroutineScope {
                val recJobs = seedTitles.map { media ->
                    async {
                        runCatching {
                            if (media.id.startsWith("tmdb_m_")) {
                                val movieId = media.id.removePrefix("tmdb_m_").toLongOrNull() ?: return@runCatching emptyList()
                                TmdbClient.api.getMovieRecommendations(movieId, apiKey, safeLanguage)
                                    .results.rankedByQuality().take(8).map { TmdbClient.toMediaEntity(it.copy(mediaType = "movie")) }
                            } else {
                                val tvId = media.id.removePrefix("tmdb_tv_").toLongOrNull() ?: return@runCatching emptyList()
                                TmdbClient.api.getTvRecommendations(tvId, apiKey, safeLanguage)
                                    .results.rankedByQuality().take(8).map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
                            }
                        }.getOrDefault(emptyList())
                    }
                }

                val personJobs = seedPeople.map { person ->
                    async {
                        runCatching {
                            val detail = TmdbClient.api.getPersonDetails(person.personId, apiKey)
                            // Only the work the person is known for: an actor's roles, a director's films.
                            val knownFor = detail.knownForDepartment?.takeIf { it.isNotBlank() } ?: person.department
                            val combinedCredits = com.example.util.FollowedPersonCredits.creditsFor(
                                knownFor,
                                detail.combinedCredits?.cast.orEmpty(),
                                detail.combinedCredits?.crew.orEmpty()
                            )
                                .distinctBy { it.id to it.mediaType }
                                .filter { !it.posterPath.isNullOrBlank() }
                                .sortedByDescending { it.voteAverage ?: 0.0 }
                                .take(8)
                            val creditEntities = combinedCredits.map { dto ->
                                com.example.util.FollowedPersonCredits.tag(TmdbClient.knownForToEntity(dto), person.name, knownFor)
                            }
                            val isActor = knownFor.equals(com.example.util.FollowedPersonCredits.ACTING, ignoreCase = true)
                            // Only actors: TMDB's with_crew matches any crew job (producer, writer…), so
                            // a director's films already come from their Director credits above.
                            val discoveredByPerson = if (!isActor) emptyList() else runCatching {
                                TmdbClient.api.discoverMovies(
                                    apiKey = apiKey,
                                    language = safeLanguage,
                                    region = safeRegion,
                                    withCast = person.personId.toString(),
                                    sortBy = "popularity.desc"
                                ).results.rankedByQuality().take(6).map {
                                    com.example.util.FollowedPersonCredits.tag(
                                        TmdbClient.toMediaEntity(it.copy(mediaType = "movie")), person.name, knownFor
                                    )
                                }
                            }.getOrDefault(emptyList())
                            (creditEntities + discoveredByPerson).distinctBy { it.id }
                        }.getOrDefault(emptyList())
                    }
                }

                val genreJobs = topGenres.map { genreName ->
                    async {
                        val (movieGenreId, tvGenreId) = PersonalizationEngine.mapGenreNameToTmdbIds(genreName)
                        val movieMatches = if (movieGenreId != null) {
                            runCatching {
                                TmdbClient.api.discoverMovies(
                                    apiKey = apiKey,
                                    language = safeLanguage,
                                    region = safeRegion,
                                    watchRegion = safeRegion,
                                    withMonetizationTypes = if (safeRegion != null) "flatrate|ads" else null,
                                    voteCountGte = 100,
                                    withGenres = movieGenreId,
                                    sortBy = "popularity.desc"
                                ).results.rankedByQuality().take(8).map { TmdbClient.toMediaEntity(it.copy(mediaType = "movie")) }
                            }.getOrDefault(emptyList())
                        } else emptyList()

                        val tvMatches = if (tvGenreId != null) {
                            runCatching {
                                TmdbClient.api.discoverTv(
                                    apiKey = apiKey,
                                    language = safeLanguage,
                                    region = safeRegion,
                                    withMonetizationTypes = if (safeRegion != null) "flatrate|ads" else null,
                                    voteCountGte = 50,
                                    withGenres = tvGenreId,
                                    sortBy = "popularity.desc"
                                ).results.rankedByQuality().take(6).map { TmdbClient.toMediaEntity(it.copy(mediaType = "tv")) }
                            }.getOrDefault(emptyList())
                        } else emptyList()

                        movieMatches + tvMatches
                    }
                }

                (recJobs + personJobs + genreJobs).awaitAll().flatten()
            }

            if (fetchedFromTmdb.isEmpty()) return@withContext null
            mediaDao.insertAll(fetchedFromTmdb.distinctBy { it.id })
            candidatePool.addAll(0, fetchedFromTmdb)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext null
        }

        val languageSelection = strictLanguageSelection()
        PersonalizationEngine.rankAndDeduplicateRecommendations(
            candidates = if (languageSelection == null) candidatePool else candidatePool.filter {
                com.example.util.LanguageSelection.matches(languageSelection, it.originalLanguage)
            },
            trackedMedia = trackedMedia,
            favoritePeople = favoritePeople,
            regionCode = resolvedRegion,
            preferredGenres = preferredGenres,
            maxItems = 18
        )
    }
}
