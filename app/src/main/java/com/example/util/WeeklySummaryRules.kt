package com.example.util

import java.util.Calendar

/** Pure rules for the weekly summary notification (unit tested). */
object WeeklySummaryRules {
    const val TITLE = "📺 Your week in shows & movies"
    const val WEEK_MS = 7L * 24 * 60 * 60 * 1000

    /** The message to show, or null when there is nothing worth saying. */
    fun message(activeThisWeek: Int, watching: Int, onWatchlist: Int): String? {
        val waiting = when {
            watching > 0 -> "${titles(watching)} still in progress."
            onWatchlist > 0 -> "${titles(onWatchlist)} waiting on your watchlist."
            else -> ""
        }
        val done = if (activeThisWeek > 0) "You updated ${titles(activeThisWeek)} this week." else ""
        return listOf(done, waiting).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { null }
    }

    private fun titles(count: Int) = if (count == 1) "1 title" else "$count titles"

    /** Sunday from 18:00 until Monday noon: a late run still counts, a midweek one waits. */
    fun isSummaryWindow(now: Calendar): Boolean = when (now.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SUNDAY -> now.get(Calendar.HOUR_OF_DAY) >= 18
        Calendar.MONDAY -> now.get(Calendar.HOUR_OF_DAY) < 12
        else -> false
    }

    /** Milliseconds from [now] until the next Sunday at 18:00 on the device clock. */
    fun delayUntilSundayEvening(now: Calendar): Long {
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 18)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            while (get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY || timeInMillis <= now.timeInMillis) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return next.timeInMillis - now.timeInMillis
    }
}
