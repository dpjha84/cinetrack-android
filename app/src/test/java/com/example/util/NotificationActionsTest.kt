package com.example.util

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationActionsTest {
    private fun at(h: Int) = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 10, h, 0, 0) }

    @Test fun remindTonightBeforeTheEveningHourOtherwiseLater() {
        assertEquals("Remind me tonight", NotificationActions.remindLabel(9, 19))
        assertEquals("Remind me later", NotificationActions.remindLabel(20, 19))
        assertEquals(10L * 60 * 60 * 1000, NotificationActions.remindDelayMs(at(9), 19))
        assertEquals(2L * 60 * 60 * 1000, NotificationActions.remindDelayMs(at(21), 19))
    }

    @Test fun remindersGetTheirOwnStableIdPerEpisode() {
        val ids = (1..50).map { NotificationActions.reminderNotificationId(EpisodeRef("tmdb_tv_$it", 1, it)) }
        ids.forEach { assertTrue(it in 6_000_000..6_999_999) }
        assertEquals(ids.size, ids.toSet().size)
        val ref = EpisodeRef("tmdb_tv_1399", 8, 6)
        assertEquals(NotificationActions.reminderNotificationId(ref), NotificationActions.reminderNotificationId(ref.copy()))
        assertNotEquals(
            NotificationActions.reminderNotificationId(ref),
            NotificationActions.reminderNotificationId(ref.copy(episode = 5))
        )
    }
}
