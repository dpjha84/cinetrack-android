package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TonightPickerTest {
    private fun movie(id: String, genres: String, runtime: Int = 100, rating: Float = 7f, providers: String = "IN:Hulu", status: String = WatchStatus.NONE.name) =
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

    @Test fun unknownRuntimeIsNeverShownForUnderTwoHours() {
        val r = rank(listOf(movie("unknown", "Comedy", runtime = 0), movie("known", "Comedy", runtime = 100)))
        assertEquals(listOf("known"), r.map { it.media.id })
    }

    @Test fun titlesNotStreamingInTheRegionAreDropped() {
        val r = rank(listOf(movie("away", "Comedy", providers = "US:Netflix"), movie("none", "Comedy", providers = ""), movie("here", "Comedy")))
        assertEquals(listOf("here"), r.map { it.media.id })
    }

    @Test fun bingeNeedsEnoughKnownEpisodes() {
        fun show(id: String, eps: Int) = movie(id, "Comedy").copy(mediaType = "TV_SHOW", totalEpisodes = eps)
        val r = rank(listOf(show("short", 3), show("long", 24)), time = TonightOptions.budgets[2])
        assertEquals(listOf("long"), r.map { it.media.id })
    }

    @Test fun myAppsOnlyKeepsJustTitlesOnTheUsersApps() {
        val c = listOf(movie("mine", "Comedy", providers = "IN:Netflix"), movie("other", "Comedy", providers = "IN:Hulu"))
        val r = TonightPicker.rank(c, "Cozy Comedy", TonightOptions.budgets[1], "Solo", emptySet(), emptySet(), setOf("Netflix"), "IN", myAppsOnly = true)
        assertEquals(listOf("mine"), r.map { it.media.id })
        assertEquals(listOf("Netflix"), r.first().providers)
    }
}
