package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Test

class ProviderDisplayNameTest {
    @Test fun hotstarOnlyInIndia() {
        assertEquals("JioHotstar", OttMoneySaverCalculator.displayProviderNameForRegion("Disney+ / Hotstar", "IN"))
        assertEquals("Disney+", OttMoneySaverCalculator.displayProviderNameForRegion("Disney+ / Hotstar", "US"))
        assertEquals("Disney+", OttMoneySaverCalculator.displayProviderNameForRegion("Disney+ / Hotstar", "gb"))
        assertEquals("Netflix", OttMoneySaverCalculator.displayProviderNameForRegion("Netflix", "US"))
    }
}
