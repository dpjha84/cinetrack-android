package com.example.util

import com.example.util.EpisodeAlertRules.ToggleResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpisodeAlertRulesTest {
    private val three = listOf("a", "b", "c")

    @Test
    fun freeStopsAtThreeShowsButCanRemove() {
        assertEquals(three to ToggleResult.LIMIT_REACHED, EpisodeAlertRules.toggle(three, "d", isPro = false))
        assertEquals(listOf("a", "c") to ToggleResult.REMOVED, EpisodeAlertRules.toggle(three, "b", isPro = false))
        assertEquals((three + "d") to ToggleResult.ADDED, EpisodeAlertRules.toggle(three, "d", isPro = true))
    }

    @Test
    fun checksPickedShowsAndAllWatchingForPro() {
        val picked = listOf("a", "b", "c", "d")
        assertEquals(three, EpisodeAlertRules.showsToCheck(picked, listOf("w"), isPro = false, proAlertsOn = false))
        assertEquals(picked, EpisodeAlertRules.showsToCheck(picked, listOf("w"), isPro = true, proAlertsOn = false))
        assertEquals(
            picked + "w",
            EpisodeAlertRules.showsToCheck(picked, listOf("a", "w"), isPro = true, proAlertsOn = true)
        )
    }

    @Test
    fun onlyLaterEpisodesNotify() {
        val s1e9 = EpisodeAlertRules.episodeKey(1, 9)
        val s2e1 = EpisodeAlertRules.episodeKey(2, 1)
        assertFalse(EpisodeAlertRules.isNewEpisode(null, s1e9))
        assertFalse(EpisodeAlertRules.isNewEpisode(s1e9, s1e9))
        assertFalse(EpisodeAlertRules.isNewEpisode(s2e1, s1e9))
        assertTrue(EpisodeAlertRules.isNewEpisode(s1e9, s2e1))
    }

    @Test
    fun batchDropIsReportedAsARange() {
        val s1e12 = EpisodeAlertRules.episodeKey(1, 12)
        // E13 to E16 all came out on the same day.
        assertEquals(13, EpisodeAlertRules.firstNewEpisode(s1e12, season = 1, episode = 16))
        // One new episode.
        assertEquals(16, EpisodeAlertRules.firstNewEpisode(EpisodeAlertRules.episodeKey(1, 15), 1, 16))
        // A new season counts from its first episode.
        assertEquals(1, EpisodeAlertRules.firstNewEpisode(s1e12, season = 2, episode = 3))
    }
}
