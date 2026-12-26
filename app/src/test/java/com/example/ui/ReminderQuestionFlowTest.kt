package com.example.ui

import android.app.Application
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import com.example.util.LibraryNotice
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.MomentAsk
import com.example.util.SavedReminder
import com.example.util.TonightNudgeWorker
import java.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** "Remind you tomorrow evening?" after saving a movie, through the real view model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReminderQuestionFlowTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val opened = ViewModelStore()
    private val scope = CoroutineScope(Dispatchers.Main)
    private val notices = mutableListOf<LibraryNotice>()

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
        runBlocking {
            AppDatabase.getDatabase(app).mediaDao().insertAll(listOf("tmdb_m_1", "tmdb_m_2").map {
                MediaEntity(
                    id = it, title = it, mediaType = "MOVIE", releaseYear = 2020, genres = "Drama", posterUrl = "", backdropUrl = "",
                    overview = "", directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = 100
                )
            })
        }
        val vm = MediaViewModel(app).also { opened.put("vm", it) }
        scope.launch { vm.libraryNotices.collect { notices += it } }
        return vm
    }

    private fun save(vm: MediaViewModel, id: String, status: WatchStatus = WatchStatus.PLAN_TO_WATCH): MomentAsk.Question? {
        val before = notices.size
        vm.updateStatus(id, status)
        val end = System.currentTimeMillis() + 10_000
        while (notices.size == before) {
            if (System.currentTimeMillis() > end) throw AssertionError("No message after saving $id")
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(10)
        }
        return (notices.last() as LibraryNotice.Status).question
    }

    @Test fun savingAMovieAsksOnceAndYesKeepsThatTitle() {
        val vm = viewModel()
        assertEquals(MomentAsk.Question.REMINDER, save(vm, "tmdb_m_1"))
        vm.remindTomorrow("tmdb_m_1")
        assertEquals("tmdb_m_1", SavedReminder.get(app)?.mediaId)
        assertNull("one question per visit", save(vm, "tmdb_m_2"))
    }

    @Test fun notAskedWhenTheEveningPickIsOff() {
        TonightNudgeWorker.setEnabled(app, false)
        assertNull(save(viewModel(), "tmdb_m_1"))
    }

    @Test fun startingAMovieDoesNotAsk() {
        assertNull(save(viewModel(), "tmdb_m_1", WatchStatus.WATCHING))
    }
}
