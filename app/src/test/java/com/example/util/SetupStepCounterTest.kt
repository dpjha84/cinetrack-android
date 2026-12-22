package com.example.util

import com.example.util.SetupChecklist.Step
import org.junit.Assert.assertEquals
import org.junit.Test

class SetupStepCounterTest {
    private val counter = SetupStepCounter()

    @Test fun whatIsAlreadyDoneAtTheStartIsNotCounted() {
        assertEquals(emptyList<Step>(), counter.update(listOf(Step.TITLES), isSignedIn = true))
    }

    @Test fun eachStepDoneIsCountedOnce() {
        counter.update(listOf(Step.APPS, Step.TASTE, Step.TITLES), isSignedIn = false)
        assertEquals(listOf(Step.TASTE, Step.TITLES), counter.update(listOf(Step.APPS), isSignedIn = false))
        assertEquals(emptyList<Step>(), counter.update(listOf(Step.APPS), isSignedIn = false))
    }

    @Test fun removingTitlesIsNotSigningIn() {
        counter.update(listOf(Step.SIGN_IN), isSignedIn = false)
        assertEquals(emptyList<Step>(), counter.update(listOf(Step.TITLES), isSignedIn = false))
        counter.update(listOf(Step.SIGN_IN), isSignedIn = false)
        assertEquals(listOf(Step.SIGN_IN), counter.update(emptyList(), isSignedIn = true))
    }
}
