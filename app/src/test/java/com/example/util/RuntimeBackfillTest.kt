package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuntimeBackfillTest {
    private fun item(
        id: String,
        type: String = "MOVIE",
        runtime: Int = 0,
        credit: String = "TMDB Creator",
        status: String = WatchStatus.PLAN_TO_WATCH.name,
        episodes: Int = 0,
        custom: Boolean = false
    ) = MediaEntity(
        id = id, title = id, mediaType = type, releaseYear = 2024, genres = "Drama", posterUrl = "", backdropUrl = "",
        overview = "", directorOrCreator = credit, cast = "", communityRating = 7f, runtimeMinutes = runtime,
        status = status, watchedEpisodes = episodes, isCustom = custom
    )

    @Test fun unknownRuntimeNeedsFetch() {
        assertTrue(RuntimeBackfill.needsRuntime(item("tmdb_m_1", runtime = 0)))
        assertTrue(RuntimeBackfill.needsRuntime(item("tmdb_tv_1", type = "TV_SHOW", runtime = 0)))
    }

    @Test fun oldPlaceholdersNeedFetch() {
        assertTrue(RuntimeBackfill.needsRuntime(item("tmdb_m_1", runtime = 120)))
        assertTrue(RuntimeBackfill.needsRuntime(item("tmdb_tv_1", type = "TV_SHOW", runtime = 50, credit = "Official Studio")))
    }

    @Test fun realRuntimesAreKept() {
        // A real 120-minute film whose details were loaded has a real director.
        assertFalse(RuntimeBackfill.needsRuntime(item("tmdb_m_1", runtime = 120, credit = "Rajkumar Hirani")))
        assertFalse(RuntimeBackfill.needsRuntime(item("tmdb_m_2", runtime = 97)))
    }

    @Test fun customAndNonTmdbTitlesAreSkipped() {
        assertFalse(RuntimeBackfill.needsRuntime(item("custom_1", runtime = 0, custom = true)))
        assertFalse(RuntimeBackfill.needsRuntime(item("imdb_tt1", runtime = 0)))
    }

    @Test fun watchTimeTitlesComeFirstAndTriedOnesAreSkipped() {
        val list = listOf(
            item("tmdb_m_plan"),
            item("tmdb_m_done", status = WatchStatus.COMPLETED.name),
            item("tmdb_tv_watching", type = "TV_SHOW", status = WatchStatus.WATCHING.name, episodes = 4),
            item("tmdb_m_tried", status = WatchStatus.COMPLETED.name)
        )
        val picked = RuntimeBackfill.candidates(list, alreadyTried = setOf("tmdb_m_tried"), limit = 2).map { it.id }
        assertEquals(listOf("tmdb_m_done", "tmdb_tv_watching"), picked)
    }

    @Test fun seriesRuntimeNeverInvents() {
        assertEquals(42, RuntimeBackfill.seriesRuntime(listOf(0, 42), null))
        assertEquals(31, RuntimeBackfill.seriesRuntime(emptyList(), 31))
        assertEquals(0, RuntimeBackfill.seriesRuntime(null, null))
    }
}
