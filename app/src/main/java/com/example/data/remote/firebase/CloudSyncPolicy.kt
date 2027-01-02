package com.example.data.remote.firebase

import com.example.data.local.CustomCollectionEntity
import com.example.data.local.FavoritePersonEntity
import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.local.UserPreferencesEntity

/**
 * Decides when a cloud sync is worth running and which documents need writing, so that
 * unchanged data does not use up Firestore reads and writes.
 */
object CloudSyncPolicy {
    /** Episodes in the cloud that this phone doesn't have yet, or has an older version of. */
    fun newerInCloud(cloud: List<TvProgressEntity>, local: List<TvProgressEntity>): List<TvProgressEntity> {
        val here = local.associate { Triple(it.mediaId, it.seasonNumber, it.episodeNumber) to it.updatedAt }
        return cloud.filter { c ->
            val mine = here[Triple(c.mediaId, c.seasonNumber, c.episodeNumber)]
            mine == null || c.updatedAt > mine
        }
    }

    /**
     * Rows on this device that another device has deleted: they reached the cloud before and are gone now.
     * A row that never got there (added offline, or before the first sync) is new, not deleted.
     */
    fun deletedElsewhere(local: Set<String>, cloud: Set<String>, seenInCloud: Set<String>?): Set<String> =
        local.filterTo(mutableSetOf()) { it !in cloud && it in seenInCloud.orEmpty() }

    private val reservedId = Regex("\\.{1,2}|__.*__")

    /**
     * Firestore can't use "/" in a document's id, so "Action/Comedy" is stored under a lookalike slash.
     * The real name is a field of the document, which is what every app version reads.
     */
    fun listDocumentId(name: String): String {
        val safe = name.replace('/', '\u2215')
        return if (reservedId.matches(safe)) "\u2215$safe" else safe
    }

    /** Automatic syncs (app start, reconnect) run at most this often. Manual sync ignores it. */
    const val AUTO_SYNC_INTERVAL_MS = 6 * 60 * 60 * 1000L

    fun isAutoSyncDue(lastPullAt: Long, now: Long): Boolean =
        lastPullAt <= 0L || now - lastPullAt !in 0 until AUTO_SYNC_INTERVAL_MS

    fun needsUpload(local: MediaEntity, cloud: MediaEntity?): Boolean {
        if (cloud == null) return true
        val localTs = local.lastWatchedDate ?: 0L
        val cloudTs = cloud.lastWatchedDate ?: 0L
        if (localTs != cloudTs) return localTs > cloudTs
        // Same watch date: a watched title was left alone before, and still is.
        if (localTs > 0L) return false
        // networkOrStudio and feedTags are device-only and never stored in the cloud.
        return local.copy(networkOrStudio = cloud.networkOrStudio, feedTags = cloud.feedTags) != cloud
    }

    fun needsUpload(local: CustomCollectionEntity, cloud: CustomCollectionEntity?): Boolean =
        local != cloud

    fun needsUpload(local: FavoritePersonEntity, cloud: FavoritePersonEntity?): Boolean =
        local != cloud

    fun needsUpload(local: UserPreferencesEntity, cloud: UserPreferencesEntity?): Boolean =
        cloud == null ||
            local.regionCode != cloud.regionCode ||
            local.languageCode != cloud.languageCode ||
            local.autoDetect != cloud.autoDetect ||
            local.filterCatalogByLanguage != cloud.filterCatalogByLanguage ||
            local.showStreamingProviders != cloud.showStreamingProviders

    fun needsEntitlementUpload(
        providers: Set<String>,
        streamOnMyAppsOnly: Boolean,
        cloud: FirestoreSyncManager.CloudEntitlement?
    ): Boolean =
        cloud == null ||
            cloud.streamOnMyAppsOnly != streamOnMyAppsOnly ||
            cloud.subscribedProviders.split(",").filter { it.isNotBlank() }.toSet() != providers
}
