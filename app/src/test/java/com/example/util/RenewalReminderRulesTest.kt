package com.example.util

import com.example.util.RenewalReminderRules.Entry
import com.example.util.RenewalReminderRules.Snapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class RenewalReminderRulesTest {

    private val today: Calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(2026, Calendar.MARCH, 10, 9, 0, 0)
    }
    private val yesterday = today.timeInMillis - StreamingPlanner.DAY_MS

    private fun entry(key: String, day: Int, needed: Set<Int> = emptySet(), amount: String = "\$10") =
        Entry(key, key, amount, day, needed)

    @Test fun encodeDecodeRoundTripsAndDropsBadDays() {
        val snapshot = Snapshot(yesterday, listOf(entry("US|Netflix", 13, setOf(0, 2)), entry("US|Max", 1)))
        assertEquals(snapshot, RenewalReminderRules.decode(RenewalReminderRules.encode(snapshot)))

        val bad = RenewalReminderRules.encode(Snapshot(yesterday, listOf(entry("A", 40), entry("B", 5))))
        assertEquals(listOf("B"), RenewalReminderRules.decode(bad)!!.entries.map { it.key })
        assertNull(RenewalReminderRules.decode(""))
        assertNull(RenewalReminderRules.decode("not a number"))
    }

    @Test fun remindsOneToThreeDaysAheadOnly() {
        val snapshot = Snapshot(yesterday, listOf(entry("in1", 11), entry("in3", 13), entry("in4", 14), entry("today", 10)))
        val due = RenewalReminderRules.due(snapshot, today, emptySet())
        assertEquals(listOf("in1" to 1, "in3" to 3), due.map { it.entry.key to it.daysUntil })
        assertEquals("in3@20260313", due[1].dedupeKey)
    }

    @Test fun skipsAppsThePlanNeedsAlreadySentAndStalePlans() {
        val needed = Snapshot(yesterday, listOf(entry("keep", 12, needed = setOf(0))))
        assertTrue(RenewalReminderRules.due(needed, today, emptySet()).isEmpty())

        val snapshot = Snapshot(yesterday, listOf(entry("A", 12)))
        assertTrue(RenewalReminderRules.due(snapshot, today, setOf("A@20260312")).isEmpty())

        val stale = Snapshot(today.timeInMillis - 36 * StreamingPlanner.DAY_MS, listOf(entry("A", 12)))
        assertTrue(RenewalReminderRules.due(stale, today, emptySet()).isEmpty())
        assertTrue(RenewalReminderRules.due(null, today, emptySet()).isEmpty())
    }

    @Test fun notificationTextForOneOrSeveralApps() {
        val one = RenewalReminderRules.due(Snapshot(yesterday, listOf(entry("Netflix", 11))), today, emptySet())
        assertEquals("Pause Netflix before it renews?", RenewalReminderRules.title(one))
        assertTrue(RenewalReminderRules.body(one).startsWith("Netflix renews tomorrow (\$10)."))

        val three = RenewalReminderRules.due(
            Snapshot(yesterday, listOf(entry("Netflix", 11), entry("Max", 12, amount = ""), entry("Hulu", 13))),
            today,
            emptySet()
        )
        assertEquals("3 apps renew soon", RenewalReminderRules.title(three))
        assertTrue(RenewalReminderRules.body(three).startsWith("Netflix, Max and Hulu renew this week."))
    }
}
