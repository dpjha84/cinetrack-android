package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayRulesTest {
    private val day = 24L * 60 * 60 * 1000

    @Test fun episodeIsFreshOnItsDayAndTheNext() {
        assertTrue(TodayRules.isFreshEpisode("2026-12-10", "2026-12-10", "2026-12-09"))
        assertTrue(TodayRules.isFreshEpisode("2026-12-09", "2026-12-10", "2026-12-09"))
        assertFalse(TodayRules.isFreshEpisode("2026-12-08", "2026-12-10", "2026-12-09"))
        assertFalse(TodayRules.isFreshEpisode("", "2026-12-10", "2026-12-09"))
    }

    @Test fun firstRunNeverFloodsArrivals() {
        val seeded = TodayRules.updateArrivals(emptyMap(), setOf("a", "b"), 100 * day, firstRun = true)
        assertEquals(emptyList<String>(), TodayRules.recentArrivals(seeded, 100 * day))
        val later = TodayRules.updateArrivals(seeded, setOf("a", "b", "c"), 101 * day, firstRun = false)
        assertEquals(listOf("c"), TodayRules.recentArrivals(later, 102 * day))
        assertEquals(emptyList<String>(), TodayRules.recentArrivals(later, 109 * day))
        // Leaving the apps forgets it, so coming back later counts as new again.
        assertEquals(setOf("a"), TodayRules.updateArrivals(later, setOf("a"), 103 * day, false).keys)
    }

    @Test fun mergeKeepsOneCardPerTitle() {
        val ep = TodayItem("x", "X", "", TodayItem.Kind.NEW_EPISODE, "S1 E2")
        val app = TodayItem("x", "X", "", TodayItem.Kind.ON_MY_APPS, "Netflix")
        val other = TodayItem("y", "Y", "", TodayItem.Kind.ON_MY_APPS, "Netflix")
        assertEquals(listOf(ep, other), TodayRules.merge(listOf(ep), listOf(app, other)))
    }
}
