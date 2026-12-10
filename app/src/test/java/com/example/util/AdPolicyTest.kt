package com.example.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdPolicyTest {
    private val day = 24L * 60 * 60 * 1000

    @Test fun firstWeekIsAdFree() {
        val installed = 1_000 * day
        assertTrue(AdPolicy.inAdFreeWeek(installed, installed + 6 * day))
        assertFalse(AdPolicy.inAdFreeWeek(installed, installed + 7 * day))
        assertFalse(AdPolicy.inAdFreeWeek(0L, installed)) // unknown install time: normal rules
    }
}
