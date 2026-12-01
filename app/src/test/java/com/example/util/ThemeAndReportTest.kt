package com.example.util

import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeAndReportTest {
    @Test
    fun themeFollowsTheSystemUnlessTheUserChose() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.from(null, null))
        assertEquals(ThemeMode.DARK, ThemeMode.from(null, true))
        assertEquals(ThemeMode.LIGHT, ThemeMode.from(null, false))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.from("SYSTEM", true))
        assertTrue(ThemeMode.SYSTEM.isDark(true))
        assertFalse(ThemeMode.SYSTEM.isDark(false))
        assertFalse(ThemeMode.LIGHT.isDark(true))
    }

    @Test
    fun wrappedIsPromotedOnlyInDecemberAndJanuary() {
        val utc = TimeZone.getTimeZone("UTC")
        fun at(month: Int) = Calendar.getInstance(utc).apply {
            clear()
            set(2026, month, 15)
        }.timeInMillis
        assertTrue(YearWrapped.isSeason(at(Calendar.DECEMBER), utc))
        assertTrue(YearWrapped.isSeason(at(Calendar.JANUARY), utc))
        assertFalse(YearWrapped.isSeason(at(Calendar.NOVEMBER), utc))
    }

    @Test
    fun reportNeedsARealMessage() {
        assertFalse(ProblemReport.canSend("  help  ", ""))
        assertTrue(ProblemReport.canSend("The app froze on search", ""))
        assertEquals(32, ProblemReport.payload("message here", "", "v".repeat(50), "15", "x")["appVersion"]?.length)
    }
}
