package com.example.data.model

import com.example.util.LanguageSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.Normalizer

class RegionalDefaultsTest {
    @Test fun regionsAreExactlyTmdbWatchRegionsWithPopularOnesFirst() {
        val codes = RegionalDefaults.supportedRegions.map { it.code }
        assertEquals(codes.size, codes.toSet().size)
        assertEquals(TmdbCatalog.watchRegions.map { it.first }.toSet(), codes.toSet())
        assertTrue(codes.containsAll(listOf("IN", "US", "AE", "SG", "ID", "NG", "GP", "XK")))
        assertFalse("GG" in codes)
        assertFalse(RegionalDefaults.globalRegion.code in codes)
        assertEquals("US", codes.first())
    }

    @Test fun flagForBuildsRegionalIndicatorPairs() {
        assertEquals("🇮🇳", RegionalDefaults.flagFor("in"))
        assertEquals("🇦🇪", RegionalDefaults.flagFor("AE"))
        assertEquals("🌐", RegionalDefaults.flagFor("GLOBAL"))
        assertEquals("🌐", RegionalDefaults.flagFor("1A"))
    }

    @Test fun searchIsAlphabeticalAndOnlyTmdbRegions() {
        val all = RegionalDefaults.searchRegions("")
        assertEquals(RegionalDefaults.supportedRegions.size, all.size)
        val names = all.map { Normalizer.normalize(it.name, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase() }
        assertEquals(names.sorted(), names)
        assertTrue(RegionalDefaults.searchRegions("worldwide").isEmpty())
    }

    @Test fun searchMatchesNamesIgnoringCaseAndAccentsAndExactCodes() {
        assertEquals(listOf("AE"), RegionalDefaults.searchRegions("emirates").map { it.code })
        assertTrue(RegionalDefaults.searchRegions("MÉXICO").any { it.code == "MX" })
        assertTrue(RegionalDefaults.searchRegions(" gb ").any { it.code == "GB" })
        assertTrue(RegionalDefaults.searchRegions("kosovo").any { it.code == "XK" })
        assertTrue(RegionalDefaults.searchRegions("zzz").isEmpty())
    }

    @Test fun regionForStillNamesSavedWorldwideAndAnyOriginCountry() {
        assertEquals(RegionalDefaults.globalRegion, RegionalDefaults.regionFor("global"))
        assertEquals("India", RegionalDefaults.regionFor("in")?.name)
        assertEquals("IR", RegionalDefaults.regionFor("IR")?.code)
        assertFalse(RegionalDefaults.isSupportedRegion("IR"))
        assertNull(RegionalDefaults.regionFor("AUTO"))
        assertNull(RegionalDefaults.regionFor(""))
    }

    @Test fun languagesAreTmdbLanguagesWithoutNoLanguage() {
        val codes = RegionalDefaults.searchLanguages("").map { it.code }
        assertEquals(TmdbCatalog.languages.size, codes.size)
        assertFalse("xx" in codes)
        assertFalse("all" in codes)
        assertEquals("all", RegionalDefaults.supportedLanguages.first().code)
        assertTrue(RegionalDefaults.supportedLanguages.all { it.nativeName.isNotBlank() })
    }

    @Test fun languageSearchMatchesEnglishOrNativeNameOrCode() {
        assertTrue(RegionalDefaults.searchLanguages("tamil").any { it.code == "ta" })
        assertTrue(RegionalDefaults.searchLanguages("deutsch").any { it.code == "de" })
        assertTrue(RegionalDefaults.searchLanguages("ESPANOL").any { it.code == "es" })
        assertTrue(RegionalDefaults.searchLanguages(" SW ").any { it.code == "sw" })
        assertTrue(RegionalDefaults.searchLanguages("qqqq").isEmpty())
    }

    @Test fun retiredAndroidLanguageCodesMapToTmdbCodes() {
        assertEquals("he", RegionalDefaults.languageFor("iw")?.code)
        assertEquals("id", RegionalDefaults.languageFor("in")?.code)
        assertEquals("pt", RegionalDefaults.languageFor("pt-BR")?.code)
    }

    @Test fun labelsHaveNoStrayFlagSpace() {
        assertEquals("🇮🇳 தமிழ்", RegionalDefaults.getLanguageLabel("ta"))
        assertFalse(RegionalDefaults.getLanguageLabel("zh").startsWith(" "))
    }

    @Test fun everySuggestedLanguageIsATmdbLanguage() {
        RegionalDefaults.supportedRegions.forEach { region ->
            LanguageSelection.suggestedFor(region.code).forEach { code ->
                assertTrue("$code for ${region.code}", RegionalDefaults.languageFor(code) != null)
            }
        }
    }
}