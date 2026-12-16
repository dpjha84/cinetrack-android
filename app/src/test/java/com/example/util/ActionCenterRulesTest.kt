package com.example.util

import com.example.util.SetupChecklist.Step
import org.junit.Assert.assertEquals
import org.junit.Test

class ActionCenterRulesTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    @Test
    fun badgesEachOneTapStepLeft() {
        assertEquals(3, ActionCenterRules.badgeCount(listOf(Step.APPS, Step.TASTE, Step.TITLES), setupSnoozed = false, emptyList(), lastOpenedMs = 0L))
    }

    @Test
    fun signInCountsLikeTheHomeLine() {
        // A guest with titles sees "3 of 4 done" on Home; the bell shows the same one step.
        assertEquals(1, ActionCenterRules.badgeCount(listOf(Step.SIGN_IN), setupSnoozed = false, emptyList(), lastOpenedMs = 0L))
    }

    @Test
    fun openingTheBellKeepsStepsThatAreStillLeft() {
        // Matches "Finish setting up · 2 of 3 done": one step left is one on the badge, opened or not.
        assertEquals(1, ActionCenterRules.badgeCount(listOf(Step.TITLES), setupSnoozed = false, emptyList(), lastOpenedMs = now - 1_000))
    }

    @Test
    fun badgeDropsByOneAsEachStepIsDone() {
        val opened = now - day
        val counts = listOf(
            listOf(Step.APPS, Step.TASTE, Step.TITLES),
            listOf(Step.TASTE, Step.TITLES),
            listOf(Step.TITLES),
            emptyList()
        ).map { ActionCenterRules.badgeCount(it, setupSnoozed = false, emptyList(), lastOpenedMs = opened) }
        assertEquals(listOf(3, 2, 1, 0), counts)
    }

    @Test
    fun notNowOnHomeHidesStepsFromTheBadgeToo() {
        assertEquals(0, ActionCenterRules.badgeCount(listOf(Step.APPS, Step.TITLES), setupSnoozed = true, emptyList(), lastOpenedMs = 0L))
    }

    @Test
    fun onlyUpdatesSinceLastOpenCount() {
        val opened = now - day
        val updates = listOf(opened - 1_000, opened + 1_000, now - 10)
        assertEquals(2, ActionCenterRules.badgeCount(emptyList(), setupSnoozed = false, updates, lastOpenedMs = opened))
        assertEquals(3, ActionCenterRules.badgeCount(listOf(Step.TITLES), setupSnoozed = false, updates, lastOpenedMs = opened))
    }

    @Test
    fun noSetupCountOnInstallDayButUpdatesStillShow() {
        val steps = listOf(Step.APPS, Step.TASTE, Step.TITLES)
        assertEquals(0, ActionCenterRules.badgeCount(steps, false, emptyList(), 0L, installedMs = now - 60_000, nowMs = now))
        assertEquals(1, ActionCenterRules.badgeCount(steps, false, listOf(now - 1_000), 0L, installedMs = now - 60_000, nowMs = now))
        assertEquals(3, ActionCenterRules.badgeCount(steps, false, emptyList(), 0L, installedMs = now - day - 1, nowMs = now))
    }
}
