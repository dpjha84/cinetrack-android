package com.example.util

import com.example.util.SetupChecklist.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupChecklistTest {

    @Test fun guestWhoSkippedEverythingSeesAllFourAppsFirst() {
        val p = SetupChecklist.progress(hasApps = false, hasTaste = false, titlesAdded = 0, isSignedIn = false)
        assertEquals(listOf(Step.APPS, Step.TASTE, Step.TITLES, Step.SIGN_IN), p.missing)
        assertEquals(0, p.done)
        assertEquals(4, p.total)
    }

    @Test fun signedInUsersAreNotAskedToSignIn() {
        val p = SetupChecklist.progress(hasApps = true, hasTaste = false, titlesAdded = 1, isSignedIn = true)
        assertEquals(listOf(Step.TASTE, Step.TITLES), p.missing)
        assertEquals(1, p.done)
        assertEquals(3, p.total)
    }

    @Test fun guestWithEverythingElseDoneIsOnlyAskedToSignIn() {
        val p = SetupChecklist.progress(hasApps = true, hasTaste = true, titlesAdded = 5, isSignedIn = false)
        assertEquals(listOf(Step.SIGN_IN), p.missing)
        assertEquals(3, p.done)
    }

    @Test fun completeWhenAllDone() {
        assertTrue(SetupChecklist.progress(hasApps = true, hasTaste = true, titlesAdded = 3, isSignedIn = true).missing.isEmpty())
    }

    @Test fun notNowHidesForAWeekOnly() {
        val now = 1_000_000_000_000L
        assertFalse(SetupChecklist.isSnoozed(0L, now))
        assertTrue(SetupChecklist.isSnoozed(now - 6L * 24 * 60 * 60 * 1000, now))
        assertFalse(SetupChecklist.isSnoozed(now - 8L * 24 * 60 * 60 * 1000, now))
    }
}
