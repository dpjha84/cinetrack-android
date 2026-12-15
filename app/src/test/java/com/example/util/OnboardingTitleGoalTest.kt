package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingTitleGoalTest {
    private fun m(id: String, genres: String = "", status: WatchStatus = WatchStatus.NONE, favorite: Boolean = false) = MediaEntity(
        id = id, title = id, mediaType = "MOVIE", releaseYear = 2024, genres = genres, posterUrl = "", backdropUrl = "",
        overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = 100,
        status = status.name, isFavorite = favorite
    )

    @Test fun countsTrackedAndHeartedTitlesOnly() {
        val list = listOf(m("a", status = WatchStatus.WATCHING), m("b", favorite = true), m("c"))
        assertEquals(2, OnboardingTitleGoal.addedCount(list))
    }

    @Test fun ratedAndOwnListTitlesCountAsAdded() {
        val list = listOf(m("a").copy(userRating = 8f), m("b").copy(customWatchlist = "Weekend"), m("c").copy(customWatchlist = ""), m("d"))
        assertEquals(2, OnboardingTitleGoal.addedCount(list))
    }

    @Test fun progressIsCappedAndGoalIsReachedAtTarget() {
        assertEquals(0f, OnboardingTitleGoal.progress(0), 0f)
        assertEquals(1f, OnboardingTitleGoal.progress(OnboardingTitleGoal.TARGET + 2), 0f)
        assertFalse(OnboardingTitleGoal.reached(OnboardingTitleGoal.TARGET - 1))
        assertTrue(OnboardingTitleGoal.reached(OnboardingTitleGoal.TARGET))
    }

    @Test fun pickedGenresComeFirstAndOtherwiseOrderIsKept() {
        val list = listOf(m("drama", "Drama"), m("scifi", "Science Fiction"), m("comedy", "Comedy"), m("show", "Sci-Fi & Fantasy"))
        val ranked = OnboardingTitleGoal.rankForTaste(list, setOf("Sci-Fi"))
        assertEquals(listOf("scifi", "show", "drama", "comedy"), ranked.map { it.id })
    }

    @Test fun noGenresKeepsTheOriginalOrder() {
        val list = listOf(m("b"), m("a"))
        assertEquals(list, OnboardingTitleGoal.rankForTaste(list, emptySet()))
    }
}
