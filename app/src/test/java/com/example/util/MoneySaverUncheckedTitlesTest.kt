package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.OttRecommendation
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Money saver must never advise pausing an app on a guess about where saved titles stream. */
class MoneySaverUncheckedTitlesTest {

    private fun media(id: String, status: WatchStatus, providers: String) = MediaEntity(
        id = id,
        title = id,
        mediaType = "TV_SHOW",
        releaseYear = 2020,
        genres = "Drama",
        posterUrl = "",
        backdropUrl = "",
        overview = "",
        directorOrCreator = "",
        cast = "",
        communityRating = 8f,
        runtimeMinutes = 30,
        totalSeasons = 1,
        totalEpisodes = 8,
        status = status.name,
        streamingProviders = providers
    )

    private val apps = setOf("Netflix", "Prime Video", "JioHotstar")

    @Test
    fun uncheckedTitlesHoldBackPauseAdvice() {
        // Two shows saved from search: nothing stored for India yet. Both are really on Prime Video.
        val tracked = listOf(
            media("tmdb_tv_1", WatchStatus.WATCHING, ""),
            media("tmdb_tv_2", WatchStatus.WATCHING, "US:Prime Video"),
            media("tmdb_m_3", WatchStatus.PLAN_TO_WATCH, "IN:Netflix")
        )
        val summary = OttMoneySaverCalculator.calculateAudit(tracked, "IN", apps)

        assertEquals(2, summary.uncheckedTitlesCount)
        assertTrue(summary.items.none { it.recommendation == OttRecommendation.PAUSE_AND_SAVE })
        assertTrue(summary.items.none { it.recommendation == OttRecommendation.CONSIDER_ROTATING })
        assertEquals(0f, summary.potentialMonthlySavingsUsd)
        assertEquals(
            "Checking where 2 titles you saved stream in IN. Advice appears once that is done.",
            OttAdviceRules.headline(summary)
        )
    }

    @Test
    fun onceCheckedTheAdviceUsesRealData() {
        val tracked = listOf(
            media("tmdb_tv_1", WatchStatus.WATCHING, "IN:Amazon Prime Video"),
            media("tmdb_tv_2", WatchStatus.WATCHING, "US:Prime Video|IN:Amazon Prime Video"),
            media("tmdb_m_3", WatchStatus.PLAN_TO_WATCH, "IN:Netflix"),
            // Looked up, and nothing streams in India: an empty block, not "unknown".
            media("tmdb_m_4", WatchStatus.PLAN_TO_WATCH, "IN:")
        )
        val summary = OttMoneySaverCalculator.calculateAudit(tracked, "IN", apps)

        assertEquals(0, summary.uncheckedTitlesCount)
        val byName = summary.items.associateBy { it.providerName }
        assertEquals(OttRecommendation.CONSIDER_ROTATING, byName.getValue("Prime Video").recommendation)
        assertEquals(2, byName.getValue("Prime Video").matchingTitlesCount)
        assertEquals(OttRecommendation.PAUSE_AND_SAVE, byName.getValue("JioHotstar").recommendation)
    }

    @Test
    fun appsWithThreeTitlesAreKeptEvenWhileChecking() {
        val tracked = listOf(
            media("tmdb_m_1", WatchStatus.PLAN_TO_WATCH, "IN:Netflix"),
            media("tmdb_m_2", WatchStatus.PLAN_TO_WATCH, "IN:Netflix"),
            media("tmdb_m_3", WatchStatus.PLAN_TO_WATCH, "IN:Netflix"),
            media("tmdb_m_4", WatchStatus.PLAN_TO_WATCH, "")
        )
        val netflix = OttMoneySaverCalculator.calculateAudit(tracked, "IN", setOf("Netflix")).items.single()
        assertEquals(OttRecommendation.KEEP_ACTIVE, netflix.recommendation)
    }

    @Test
    fun handAddedTitlesNeverHoldAdviceBack() {
        val tracked = listOf(media("custom_1", WatchStatus.PLAN_TO_WATCH, ""))
        val summary = OttMoneySaverCalculator.calculateAudit(tracked, "IN", setOf("Netflix"))
        assertEquals(0, summary.uncheckedTitlesCount)
        assertEquals(OttRecommendation.PAUSE_AND_SAVE, summary.items.single().recommendation)
    }

    @Test
    fun regionBlockWinsOverGlobalWhereverItSits() {
        val m = media("tmdb_m_1", WatchStatus.PLAN_TO_WATCH, "GLOBAL:Apple TV|IN:Netflix")
        assertEquals(listOf("Netflix"), m.getProvidersForRegion("IN"))
        assertTrue(m.hasAvailabilityFor("IN"))
        assertFalse(m.hasAvailabilityFor("US"))
        assertEquals(emptyList<String>(), media("tmdb_m_2", WatchStatus.PLAN_TO_WATCH, "IN:|GLOBAL:Max").getProvidersForRegion("IN"))
    }
}
