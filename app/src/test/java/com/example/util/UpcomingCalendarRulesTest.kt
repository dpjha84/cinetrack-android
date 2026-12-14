package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import com.example.util.UpcomingCalendarRules.Entry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class UpcomingCalendarRulesTest {
    private fun m(
        id: String, type: String, status: WatchStatus, year: Int = 2026, favorite: Boolean = false, last: Long? = null
    ) = MediaEntity(
        id = id, title = id, mediaType = type, releaseYear = year, genres = "", posterUrl = "", backdropUrl = "",
        overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = 40,
        status = status.name, isFavorite = favorite, lastWatchedDate = last
    )

    private fun e(id: String, date: String, movie: Boolean = false, title: String = id, ep: Int? = 2) =
        Entry(id, title, "", date, movie, season = if (movie) null else 1, episode = if (movie) null else ep)

    @Test fun candidatesRankWatchingShowsFirstAndSkipWatchedMovies() {
        val list = listOf(
            m("finished", "TV_SHOW", WatchStatus.COMPLETED),
            m("oldMovie", "MOVIE", WatchStatus.PLAN_TO_WATCH, year = 2010),
            m("newMovie", "MOVIE", WatchStatus.PLAN_TO_WATCH),
            m("seenMovie", "MOVIE", WatchStatus.COMPLETED, favorite = true),
            m("saved", "TV_SHOW", WatchStatus.PLAN_TO_WATCH),
            m("watchingOld", "TV_SHOW", WatchStatus.WATCHING, last = 1L),
            m("watchingNew", "TV_SHOW", WatchStatus.WATCHING, last = 9L),
            m("untracked", "TV_SHOW", WatchStatus.NONE)
        )
        assertEquals(
            listOf("watchingNew", "watchingOld", "saved", "newMovie", "finished"),
            UpcomingCalendarRules.candidates(list, currentYear = 2026).map { it.id }
        )
        assertEquals(2, UpcomingCalendarRules.candidates(list, currentYear = 2026, limit = 2).size)
    }

    @Test fun groupKeepsTheWindowDedupesAndSortsShowsBeforeMovies() {
        val days = UpcomingCalendarRules.group(
            listOf(
                e("past", "2026-03-09"),
                e("movie", "2026-03-10", movie = true),
                e("b", "2026-03-10", title = "Beta"),
                e("a", "2026-03-10", title = "alpha"),
                e("a", "2026-03-10", title = "alpha"),
                e("later", "2026-03-12"),
                e("bad", "2026-02-30"),
                e("far", "2026-12-31")
            ),
            today = "2026-03-10",
            horizonDays = 30
        )
        assertEquals(listOf("2026-03-10", "2026-03-12"), days.map { it.date })
        assertEquals(listOf("a", "b", "movie"), days[0].entries.map { it.mediaId })
    }

    @Test fun dayLabels() {
        val today = "2026-03-10" // a Tuesday
        assertEquals("Today", UpcomingCalendarRules.dayLabel(today, today, Locale.US))
        assertEquals("Tomorrow", UpcomingCalendarRules.dayLabel("2026-03-11", today, Locale.US))
        assertEquals("Friday", UpcomingCalendarRules.dayLabel("2026-03-13", today, Locale.US))
        assertEquals("Sat, 21 Mar", UpcomingCalendarRules.dayLabel("2026-03-21", today, Locale.US))
        assertEquals("soon", UpcomingCalendarRules.dayLabel("soon", today, Locale.US))
    }

    @Test fun detailLabels() {
        assertEquals("Release day", UpcomingCalendarRules.detailLabel(e("m", "2026-03-10", movie = true)))
        assertEquals("Series premiere", UpcomingCalendarRules.detailLabel(Entry("s", "s", "", "2026-03-10", false, 1, 1)))
        assertEquals("Season 3 premiere", UpcomingCalendarRules.detailLabel(Entry("s", "s", "", "2026-03-10", false, 3, 1)))
        assertEquals("S2 E5 · Reunion", UpcomingCalendarRules.detailLabel(Entry("s", "s", "", "2026-03-10", false, 2, 5, "Reunion")))
        assertEquals("S2 E5", UpcomingCalendarRules.detailLabel(Entry("s", "s", "", "2026-03-10", false, 2, 5, "Episode 5")))
        assertEquals("Season 2", UpcomingCalendarRules.detailLabel(Entry("s", "s", "", "2026-03-10", false, 2, null)))
        assertEquals("New episode", UpcomingCalendarRules.detailLabel(Entry("s", "s", "", "2026-03-10", false)))
    }

    @Test fun countWithinAWeekAndDaysUntil() {
        val days = UpcomingCalendarRules.group(
            listOf(e("a", "2026-03-10"), e("b", "2026-03-10", title = "b"), e("c", "2026-03-16"), e("d", "2026-03-17")),
            today = "2026-03-10"
        )
        assertEquals(3, UpcomingCalendarRules.countWithin(days, "2026-03-10", 7))
        assertEquals(7, UpcomingCalendarRules.daysUntil("2026-03-17", "2026-03-10"))
        assertNull(UpcomingCalendarRules.daysUntil("tbd", "2026-03-10"))
    }

    @Test fun todayFollowsTheGivenZone() {
        val ms = 1_773_100_800_000L // 2026-03-10T00:00:00Z
        assertEquals("2026-03-10", UpcomingCalendarRules.todayString(ms, TimeZone.getTimeZone("UTC")))
        assertEquals("2026-03-09", UpcomingCalendarRules.todayString(ms, TimeZone.getTimeZone("America/New_York")))
    }
}
