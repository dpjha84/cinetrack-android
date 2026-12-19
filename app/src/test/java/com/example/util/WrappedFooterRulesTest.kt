package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WrappedFooterRulesTest {
    // Rough stand-in for a font: every character is the same width.
    private fun measure(perChar: Float) = { s: String -> s.length * perChar }

    @Test
    fun hookUsesApprovedCopy() {
        val hook = WrappedFooterRules.HOOK
        assertTrue(hook.startsWith("WatchPilot"))
        assertTrue(hook.contains("in your language"))
        assertTrue(hook.contains("free on Google Play"))
        assertFalse(hook.contains("forever", ignoreCase = true))
        assertFalse(hook.contains("Pro"))
    }

    @Test
    fun oneLineWhenItFits() {
        assertEquals(listOf(WrappedFooterRules.HOOK), WrappedFooterRules.lines(2000f, measure(10f)))
    }

    @Test
    fun splitsIntoPitchAndStoreLineWhenTooWide() {
        val lines = WrappedFooterRules.lines(888f, measure(15f))
        assertEquals(
            listOf("WatchPilot · what to watch tonight, on your apps, in your language", "Free on Google Play"),
            lines
        )
    }

    @Test
    fun shrinksUntilItFitsButNotBelowMin() {
        val text = "x".repeat(100)
        val measureAt = { s: String, size: Float -> s.length * size * 0.5f }
        assertEquals(17f, WrappedFooterRules.textSizeToFit(text, 888f, 28f, 16f, measureAt))
        assertEquals(16f, WrappedFooterRules.textSizeToFit(text, 100f, 28f, 16f, measureAt))
        assertEquals(28f, WrappedFooterRules.textSizeToFit("short", 888f, 28f, 16f, measureAt))
    }
}
