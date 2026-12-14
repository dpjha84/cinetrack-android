package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PaywallPricingTest {
    @Test fun annualSavingIsRoundedDown() {
        // 12 × 1.99 = 23.88; 9.99 saves 58.16%.
        assertEquals(58, PaywallPricing.annualSavingPercent(1_990_000, "USD", 9_990_000, "USD"))
        // 12 × 149 = 1788; 999 saves 44.1%.
        assertEquals(44, PaywallPricing.annualSavingPercent(149_000_000, "INR", 999_000_000, "inr"))
    }

    @Test fun noSavingClaimWithoutRealPrices() {
        assertNull(PaywallPricing.annualSavingPercent(0, "USD", 9_990_000, "USD"))
        assertNull(PaywallPricing.annualSavingPercent(1_990_000, "", 9_990_000, ""))
        assertNull(PaywallPricing.annualSavingPercent(1_990_000, "USD", 9_990_000, "EUR"))
        assertNull(PaywallPricing.annualSavingPercent(1_000_000, "USD", 12_000_000, "USD"))
        assertNull(PaywallPricing.annualSavingPercent(1_000_000, "USD", 11_500_000, "USD")) // 4%
    }

    @Test fun annualPriceInMonths() {
        assertEquals(6, PaywallPricing.annualInMonths(1_990_000, 9_990_000)) // 5.02 → 6
        assertEquals(5, PaywallPricing.annualInMonths(2_000_000, 10_000_000))
        assertNull(PaywallPricing.annualInMonths(1_000_000, 12_000_000))
        assertNull(PaywallPricing.annualInMonths(0, 9_990_000))
    }
}
