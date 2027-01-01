package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.MediaEntity
import com.example.data.local.OnboardingPreferences
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.WatchStatus
import com.example.ui.viewmodel.MediaViewModel
import com.example.ui.viewmodel.MediaViewModel.HomeProviderRow
import com.example.util.HomeSnapshot
import com.example.util.TodayItem
import com.example.util.TodayRules
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Home opens with the lists it had last time, instead of adding rows above the others seconds later. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HomeListsAtStartTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val opened = ViewModelStore()
    private val now = System.currentTimeMillis()

    @Before @After fun freshStart() {
        opened.clear()
        AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }.set(null, null)
        HomeSnapshot.clear(app.noBackupFilesDir)
    }

    private fun title(id: String, status: WatchStatus = WatchStatus.NONE) = MediaEntity(
        id = id, title = "Título \"$id\"\n2", mediaType = "TV_SHOW", releaseYear = 2025, genres = "Drama, Crime",
        posterUrl = "p$id", backdropUrl = "b", overview = "o", directorOrCreator = "d", cast = "c1, c2",
        communityRating = 7.4f, runtimeMinutes = 45, totalSeasons = 2, totalEpisodes = 16, networkOrStudio = "n",
        originalLanguage = "hi", originCountry = "IN", streamingProviders = "IN:Netflix", feedTags = "POPULAR",
        status = status.name, createdAt = 5L
    )

    private fun row(name: String, count: Int, logo: String? = "logo") =
        HomeProviderRow(name, "$name label", logo, (1..count).map { title("tmdb_tv_$name$it") }, includesOtherLanguages = count % 2 == 0)

    private fun rows(key: String = KEY, savedAt: Long = now) = HomeSnapshot.Rows(
        key, savedAt, mine = emptyList(), top = listOf("B", "A", "C"),
        apps = mapOf("A" to row("A", 7), "B" to row("B", 6, logo = null), "C" to row("C", 3))
    )

    private fun open(): MediaViewModel {
        runBlocking {
            AppDatabase.getDatabase(app).preferencesDao().savePreferences(
                UserPreferencesEntity(id = 1, regionCode = "IN", languageCode = "hi|en", autoDetect = false, customTmdbApiKey = NO_KEY)
            )
        }
        OnboardingPreferences.setCompletedOnboarding(app, true)
        return MediaViewModel(app).also { opened.put("vm", it) }
    }

    private fun settle(until: () -> Boolean = { false }) {
        repeat(150) {
            if (until()) return
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            Thread.sleep(10)
        }
    }

    @Test fun savedRowsComeBackTheSame() {
        val saved = rows()
        val back = HomeSnapshot.decode(HomeSnapshot.encode(saved))!!
        // createdAt is when a title was stored, which a Home row doesn't need.
        fun plain(r: HomeSnapshot.Rows) =
            r.copy(apps = r.apps.mapValues { (_, a) -> a.copy(items = a.items.map { it.copy(createdAt = 0L) }) })
        assertEquals(plain(saved), plain(back))
    }

    @Test fun anUnreadableFileCountsAsNothingSaved() {
        java.io.File(app.noBackupFilesDir, "home_app_rows.json").writeText("{\"version\":1,\"key\":")
        assertNull(HomeSnapshot.read(app.noBackupFilesDir))
    }

    @Test fun anAppThatFailedToLoadKeepsItsTitles() {
        val merged = HomeSnapshot.merge(
            fresh = mapOf("A" to row("A", 0), "B" to row("B", 8)), previous = mapOf("A" to row("A", 7), "B" to row("B", 6))
        )
        assertEquals(listOf(7, 8), merged.values.map { it.items.size })
    }

    @Test fun appRowsAreThereWhenHomeOpens() {
        HomeSnapshot.write(app.noBackupFilesDir, rows())
        val vm = open()
        settle { vm.homeProviderRows.value.isNotEmpty() }
        assertEquals("popular order, too short a row left out", listOf("B", "A"), vm.homeProviderRows.value.map { it.canonicalName })
        assertTrue(vm.homeRowsReady.value)
    }

    @Test fun oldRowsStayWhenTheRefreshFails() {
        HomeSnapshot.write(app.noBackupFilesDir, rows(savedAt = now - 24L * 60 * 60 * 1000))
        val vm = open()
        settle()
        assertEquals(listOf("B", "A"), vm.homeProviderRows.value.map { it.canonicalName })
    }

    @Test fun rowsForOtherLanguagesAreNotShownAndTheirPlaceIsGivenUpWhenNothingLoads() {
        HomeSnapshot.write(app.noBackupFilesDir, rows(key = "IN|ta|"))
        val vm = open()
        assertFalse(vm.homeRowsReady.value)
        settle { vm.homeRowsReady.value }
        assertTrue(vm.homeRowsReady.value)
        assertTrue(vm.homeProviderRows.value.isEmpty())
    }

    @Test fun trendingIsThereWhenHomeOpensWithoutFinishedTitles() {
        runBlocking {
            AppDatabase.getDatabase(app).mediaDao()
                .insertAll(listOf(title("tmdb_tv_1"), title("tmdb_tv_2", WatchStatus.COMPLETED), title("tmdb_tv_3")))
        }
        app.getSharedPreferences("watchpilot_home", Context.MODE_PRIVATE).edit()
            .putString("trending_scope", "IN|hi|en").putString("trending_ids", "tmdb_tv_3\ntmdb_tv_2\ntmdb_tv_1")
            .putLong("trending_at", 1L).commit()
        val vm = open()
        settle { vm.trendingItems.value.isNotEmpty() }
        assertEquals(listOf("tmdb_tv_3", "tmdb_tv_1"), vm.trendingItems.value.map { it.id })
        settle()
        assertEquals("a failed refresh keeps it", 2, vm.trendingItems.value.size)
    }

    @Test fun continueWatchingAndWrappedAreReadyWithoutAnyScreenAsking() {
        // In January Wrapped is about the year before, so a title finished today is not in it yet.
        val january = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) == java.util.Calendar.JANUARY
        val watched = if (january) now - 31L * 24 * 60 * 60 * 1000 else now
        val finished = title("tmdb_m_9", WatchStatus.COMPLETED).copy(mediaType = "MOVIE", lastWatchedDate = watched)
        runBlocking {
            AppDatabase.getDatabase(app).mediaDao().insertAll(listOf(title("tmdb_tv_1", WatchStatus.WATCHING), finished))
        }
        val vm = open()
        settle { vm.continueWatching.value.isNotEmpty() && vm.hasWrappedActivity.value }
        assertEquals(listOf("tmdb_tv_1"), vm.continueWatching.value.map { it.id })
        assertTrue(vm.hasWrappedActivity.value)
    }

    @Test fun nothingFinishedMeansNoWrapped() {
        runBlocking { AppDatabase.getDatabase(app).mediaDao().insertAll(listOf(title("tmdb_tv_1", WatchStatus.WATCHING))) }
        val vm = open()
        settle { vm.continueWatching.value.isNotEmpty() }
        settle()
        assertFalse(vm.hasWrappedActivity.value)
    }

    @Test fun theOpeningLogoWaitsForTheSavedLists() {
        HomeSnapshot.write(app.noBackupFilesDir, rows())
        runBlocking { AppDatabase.getDatabase(app).mediaDao().insertAll(listOf(title("tmdb_tv_1"))) }
        app.getSharedPreferences("watchpilot_home", Context.MODE_PRIVATE).edit()
            .putString("trending_scope", "IN|hi|en").putString("trending_ids", "tmdb_tv_1").putLong("trending_at", now).commit()
        val vm = open()
        var shown: Pair<Int, Int>? = null
        CoroutineScope(Dispatchers.Main).launch {
            vm.awaitSavedHome()
            shown = vm.homeProviderRows.value.size to vm.trendingItems.value.size
        }
        settle { shown != null }
        assertEquals(2 to 1, shown)
    }

    @Test fun theOpeningLogoDoesNotWaitWhenNothingIsSaved() {
        app.getSharedPreferences("watchpilot_home", Context.MODE_PRIVATE).edit().clear().commit()
        val vm = open()
        var done = false
        CoroutineScope(Dispatchers.Main).launch { vm.awaitSavedHome(); done = true }
        settle { done }
        assertTrue(done)
    }

    @Test fun todaysEpisodesComeBackTheSame() {
        val items = listOf(TodayItem("tmdb_tv_1", "A \"b\", c", "p", TodayItem.Kind.NEW_EPISODE, "S2 E5"))
        assertEquals(items, TodayRules.decodeEpisodes(TodayRules.encodeEpisodes(items)))
        assertEquals(emptyList<TodayItem>(), TodayRules.decodeEpisodes(TodayRules.encodeEpisodes(emptyList())))
        assertNull(TodayRules.decodeEpisodes("oops"))
        assertNull(TodayRules.decodeEpisodes(null))
    }

    private companion object {
        const val KEY = "IN|hi|en|"

        /** Counts as no key, so nothing here goes out to TMDB: every fetch fails at once. */
        const val NO_KEY = "YOUR_TMDB_API_KEY"
    }
}
