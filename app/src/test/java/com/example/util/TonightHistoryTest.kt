package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TonightHistoryTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    @Test fun titlesAreRememberedForAWeek() {
        val first = TonightHistory.updated(emptySet(), listOf("a", "b"), now)
        val later = TonightHistory.updated(first, listOf("b", "c"), now + 5 * day)
        assertEquals(setOf("a", "b", "c"), TonightHistory.parse(later, now + 5 * day).keys)
        // "a" is a week old; "b" was shown again since.
        assertEquals(setOf("b", "c"), TonightHistory.parse(later, now + 8 * day).keys)
    }

    @Test fun damagedEntriesAreIgnored() {
        assertEquals(emptySet<String>(), TonightHistory.parse(setOf("", "x", "|5", "a|b"), now).keys)
    }
}
