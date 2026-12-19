package com.example.util

import com.example.util.SetupChecklist.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionCenterRulesTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L
    private val all = listOf(Step.APPS, Step.TASTE, Step.TITLES)

    @Test
    fun onlyUpdatesSinceLastOpenAreCounted() {
        val opened = now - day
        val updates = listOf(opened - 1_000, opened + 1_000, now - 10)
        assertEquals(2, ActionCenterRules.updateCount(updates, lastOpenedMs = opened))
        assertEquals(0, ActionCenterRules.updateCount(emptyList(), lastOpenedMs = opened))
    }

    @Test
    fun newUserSeesADotBeforeEverOpeningTheBell() {
        // Install day included: a dot, never a to-do count.
        assertTrue(ActionCenterRules.showSetupDot(all, emptySet(), lastOpenedMs = 0L, snoozeEndsMs = null, nowMs = now))
    }

    @Test
    fun openingTheBellClearsTheDot() {
        assertFalse(ActionCenterRules.showSetupDot(all, all.toSet(), lastOpenedMs = now - 1_000, snoozeEndsMs = null, nowMs = now))
    }

    @Test
    fun doingAStepAfterOpeningKeepsTheDotAway() {
        assertFalse(ActionCenterRules.showSetupDot(listOf(Step.TITLES), all.toSet(), now - day, null, now))
    }

    @Test
    fun aNewStepBringsTheDotBack() {
        // A guest reaches 5 titles: signing in is a step they have not seen in the bell yet.
        val seen = setOf(Step.APPS)
        assertTrue(ActionCenterRules.showSetupDot(listOf(Step.APPS, Step.SIGN_IN), seen, now - day, null, now))
    }

    @Test
    fun aSnoozeRunningOutAfterTheLastOpenBringsTheDotBack() {
        val opened = now - 3 * day
        val endsAt = now - day
        assertTrue(ActionCenterRules.showSetupDot(all, all.toSet(), opened, endsAt, now))
        // Not yet run out, or opened again since: no dot.
        assertFalse(ActionCenterRules.showSetupDot(all, all.toSet(), opened, now + day, now))
        assertFalse(ActionCenterRules.showSetupDot(all, all.toSet(), endsAt + 1_000, endsAt, now))
    }

    @Test
    fun noDotOnceSetupIsDone() {
        assertFalse(ActionCenterRules.showSetupDot(emptyList(), emptySet(), 0L, null, now))
    }

    @Test
    fun snoozeEndsTwoDaysThenSevenThenNever() {
        val at = now - day
        assertEquals(at + 2 * day, SetupChecklist.snoozeEndsAt(at, 1))
        assertEquals(at + 7 * day, SetupChecklist.snoozeEndsAt(at, 2))
        assertEquals(null, SetupChecklist.snoozeEndsAt(at, 3))
        assertEquals(null, SetupChecklist.snoozeEndsAt(0L, 0))
    }
}
