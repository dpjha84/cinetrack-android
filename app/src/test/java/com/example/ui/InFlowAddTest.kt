package com.example.ui

import android.app.Application
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.LibraryNotice
import com.example.data.local.OnboardingPreferences
import com.example.util.MomentAsk
import com.example.util.OpenedInApp
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Adding while browsing: Home's bookmark, and the question on the way back from a streaming app. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class InFlowAddTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val opened = ViewModelStore()
    private val scope = CoroutineScope(Dispatchers.Main)
    private val notices = mutableListOf<LibraryNotice>()
    private val dao get() = AppDatabase.getDatabase(app).mediaDao()

    private fun title(id: String, type: String) = MediaEntity(
        id = id, title = id, mediaType = type, releaseYear = 2020, genres = "Drama", posterUrl = "", backdropUrl = "",
        overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = 100
    )

    @Before fun fresh() = resetDatabase()

    @After fun close() {
        scope.cancel()
        opened.clear()
        resetDatabase()
    }

    private fun resetDatabase() {
        AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }.set(null, null)
    }

    private fun viewModel(): MediaViewModel {
        OnboardingPreferences.setCompletedOnboarding(app, true)
        runBlocking { dao.insertAll(listOf(title("tmdb_tv_1", "TV_SHOW"), title("tmdb_m_1", "MOVIE"))) }
        val vm = MediaViewModel(app).also { opened.put("vm", it) }
        scope.launch { vm.libraryNotices.collect { notices += it } }
        return vm
    }

    private fun waitFor(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!done()) {
            if (System.currentTimeMillis() > end) throw AssertionError("Never happened: $what")
            pass(50)
        }
    }

    private fun pass(ms: Long) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        Thread.sleep(10)
    }

    private fun statusOf(id: String) = runBlocking { dao.getMediaByIdDirect(id)?.getWatchStatusEnum() }

    private fun comeBack(vm: MediaViewModel, id: String, minutes: Long) {
        val now = System.currentTimeMillis()
        OpenedInApp.save(app, id, now - minutes * 60_000)
        vm.onAppShown(now)
    }

    @Test fun aSeriesOpenedInItsAppGoesToWatchingOnYes() {
        val vm = viewModel()
        comeBack(vm, "tmdb_tv_1", 30)
        waitFor("the question") { notices.isNotEmpty() }
        assertEquals(LibraryNotice.AskStarted("tmdb_tv_1", "tmdb_tv_1", false), notices.single())
        assertEquals("asking alone saves nothing", WatchStatus.NONE, statusOf("tmdb_tv_1"))
        assertNull("asked once", OpenedInApp.get(app))
        vm.startedFromMessage("tmdb_tv_1", isMovie = false)
        waitFor("Watching") { statusOf("tmdb_tv_1") == WatchStatus.WATCHING }
    }

    @Test fun aFilmIsCompletedOnYes() {
        val vm = viewModel()
        comeBack(vm, "tmdb_m_1", 90)
        waitFor("the question") { notices.isNotEmpty() }
        assertTrue((notices.single() as LibraryNotice.AskStarted).isMovie)
        vm.startedFromMessage("tmdb_m_1", isMovie = true)
        waitFor("Completed") { statusOf("tmdb_m_1") == WatchStatus.COMPLETED }
    }

    @Test fun everyUnratedTitleCompletedOffersARatingOutOfTen() {
        val vm = viewModel()
        runBlocking { dao.insertAll(listOf(title("tmdb_m_2", "MOVIE"))) }
        listOf("tmdb_m_1", "tmdb_m_2").forEachIndexed { i, id ->
            vm.updateStatus(id, WatchStatus.COMPLETED)
            waitFor("message ${i + 1}") { notices.size == i + 1 }
            assertEquals(MomentAsk.Question.LIKED, (notices.last() as LibraryNotice.Status).question)
        }
        vm.rateFromMessage("tmdb_m_1", 9)
        waitFor("rated") { runBlocking { dao.getMediaByIdDirect("tmdb_m_1") }?.getFormattedUserRating() == "9 / 10" }
        vm.updateStatus("tmdb_m_1", WatchStatus.WATCHING)
        waitFor("watching") { notices.size == 3 }
        // Whether a change deserves a message is judged by the list in memory, a moment behind the database.
        waitFor("shown as watching") { vm.allMedia.value.any { it.id == "tmdb_m_1" && it.getWatchStatusEnum() == WatchStatus.WATCHING } }
        vm.updateStatus("tmdb_m_1", WatchStatus.COMPLETED)
        waitFor("completed again") { notices.size == 4 }
        assertNull("already rated", (notices.last() as LibraryNotice.Status).question)
    }

    @Test fun aQuickLookStaysQuietButIsRemembered() {
        val vm = viewModel()
        comeBack(vm, "tmdb_m_1", 5)
        repeat(30) { pass(50) }
        assertTrue(notices.isEmpty())
        assertNotNull(OpenedInApp.get(app))
    }

    @Test fun theBookmarkSavesAndTakesOffAgain() {
        val vm = viewModel()
        val movie = title("tmdb_m_1", "MOVIE")
        vm.toggleWatchlistQuick(movie)
        waitFor("saved") { notices.size == 1 && statusOf(movie.id) == WatchStatus.PLAN_TO_WATCH }
        waitFor("shown as saved") { vm.allMedia.value.any { it.id == movie.id && it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH } }
        vm.toggleWatchlistQuick(movie)
        waitFor("removed") { notices.size == 2 && statusOf(movie.id) == WatchStatus.NONE }
        val removed = notices.last() as LibraryNotice.Removed
        assertTrue(removed.fromWatchlist)
        vm.undoLastChange(removed.undoToken!!)
        waitFor("undone") { statusOf(movie.id) == WatchStatus.PLAN_TO_WATCH }
    }

    @Test fun theTitlePageCanTakeATitleOffTheWatchlist() {
        val vm = viewModel()
        vm.updateStatus("tmdb_m_1", WatchStatus.PLAN_TO_WATCH)
        waitFor("saved") { notices.size == 1 }
        waitFor("shown as saved") { vm.allMedia.value.any { it.id == "tmdb_m_1" && it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH } }
        vm.updateStatus("tmdb_m_1", WatchStatus.NONE)
        waitFor("removed") { notices.size == 2 }
        assertTrue((notices.last() as LibraryNotice.Removed).fromWatchlist)
        assertEquals(WatchStatus.NONE, statusOf("tmdb_m_1"))
    }
}
