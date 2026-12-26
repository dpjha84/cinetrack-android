package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageSelectionTest {
    @Test fun parsesSingleAndMultiple() {
        assertEquals(listOf("de"), LanguageSelection.parse("de"))
        assertEquals(listOf("hi", "en", "mr"), LanguageSelection.parse("hi|en|MR"))
        assertEquals(emptyList<String>(), LanguageSelection.parse("all"))
        assertEquals(emptyList<String>(), LanguageSelection.parse(null))
    }

    @Test fun joinAndPrimary() {
        assertEquals("hi|en", LanguageSelection.join(listOf("hi", "en", "hi")))
        assertEquals("all", LanguageSelection.join(emptyList()))
        assertEquals("hi", LanguageSelection.primary("hi|en"))
        assertEquals("all", LanguageSelection.primary("all"))
    }

    @Test fun capsAtFour() {
        assertEquals(4, LanguageSelection.parse("a|b|c|d|e|f").size)
    }

    @Test fun matching() {
        assertTrue(LanguageSelection.matches("all", "ja"))
        assertTrue(LanguageSelection.matches("hi|en", "EN"))
        assertFalse(LanguageSelection.matches("hi|en", "mr"))
    }

    @Test fun shortLabelNamesTwoLanguagesAndCountsTheRest() {
        val short = com.example.data.model.RegionalDefaults::getShortLanguageLabel
        assertEquals("हिन्दी, English +2", short("hi|en|ta|ml"))
        assertEquals("हिन्दी, English +1", short("hi|en|ta"))
        assertEquals("हिन्दी, English", short("hi|en"))
    }

    @Test
    fun analyticsValueTellsTheAppsDefaultFromAChoice() {
        val india = listOf("hi", "en")
        assertEquals("default_2", LanguageSelection.analyticsValue("hi|en", india))
        assertEquals("chosen_1", LanguageSelection.analyticsValue("hi", india))
        assertEquals("chosen_3", LanguageSelection.analyticsValue("hi|en|ta", india))
        assertEquals("chosen_0", LanguageSelection.analyticsValue("all", india))
    }
}
