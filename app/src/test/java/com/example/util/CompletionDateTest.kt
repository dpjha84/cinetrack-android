package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CompletionDateTest {
    private fun item(status: WatchStatus, completedOn: Long? = null, last: Long? = null) = MediaEntity(
        id = "tmdb_m_1", title = "T", mediaType = "MOVIE", releaseYear = 2024, genres = "", posterUrl = "p", backdropUrl = "",
        overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = 100,
        status = status.name, lastWatchedDate = last, completedOn = completedOn
    )

    @Test fun newlyCompletedGetsTheCurrentTime() {
        val r = CompletionDate.apply(item(WatchStatus.WATCHING), item(WatchStatus.COMPLETED), now = 500L)
        assertEquals(500L, r.completedOn)
    }

    @Test fun staysFixedWhileStillCompleted() {
        val before = item(WatchStatus.COMPLETED, completedOn = 100L)
        val r = CompletionDate.apply(before, before.copy(userRating = 4f), now = 900L)
        assertEquals(100L, r.completedOn)
    }

    @Test fun olderCompletedTitleWithoutDateIsNotInvented() {
        val before = item(WatchStatus.COMPLETED, completedOn = null, last = 50L)
        val r = CompletionDate.apply(before, before.copy(isFavorite = true), now = 900L)
        assertNull(r.completedOn)
        assertEquals(50L, CompletionDate.finishedAt(r))
    }

    @Test fun leavingCompletedClearsAndRecompletingSetsAgain() {
        val done = item(WatchStatus.COMPLETED, completedOn = 100L)
        val back = CompletionDate.apply(done, done.copy(status = WatchStatus.WATCHING.name), now = 200L)
        assertNull(back.completedOn)
        val again = CompletionDate.apply(back, back.copy(status = WatchStatus.COMPLETED.name), now = 300L)
        assertEquals(300L, again.completedOn)
    }

    @Test fun wrappedPrefersCompletionDate() {
        assertEquals(10L, CompletionDate.finishedAt(item(WatchStatus.COMPLETED, completedOn = 10L, last = 99L)))
    }
}
