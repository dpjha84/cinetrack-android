package com.example.util

import com.example.data.model.ViewingStats
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YearWrappedNotificationTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private fun at(m: Int, d: Int) = Calendar.getInstance(utc).apply { clear(); set(2026, m, d, 19, 0, 0) }.timeInMillis

    @Test fun windowIsDecemberToMidJanuary() {
        assertTrue(YearWrapped.isNotificationWindow(at(Calendar.DECEMBER, 1), utc))
        assertTrue(YearWrapped.isNotificationWindow(at(Calendar.JANUARY, 15), utc))
        assertFalse(YearWrapped.isNotificationWindow(at(Calendar.JANUARY, 16), utc))
        assertFalse(YearWrapped.isNotificationWindow(at(Calendar.NOVEMBER, 30), utc))
    }

    @Test fun bodyNamesWhatWasWatched() {
        assertEquals(
            "12 movies, 1 show and 40 episodes. See your year on screen and share it.",
            YearWrapped.notificationBody(ViewingStats(completedMoviesCount = 12, completedShowsCount = 1, totalEpisodesLogged = 40))
        )
        assertEquals(
            "1 movie. See your year on screen and share it.",
            YearWrapped.notificationBody(ViewingStats(completedMoviesCount = 1))
        )
        assertEquals("🎬 Your 2026 Wrapped is ready", YearWrapped.notificationTitle(2026))
    }
}
