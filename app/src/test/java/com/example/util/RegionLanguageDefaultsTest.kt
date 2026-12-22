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
    }

    @Test
    fun aPhoneLanguageFromElsewhereGoesFirst() {
        assertEquals(listOf("hi", "en"), RegionLanguageDefaults.defaultsFor("US", "hi"))
        assertEquals(listOf("es", "en"), RegionLanguageDefaults.defaultsFor("US", "es-MX"))
        assertEquals(listOf("hi", "ar", "en"), RegionLanguageDefaults.defaultsFor("AE", "hi"))
        assertEquals(listOf("tr", "de", "en"), RegionLanguageDefaults.defaultsFor("DE", "tr"))
        assertEquals(listOf("fr", "hi", "en"), RegionLanguageDefaults.defaultsFor("IN", "fr"))
        // Never more than the picker allows.
        assertEquals(listOf("tr", "de", "fr", "it"), RegionLanguageDefaults.defaultsFor("CH", "tr"))
        // A language the picker has no name for could not be changed there.
        assertEquals(listOf("en"), RegionLanguageDefaults.defaultsFor("US", "xx"))
    }

    @Test
    fun anEnglishPhoneOnlyMovesEnglishFirstWhereItIsALocalLanguage() {
        assertEquals(listOf("en", "tl"), RegionLanguageDefaults.defaultsFor("PH", "en"))
        assertEquals(listOf("de", "en"), RegionLanguageDefaults.defaultsFor("DE", "en"))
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
    fun countriesStartOnTheirOwnLanguageEvenOnAnEnglishPhone() {
        assertEquals(listOf("ro", "en"), RegionLanguageDefaults.defaultsFor("RO", "en"))
        assertEquals(listOf("pl", "en"), RegionLanguageDefaults.defaultsFor("PL", "en"))
        assertEquals(listOf("he", "en"), RegionLanguageDefaults.defaultsFor("IL", "iw"))
        assertEquals(listOf("ar", "en"), RegionLanguageDefaults.defaultsFor("AE", "en"))
        assertEquals(listOf("en"), RegionLanguageDefaults.defaultsFor("NG", "en"))
    }

    @Test
    fun pakistanIsUrduThenHindiThenEnglish() {
        assertEquals(listOf("ur", "hi", "en"), RegionLanguageDefaults.defaultsFor("PK", "en"))
        assertEquals(listOf("ur", "hi", "en"), RegionLanguageDefaults.defaultsFor("PK", "ur"))
    }

    @Test
    fun aCountrysOtherLanguageOnThePhoneGoesFirst() {
        assertEquals(listOf("fr", "ar", "en"), RegionLanguageDefaults.defaultsFor("MA", "fr"))
        assertEquals(listOf("zh", "cn", "en"), RegionLanguageDefaults.defaultsFor("HK", "zh-HK"))
    }

    @Test
    fun unlistedCountriesUseThePhoneLanguageThenEnglish() {
        assertEquals(listOf("en"), RegionLanguageDefaults.defaultsFor("AQ", "en"))
        assertEquals(listOf("fr", "en"), RegionLanguageDefaults.defaultsFor("HT", "fr"))
        assertTrue(RegionLanguageDefaults.defaultsFor(null, "ta").isEmpty())
    }

    @Test
    fun defaultsJoinIntoTheStoredLanguageFormat() {
        assertEquals("ta|hi|en", LanguageSelection.join(RegionLanguageDefaults.defaultsFor("IN", "ta")))
        assertEquals("en|fr", LanguageSelection.join(RegionLanguageDefaults.defaultsFor("CA", "en")))
    }
}
