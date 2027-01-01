package com.example.ui

import android.app.Application
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import com.example.ui.viewmodel.MediaViewModel
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The way out of first setup for someone already signed in on Welcome, through the real view model. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SetupEndFlowTest {
    private val app: Application = ApplicationProvider.getApplicationContext()

    private val opened = ViewModelStore()

    private fun viewModel() = MediaViewModel(app).also { opened.put("vm", it) }

    /** The app keeps one database for its lifetime; each test needs its own. */
    @Before @After fun freshStart() {
        opened.clear()
        AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }.set(null, null)
    }

    private fun waitFor(what: String, condition: () -> Boolean) {
        // Generous: the first test also loads everything, which takes half a minute on a busy computer.
        val end = System.currentTimeMillis() + 60_000
        while (!condition()) {
            if (System.currentTimeMillis() > end) throw AssertionError("Never happened: $what")
            // Moves the simulated clock too, or waits inside the view model would never end.
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50))
            Thread.sleep(10)
        }
    }

    @Test fun appsPickedAndNothingSavedOpensTonightBeforeHome() {
        val vm = viewModel()
        vm.toggleSubscribedProvider("Netflix")
        waitFor("apps saved") { vm.monetizationState.value.subscribedProviders.isNotEmpty() }
        vm.advanceFromOnboardingWelcome()
        waitFor("Tonight opens") { vm.tonightPickerWatchlistOnly.value != null }
        assertEquals(false, vm.tonightPickerWatchlistOnly.value)
        assertTrue("counts as the first opening", vm.tonightIsFirstOpening.value)
        assertTrue(vm.hasCompletedOnboarding.value)
    }

    @Test fun leavingBeforeTheFirstPickIsRecordedOnce() {
        val events = java.util.concurrent.CopyOnWriteArrayList<Pair<String, Map<String, String>>>()
        com.example.util.AnalyticsTracker.testEventObserver = { name, params -> events += name to params }
        try {
            val vm = viewModel()
            waitFor("ready") { vm.userPreferences.value.id == 1 }
            vm.openTonightPicker(watchlistOnly = false, firstOpening = true)
            assertTrue(vm.tonightPickerWatchlistOnly.value != null)
            vm.onAppLeft()
            vm.closeTonightPicker()
            val left = events.filter { it.first == "tonight_left_waiting" }
            assertEquals(1, left.size)
            assertEquals("app_left", left[0].second["how"])
            assertEquals("setup", left[0].second["source"])
            vm.closeTonightPicker()
            vm.onAppLeft()
            assertEquals("closed is closed", 1, events.count { it.first == "tonight_left_waiting" })
        } finally {
            com.example.util.AnalyticsTracker.testEventObserver = null
        }
    }

    @Test fun aSavedLibraryLeadsHome() {
        runBlocking {
            AppDatabase.getDatabase(app).mediaDao().insertAll(
                listOf(
                    MediaEntity(
                        id = "tmdb_m_1", title = "Saved", mediaType = "MOVIE", releaseYear = 2020, genres = "Drama",
                        posterUrl = "", backdropUrl = "", overview = "", directorOrCreator = "", cast = "",
                        communityRating = 7f, runtimeMinutes = 100, status = WatchStatus.PLAN_TO_WATCH.name
                    )
                )
            )
        }
        val vm = viewModel()
        vm.toggleSubscribedProvider("Netflix")
        waitFor("apps saved") { vm.monetizationState.value.subscribedProviders.isNotEmpty() }
        vm.advanceFromOnboardingWelcome()
        waitFor("setup ends") { vm.hasCompletedOnboarding.value }
        assertEquals("Tonight stays closed", null, vm.tonightPickerWatchlistOnly.value)
    }

    @Test fun withoutAppsTheQuestionIsStillAsked() {
        val vm = viewModel()
        vm.advanceFromOnboardingWelcome()
        waitFor("apps question") { vm.onboardingStep.value != 0 }
        assertFalse(vm.hasCompletedOnboarding.value)
        assertEquals(null, vm.tonightPickerWatchlistOnly.value)
    }
}
