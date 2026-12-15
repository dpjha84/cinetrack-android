package com.example.util

import com.example.util.SetupChecklist.Step
import org.junit.Assert.assertEquals
import org.junit.Test

class ActionCenterRulesTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    @Test
    fun neverOpenedBadgesEachOneTapStep() {
        assertEquals(3, ActionCenterRules.badgeCount(listOf(Step.APPS, Step.TASTE, Step.TITLES), emptyList(), lastOpenedMs = 0L, nowMs = now))
    }

    @Test
    fun signInNeverAddsToTheBadge() {
        assertEquals(0, ActionCenterRules.badgeCount(listOf(Step.SIGN_IN), emptyList(), lastOpenedMs = 0L, nowMs = now))
    }

    @Test
    fun openingClearsSetupUntilAWeekLater() {
        val steps = listOf(Step.APPS)
        assertEquals(0, ActionCenterRules.badgeCount(steps, emptyList(), lastOpenedMs = now - day, nowMs = now))
        assertEquals(1, ActionCenterRules.badgeCount(steps, emptyList(), lastOpenedMs = now - 7 * day, nowMs = now))
    }

    @Test
    fun onlyUpdatesSinceLastOpenCount() {
        val opened = now - day
        val updates = listOf(opened - 1_000, opened + 1_000, now - 10)
        assertEquals(2, ActionCenterRules.badgeCount(emptyList(), updates, lastOpenedMs = opened, nowMs = now))
    }
}
