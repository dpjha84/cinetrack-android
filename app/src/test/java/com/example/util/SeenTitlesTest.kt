package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class SeenTitlesTest {

    private fun title(
        id: String, status: WatchStatus = WatchStatus.NONE, favorite: Boolean = false, poster: String = "https://p/$id.jpg"
    ) = MediaEntity(
        id = id, title = id, mediaType = MediaType.MOVIE.name, releaseYear = 2015, genres = "Drama",
        posterUrl = poster, backdropUrl = "", overview = "", directorOrCreator = "", cast = "",
        communityRating = 7f, runtimeMinutes = 100, status = status.name, isFavorite = favorite
    )

    private fun ids(list: List<MediaEntity>) = list.joinToString(",") { it.id }

    @Test
    fun onlyTitlesOutForAYearAreOffered() {
        // 22 December 2026, noon UTC
        assertEquals("2025-12-22", SeenTitles.releasedBy(1_797_940_800_000L))
    }

    @Test
    fun languagesAndKindsTakeTurns() {
        val hiMovies = listOf("hm1", "hm2", "hm3").map { title(it) }
        val hiShows = listOf("hs1").map { title(it) }
        val enMovies = listOf("em1", "em2").map { title(it) }
        assertEquals("hm1,hs1,em1,hm2,em2,hm3", ids(SeenTitles.mix(listOf(hiMovies, hiShows, enMovies))))
        assertEquals("hm1,hs1", ids(SeenTitles.mix(listOf(hiMovies, hiShows, enMovies), limit = 2)))
    }

    @Test
    fun repeatedTitlesAndMissingPostersAreLeftOut() {
        val list = listOf(title("a"), title("b", poster = ""), title("a"), title("c"))
        assertEquals("a,c", ids(SeenTitles.mix(listOf(list))))
    }

    @Test
    fun theQuestionSkipsTheLibraryAndThePicksOnScreen() {
        val pool = listOf("a", "b", "c", "d", "e", "f").map { title(it) }
        val library = listOf(title("a", favorite = true), title("c", status = WatchStatus.WATCHING))
        assertEquals("d,e,f", ids(SeenTitles.first(pool, library, picks = setOf("b"))))
    }

    @Test
    fun aTappedTitleIsReplacedInItsPlace() {
        val pool = listOf("a", "b", "c", "d", "e").map { title(it) }
        val slots = pool.take(3)
        val next = SeenTitles.replace(slots, "b", pool, library = emptyList(), shown = setOf("a", "b", "c"))
        assertEquals("a,d,c", ids(next))
        // d was offered before, so it doesn't come back.
        assertEquals("e,d,c", ids(SeenTitles.replace(next, "a", pool, emptyList(), setOf("a", "b", "c", "d"))))
    }

    @Test
    fun thePlaceClosesWhenNothingIsLeft() {
        val pool = listOf("a", "b", "c").map { title(it) }
        assertEquals("a,c", ids(SeenTitles.replace(pool, "b", pool, emptyList(), setOf("a", "b", "c"))))
    }
}
