package com.example.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

class RegionalDefaultsTest {
    @Test fun regionCodesAreUniqueAndIncludeMoreThanTheFeaturedFew() {
        val codes = RegionalDefaults.supportedRegions.map { it.code }
        assertEquals(codes.size, codes.toSet().size)
        assertTrue(codes.containsAll(listOf("IN", "US", "AE", "SG", "ID", "NG")))
        assertEquals("GLOBAL", codes.last())
    }

    @Test fun flagForBuildsRegionalIndicatorPairs() {
        assertEquals("🇮🇳", RegionalDefaults.flagFor("in"))
        assertEquals("🇦🇪", RegionalDefaults.flagFor("AE"))
        assertEquals("🌐", RegionalDefaults.flagFor("GLOBAL"))
        assertEquals("🌐", RegionalDefaults.flagFor("1A"))
    }

    @Test fun searchIsAlphabeticalWithWorldwideLast() {
        val all = RegionalDefaults.searchRegions("")
        assertEquals(RegionalDefaults.supportedRegions.size, all.size)
        val names = all.dropLast(1).map { Normalizer.normalize(it.name, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase() }
        assertEquals(names.sorted(), names)
        assertEquals("GLOBAL", all.last().code)
    }

    @Test fun searchMatchesNamesIgnoringCaseAndAccentsAndExactCodes() {
        assertEquals(listOf("AE"), RegionalDefaults.searchRegions("emirates").map { it.code })
        assertTrue(RegionalDefaults.searchRegions("MÉXICO").any { it.code == "MX" })
        assertTrue(RegionalDefaults.searchRegions(" gb ").any { it.code == "GB" })
        assertTrue(RegionalDefaults.searchRegions("zzz").isEmpty())
    }
}
