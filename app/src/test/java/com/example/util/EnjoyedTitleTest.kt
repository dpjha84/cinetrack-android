package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnjoyedTitleTest {
    private fun title(type: String = "MOVIE", status: WatchStatus = WatchStatus.NONE) = MediaEntity(
        id = "tmdb_1", title = "Lagaan", mediaType = type, releaseYear = 2001, genres = "Drama", posterUrl = "", backdropUrl = "",
        overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = 224, status = status.name
    )

    @Test
    fun anEnjoyedMovieIsCompletedAndUntickingUndoesIt() {
        val untouched = title()
        val ticked = EnjoyedTitle.apply(untouched, true)
        assertTrue(ticked.isFavorite)
        assertEquals(WatchStatus.COMPLETED, ticked.getWatchStatusEnum())
        assertEquals(untouched, EnjoyedTitle.apply(ticked, false))
    }

    @Test
    fun itIsNotCountedAsFinishedThisYear() {
        val now = System.currentTimeMillis()
        val ticked = EnjoyedTitle.apply(title(), true).copy(lastWatchedDate = now)
        assertEquals(CompletionDate.UNKNOWN, CompletionDate.finishedAt(ticked))
        // Rating it later doesn't give it a date either.
        val rated = CompletionDate.apply(ticked, ticked.copy(userRating = 5f), now)
        assertEquals(CompletionDate.UNKNOWN, rated.completedOn)
    }

    @Test
    fun aSeriesKeepsNoStatus() {
        val ticked = EnjoyedTitle.apply(title("TV_SHOW"), true)
        assertTrue(ticked.isFavorite)
        assertEquals(WatchStatus.NONE, ticked.getWatchStatusEnum())
        assertNull(ticked.completedOn)
    }

    @Test
    fun aStatusChosenByThePersonStays() {
        listOf(WatchStatus.PLAN_TO_WATCH, WatchStatus.WATCHING, WatchStatus.DROPPED).forEach {
            assertEquals(it, EnjoyedTitle.apply(title(status = it), true).getWatchStatusEnum())
        }
        val finished = title(status = WatchStatus.COMPLETED).copy(completedOn = 123L, isFavorite = true)
        assertEquals(finished.copy(isFavorite = false), EnjoyedTitle.apply(finished, false))
    }
}
