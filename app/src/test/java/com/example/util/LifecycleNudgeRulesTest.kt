package com.example.util

import com.example.util.LifecycleNudgeRules.Destination
import com.example.util.LifecycleNudgeRules.Input
import com.example.util.LifecycleNudgeRules.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LifecycleNudgeRulesTest {
    private fun input(
        install: Int, open: Int = 0, tracked: Int = 0, signedIn: Boolean = true,
        sent: Set<Kind> = emptySet(), stage: Int = 0
    ) = Input(install, open, tracked, watchingCount = 0, watchlistCount = 0, signedIn = signedIn, sent = sent, winBackStage = stage)

    @Test fun earlyRemindersFollowTheFirstWeek() {
        assertNull(LifecycleNudgeRules.pick(input(install = 0)))
        assertEquals(Kind.BUILD_LIBRARY, LifecycleNudgeRules.pick(input(install = 1, tracked = 1)))
        assertEquals(Kind.CALENDAR, LifecycleNudgeRules.pick(input(install = 3, tracked = 2)))
        assertEquals(Kind.TONIGHT, LifecycleNudgeRules.pick(input(install = 6)))
    }

    @Test fun eachEarlyReminderNeedsItsStepToMakeSense() {
        assertNull(LifecycleNudgeRules.pick(input(install = 1, tracked = OnboardingTitleGoal.TARGET)))
        assertNull(LifecycleNudgeRules.pick(input(install = 3, tracked = 0)))
        assertNull(LifecycleNudgeRules.pick(input(install = 6, signedIn = false)))
    }

    @Test fun earlyRemindersAreSentOnce() {
        assertNull(LifecycleNudgeRules.pick(input(install = 2, sent = setOf(Kind.BUILD_LIBRARY))))
    }

    @Test fun winBackAfterAWeekThenTwoWeeksThenStops() {
        assertEquals(Kind.WIN_BACK_WEEK, LifecycleNudgeRules.pick(input(install = 30, open = 7)))
        assertNull(LifecycleNudgeRules.pick(input(install = 30, open = 10, stage = 1)))
        assertEquals(Kind.WIN_BACK_FORTNIGHT, LifecycleNudgeRules.pick(input(install = 30, open = 14, stage = 1)))
        assertNull(LifecycleNudgeRules.pick(input(install = 30, open = 40, stage = 2)))
    }

    @Test fun winBackStageOnlyMovesForward() {
        assertEquals(1, LifecycleNudgeRules.stageAfter(Kind.WIN_BACK_WEEK, 0))
        assertEquals(2, LifecycleNudgeRules.stageAfter(Kind.WIN_BACK_WEEK, 2))
        assertEquals(2, LifecycleNudgeRules.stageAfter(Kind.WIN_BACK_FORTNIGHT, 0))
        assertEquals(1, LifecycleNudgeRules.stageAfter(Kind.CALENDAR, 1))
    }

    @Test fun dayOneInvitesToTonightsPicks() {
        for (tracked in 0 until OnboardingTitleGoal.TARGET) {
            val copy = LifecycleNudgeRules.copy(Kind.BUILD_LIBRARY, tracked, watchingCount = 0, watchlistCount = 0, canOpenTonight = true)
            assertEquals("What to watch tonight?", copy.title)
            assertEquals("Pick a mood and time, and get 3 picks for tonight.", copy.body)
            assertEquals(Destination.TONIGHT, copy.destination)
        }
    }

    @Test fun dayOneLeadsHomeWhenTonightWouldAskToSignIn() {
        val used = GuestTonightTrial.FREE_SESSIONS
        val copy = LifecycleNudgeRules.copy(
            Kind.BUILD_LIBRARY, trackedCount = 1, watchingCount = 0, watchlistCount = 0,
            canOpenTonight = GuestTonightTrial.canOpen(isSignedIn = false, used = used)
        )
        assertEquals(Destination.HOME, copy.destination)
        assertFalse("must not promise picks", copy.body.contains("3 picks"))
        // Signing in lifts the limit.
        assertTrue(GuestTonightTrial.canOpen(isSignedIn = true, used = used))
    }

    @Test fun winBackCopyFitsTheLibraryAndSaysWhereItLeads() {
        val back = LifecycleNudgeRules.copy(Kind.WIN_BACK_WEEK, trackedCount = 4, watchingCount = 2, watchlistCount = 0, canOpenTonight = true)
        assertTrue(back.body.contains("2 shows"))
        assertEquals(Destination.CALENDAR, back.destination)
        val empty = LifecycleNudgeRules.copy(Kind.WIN_BACK_FORTNIGHT, trackedCount = 0, watchingCount = 0, watchlistCount = 0, canOpenTonight = true)
        assertEquals(Destination.HOME, empty.destination)
    }
}
