package com.example.util

import com.example.data.local.MediaEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageFallbackRulesTest {
    private fun title(id: String, poster: String = "p") =
        MediaEntity(id = id, title = id, mediaType = "MOVIE", releaseYear = 2024, genres = "", posterUrl = poster, backdropUrl = "",
            overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = 100)

    @Test
    fun enoughInLanguageKeepsOnlyThose() {
        val tamil = (1..10).map { title("ta$it") }
        var askedForOthers = false
        val mix = LanguageFallbackRules.mix(tamil) { askedForOthers = true; listOf(title("en1")) }
        assertEquals(10, mix.items.size)
        assertEquals(10, mix.inLanguageCount)
        assertFalse(mix.includesOtherLanguages)
        assertFalse(askedForOthers)
    }

    @Test
    fun fewInLanguageComeFirstThenOthersAndItIsFlagged() {
        val tamil = listOf(title("ta1"), title("ta2"))
        val any = listOf(title("ta1"), title("en1"), title("hi1"))
        val mix = LanguageFallbackRules.mix(tamil) { any }
        assertEquals(listOf("ta1", "ta2", "en1", "hi1"), mix.items.map { it.id })
        assertEquals(2, mix.inLanguageCount)
        assertTrue(mix.includesOtherLanguages)
    }

    @Test
    fun nothingExtraToAddIsNotFlagged() {
        val tamil = listOf(title("ta1"))
        val mix = LanguageFallbackRules.mix(tamil) { listOf(title("ta1")) }
        assertEquals(1, mix.items.size)
        assertFalse(mix.includesOtherLanguages)
    }

    @Test
    fun noLanguageFilterIsNeverFlagged() {
        val mix = LanguageFallbackRules.mix(null) { listOf(title("a"), title("b", poster = ""), title("a")) }
        assertEquals(listOf("a"), mix.items.map { it.id })
        assertFalse(mix.includesOtherLanguages)
    }
}
