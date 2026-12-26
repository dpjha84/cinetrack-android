package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.MediaEntity
import com.example.data.local.UserPreferencesEntity
import com.example.data.model.WatchStatus
import com.example.ui.viewmodel.MediaViewModel
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Opening the app shows the last top picks at once, instead of a spinner until TMDB answers. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TopPicksAtStartTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val saved = app.getSharedPreferences("watchpilot_top_picks", Context.MODE_PRIVATE)
    private val opened = ViewModelStore()

    @Before @After fun freshStart() {
        opened.clear()
        AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }.set(null, null)
    }

    private fun title(id: String, status: WatchStatus = WatchStatus.NONE) = MediaEntity(
        id = id, title = "Title $id", mediaType = "MOVIE", releaseYear = 2020, genres = "Drama",
        posterUrl = "p", backdropUrl = "", overview = "", directorOrCreator = "", cast = "",
        communityRating = 7f, runtimeMinutes = 100, status = status.name
    )

    private fun open(scope: String, vararg titles: MediaEntity): MediaViewModel {
        runBlocking {
            AppDatabase.getDatabase(app).mediaDao().insertAll(titles.toList())
            // A country chosen by hand, which is not this device's.
            AppDatabase.getDatabase(app).preferencesDao().savePreferences(
                UserPreferencesEntity(id = 1, regionCode = "IN", languageCode = "hi|en", autoDetect = false, customTmdbApiKey = NO_KEY)
            )
        }
        saved.edit().putString("scope", scope).putString("ids", "tmdb_m_3\ntmdb_m_2\ntmdb_m_gone\ntmdb_m_1").commit()
        com.example.data.local.OnboardingPreferences.setCompletedOnboarding(app, true)
        return MediaViewModel(app).also { opened.put("vm", it) }
    }

    /** Lets the simulated clock and the background reads run for a while. */
    private fun settle(until: () -> Boolean = { false }) {
        repeat(150) {
            if (until()) return
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            Thread.sleep(10)
        }
    }

    @Test fun lastPicksShowInOrderWithoutASpinnerAndWithoutLibraryTitles() {
        val vm = open("IN|hi|en|true", title("tmdb_m_1"), title("tmdb_m_2", WatchStatus.COMPLETED), title("tmdb_m_3"))
        var spinner = false
        settle {
            spinner = spinner || (vm.pickedForYouItems.value.isEmpty() && vm.isLoadingPickedForYou.value)
            vm.pickedForYouItems.value.isNotEmpty()
        }
        assertEquals(listOf("tmdb_m_3", "tmdb_m_1"), vm.pickedForYouItems.value.map { it.id })
        assertFalse("no spinner before the picks", spinner)

        vm.refreshPickedForYou()
        settle()
        assertEquals("a refresh that finds nothing keeps them", listOf("tmdb_m_3", "tmdb_m_1"), vm.pickedForYouItems.value.map { it.id })
    }

    @Test fun noSpinnerOnLaterOpensEvenWhenThereWereNoPicks() {
        val vm = open("IN|hi|en|true", title("tmdb_m_9", WatchStatus.PLAN_TO_WATCH))
        var spinner = false
        settle { spinner = spinner || vm.isLoadingPickedForYou.value; false }
        assertFalse(spinner)
    }

    @Test fun picksForAnotherLanguageAreNotShown() {
        val vm = open("IN|ta|true", title("tmdb_m_1"), title("tmdb_m_3"))
        settle()
        assertEquals(emptyList<String>(), vm.pickedForYouItems.value.map { it.id })
    }

    private companion object {
        /** Counts as no key, so nothing here goes out to TMDB: every fetch fails at once. */
        const val NO_KEY = "YOUR_TMDB_API_KEY"
    }
}
