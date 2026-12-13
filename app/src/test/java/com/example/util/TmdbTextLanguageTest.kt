package com.example.util

import com.example.data.remote.tmdb.TmdbTextLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TmdbTextLanguageTest {
    @Test
    fun indianLanguagesAskForEnglishText() {
        listOf("hi", "ta", "te", "ml", "kn", "bn", "mr", "pa", "gu", "ta-IN", "HI")
            .forEach { assertEquals(it, "en", TmdbTextLanguage.forRequest(it)) }
    }

    @Test
    fun otherLanguagesAreUnchanged() {
        listOf("en", "ja", "ko", "es", "fr", "de", "it", "en-US", "pt-BR")
            .forEach { assertEquals(it, TmdbTextLanguage.forRequest(it)) }
    }

    @Test
    fun languagesTmdbHasNoTranslationsForAskForEnglishText() {
        listOf("cn", "yo").forEach { assertEquals(it, "en", TmdbTextLanguage.forRequest(it)) }
        listOf("sw", "th", "zh", "all").forEach { assertEquals(it, TmdbTextLanguage.forRequest(it)) }
    }

    @Test
    fun nullStaysNull() {
        assertNull(TmdbTextLanguage.forRequest(null))
    }
}
