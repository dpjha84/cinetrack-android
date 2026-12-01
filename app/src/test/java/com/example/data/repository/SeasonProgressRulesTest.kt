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
}
