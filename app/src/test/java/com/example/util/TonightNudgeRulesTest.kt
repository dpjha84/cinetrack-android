package com.example.util

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TonightNudgeRulesTest {
    private fun at(y: Int, m: Int, d: Int, h: Int) = Calendar.getInstance().apply {
        clear(); set(y, m, d, h, 0, 0)
    }

    @Test fun fromMondayWaitsUntilFridaySixPm() {
        val now = at(2026, Calendar.DECEMBER, 7, 9) // Monday
        val target = Calendar.getInstance().apply { timeInMillis = now.timeInMillis + TonightNudgeRules.delayUntilFridayEvening(now) }
        assertEquals(Calendar.FRIDAY, target.get(Calendar.DAY_OF_WEEK))
        assertEquals(18, target.get(Calendar.HOUR_OF_DAY))
        assertEquals(11, target.get(Calendar.DAY_OF_MONTH))
    }

    @Test fun fridayAfterSixWaitsAWeek() {
        val now = at(2026, Calendar.DECEMBER, 11, 19)
        assertTrue(TonightNudgeRules.delayUntilFridayEvening(now) > 6L * 24 * 60 * 60 * 1000)
    }

    @Test fun cloudChoicesAreAdoptedOnlyWhenNewerThanThisDevice() {
        assertTrue(AlertChoices.shouldAdoptCloud(localChangedAt = 100, cloudUpdatedAt = 200))
        assertEquals(false, AlertChoices.shouldAdoptCloud(localChangedAt = 300, cloudUpdatedAt = 200))
        assertEquals(false, AlertChoices.shouldAdoptCloud(localChangedAt = 0, cloudUpdatedAt = 0))
    }
}
