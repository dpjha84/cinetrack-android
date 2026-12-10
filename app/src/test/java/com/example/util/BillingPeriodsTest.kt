package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Test

class BillingPeriodsTest {
    @Test
    fun pricesAreStoredPerMonth() {
        assertEquals(500f, BillingPeriods.toMonthly(1500f, 3), 0.001f)
        assertEquals(1500f, BillingPeriods.fromMonthly(500f, 3), 0.001f)
        assertEquals(125f, BillingPeriods.toMonthly(1499f, 12), 0.1f)
        // Anything unexpected is treated as monthly.
        assertEquals(299f, BillingPeriods.toMonthly(299f, 5), 0.001f)
    }

    @Test
    fun encodeKeepsOnlyLongerPeriodsAndRoundTrips() {
        val periods = mapOf("IN|Netflix" to 3, "IN|JioHotstar" to 12, "IN|Prime Video" to 1)
        val encoded = BillingPeriods.encode(periods)
        assertEquals(mapOf("IN|Netflix" to 3, "IN|JioHotstar" to 12), BillingPeriods.decode(encoded))
        assertEquals(emptyMap<String, Int>(), BillingPeriods.decode(""))
        assertEquals(emptyMap<String, Int>(), BillingPeriods.decode("IN|X=7;broken"))
    }

    @Test
    fun yearlyFromBeforeFiveSixBecomesTwelveMonths() {
        assertEquals(mapOf("US|Hulu" to 12), BillingPeriods.fromLegacyAnnualKeys(setOf("US|Hulu")))
    }
}
