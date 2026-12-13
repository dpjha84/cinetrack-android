package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EveningPickRulesTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_000L * day

    private fun at(y: Int, m: Int, d: Int, h: Int) = Calendar.getInstance().apply { clear(); set(y, m, d, h, 0, 0) }

    private fun show(id: String, status: String, lastWatched: Long?, type: String = "TV_SHOW") = MediaEntity(
        id = id, title = id, mediaType = type, releaseYear = 2026, genres = "",
        posterUrl = "", backdropUrl = "", overview = "", directorOrCreator = "", cast = "",
        communityRating = 7f, runtimeMinutes = 40, status = status, lastWatchedDate = lastWatched
    )

    @Test fun delayRunsLaterTodayOrTomorrow() {
        val morning = at(2026, Calendar.DECEMBER, 10, 9)
        assertEquals(10L * 60 * 60 * 1000, EveningPickRules.delayUntil(19, morning))
        val late = at(2026, Calendar.DECEMBER, 10, 20)
        assertEquals(23L * 60 * 60 * 1000, EveningPickRules.delayUntil(19, late))
        // A run that starts right on the hour queues tomorrow, not another run straight away.
        assertEquals(24L * 60 * 60 * 1000, EveningPickRules.delayUntil(19, at(2026, Calendar.DECEMBER, 10, 19)))
    }

    @Test fun pickUpNeedsThreeIdleDaysAndAWeekBetweenNudges() {
        val media = listOf(
            show("fresh", "WATCHING", now - day),
            show("idle", "WATCHING", now - 4 * day),
            show("stale", "WATCHING", now - 90 * day),
            show("done", "COMPLETED", now - 5 * day),
            show("movie", "WATCHING", now - 5 * day, type = "MOVIE"),
            show("nudged", "WATCHING", now - 5 * day)
        )
        val picked = EveningPickRules.pickUpCandidates(media, now) { if (it == "nudged") now - 2 * day else 0L }
        assertEquals(listOf("idle"), picked.map { it.id })
    }

    @Test fun nextEpisodeRollsOverToTheNextSeason() {
        val progress = listOf(
            TvProgressEntity(mediaId = "s", seasonNumber = 1, episodeNumber = 8, status = "WATCHED"),
            TvProgressEntity(mediaId = "s", seasonNumber = 1, episodeNumber = 3, status = "WATCHED"),
            TvProgressEntity(mediaId = "s", seasonNumber = 0, episodeNumber = 9, status = "WATCHED")
        )
        val last = EveningPickRules.lastWatched(progress)!!
        assertEquals(1 to 8, last)
        assertEquals(2 to 1, EveningPickRules.nextEpisode(last) { 8 })
        assertEquals(1 to 9, EveningPickRules.nextEpisode(last) { null })
        assertTrue(EveningPickRules.hasAired(2 to 1, 2 to 3))
        assertFalse(EveningPickRules.hasAired(2 to 1, 1 to 8))
        assertFalse(EveningPickRules.hasAired(2 to 1, null))
    }

    @Test fun watchlistPickSkipsRecentSuggestionsAndOtherApps() {
        val media = listOf(show("a", "PLAN_TO_WATCH", null), show("b", "PLAN_TO_WATCH", null), show("c", "WATCHING", null))
        assertEquals("b", EveningPickRules.watchlistPick(media, { it.id != "a" }, now) { 0L }?.id)
        assertNull(EveningPickRules.watchlistPick(media, { it.id == "b" }, now) { now - day })
    }

    @Test fun openedTodayCountsFromFourAm() {
        val evening = at(2026, Calendar.DECEMBER, 10, 19).timeInMillis
        assertTrue(EveningPickRules.openedToday(at(2026, Calendar.DECEMBER, 10, 9).timeInMillis, evening))
        assertFalse(EveningPickRules.openedToday(at(2026, Calendar.DECEMBER, 10, 3).timeInMillis, evening))
        assertFalse(EveningPickRules.openedToday(0L, evening))
    }

    @Test fun genericReminderOnlyOnFridayAndSaturday() {
        assertTrue(EveningPickRules.isWeekendEvening(at(2026, Calendar.DECEMBER, 11, 19)))
        assertFalse(EveningPickRules.isWeekendEvening(at(2026, Calendar.DECEMBER, 10, 19)))
    }
}
