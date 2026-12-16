package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionLanguageDefaultsTest {

    @Test
    fun indiaWithEnglishPhoneGetsHindiAndEnglish() {
        assertEquals(listOf("hi", "en"), RegionLanguageDefaults.defaultsFor("IN", "en"))
    }

    @Test
    fun indiaWithTamilPhonePutsTamilFirst() {
        assertEquals(listOf("ta", "hi", "en"), RegionLanguageDefaults.defaultsFor("IN", "ta"))
        assertEquals(listOf("mr", "hi", "en"), RegionLanguageDefaults.defaultsFor("in", "mr-IN"))
    }

    @Test
    fun indiaWithHindiPhoneDoesNotRepeatHindi() {
        assertEquals(listOf("hi", "en"), RegionLanguageDefaults.defaultsFor("IN", "hi"))
    }

    @Test
    fun canadaIsEnglishThenFrenchUnlessThePhoneIsFrench() {
        assertEquals(listOf("en", "fr"), RegionLanguageDefaults.defaultsFor("CA", "en"))
        assertEquals(listOf("fr", "en"), RegionLanguageDefaults.defaultsFor("CA", "fr-CA"))
    }

    @Test
    fun englishSpeakingCountriesStartOnEnglish() {
        listOf("US", "GB", "AU", "NZ", "IE").forEach {
            assertEquals(listOf("en"), RegionLanguageDefaults.defaultsFor(it, "en"))
        }
        // A Spanish phone in the US still starts on English: Spanish isn't on the US list.
        assertEquals(listOf("en"), RegionLanguageDefaults.defaultsFor("US", "es"))
    }

    @Test
    fun otherListedCountriesAddEnglishAfterTheirOwn() {
        assertEquals(listOf("nl", "fr", "en"), RegionLanguageDefaults.defaultsFor("BE", "nl"))
        assertEquals(listOf("fr", "nl", "en"), RegionLanguageDefaults.defaultsFor("BE", "fr"))
        assertEquals(listOf("de", "fr", "it", "en"), RegionLanguageDefaults.defaultsFor("CH", "en"))
        assertEquals(listOf("it", "de", "fr", "en"), RegionLanguageDefaults.defaultsFor("CH", "it"))
        assertEquals(listOf("de", "en"), RegionLanguageDefaults.defaultsFor("AT", "de"))
        assertEquals(listOf("pt", "en"), RegionLanguageDefaults.defaultsFor("BR", "pt"))
        assertEquals(listOf("ja", "en"), RegionLanguageDefaults.defaultsFor("jp", "ja"))
        assertEquals(listOf("es", "en"), RegionLanguageDefaults.defaultsFor("MX", "es"))
    }

    @Test
    fun unlistedCountriesUseThePhoneLanguageThenEnglish() {
        assertEquals(listOf("pl", "en"), RegionLanguageDefaults.defaultsFor("PL", "pl"))
        assertEquals(listOf("en"), RegionLanguageDefaults.defaultsFor("NG", "en"))
        assertEquals(listOf("he", "en"), RegionLanguageDefaults.defaultsFor("IL", "iw"))
        assertTrue(RegionLanguageDefaults.defaultsFor(null, "ta").isEmpty())
    }

    @Test
    fun defaultsJoinIntoTheStoredLanguageFormat() {
        assertEquals("ta|hi|en", LanguageSelection.join(RegionLanguageDefaults.defaultsFor("IN", "ta")))
        assertEquals("en|fr", LanguageSelection.join(RegionLanguageDefaults.defaultsFor("CA", "en")))
    }
}
