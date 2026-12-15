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
    fun otherRegionsKeepTheGlobalCatalog() {
        assertTrue(RegionLanguageDefaults.defaultsFor("US", "en").isEmpty())
        assertTrue(RegionLanguageDefaults.defaultsFor(null, "ta").isEmpty())
    }

    @Test
    fun defaultsJoinIntoTheStoredLanguageFormat() {
        assertEquals("ta|hi|en", LanguageSelection.join(RegionLanguageDefaults.defaultsFor("IN", "ta")))
        assertEquals(LanguageSelection.ALL, LanguageSelection.join(RegionLanguageDefaults.defaultsFor("US", "en")))
    }
}
