package com.example.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationCopyTest {
    @Test
    fun batchOfEpisodesSaysHowManyAndWhen() {
        val t = NotificationCopy.newEpisodes("Mr & Mrs Office", 1, 13, 16, "Episode 16", "9 Dec", isToday = false)
        assertEquals("🍿 4 new episodes of Mr & Mrs Office", t.title)
        assertEquals("S1 E13–E16 dropped on 9 Dec. Binge time?", t.body)
    }

    @Test
    fun singleEpisodeQuotesARealNameButNotAPlaceholder() {
        val named = NotificationCopy.newEpisodes("Severance", 2, 3, 3, "Who Is Alive?", "9 Dec", isToday = true)
        assertEquals("🍿 New episode of Severance", named.title)
        assertEquals("S2 E3 “Who Is Alive?” is out today. Ready when you are.", named.body)
        val generic = NotificationCopy.newEpisodes("Severance", 2, 3, 3, "Episode 3", null, isToday = false)
        assertFalse(generic.body.contains("“"))
    }

    @Test
    fun seasonPremiereIsAnnouncedAsANewSeason() {
        val t = NotificationCopy.newEpisodes("The Bear", 4, 1, 1, "Episode 1", "9 Dec", isToday = false)
        assertEquals("🎬 The Bear Season 4 is here", t.title)
        val batch = NotificationCopy.newEpisodes("The Bear", 4, 1, 10, "", "9 Dec", isToday = false)
        assertTrue(batch.body.startsWith("Episodes 1–10 dropped"))
    }

    @Test
    fun watchlistAlertsAreFriendly() {
        assertEquals("🎉 Dune is now on Netflix & Prime Video", NotificationCopy.nowOnMyApps("Dune", listOf("Netflix", "Prime Video", "Hotstar")).title)
        assertEquals("🎬 Season 3 of Andor is out", NotificationCopy.newSeason("Andor", 3).title)
        assertEquals("Season 3 is out now", NotificationCopy.feedNewSeason(3))
    }

    @Test
    fun oneEpisodeFromAnEarlierDayCameOutThen() {
        assertEquals(
            "S26 E7 “Class War” came out on 3 Dec. Ready when you are.",
            NotificationCopy.newEpisodes("Law & Order", 26, 7, 7, "Class War", "3 Dec", isToday = false).body
        )
        assertEquals(
            "Episode 1 came out on 3 Dec. Ready to dive back in?",
            NotificationCopy.newEpisodes("Andor", 2, 1, 1, "", "3 Dec", isToday = false).body
        )
        assertEquals(
            "S26 E7 is out. Ready when you are.",
            NotificationCopy.newEpisodes("Law & Order", 26, 7, 7, "", null, isToday = false).body
        )
    }
}
