package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import com.example.util.SavedReminder.Next
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SavedReminderTest {
    private fun at(day: Int, hour: Int) =
        Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, day, hour, 0) }.timeInMillis

    private fun title(status: WatchStatus) = MediaEntity(id = "tmdb_m_1", title = "Whiplash", mediaType = "MOVIE", releaseYear = 2020, genres = "Drama", posterUrl = "", backdropUrl = "", overview = "",
        directorOrCreator = "", cast = "", communityRating = 7f, runtimeMinutes = 100, status = status.name)

    private fun next(askedAt: Long, now: Long, status: WatchStatus = WatchStatus.PLAN_TO_WATCH) =
        SavedReminder.next(SavedReminder.Asked("tmdb_m_1", askedAt), title(status), now)

    @Test fun waitsForTheNextEvening() {
        assertEquals(Next.WAIT, next(at(20, 14), at(20, 19)))
        assertEquals(Next.SEND, next(at(20, 14), at(21, 19)))
        assertEquals(Next.SEND, next(at(20, 23), at(21, 19)))
    }

    @Test fun askedAfterMidnightMeansTheEveningAfterSleeping() {
        assertEquals(Next.SEND, next(at(21, 1), at(21, 19)))
    }

    @Test fun droppedOnceTheTitleIsNoLongerWaiting() {
        listOf(WatchStatus.COMPLETED, WatchStatus.WATCHING, WatchStatus.NONE).forEach {
            assertEquals(Next.DROP, next(at(20, 14), at(21, 19), it))
        }
        assertEquals(Next.DROP, SavedReminder.next(SavedReminder.Asked("gone", at(20, 14)), null, at(21, 19)))
    }

    @Test fun droppedWhenItCouldNotGoOutForDays() {
        assertEquals(Next.SEND, next(at(20, 19), at(24, 19)))
        assertEquals(Next.DROP, next(at(20, 19), at(25, 19)))
    }

    @Test fun oneReminderIsKeptAndTheLatestWins() {
        val context = RuntimeEnvironment.getApplication()
        assertNull(SavedReminder.get(context))
        SavedReminder.save(context, "a", 1L)
        SavedReminder.save(context, "b", 2L)
        assertEquals(SavedReminder.Asked("b", 2L), SavedReminder.get(context))
        SavedReminder.clear(context)
        assertNull(SavedReminder.get(context))
    }
}
