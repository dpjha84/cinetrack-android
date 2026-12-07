package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Test

class TrendingRankPolicyTest {

    private fun media(id: String, type: MediaType = MediaType.MOVIE): MediaEntity = MediaEntity(
        id = id,
        title = "Title $id",
        mediaType = type.name,
        releaseYear = 2025,
        genres = "Drama",
        posterUrl = "https://image.tmdb.org/t/p/w500/$id.jpg",
        backdropUrl = "",
        overview = "",
        directorOrCreator = "",
        cast = "",
        communityRating = 8.0f,
        runtimeMinutes = 120
    )

    @Test
    fun interleaveKeepsEachListsOrderAndSkipsRepeats() {
        val a = listOf(media("a1"), media("a2"), media("shared"))
        val b = listOf(media("b1"), media("shared"), media("b3"))
        assertEquals(
            listOf("a1", "b1", "a2", "shared", "b3"),
            TrendingRankPolicy.interleave(listOf(a, b)).map { it.id }
        )
    }

    @Test
    fun blendIsIdenticalOnEveryCall() {
        val regional = (1..6).map { media("r$it", MediaType.TV_SHOW) }
        val global = (1..6).map { media("g$it") }
        val first = TrendingRankPolicy.blend(regional, global).map { it.id }
        val second = TrendingRankPolicy.blend(regional, global).map { it.id }
        assertEquals(first, second)
        assertEquals(listOf("r1", "g1", "r2", "g2"), first.take(4))
    }

    @Test
    fun regionalSeriesAreNotLost() {
        val regional = listOf(media("panchayat", MediaType.TV_SHOW))
        val global = (1..3).map { media("g$it") }
        val ids = TrendingRankPolicy.blend(regional, global).map { it.id }
        assertEquals("panchayat", ids.first())
    }

    @Test
    fun finishedTitlesGoLastKeepingRank() {
        val regional = listOf(media("r1"), media("r2"))
        val global = listOf(media("g1"))
        // Merged order is r1, g1, r2; r1 is finished, so it moves to the end.
        val ids = TrendingRankPolicy.blend(regional, global, watchedIds = setOf("r1")).map { it.id }
        assertEquals(listOf("g1", "r2", "r1"), ids)
    }

    @Test
    fun limitIsApplied() {
        val regional = (1..30).map { media("r$it") }
        val global = (1..30).map { media("g$it") }
        assertEquals(40, TrendingRankPolicy.blend(regional, global).size)
    }
}
