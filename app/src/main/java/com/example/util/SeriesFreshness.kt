package com.example.util

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Decides whether a series counts as "new" for Trending: it started recently, or one of its seasons
 * did. A show that only has episodes airing (The Simpsons, weekly for decades) does not count on that alone.
 */
object SeriesFreshness {
    const val NEW_SERIES_DAYS = 120
    const val NEW_SEASON_DAYS = 60

    data class SeasonStart(val seasonNumber: Int, val airDate: String?)

    fun isFresh(
        firstAirDate: String?,
        seasons: List<SeasonStart>,
        nowMs: Long
    ): Boolean {
        val first = parse(firstAirDate)
        if (first != null && ageDays(first, nowMs) in 0..NEW_SERIES_DAYS) return true
        return seasons
            .filter { it.seasonNumber > 0 }
            .mapNotNull { parse(it.airDate) }
            .any { ageDays(it, nowMs) in 0..NEW_SEASON_DAYS }
    }

    private fun parse(date: String?): Long? {
        if (date.isNullOrBlank()) return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(date)?.time
        }.getOrNull()
    }

    private fun ageDays(thenMs: Long, nowMs: Long): Long = (nowMs - thenMs) / 86_400_000L

    const val UPCOMING_WINDOW_DAYS = 120
    const val QUIET_GAP_DAYS = 28

    /**
     * "Upcoming" for a series: its next episode is still ahead (within about four months) and it is not
     * already airing week to week, meaning no episode in the last four weeks. That keeps new series and
     * returning seasons, and drops long-running shows that simply have an episode next Sunday.
     */
    fun isUpcoming(nextAirDate: String?, lastAirDate: String?, nowMs: Long): Boolean {
        val next = parse(nextAirDate) ?: return false
        val untilNext = (next - nowMs) / 86_400_000L
        if (untilNext !in 1..UPCOMING_WINDOW_DAYS) return false
        val last = parse(lastAirDate) ?: return true
        return ageDays(last, nowMs) > QUIET_GAP_DAYS
    }
}
