package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import com.example.util.OpenedInApp.Next
import org.junit.Assert.assertEquals
import org.junit.Test

class OpenedInAppTest {
    private val minute = 60_000L
    private val opened = OpenedInApp.Opened("x", 1_800_000_000_000L)

    private fun title(type: String, status: WatchStatus = WatchStatus.NONE, runtime: Int = 100) = MediaEntity(
        id = "x", title = "x", mediaType = type, releaseYear = 2020, genres = "", posterUrl = "", backdropUrl = "",
        overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = runtime, status = status.name
    )

    private fun after(minutes: Long, media: MediaEntity?) = OpenedInApp.next(opened, media, opened.at + minutes * minute)

    @Test
    fun aQuickLookIsNotAskedAbout() {
        assertEquals(Next.WAIT, after(9, title("TV_SHOW")))
        assertEquals(Next.ASK, after(10, title("TV_SHOW")))
        assertEquals(Next.WAIT, after(69, title("MOVIE")))
        assertEquals(Next.ASK, after(70, title("MOVIE")))
        assertEquals(Next.WAIT, after(59, title("MOVIE", runtime = 0)))
        assertEquals(Next.ASK, after(60, title("MOVIE", runtime = 0)))
    }

    @Test
    fun onlyWhenTheAnswerIsNotKnownYet() {
        listOf(WatchStatus.WATCHING, WatchStatus.COMPLETED, WatchStatus.DROPPED).forEach {
            assertEquals(Next.DROP, after(90, title("TV_SHOW", it)))
        }
        listOf(WatchStatus.NONE, WatchStatus.PLAN_TO_WATCH, WatchStatus.ON_HOLD).forEach {
            assertEquals(Next.ASK, after(90, title("TV_SHOW", it)))
        }
    }

    @Test
    fun forgottenAfterTwoDaysOrWithoutTheTitle() {
        assertEquals(Next.ASK, after(48 * 60, title("MOVIE")))
        assertEquals(Next.DROP, after(48 * 60 + 1, title("MOVIE")))
        assertEquals(Next.DROP, after(90, null))
    }
}
