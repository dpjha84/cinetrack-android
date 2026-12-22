package com.example.data

import com.example.data.local.MediaEntity
import com.example.data.remote.firebase.CloudSyncPolicy
import com.example.data.remote.firebase.FirestoreSyncManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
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

    @Test
    fun onlyEpisodesThatAreNewOrNewerInTheCloudAreSaved() {
        fun ep(number: Int, at: Long) = com.example.data.local.TvProgressEntity("tmdb_tv_1", 1, number, "WATCHED", at)
        val newer = CloudSyncPolicy.newerInCloud(
            cloud = listOf(ep(1, 50), ep(2, 50), ep(3, 50), ep(4, 50)),
            local = listOf(ep(2, 40), ep(3, 50), ep(4, 60))
        )
        assertEquals(listOf(1, 2), newer.map { it.episodeNumber })
    }
}
