package com.example.data

import com.example.data.local.MediaEntity
import com.example.data.remote.firebase.CloudSyncPolicy
import com.example.data.remote.firebase.FirestoreSyncManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncPolicyTest {
    private val title = MediaEntity(
        id = "m1", title = "Title", mediaType = "MOVIE", releaseYear = 2024, genres = "",
        posterUrl = "", backdropUrl = "", overview = "", directorOrCreator = "", cast = "",
        communityRating = 7.1f, runtimeMinutes = 100, status = "WATCHLIST", createdAt = 1L
    )

    @Test
    fun unchangedUnwatchedTitleIsNotUploadedAgain() {
        assertFalse(CloudSyncPolicy.needsUpload(title.copy(feedTags = "POPULAR"), title))
    }

    @Test
    fun newOrChangedTitlesAreUploaded() {
        assertTrue(CloudSyncPolicy.needsUpload(title, null))
        assertTrue(CloudSyncPolicy.needsUpload(title.copy(isFavorite = true), title))
        assertTrue(CloudSyncPolicy.needsUpload(title.copy(lastWatchedDate = 5L), title))
        assertFalse(CloudSyncPolicy.needsUpload(title, title.copy(lastWatchedDate = 5L)))
    }

    @Test
    fun automaticSyncWaitsForTheInterval() {
        val last = 1_000_000L
        assertTrue(CloudSyncPolicy.isAutoSyncDue(0L, last))
        assertFalse(CloudSyncPolicy.isAutoSyncDue(last, last + 1))
        assertTrue(CloudSyncPolicy.isAutoSyncDue(last, last + CloudSyncPolicy.AUTO_SYNC_INTERVAL_MS))
        assertTrue(CloudSyncPolicy.isAutoSyncDue(last, last - 1))
    }

    @Test
    fun entitlementProviderOrderDoesNotMatter() {
        val cloud = FirestoreSyncManager.CloudEntitlement("B,A", false)
        assertFalse(CloudSyncPolicy.needsEntitlementUpload(setOf("A", "B"), false, cloud))
        assertTrue(CloudSyncPolicy.needsEntitlementUpload(setOf("A"), false, cloud))
    }
}
