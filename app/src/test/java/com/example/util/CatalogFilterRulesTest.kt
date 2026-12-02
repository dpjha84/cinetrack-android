package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class CatalogFilterRulesTest {
    private fun m(id: String, type: String, genres: String, lang: String) = MediaEntity(
        id = id, title = id, mediaType = type, releaseYear = 2026, genres = genres,
        posterUrl = "p", backdropUrl = "", overview = "", directorOrCreator = "", cast = "",
        communityRating = 7f, runtimeMinutes = 100, originalLanguage = lang
    )

    private val items = listOf(
        m("a", "MOVIE", "Drama, Crime", "hi"),
        m("b", "TV_SHOW", "Drama", "en"),
        m("c", "TV_SHOW", "Comedy", "hi")
    )

    @Test
    fun filtersCombine() {
        assertEquals(listOf("c"), CatalogFilterRules.apply(items, type = MediaType.TV_SHOW, language = "hi").map { it.id })
        assertEquals(listOf("a", "b"), CatalogFilterRules.apply(items, genre = "drama").map { it.id })
        assertEquals(3, CatalogFilterRules.apply(items).size)
    }

    @Test
    fun filtersByApp() {
        val apps = mapOf("a" to setOf("Netflix"), "b" to setOf("Netflix", "Hulu"), "c" to setOf("Hulu"))
        assertEquals(listOf("b", "c"), CatalogFilterRules.apply(items, appId = "Hulu", appsByItem = apps).map { it.id })
    }

    @Test
    fun listsFacetsMostCommonFirst() {
        assertEquals(listOf("hi", "en"), CatalogFilterRules.languagesIn(items))
        assertEquals("Drama", CatalogFilterRules.genresIn(items).first())
    }
}
