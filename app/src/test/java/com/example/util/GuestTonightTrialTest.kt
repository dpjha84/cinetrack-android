package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestTonightTrialTest {

    @Test
    fun guestsGetThreeSessionsThenTheAsk() {
        assertTrue(GuestTonightTrial.canOpen(isSignedIn = false, used = 0))
        assertTrue(GuestTonightTrial.canOpen(isSignedIn = false, used = 2))
        assertFalse(GuestTonightTrial.canOpen(isSignedIn = false, used = 3))
        assertFalse(GuestTonightTrial.canOpen(isSignedIn = false, used = 7))
    }

    @Test
    fun signedInPeopleAreNeverLimitedOrCounted() {
        assertTrue(GuestTonightTrial.canOpen(isSignedIn = true, used = 99))
        assertFalse(GuestTonightTrial.shouldCount(isSignedIn = true, firstPicksInSession = true))
        assertNull(GuestTonightTrial.note(isSignedIn = true, used = 0))
    }

    @Test
    fun onlyTheFirstPicksOfASessionCount() {
        assertTrue(GuestTonightTrial.shouldCount(isSignedIn = false, firstPicksInSession = true))
        // Changing mood or time inside the same session does not use another one.
        assertFalse(GuestTonightTrial.shouldCount(isSignedIn = false, firstPicksInSession = false))
    }

    @Test
    fun theOpeningThatEndsSetupIsNotCounted() {
        assertFalse(GuestTonightTrial.shouldCount(isSignedIn = false, firstPicksInSession = true, firstOpening = true))
    }

    @Test
    fun noteShowsWhatIsLeft() {
        assertEquals("2 free picks left · Sign in free for unlimited", GuestTonightTrial.note(false, used = 1))
        assertEquals("1 free pick left · Sign in free for unlimited", GuestTonightTrial.note(false, used = 2))
        assertEquals("Last free pick · Sign in free for unlimited", GuestTonightTrial.note(false, used = 3))
        assertEquals(0, GuestTonightTrial.remaining(5))
    }

    @Test
    fun theAskNamesWhatTheyKeep() {
        assertEquals(
            "Sign in free for unlimited picks. Your 7 titles, apps and taste come with you.",
            GuestTonightTrial.signInReason(7)
        )
    }
}
