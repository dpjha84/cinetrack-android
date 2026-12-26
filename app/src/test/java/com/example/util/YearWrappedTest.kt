package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.util.GregorianCalendar
import java.util.TimeZone

class YearWrappedTest {
    private val utc = TimeZone.getTimeZone("UTC")

    private fun time(year: Int, month: Int = 5) =
        GregorianCalendar(utc).apply { clear(); set(year, month, 10) }.timeInMillis

    private fun item(id: String, type: String, status: String, watched: Long?) = MediaEntity(
        id = id, title = id, mediaType = type, releaseYear = 2024, genres = "Drama",
        posterUrl = "", backdropUrl = "", overview = "", directorOrCreator = "", cast = "",
        communityRating = 0f, runtimeMinutes = 100, status = status, lastWatchedDate = watched
    )

    @Test
    fun countsOnlyThatYear() {
        val items = listOf(
            item("new", "MOVIE", "COMPLETED", time(2026)),
            item("old", "MOVIE", "COMPLETED", time(2025)),
            item("show", "TV_SHOW", "WATCHING", time(2026))
        )
        val progress = listOf(
            TvProgressEntity("show", 1, 0, "WATCHED", time(2026)),
            TvProgressEntity("show", 1, 1, "WATCHED", time(2026)),
            TvProgressEntity("show", 1, 2, "WATCHED", time(2025))
        )
        val stats = YearWrapped.statsFor(2026, items, progress, utc)
        assertEquals(1, stats.completedMoviesCount)
        assertEquals(1, stats.totalEpisodesLogged)
        assertEquals(200L, stats.totalTimeMinutes)
        assertFalse(YearWrapped.hasActivity(YearWrapped.statsFor(2024, items, progress, utc)))
    }

    @Test
    fun moviesTickedAsEnjoyedAreNotWatchedThisYear() {
        val ticked = EnjoyedTitle.apply(item("lagaan", "MOVIE", "NONE", null), true).copy(lastWatchedDate = time(2026))
        assertFalse(YearWrapped.hasActivity(YearWrapped.statsFor(2026, listOf(ticked), emptyList(), utc)))
    }

    @Test
    fun januaryShowsThePreviousYear() {
        assertEquals(2026, YearWrapped.wrappedYear(time(2027, 0), utc))
        assertEquals(2026, YearWrapped.wrappedYear(time(2026, 11), utc))
    }

    @Test
    fun markingAWholeShowWatchedIsNotAYearOfViewing() {
        val items = listOf(item("long", "TV_SHOW", "COMPLETED", time(2026)), item("week", "TV_SHOW", "WATCHING", time(2026)))
        val bulk = (1..62).map { TvProgressEntity("long", 1, it, "WATCHED", time(2026)) }
        // Ticked one by one over a week: each has its own time.
        val single = (1..5).map { TvProgressEntity("week", 1, it, "WATCHED", time(2026) + it * 1000L) }
        val stats = YearWrapped.statsFor(2026, items, bulk + single, utc)
        assertEquals(5, stats.totalEpisodesLogged)
    }
}
