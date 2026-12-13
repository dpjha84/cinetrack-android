package com.example.data.repository

import com.example.data.model.TvWatchStatus
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonProgressRulesTest {
    @Test
    fun onlyAiredOrUndatedEpisodesCount() {
        assertTrue(SeasonProgressRules.hasAired("2026-11-30", "2026-12-01"))
        assertTrue(SeasonProgressRules.hasAired("2026-12-01", "2026-12-01"))
        assertTrue(SeasonProgressRules.hasAired("", "2026-12-01"))
        assertFalse(SeasonProgressRules.hasAired("2026-12-08", "2026-12-01"))
    }

    @Test
    fun untickingOneEpisodeStopsTheSeasonShowingWatched() {
        assertEquals(TvWatchStatus.WATCHING, SeasonProgressRules.seasonStatus(TvWatchStatus.WATCHED, 9, 10))
        assertEquals(TvWatchStatus.WATCHED, SeasonProgressRules.seasonStatus(TvWatchStatus.WATCHING, 10, 10))
        assertEquals(TvWatchStatus.UNWATCHED, SeasonProgressRules.seasonStatus(TvWatchStatus.WATCHED, 0, 10))
        assertEquals(TvWatchStatus.PLAN_TO_WATCH, SeasonProgressRules.seasonStatus(TvWatchStatus.PLAN_TO_WATCH, 0, 10))
    }

    @Test
    fun clearingRestoresTheEarlierStatus() {
        assertEquals(WatchStatus.NONE, SeasonProgressRules.statusAfterClearing(WatchStatus.COMPLETED, WatchStatus.NONE))
        assertEquals(WatchStatus.WATCHING, SeasonProgressRules.statusAfterClearing(WatchStatus.WATCHING, WatchStatus.WATCHING))
        assertEquals(WatchStatus.PLAN_TO_WATCH, SeasonProgressRules.statusAfterClearing(WatchStatus.COMPLETED, null))
        assertEquals(WatchStatus.DROPPED, SeasonProgressRules.statusAfterClearing(WatchStatus.DROPPED, WatchStatus.NONE))
    }

    @Test
    fun markUpToCoversEarlierSeasonsAndSkipsSpecialsAndUnaired() {
        fun ep(n: Int, date: String = "2020-01-01") = SeasonProgressRules.EpisodeRef(n, date)
        val seasons = mapOf(
            0 to listOf(ep(1)),
            2 to listOf(ep(1), ep(2), ep(3), ep(4, "2099-01-01")),
            1 to listOf(ep(2), ep(1))
        )
        assertEquals(
            listOf(1 to 1, 1 to 2, 2 to 1, 2 to 2),
            SeasonProgressRules.episodesUpTo(seasons, 2, 2, "2026-01-01")
        )
        // Asking past the last aired episode stops at what has aired.
        assertEquals(
            listOf(1 to 1, 1 to 2, 2 to 1, 2 to 2, 2 to 3),
            SeasonProgressRules.episodesUpTo(seasons, 2, 4, "2026-01-01")
        )
    }
}
