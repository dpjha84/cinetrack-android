package com.example.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * When to remind someone to pause an app before it renews (unit tested). The plan is saved as a snapshot
 * whenever a Pro member opens it; a daily check reminds them 1–3 days before a renewal the plan does not need.
 */
object RenewalReminderRules {

    const val REMIND_DAYS_MIN = 1
    const val REMIND_DAYS_MAX = 3
    /** An old plan no longer reflects the library, so it stops driving reminders. */
    const val MAX_SNAPSHOT_AGE_MS = 35 * StreamingPlanner.DAY_MS

    private const val FIELD = '\u001F'
    private const val ROW = '\u001E'

    data class Entry(
        val key: String,
        val displayName: String,
        val amountLabel: String,
        val renewalDay: Int,
        /** Plan months (0-based) that need this app. */
        val neededMonths: Set<Int>
    )

    data class Snapshot(val createdAt: Long, val entries: List<Entry>)

    data class Due(val entry: Entry, val daysUntil: Int, val dedupeKey: String)

    fun encode(snapshot: Snapshot): String = buildString {
        append(snapshot.createdAt)
        snapshot.entries.forEach { e ->
            append(ROW)
            append(listOf(e.key, e.displayName, e.amountLabel, e.renewalDay.toString(), e.neededMonths.sorted().joinToString(","))
                .joinToString(FIELD.toString()) { it.replace(FIELD, ' ').replace(ROW, ' ') })
        }
    }

    fun decode(encoded: String?): Snapshot? {
        if (encoded.isNullOrBlank()) return null
        val rows = encoded.split(ROW)
        val createdAt = rows.first().toLongOrNull() ?: return null
        val entries = rows.drop(1).mapNotNull { row ->
            val f = row.split(FIELD)
            if (f.size < 5) return@mapNotNull null
            val day = f[3].toIntOrNull()?.takeIf { it in 1..31 } ?: return@mapNotNull null
            Entry(f[0], f[1], f[2], day, f[4].split(",").mapNotNull { it.toIntOrNull() }.toSet())
        }
        return Snapshot(createdAt, entries)
    }

    fun due(snapshot: Snapshot?, today: Calendar, alreadySent: Set<String>): List<Due> {
        if (snapshot == null) return emptyList()
        val age = today.timeInMillis - snapshot.createdAt
        if (age < 0 || age > MAX_SNAPSHOT_AGE_MS) return emptyList()
        val keyFormat = SimpleDateFormat("yyyyMMdd", Locale.US).apply { timeZone = today.timeZone }
        return snapshot.entries.mapNotNull { entry ->
            val renewal = StreamingPlanner.nextRenewal(entry.renewalDay, today)
            val days = StreamingPlanner.daysBetween(today, renewal)
            if (days !in REMIND_DAYS_MIN..REMIND_DAYS_MAX) return@mapNotNull null
            val month = ((renewal.timeInMillis - snapshot.createdAt).coerceAtLeast(0L) / StreamingPlanner.MONTH_MS).toInt()
            if (month >= StreamingPlanner.HORIZON_MONTHS || month in entry.neededMonths) return@mapNotNull null
            val dedupe = "${entry.key}@${keyFormat.format(renewal.time)}"
            if (dedupe in alreadySent) return@mapNotNull null
            Due(entry, days, dedupe)
        }
    }

    fun title(due: List<Due>): String =
        if (due.size == 1) "Pause ${due.first().entry.displayName} before it renews?"
        else "${due.size} apps renew soon"

    fun body(due: List<Due>): String {
        if (due.size == 1) {
            val d = due.first()
            val amount = d.entry.amountLabel.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            return "${d.entry.displayName} renews ${whenText(d.daysUntil)}$amount. Your Autopilot plan doesn't need it this month, " +
                "so you could pause it and come back later."
        }
        val names = due.map { it.entry.displayName }
        val list = names.dropLast(1).joinToString(", ") + " and " + names.last()
        return "$list renew this week. Your Autopilot plan doesn't need them this month, so you could pause them and save."
    }

    private fun whenText(days: Int): String = if (days == 1) "tomorrow" else "in $days days"
}
