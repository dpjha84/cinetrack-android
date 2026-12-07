package com.example.util

import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BannerAdAvailabilityTest {
    @After
    fun reset() = BannerAdAvailability.onLoaded()

    @Test
    fun slotShowsBeforeAnyFailure() {
        BannerAdAvailability.onLoaded()
        assertTrue(BannerAdAvailability.shouldShowSlot())
    }

    @Test
    fun noFillHidesTheSlotUntilTheWaitIsOver() {
        assertTrue(BannerAdAvailability.onFailed(3))
        assertTrue(BannerAdAvailability.unavailable.value)
        assertFalse(BannerAdAvailability.shouldShowSlot())
        val later = System.currentTimeMillis() + AdLoadBackoff.RETRY_AFTER_FAILURE_MS + 1
        assertTrue(BannerAdAvailability.shouldShowSlot(later))
    }

    @Test
    fun networkErrorKeepsTheSlot() {
        assertFalse(BannerAdAvailability.onFailed(2))
        assertTrue(BannerAdAvailability.shouldShowSlot())
    }

    @Test
    fun successBringsTheSlotBack() {
        BannerAdAvailability.onFailed(3)
        BannerAdAvailability.onLoaded()
        assertTrue(BannerAdAvailability.shouldShowSlot())
    }
}
