package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TonightPickerTest {
    private fun movie(id: String, genres: String, runtime: Int = 100, rating: Float = 7f, providers: String = "", status: String = WatchStatus.NONE.name) =
        MediaEntity(id = id, title = id, mediaType = "MOVIE", releaseYear = 2024, genres = genres, posterUrl = "p", backdropUrl = "",
            overview = "", directorOrCreator = "", cast = "", communityRating = rating, runtimeMinutes = runtime,
            streamingProviders = providers, status = status)

    private fun rank(c: List<MediaEntity>, mood: String = "Cozy Comedy", time: String = TonightOptions.budgets[1], aud: String = "Solo", subs: Set<String> = emptySet()) =
        TonightPicker.rank(c, mood, time, aud, emptySet(), emptySet(), subs, "IN")

    @Test fun moodGenreWins() {
        val r = rank(listOf(movie("a", "Horror"), movie("b", "Comedy")))
        assertEquals("b", r.first().media.id)
    }

    @Test fun longMoviesAreExcludedForUnderTwoHours() {
        val r = rank(listOf(movie("long", "Comedy", runtime = 160), movie("ok", "Comedy", runtime = 95)))
        assertEquals(listOf("ok"), r.map { it.media.id })
    }

    @Test fun familyNightSkipsDarkTitles() {
        val r = rank(listOf(movie("dark", "Thriller, Comedy"), movie("kid", "Family, Comedy")), aud = "Family")
        assertEquals(listOf("kid"), r.map { it.media.id })
    }

    @Test fun ownedAppBoostsAndExplains() {
        val r = rank(listOf(movie("x", "Comedy", providers = "IN:Netflix"), movie("y", "Comedy", providers = "IN:Hulu")), subs = setOf("Netflix"))
        assertEquals("x", r.first().media.id)
        assertTrue(r.first().reason.contains("Netflix"))
    }

    @Test fun completedTitlesNeverReturn() {
        val r = rank(listOf(movie("done", "Comedy", status = WatchStatus.COMPLETED.name)))
        assertTrue(r.isEmpty())
    }

    @Test fun sameInputsSameOrder() {
        val c = listOf(movie("a", "Comedy"), movie("b", "Comedy"), movie("c", "Comedy"))
        assertEquals(rank(c).map { it.media.id }, rank(c.reversed()).map { it.media.id })
    }
}
