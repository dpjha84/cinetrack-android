package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class AppOpenRulesTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val kolkata = TimeZone.getTimeZone("Asia/Kolkata")
    private val hour = 60L * 60 * 1000
    private val day = 24 * hour

    @Test fun dayIndexCountsCalendarDaysNotHours() {
        val install = 10 * day + 23 * hour // 23:00 UTC
        assertEquals(0, AppOpenRules.dayIndex(install, install + hour / 2, utc))
        assertEquals(1, AppOpenRules.dayIndex(install, install + 2 * hour, utc)) // 01:00 next day
        assertEquals(7, AppOpenRules.dayIndex(install, install + 7 * day, utc))
    }

    @Test fun dayIndexFollowsLocalTime() {
        val install = 10 * day + 17 * hour // 22:30 in Kolkata
        assertEquals(1, AppOpenRules.dayIndex(install, install + 2 * hour, kolkata))
        assertEquals(0, AppOpenRules.dayIndex(install, install + 2 * hour, utc))
    }

    @Test fun unknownOrFutureInstallIsDayZero() {
        assertEquals(0, AppOpenRules.dayIndex(0L, 50 * day, utc))
        assertEquals(0, AppOpenRules.dayIndex(50 * day, 10 * day, utc))
    }

    @Test fun newDayAndGap() {
        assertTrue(AppOpenRules.isNewDay(-1L, 5L))
        assertTrue(AppOpenRules.isNewDay(4L, 5L))
        assertFalse(AppOpenRules.isNewDay(5L, 5L))
        assertEquals(0, AppOpenRules.gapDays(-1L, 5L))
        assertEquals(3, AppOpenRules.gapDays(2L, 5L))
        assertEquals(0, AppOpenRules.gapDays(6L, 5L))
    }

    @Test fun milestonesAreLoggedOnceEachAndInOrder() {
        assertEquals(emptyList<Int>(), AppOpenRules.newMilestones(0, emptySet()))
        assertEquals(listOf(1, 3, 7), AppOpenRules.newMilestones(9, emptySet()))
        assertEquals(listOf(7), AppOpenRules.newMilestones(9, setOf(1, 3)))
    }
}
