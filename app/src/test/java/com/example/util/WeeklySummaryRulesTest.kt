package com.example.util

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
