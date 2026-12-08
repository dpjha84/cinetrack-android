package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextEpisodeRulesTest {
    private fun show(id: String, status: WatchStatus, watched: Int, total: Int, last: Long) = MediaEntity(
        id = id, title = id, mediaType = "TV_SHOW", releaseYear = 0, genres = "", posterUrl = "", backdropUrl = "",
        overview = "", directorOrCreator = "", cast = "", communityRating = 0f, runtimeMinutes = 0,
        status = status.name, watchedEpisodes = watched, totalEpisodes = total, lastWatchedDate = last
    )

    @Test fun picksTheMostRecentlyWatchedShowInProgress() {
        val list = listOf(show("a", WatchStatus.WATCHING, 1, 10, 5), show("b", WatchStatus.WATCHING, 2, 8, 9), show("c", WatchStatus.COMPLETED, 8, 8, 99))
        assertEquals("b", NextEpisodeRules.pick(list, emptyList())?.mediaId)
    }

    @Test fun nothingInProgressGivesNothing() {
        assertNull(NextEpisodeRules.pick(listOf(show("c", WatchStatus.COMPLETED, 8, 8, 1)), emptyList()))
    }

    @Test fun usesFirstUnwatchedEpisodeWhenKnown() {
        val s = show("a", WatchStatus.WATCHING, 3, 10, 1)
        val p = listOf(
            TvProgressEntity("a", 1, 1, "WATCHED", 1), TvProgressEntity("a", 1, 2, "UNWATCHED", 1),
            TvProgressEntity("a", 1, 3, "UNWATCHED", 1), TvProgressEntity("a", 1, 0, "PLAN_TO_WATCH", 1)
        )
        assertEquals("Up next: S1 E2", NextEpisodeRules.upNext(s, p))
    }

    @Test fun fallsBackToCountOnlyWhenTotalIsKnown() {
        assertEquals("Up next: episode 4 of 10", NextEpisodeRules.upNext(show("a", WatchStatus.WATCHING, 3, 10, 1), emptyList()))
        assertNull(NextEpisodeRules.upNext(show("a", WatchStatus.WATCHING, 3, 0, 1), emptyList()))
    }

    @Test fun listsUpToThreeShowsMostRecentFirst() {
        val list = listOf(
            show("a", WatchStatus.WATCHING, 1, 10, 5), show("b", WatchStatus.WATCHING, 1, 10, 9),
            show("c", WatchStatus.WATCHING, 1, 10, 7), show("d", WatchStatus.WATCHING, 1, 10, 1)
        )
        assertEquals(listOf("b", "c", "a"), NextEpisodeRules.pickAll(list, emptyList()).map { it.mediaId })
    }

    @Test fun tallerWidgetShowsMoreRows() {
        assertEquals(1, NextEpisodeWidget.rowsFor(90))
        assertEquals(1, NextEpisodeWidget.rowsFor(150))
        assertEquals(2, NextEpisodeWidget.rowsFor(180))
        assertEquals(3, NextEpisodeWidget.rowsFor(250))
    }
}
