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

    @Test fun onlyTitlesThatMoveOntoTheAppsAreArrivals() {
        // First sighting: already on the apps is never "new"; off the apps is tracked.
        val seeded = TodayRules.updateArrivals(emptyMap(), mapOf("a" to true, "b" to false), 100 * day)
        assertEquals(emptyList<String>(), TodayRules.recentArrivals(seeded, 100 * day))
        // b moves onto the apps; c is added to the watchlist while already streaming there.
        val later = TodayRules.updateArrivals(seeded, mapOf("a" to true, "b" to true, "c" to true), 101 * day)
        assertEquals(listOf("b"), TodayRules.recentArrivals(later, 102 * day))
        assertEquals(emptyList<String>(), TodayRules.recentArrivals(later, 109 * day))
        // Leaving the apps and coming back counts as new again; leaving the watchlist forgets it.
        val left = TodayRules.updateArrivals(later, mapOf("a" to false, "b" to true), 103 * day)
        assertEquals(setOf("a", "b"), left.keys)
        val back = TodayRules.updateArrivals(left, mapOf("a" to true, "b" to true), 104 * day)
        assertEquals(listOf("a", "b"), TodayRules.recentArrivals(back, 104 * day))
    }

    @Test fun unknownAvailabilityAndAppChangesAreNotArrivals() {
        // Not looked up yet: not tracked, so a later lookup that finds it on the apps isn't "new".
        val unknown = TodayRules.updateArrivals(emptyMap(), mapOf("a" to null), 100 * day)
        assertTrue(unknown.isEmpty())
        val found = TodayRules.updateArrivals(unknown, mapOf("a" to true), 101 * day)
        assertEquals(emptyList<String>(), TodayRules.recentArrivals(found, 101 * day))
        // A known state survives a refresh where availability is temporarily unknown.
        val off = TodayRules.updateArrivals(emptyMap(), mapOf("b" to false), 100 * day)
        assertEquals(off, TodayRules.updateArrivals(off, mapOf("b" to null), 101 * day))
        // Adding a new app isn't the title arriving.
        val subscribed = TodayRules.updateArrivals(off, mapOf("b" to true), 101 * day, appsChanged = true)
        assertEquals(emptyList<String>(), TodayRules.recentArrivals(subscribed, 101 * day))
    }

    @Test fun mergeKeepsOneCardPerTitle() {
        val ep = TodayItem("x", "X", "", TodayItem.Kind.NEW_EPISODE, "S1 E2")
        val app = TodayItem("x", "X", "", TodayItem.Kind.ON_MY_APPS, "Netflix")
        val other = TodayItem("y", "Y", "", TodayItem.Kind.ON_MY_APPS, "Netflix")
        assertEquals(listOf(ep, other), TodayRules.merge(listOf(ep), listOf(app, other)))
    }
}
