package com.example.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdLoadBackoffTest {
    private val now = 10_000_000L

    @Test
    fun firstLoadIsAlwaysAttempted() {
        assertTrue(AdLoadBackoff.shouldAttemptLoad(0L, now))
    }

    @Test
    fun recentFailureWaits() {
        assertFalse(AdLoadBackoff.shouldAttemptLoad(now - 60_000L, now))
    }

    @Test
    fun oldFailureIsRetried() {
        assertTrue(AdLoadBackoff.shouldAttemptLoad(now - AdLoadBackoff.RETRY_AFTER_FAILURE_MS, now))
    }

    @Test
    fun clockMovedBackRetries() {
        assertTrue(AdLoadBackoff.shouldAttemptLoad(now + 5_000L, now))
    }

    @Test
    fun noFillAndInvalidRequestMeanUnavailable() {
        assertTrue(AdLoadBackoff.meansAdsUnavailable(3))
        assertTrue(AdLoadBackoff.meansAdsUnavailable(1))
    }

    @Test
    fun networkAndInternalErrorsArePassing() {
        assertFalse(AdLoadBackoff.meansAdsUnavailable(2))
        assertFalse(AdLoadBackoff.meansAdsUnavailable(0))
    }
}
