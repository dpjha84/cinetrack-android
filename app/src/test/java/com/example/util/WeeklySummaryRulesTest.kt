package com.example.util

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklySummaryRulesTest {
    @Test
    fun saysNothingForAnEmptyLibrary() {
        assertNull(WeeklySummaryRules.message(0, 0, 0))
    }

    @Test
    fun mentionsActivityAndWhatIsInProgress() {
        assertEquals(
            "You updated 1 title this week. 2 titles still in progress.",
            WeeklySummaryRules.message(1, 2, 5)
        )
        assertEquals("5 titles waiting on your watchlist.", WeeklySummaryRules.message(0, 0, 5))
    }

    @Test
    fun nextRunIsSundayEvening() {
        // Wednesday 2 December 2026, 18:00 -> Sunday 6 December, 18:00.
        val now = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.DECEMBER, 2, 18, 0, 0)
        }
        assertEquals(4L * 24 * 60 * 60 * 1000, WeeklySummaryRules.delayUntilSundayEvening(now))
    }
    @Test
    fun aRunExactlyOnSundayEveningQueuesTheNextSunday() {
        // Sunday 6 December 2026, 18:00 -> Sunday 13 December, 18:00 (the chain never repeats at once).
        val now = at(6, 18, 0)
        assertEquals(7L * 24 * 60 * 60 * 1000, WeeklySummaryRules.delayUntilSundayEvening(now))
    }

    @Test
    fun onlySendsFromSundayEveningUntilMondayNoon() {
        assertTrue(WeeklySummaryRules.isSummaryWindow(at(6, 18, 0)))
        assertTrue(WeeklySummaryRules.isSummaryWindow(at(6, 23, 30)))
        assertTrue(WeeklySummaryRules.isSummaryWindow(at(7, 11, 59)))
        assertFalse(WeeklySummaryRules.isSummaryWindow(at(6, 17, 59)))
        assertFalse(WeeklySummaryRules.isSummaryWindow(at(7, 12, 0)))
        // Held back until Wednesday: wait for the next Sunday instead.
        assertFalse(WeeklySummaryRules.isSummaryWindow(at(9, 19, 0)))
    }

    private fun at(day: Int, hour: Int, minute: Int): Calendar = Calendar.getInstance().apply {
        clear()
        set(2026, Calendar.DECEMBER, day, hour, minute, 0)
    }
}