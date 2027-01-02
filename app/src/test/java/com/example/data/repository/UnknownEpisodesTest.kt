package com.example.data.repository

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.CachedTvEpisodeEntity
import com.example.data.local.MediaEntity
import com.example.data.model.SeasonItem
import com.example.data.model.TvWatchStatus
import com.example.data.model.WatchStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What happens to a show whose seasons or episodes can't be read: nothing is made up. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnknownEpisodesTest {
    private val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Application>(), AppDatabase::class.java)
        .allowMainThreadQueries().build()
    private val repo = MediaRepository(
        db.mediaDao(), db.preferencesDao(), db.searchHistoryDao(), db.customCollectionDao(),
        db.tvProgressDao(), db.favoritePersonDao(), tvEpisodeCacheDao = db.tvEpisodeCacheDao()
    )
    private val show = MediaEntity(
        id = "tmdb_tv_99999991", title = "Show", mediaType = "TV_SHOW", releaseYear = 2026, genres = "Drama",
        posterUrl = "p", backdropUrl = "b", overview = "", directorOrCreator = "", cast = "", communityRating = 7f,
        runtimeMinutes = 0, totalSeasons = 2, totalEpisodes = 20
    )

    @After
    fun close() = db.close()

    private suspend fun rows() =
        db.tvProgressDao().getProgressForMediaDirect(show.id).filter { it.episodeNumber > 0 && it.status == "WATCHED" }

    private suspend fun saveSeason(airDate: String = "2020-01-01", episodes: Int = 10) = db.tvEpisodeCacheDao().insertAll(
        listOf(
            CachedTvEpisodeEntity.fromSeason(
                SeasonItem(
                    seriesId = show.id, seriesTitle = show.title, seasonNumber = 1, name = "Season 1", overview = "",
                    posterUrl = "", backdropUrl = "", episodeCount = episodes, releaseYear = 2020, airDate = airDate, rating = 0f
                )
            )
        )
    )

    @Test
    fun unknownShowGetsNoEpisodesAndNoneAreSavedAsWatched() = runBlocking {
        db.mediaDao().insertOrUpdate(show)
        assertTrue(repo.getSeasonsForTvShow(show, "").isEmpty())
        assertTrue(repo.getEpisodesForSeason(show, 1, "").isEmpty())

        repo.updateStatus(show.id, WatchStatus.COMPLETED)

        assertTrue(rows().isEmpty())
        val saved = db.mediaDao().getMediaByIdDirect(show.id)!!
        assertEquals(WatchStatus.COMPLETED.name, saved.status)
        assertEquals(20, saved.watchedEpisodes)
    }

    @Test
    fun oneEpisodeOfAShowWithUnknownLengthDoesNotFinishIt() = runBlocking {
        db.mediaDao().insertOrUpdate(show.copy(totalSeasons = 1, totalEpisodes = 1, status = "PLAN_TO_WATCH"))
        repo.incrementEpisode(show.id)
        val saved = db.mediaDao().getMediaByIdDirect(show.id)!!
        assertEquals(WatchStatus.WATCHING.name, saved.status)
        assertEquals(1, saved.watchedEpisodes)
    }

    @Test
    fun episodesCountedOfflineAreKeptWhenTheNextOneIsTicked() = runBlocking {
        db.mediaDao().insertOrUpdate(show)
        repeat(3) { repo.incrementEpisode(show.id) }
        assertEquals(3, db.mediaDao().getMediaByIdDirect(show.id)!!.watchedEpisodes)

        saveSeason()
        repo.setEpisodeWatchStatus(show, 1, 4, TvWatchStatus.WATCHED)

        assertEquals(listOf(1, 2, 3, 4), rows().map { it.episodeNumber }.sorted())
        assertEquals(4, db.mediaDao().getMediaByIdDirect(show.id)!!.watchedEpisodes)
    }

    @Test
    fun seasonWithAKnownSizeIsNumberedWithoutInventedDetails() = runBlocking {
        db.mediaDao().insertOrUpdate(show)
        saveSeason()
        val episodes = repo.getEpisodesForSeason(show, 1, "")
        assertEquals((1..10).map { "Episode $it" }, episodes.map { it.title })
        assertTrue(episodes.all { it.overview.isBlank() && it.airDate.isBlank() && it.rating == 0f && it.runtimeMinutes == 0 })
    }

    @Test
    fun seasonThatHasNotStartedCannotBeTickedAsWatched() = runBlocking {
        db.mediaDao().insertOrUpdate(show)
        saveSeason(airDate = "2999-01-01")
        assertEquals(false, repo.setSeasonWatchStatus(show, 1, TvWatchStatus.WATCHED))
        assertTrue(rows().isEmpty())
    }
}
