package com.example.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFreshnessTest {
    private val hour = 60L * 60 * 1000

    @Test fun staleAfterSixHours() {
        assertFalse(HomeFreshness.isStale(0L, 100 * hour))
        assertFalse(HomeFreshness.isStale(100 * hour, 105 * hour))
        assertTrue(HomeFreshness.isStale(100 * hour, 106 * hour))
    }
}
