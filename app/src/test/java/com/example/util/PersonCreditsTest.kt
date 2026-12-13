package com.example.util

import com.example.data.remote.tmdb.TmdbKnownForDto
import org.junit.Assert.assertEquals
import org.junit.Test

class PersonCreditsTest {
    private fun movie(id: Long, date: String?) = TmdbKnownForDto(id = id, title = "m$id", mediaType = "movie", releaseDate = date)
    private fun show(id: Long, date: String?) = TmdbKnownForDto(id = id, name = "s$id", mediaType = "tv", firstAirDate = date)

    @Test fun newestFirstAcrossFilmsAndShowsUndatedLast() {
        val credits = listOf(movie(1, "2014-08-08"), show(2, "2019-02-07"), movie(3, ""), movie(4, "2024-04-11"), movie(5, null), movie(6, "2019-02-07"))
        assertEquals(listOf(4L, 2L, 6L, 1L, 3L, 5L), PersonCredits.newestFirst(credits).map { it.id })
    }
}
