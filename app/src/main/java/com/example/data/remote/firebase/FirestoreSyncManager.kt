package com.example.data.remote.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.CustomCollectionEntity
import com.example.data.local.FavoritePersonEntity
import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.local.UserPreferencesEntity
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.tasks.await

import com.example.data.model.MonetizationState

class FirestoreSyncManager(
    private val context: Context,
    private val injectedFirestore: FirebaseFirestore? = null
) {
    private val TAG = "FirestoreSyncManager"
    private val REQUEST_TIMEOUT_MS = 30_000L
    /** Firestore takes at most 500 writes at once. */
    private val DELETE_BATCH_SIZE = 400

    private val syncPrefs by lazy {
        context.getSharedPreferences("movieverse_sync_prefs", Context.MODE_PRIVATE)
    }

    fun getLastSyncedUserId(): String? =
        syncPrefs.getString("last_synced_uid", null)?.takeIf { it.isNotBlank() }

    fun setLastSyncedUserId(userId: String?) {
        syncPrefs.edit().apply {
            if (userId.isNullOrBlank()) {
                remove("last_synced_uid")
                // Signed out: local data is gone, so the next sign-in must sync straight away.
                remove("last_pull_uid")
                remove("last_pull_at")
                remove(KEY_STARTER_LISTS_DONE)
            } else putString("last_synced_uid", userId)
            // What is remembered about cloud rows belongs to one account only.
            if (userId != getLastSyncedUserId()) {
                SyncedKind.entries.forEach {
                    remove(it.seenKey)
                    remove(it.deletedKey)
                }
            }
        }.commit()
    }

    /** Rows that carry no change time of their own, so a deletion has to be remembered here. */
    enum class SyncedKind(internal val seenKey: String, internal val deletedKey: String) {
        LIST("lists_seen_in_cloud", "lists_deleted_here"),
        PERSON("people_seen_in_cloud", "people_deleted_here")
    }

    /** Rows known to have reached the cloud, or null before this account's first sync on this device. */
    fun seenInCloud(kind: SyncedKind): Set<String>? = syncPrefs.getStringSet(kind.seenKey, null)?.toSet()

    /** Rows deleted on this device whose cloud copy is not confirmed gone. */
    fun deletedHere(kind: SyncedKind): Set<String> = syncPrefs.getStringSet(kind.deletedKey, null)?.toSet().orEmpty()

    fun setSeenInCloud(kind: SyncedKind, ids: Set<String>) {
        synchronized(syncPrefs) { syncPrefs.edit().putStringSet(kind.seenKey, ids).commit() }
    }

    private fun noteUploaded(kind: SyncedKind, id: String) = synchronized(syncPrefs) {
        // Before the first sync there is nothing to add to: that sync records everything itself.
        seenInCloud(kind)?.let { syncPrefs.edit().putStringSet(kind.seenKey, it + id).commit() }
    }

    private fun noteDeleted(kind: SyncedKind, id: String, inCloudToo: Boolean) = synchronized(syncPrefs) {
        val waiting = deletedHere(kind)
        syncPrefs.edit().putStringSet(kind.deletedKey, if (inCloudToo) waiting - id else waiting + id).apply {
            if (inCloudToo) seenInCloud(kind)?.let { putStringSet(kind.seenKey, it - id) }
        }.commit()
    }

    /** The row exists here again, so an earlier deletion no longer counts. */
    private fun forgetDeleted(kind: SyncedKind, id: String) = synchronized(syncPrefs) {
        val waiting = deletedHere(kind)
        if (id in waiting) syncPrefs.edit().putStringSet(kind.deletedKey, waiting - id).commit()
    }

    /** The starter lists are offered once; someone who deletes them all doesn't get them again. */
    var starterListsDone: Boolean
        get() = syncPrefs.getBoolean(KEY_STARTER_LISTS_DONE, false)
        set(value) { syncPrefs.edit().putBoolean(KEY_STARTER_LISTS_DONE, value).commit() }

    fun isAutoSyncDue(userId: String, now: Long = System.currentTimeMillis()): Boolean =
        syncPrefs.getString("last_pull_uid", null) != userId ||
            CloudSyncPolicy.isAutoSyncDue(syncPrefs.getLong("last_pull_at", 0L), now)

    fun markSynced(userId: String, now: Long = System.currentTimeMillis()) {
        syncPrefs.edit().putString("last_pull_uid", userId).putLong("last_pull_at", now).apply()
    }

    val firestore: FirebaseFirestore by lazy {
        injectedFirestore ?: run {
            val dbId = try {
                context.getString(R.string.firestore_database_id).trim()
            } catch (_: Exception) {
                "(default)"
            }
            if (dbId.isBlank() || dbId == "(default)") {
                FirebaseFirestore.getInstance()
            } else {
                FirebaseFirestore.getInstance(dbId)
            }
        }
    }

    suspend fun uploadMonetizationEntitlement(
        userId: String,
        state: MonetizationState,
        weeklySummary: Boolean? = null,
        tonightNudge: Boolean? = null
    ) {
        if (userId.isBlank()) return
        try {
            val docRef = firestore.collection("users").document(userId)
                .collection("monetization").document("entitlement")
            val payload = hashMapOf(
                // The deployed rules require these two. They are fixed and never read back:
                // Pro comes only from Google Play.
                "isPro" to false,
                "planType" to "FREE",
                "subscribedProviders" to state.subscribedProviders.joinToString(",").take(1000),
                "streamOnMyAppsOnly" to state.streamOnMyAppsOnly,
                "userId" to userId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
            // Alert choices go in a second write so that, until the new rules are deployed, a refusal
            // here can never block the providers above from syncing.
            val alertPayload = hashMapOf<String, Any>(
                "proAlertsEnabled" to state.proAlertsEnabled,
                "userId" to userId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            weeklySummary?.let { alertPayload["weeklySummaryEnabled"] = it }
            tonightNudge?.let { alertPayload["tonightNudgeEnabled"] = it }
            try {
                docRef.set(alertPayload, SetOptions.merge()).await()
            } catch (e: Exception) {
                Log.w(TAG, "Alert choices not synced: ${e.message}")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to upload monetization entitlement to Firestore: ${e.message}")
        }
    }

    suspend fun uploadTrackedMedia(userId: String, item: MediaEntity) {
        if (userId.isBlank()) return
        try {
            val docRef = firestore.collection("users").document(userId)
                .collection("tracked_media").document(item.id)

            val payload = hashMapOf<String, Any?>(
                "id" to item.id,
                "title" to item.title,
                "mediaType" to item.mediaType,
                "releaseYear" to item.releaseYear,
                "genres" to item.genres,
                "posterUrl" to item.posterUrl,
                "backdropUrl" to item.backdropUrl,
                "overview" to item.overview,
                "directorOrCreator" to item.directorOrCreator,
                "cast" to item.cast,
                "communityRating" to item.communityRating,
                "runtimeMinutes" to item.runtimeMinutes,
                "totalSeasons" to item.totalSeasons,
                "totalEpisodes" to item.totalEpisodes,
                "status" to item.status,
                "userRating" to item.userRating,
                "userReview" to item.userReview,
                "isFavorite" to item.isFavorite,
                "lastWatchedDate" to item.lastWatchedDate,
                "completedOn" to item.completedOn,
                "watchedEpisodes" to item.watchedEpisodes,
                "watchedSeasons" to item.watchedSeasons,
                "customWatchlist" to item.customWatchlist,
                "isCustom" to item.isCustom,
                "originalLanguage" to item.originalLanguage,
                "originCountry" to item.originCountry,
                "streamingProviders" to item.streamingProviders,
                "createdAt" to item.createdAt,
                "userId" to userId,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            try {
                docRef.set(payload, SetOptions.merge()).await()
            } catch (e: Exception) {
                // Rules from before completedOn existed refuse the new field: save the rest.
                if (payload.containsKey("completedOn")) {
                    payload.remove("completedOn")
                    docRef.set(payload, SetOptions.merge()).await()
                } else throw e
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to upload tracked media ${item.id} to Firestore: ${e.message}")
        }
    }

    suspend fun deleteTrackedMedia(userId: String, mediaId: String) {
        if (userId.isBlank()) return
        try {
            firestore.collection("users").document(userId)
                .collection("tracked_media").document(mediaId)
                .delete().await()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete tracked media $mediaId in Firestore: ${e.message}")
        }
    }

    /** True when the cloud confirmed it. */
    suspend fun uploadCollection(userId: String, collection: CustomCollectionEntity): Boolean {
        if (userId.isBlank()) return false
        forgetDeleted(SyncedKind.LIST, collection.name)
        return try {
            val docRef = firestore.collection("users").document(userId)
                .collection("custom_collections").document(CloudSyncPolicy.listDocumentId(collection.name))

            val payload = hashMapOf(
                "name" to collection.name,
                "description" to collection.description,
                "createdAt" to collection.createdAt,
                "userId" to userId
            )
            docRef.set(payload, SetOptions.merge()).await()
            noteUploaded(SyncedKind.LIST, collection.name)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to upload collection ${collection.name} to Firestore: ${e.message}")
            false
        }
    }

    suspend fun deleteCollection(userId: String, name: String) {
        if (userId.isBlank()) return
        // Noted first: if this can't reach the cloud now, the next sync finishes it.
        noteDeleted(SyncedKind.LIST, name, inCloudToo = false)
        try {
            firestore.collection("users").document(userId)
                .collection("custom_collections").document(CloudSyncPolicy.listDocumentId(name))
                .delete().await()
            noteDeleted(SyncedKind.LIST, name, inCloudToo = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete collection $name in Firestore: ${e.message}")
        }
    }

    suspend fun uploadPreferences(userId: String, prefs: UserPreferencesEntity) {
        if (userId.isBlank()) return
        try {
            val docRef = firestore.collection("users").document(userId)
                .collection("preferences").document("user_preferences")

            val payload = hashMapOf(
                "regionCode" to prefs.regionCode,
                "languageCode" to com.example.util.LanguageSelection.primary(prefs.languageCode),
                "languageCodes" to prefs.languageCode,
                "autoDetect" to prefs.autoDetect,
                "filterCatalogByLanguage" to prefs.filterCatalogByLanguage,
                "showStreamingProviders" to prefs.showStreamingProviders,
                "userId" to userId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to upload preferences to Firestore: ${e.message}")
        }
    }

    /** Favourite genres picked in setup. Kept in its own document so a rules mismatch can't block region sync. */
    suspend fun uploadGenres(userId: String, genres: Set<String>) {
        if (userId.isBlank()) return
        try {
            val docRef = firestore.collection("users").document(userId)
                .collection("preferences").document("taste")
            val payload = hashMapOf(
                "genres" to genres.sorted().take(30),
                "userId" to userId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to upload genres to Firestore: ${e.message}")
        }
    }

    /** Null when the document can't be read, so a failed read is never mistaken for "no genres". */
    suspend fun pullGenres(userId: String): Set<String>? {
        if (userId.isBlank()) return null
        return try {
            val doc = firestore.collection("users").document(userId)
                .collection("preferences").document("taste").get().await()
            if (!doc.exists()) emptySet()
            else (doc.get("genres") as? List<*>).orEmpty().filterIsInstance<String>().toSet()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read genres from Firestore: ${e.message}")
            null
        }
    }

    /** Versions up to 5.9 kept the words people searched here. Nothing is added any more; clearing still removes them. */
    suspend fun clearSearchHistory(userId: String) {
        if (userId.isBlank()) return
        try {
            val snapshot = firestore.collection("users").document(userId)
                .collection("search_history").get().await()
            for (doc in snapshot.documents) {
                doc.reference.delete().await()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to clear search history in Firestore: ${e.message}")
        }
    }

    /** True when the cloud confirmed it. */
    suspend fun uploadFavoritePerson(userId: String, person: FavoritePersonEntity): Boolean {
        if (userId.isBlank()) return false
        forgetDeleted(SyncedKind.PERSON, person.id)
        return try {
            val docRef = firestore.collection("users").document(userId)
                .collection("favorite_people").document(person.id)

            val payload = hashMapOf(
                "id" to person.id,
                "personId" to person.personId,
                "name" to person.name,
                "profileUrl" to person.profileUrl,
                "department" to person.department,
                "birthday" to person.birthday,
                "placeOfBirth" to person.placeOfBirth,
                "createdAt" to person.createdAt,
                "userId" to userId,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
            noteUploaded(SyncedKind.PERSON, person.id)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to upload favorite person ${person.name} to Firestore: ${e.message}")
            false
        }
    }

    suspend fun deleteFavoritePerson(userId: String, personStorageId: String) {
        if (userId.isBlank()) return
        noteDeleted(SyncedKind.PERSON, personStorageId, inCloudToo = false)
        try {
            firestore.collection("users").document(userId)
                .collection("favorite_people").document(personStorageId)
                .delete().await()
            noteDeleted(SyncedKind.PERSON, personStorageId, inCloudToo = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete favorite person $personStorageId in Firestore: ${e.message}")
        }
    }

    suspend fun uploadTvProgress(userId: String, progress: TvProgressEntity) {
        if (userId.isBlank()) return
        try {
            val safeMediaId = progress.mediaId.replace("/", "_")
            val docId = "${safeMediaId}_s${progress.seasonNumber}_e${progress.episodeNumber}"
            val docRef = firestore.collection("users").document(userId)
                .collection("tv_progress").document(docId)

            val payload = hashMapOf(
                "mediaId" to progress.mediaId,
                "seasonNumber" to progress.seasonNumber,
                "episodeNumber" to progress.episodeNumber,
                "status" to progress.status,
                "updatedAt" to progress.updatedAt,
                "userId" to userId,
                "serverUpdatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload, SetOptions.merge()).await()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to upload tv progress ${progress.mediaId}: ${e.message}")
        }
    }

    suspend fun uploadTvProgressList(userId: String, items: List<TvProgressEntity>) {
        if (userId.isBlank() || items.isEmpty()) return
        items.forEach { uploadTvProgress(userId, it) }
    }

    suspend fun pullCloudData(userId: String): CloudDataPackage? {
        if (userId.isBlank()) return null
        return try {
            val userRef = firestore.collection("users").document(userId)

            val mediaSnap = userRef.collection("tracked_media").get().await()
            val mediaList = mediaSnap.documents.mapNotNull { doc ->
                try {
                    val id = doc.getString("id") ?: doc.id
                    val title = doc.getString("title") ?: return@mapNotNull null
                    MediaEntity(
                        id = id,
                        title = title,
                        mediaType = doc.getString("mediaType") ?: "MOVIE",
                        releaseYear = (doc.getLong("releaseYear") ?: 0L).toInt(),
                        genres = doc.getString("genres") ?: "",
                        posterUrl = doc.getString("posterUrl") ?: "",
                        backdropUrl = doc.getString("backdropUrl") ?: "",
                        overview = doc.getString("overview") ?: "",
                        directorOrCreator = doc.getString("directorOrCreator") ?: "",
                        cast = doc.getString("cast") ?: "",
                        communityRating = (doc.getDouble("communityRating") ?: 0.0).toFloat(),
                        runtimeMinutes = (doc.getLong("runtimeMinutes") ?: 0L).toInt(),
                        totalSeasons = (doc.getLong("totalSeasons") ?: 0L).toInt(),
                        totalEpisodes = (doc.getLong("totalEpisodes") ?: 1L).toInt(),
                        status = doc.getString("status") ?: "NONE",
                        userRating = (doc.getDouble("userRating") ?: 0.0).toFloat(),
                        userReview = doc.getString("userReview") ?: "",
                        isFavorite = doc.getBoolean("isFavorite") ?: false,
                        lastWatchedDate = doc.getLong("lastWatchedDate"),
                        completedOn = doc.getLong("completedOn"),
                        watchedEpisodes = (doc.getLong("watchedEpisodes") ?: 0L).toInt(),
                        watchedSeasons = (doc.getLong("watchedSeasons") ?: 0L).toInt(),
                        customWatchlist = doc.getString("customWatchlist"),
                        isCustom = doc.getBoolean("isCustom") ?: false,
                        originalLanguage = doc.getString("originalLanguage") ?: "en",
                        originCountry = doc.getString("originCountry") ?: "US",
                        streamingProviders = doc.getString("streamingProviders") ?: "",
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    )
                } catch (_: Exception) {
                    null
                }
            }

            val collectionsSnap = userRef.collection("custom_collections").get().await()
            val collections = collectionsSnap.documents.mapNotNull { doc ->
                val name = doc.getString("name") ?: doc.id
                if (name.isNotBlank()) {
                    CustomCollectionEntity(
                        name = name,
                        description = doc.getString("description") ?: "",
                        createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                    )
                } else null
            }

            val prefsDoc = userRef.collection("preferences").document("user_preferences").get().await()
            val prefs = if (prefsDoc.exists()) {
                UserPreferencesEntity(
                    id = 1,
                    regionCode = prefsDoc.getString("regionCode") ?: "AUTO",
                    languageCode = prefsDoc.getString("languageCodes") ?: prefsDoc.getString("languageCode") ?: "all",
                    autoDetect = prefsDoc.getBoolean("autoDetect") ?: true,
                    // Before 5.5 the switch defaulted to off and few people ever touched it, so a saved
                    // preference with no languageCodes (written by an older app) takes the new default.
                    filterCatalogByLanguage = if (prefsDoc.getString("languageCodes") == null) true
                    else prefsDoc.getBoolean("filterCatalogByLanguage") ?: true,
                    showStreamingProviders = prefsDoc.getBoolean("showStreamingProviders") ?: true
                )
            } else null

            val favPeopleSnap = userRef.collection("favorite_people").get().await()
            val favPeople = favPeopleSnap.documents.mapNotNull { doc ->
                val id = doc.getString("id") ?: doc.id
                val name = doc.getString("name") ?: return@mapNotNull null
                FavoritePersonEntity(
                    id = id,
                    personId = doc.getLong("personId") ?: 0L,
                    name = name,
                    profileUrl = doc.getString("profileUrl") ?: "",
                    department = doc.getString("department") ?: "Acting",
                    birthday = doc.getString("birthday") ?: "",
                    placeOfBirth = doc.getString("placeOfBirth") ?: "",
                    createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                )
            }

            val tvProgressSnap = userRef.collection("tv_progress").get().await()
            val tvProgress = tvProgressSnap.documents.mapNotNull { doc ->
                val mediaId = doc.getString("mediaId") ?: return@mapNotNull null
                val seasonNum = doc.getLong("seasonNumber")?.toInt() ?: return@mapNotNull null
                val episodeNum = doc.getLong("episodeNumber")?.toInt() ?: return@mapNotNull null
                val status = doc.getString("status") ?: return@mapNotNull null
                TvProgressEntity(
                    mediaId = mediaId,
                    seasonNumber = seasonNum,
                    episodeNumber = episodeNum,
                    status = status,
                    updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
                )
            }

            val entDoc = userRef.collection("monetization").document("entitlement").get().await()
            val cloudEntitlement = if (entDoc.exists()) {
                CloudEntitlement(
                    subscribedProviders = entDoc.getString("subscribedProviders").orEmpty(),
                    streamOnMyAppsOnly = entDoc.getBoolean("streamOnMyAppsOnly") ?: false,
                    proAlertsEnabled = entDoc.getBoolean("proAlertsEnabled"),
                    weeklySummaryEnabled = entDoc.getBoolean("weeklySummaryEnabled"),
                    tonightNudgeEnabled = entDoc.getBoolean("tonightNudgeEnabled"),
                    updatedAtMs = entDoc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                )
            } else null

            // Without a connection Firestore answers from its own copy, which may be old or empty.
            val fromServer = listOf(mediaSnap, collectionsSnap, favPeopleSnap, tvProgressSnap).none { it.metadata.isFromCache }
            CloudDataPackage(mediaList, collections, prefs, favPeople, tvProgress, cloudEntitlement, fromServer)
        } catch (e: Exception) {
            Log.e(TAG, "Error pulling data from Firestore: ${e.message}", e)
            null
        }
    }

    suspend fun deleteUserCloudData(userId: String): Boolean {
        if (userId.isBlank()) return false
        return try {
            // Offline, Firestore would answer from cache or wait forever; require the server. The limit is
            // per request: a long watch history has thousands of records and needs more than 30 s in all.
            val userRef = firestore.collection("users").document(userId)
            val subcollections = listOf(
                "tracked_media",
                "custom_collections",
                "preferences",
                "search_history",
                "favorite_people",
                "tv_progress",
                "monetization"
            )
            for (sub in subcollections) {
                val snapshot = withTimeout(REQUEST_TIMEOUT_MS) { userRef.collection(sub).get(Source.SERVER).await() }
                snapshot.documents.chunked(DELETE_BATCH_SIZE).forEach { docs ->
                    val batch = firestore.batch()
                    docs.forEach { batch.delete(it.reference) }
                    withTimeout(REQUEST_TIMEOUT_MS) { batch.commit().await() }
                }
            }
            withTimeout(REQUEST_TIMEOUT_MS) { userRef.delete().await() }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting user cloud data: ${e.message}", e)
            false
        }
    }

    data class CloudEntitlement(
        val subscribedProviders: String,
        val streamOnMyAppsOnly: Boolean,
        val proAlertsEnabled: Boolean? = null,
        val weeklySummaryEnabled: Boolean? = null,
        val tonightNudgeEnabled: Boolean? = null,
        val updatedAtMs: Long = 0L
    )

    data class CloudDataPackage(
        val media: List<MediaEntity>,
        val collections: List<CustomCollectionEntity>,
        val preferences: UserPreferencesEntity?,
        val favoritePeople: List<FavoritePersonEntity> = emptyList(),
        val tvProgress: List<TvProgressEntity> = emptyList(),
        val entitlement: CloudEntitlement? = null,
        /** False when Firestore answered from this device: something missing then doesn't mean it was deleted. */
        val fromServer: Boolean = false
    )

    private companion object {
        const val KEY_STARTER_LISTS_DONE = "starter_lists_done"
    }
}
