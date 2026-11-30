package com.example.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.model.WatchStatus
import com.example.data.repository.MediaRepository
import com.example.data.repository.TrackingRules
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TrackingRulesTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: MediaRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        repository = MediaRepository(
            db.mediaDao(),
            db.preferencesDao(),
            db.searchHistoryDao(),
            db.customCollectionDao(),
            db.tvProgressDao(),
            db.favoritePersonDao()
        )
    }

    @After
    fun tearDown() = db.close()

    private fun show(watched: Int, status: WatchStatus = WatchStatus.WATCHING, collection: String? = null) = MediaEntity(
        id = "custom_show",
        title = "Test Show",
        mediaType = "TV_SHOW",
        releaseYear = 2020,
        genres = "Drama",
        posterUrl = "",
        backdropUrl = "",
        overview = "",
        directorOrCreator = "",
        cast = "",
        communityRating = 7f,
        runtimeMinutes = 40,
        totalSeasons = 1,
        totalEpisodes = 10,
        status = status.name,
        watchedEpisodes = watched,
        customWatchlist = collection
    )

    @Test
    fun planToWatchKeepsWatchedEpisodes() = runBlocking {
        db.mediaDao().insertOrUpdate(show(watched = 3))
        db.tvProgressDao().insertAll((1..3).map { TvProgressEntity("custom_show", 1, it, "WATCHED", 1L) })

        repository.updateStatus("custom_show", WatchStatus.PLAN_TO_WATCH)

        assertEquals(3, db.mediaDao().getMediaByIdDirect("custom_show")!!.watchedEpisodes)
        assertEquals(3, db.tvProgressDao().getProgressForMediaDirect("custom_show").count { it.status == "WATCHED" })
    }

    @Test
    fun removingAndReAddingAShowKeepsProgress() = runBlocking {
        val item = show(watched = 3)
        db.mediaDao().insertOrUpdate(item)

        repository.toggleWatchlistForEntity(item)
        repository.toggleWatchlistForEntity(item)

        val result = db.mediaDao().getMediaByIdDirect("custom_show")!!
        assertEquals(3, result.watchedEpisodes)
        assertEquals(WatchStatus.WATCHING, result.getWatchStatusEnum())
    }

    @Test
    fun renameAndDeleteCollectionKeepTheTitle() = runBlocking {
        repository.createCustomCollection("Old")
        db.mediaDao().insertOrUpdate(show(watched = 2, collection = "Old"))

        repository.renameCustomCollection("Old", "New")
        assertEquals("New", db.mediaDao().getMediaByIdDirect("custom_show")!!.customWatchlist)

        repository.deleteCustomCollection("New")
        val result = db.mediaDao().getMediaByIdDirect("custom_show")!!
        assertEquals(null, result.customWatchlist)
        assertEquals(2, result.watchedEpisodes)
        assertEquals(0, db.customCollectionDao().count())
    }

    @Test
    fun onlyAiredRegularSeasonsAreCounted() {
        val seasons = listOf(0 to "2019-01-01", 1 to "2020-01-01", 2 to "2026-11-30", 3 to "2027-05-01", 4 to null)
        assertEquals(2, TrackingRules.airedSeasonCount(seasons, "2026-11-30"))
    }
}
