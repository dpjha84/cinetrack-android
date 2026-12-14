package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.model.MonetizationState
import com.example.data.model.WatchStatus
import com.example.ui.viewmodel.LibraryTab
import com.example.ui.viewmodel.SortOption
import com.example.ui.viewmodel.filterAndSortLibraryForTab
import com.example.util.CaughtUpRules.Airing
import com.example.util.CaughtUpRules.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaughtUpRulesTest {
    private fun show(id: String, last: Long, status: WatchStatus = WatchStatus.WATCHING) = MediaEntity(
        id = id, title = id, mediaType = "TV_SHOW", releaseYear = 2024, genres = "", posterUrl = "", backdropUrl = "",
        overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = 40,
        status = status.name, lastWatchedDate = last
    )

    private fun p(s: Int, e: Int, status: String = "WATCHED") = TvProgressEntity("x", s, e, status)

    @Test fun watchedEpisodesKeepsOnlyWatchedRegularEpisodes() {
        val watched = CaughtUpRules.watchedEpisodes(
            listOf(p(1, 1), p(1, 2, "UNWATCHED"), p(0, 1), p(2, 3))
        )
        assertEquals(setOf(1 to 1, 2 to 3), watched)
    }

    @Test fun caughtUpOnlyWhenLatestAiredEpisodeIsWatched() {
        val airing = Airing(lastSeason = 2, lastEpisode = 4, nextAirDate = "2026-03-14", nextSeason = 2, nextEpisode = 5)

        val upToDate = CaughtUpRules.stateFor(airing, setOf(2 to 3, 2 to 4))!!
        assertTrue(upToDate.caughtUp)
        assertEquals("2026-03-14", upToDate.nextAirDate)

        assertFalse(CaughtUpRules.stateFor(airing, setOf(2 to 3))!!.caughtUp)
    }

    @Test fun unknownWhenTmdbHasNoUsableLatestEpisode() {
        assertNull(CaughtUpRules.stateFor(null, emptySet()))
        assertNull(CaughtUpRules.stateFor(Airing(0, 1, null, null, null), setOf(0 to 1)))
        assertNull(CaughtUpRules.stateFor(Airing(1, 0, null, null, null), emptySet()))
        assertNull(CaughtUpRules.stateFor(Airing(1, 2, "", 1, 3), setOf(1 to 2))!!.nextAirDate)
    }

    @Test fun nextEpisodeSortPutsReadyShowsFirstThenCaughtUpBySoonestDate() {
        val items = listOf(
            show("readyOld", last = 1), show("readyNew", last = 9),
            show("noDate", last = 50), show("later", last = 40), show("soon", last = 30)
        )
        val states = mapOf(
            "readyOld" to State(false, "2026-01-01", 1, 2),
            "noDate" to State(true, null, null, null),
            "later" to State(true, "2026-05-01", 3, 1),
            "soon" to State(true, "2026-03-14", 2, 5)
        )
        val expected = listOf("readyNew", "readyOld", "soon", "later", "noDate")

        assertEquals(expected, CaughtUpRules.sortByNextEpisode(items, states).map { it.id })
        assertEquals(
            expected,
            filterAndSortLibraryForTab(
                items = items,
                tab = LibraryTab.WATCHING,
                sort = SortOption.NEXT_EPISODE,
                collection = null,
                monState = MonetizationState(),
                regionCode = "US",
                caughtUp = states
            ).map { it.id }
        )
    }
}
