package com.example.util

import com.example.util.SetupChecklist.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupChecklistTest {

    @Test fun newGuestGetsTheSameStepsAndNoSignInAtZeroTitles() {
        val p = SetupChecklist.progress(isSignedIn = false, hasApps = false, pickedGenresOrPeople = false, titlesAdded = 0)
        assertEquals(listOf(Step.APPS, Step.TASTE, Step.TITLES), p.missing)
        assertEquals(3, p.total)
    }

    @Test fun guestIsAskedToSaveOnlyOnceThereAreTitlesToLose() {
        val four = SetupChecklist.progress(isSignedIn = false, hasApps = true, pickedGenresOrPeople = true, titlesAdded = 4)
        assertTrue(four.missing.isEmpty())
        val five = SetupChecklist.progress(isSignedIn = false, hasApps = true, pickedGenresOrPeople = true, titlesAdded = 5)
        assertEquals(listOf(Step.SIGN_IN), five.missing)
        assertEquals(4, five.total)
        assertEquals(3, five.done)
    }

    @Test fun signedInUsersAreNeverAskedToSignIn() {
        val p = SetupChecklist.progress(isSignedIn = true, hasApps = true, pickedGenresOrPeople = true, titlesAdded = 40)
        assertFalse(Step.SIGN_IN in p.missing)
        assertEquals(3, p.total)
    }

    @Test fun signedInUserWhoSkippedEverythingSeesAllThreeAppsFirst() {
        val p = SetupChecklist.progress(isSignedIn = true, hasApps = false, pickedGenresOrPeople = false, titlesAdded = 0)
        assertEquals(listOf(Step.APPS, Step.TASTE, Step.TITLES), p.missing)
        assertEquals(0, p.done)
        assertEquals(3, p.total)
    }

    @Test fun aLibraryCountsAsTasteSoLongTimeUsersAreNotAskedForGenres() {
        val p = SetupChecklist.progress(isSignedIn = true, hasApps = true, pickedGenresOrPeople = false, titlesAdded = 40)
        assertTrue(p.missing.isEmpty())
    }

    @Test fun onlyWhatIsMissingIsListed() {
        val p = SetupChecklist.progress(isSignedIn = true, hasApps = true, pickedGenresOrPeople = false, titlesAdded = 1)
        assertEquals(listOf(Step.TASTE, Step.TITLES), p.missing)
        assertEquals(1, p.done)
    }

    @Test fun notNowHidesForAWeekOnly() {
        val now = 1_000_000_000_000L
        assertFalse(SetupChecklist.isSnoozed(0L, now))
        assertTrue(SetupChecklist.isSnoozed(now - 6L * 24 * 60 * 60 * 1000, now))
        assertFalse(SetupChecklist.isSnoozed(now - 8L * 24 * 60 * 60 * 1000, now))
    }
}
