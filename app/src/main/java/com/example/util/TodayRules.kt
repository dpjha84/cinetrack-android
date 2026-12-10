package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus

/** One card in Home's "Today" strip. */
data class TodayItem(
    val mediaId: String,
    val title: String,
    val posterUrl: String,
    val kind: Kind,
    /** e.g. "S2 E5" for an episode, or the app name for an arrival. */
    val detail: String
) {
    enum class Kind { NEW_EPISODE, ON_MY_APPS, NEW_SEASON }
}

/** Rules for Home's "Today" strip (unit tested). */
object TodayRules {
    private const val DAY_MS = 24L * 60 * 60 * 1000
    const val ARRIVAL_DAYS = 7
    const val MAX_ITEMS = 8

    /** An episode counts as new on its air date and the day after (time zones differ). */
    fun isFreshEpisode(airDate: String, today: String, yesterday: String): Boolean =
        airDate.isNotBlank() && (airDate == today || airDate == yesterday)

    /**
     * Tracks when each watchlist title was first seen on one of the person's apps.
     * [seen] maps id → first-seen time; 0 means "already there when tracking started" (never shown
     * as new). Returns the updated map: titles no longer on the watchlist or apps are dropped.
     */
    fun updateArrivals(seen: Map<String, Long>, onAppsNow: Set<String>, nowMs: Long, firstRun: Boolean): Map<String, Long> =
        onAppsNow.associateWith { id -> seen[id] ?: if (firstRun) 0L else nowMs }

    /** Watchlist titles that showed up on the person's apps in the last week, newest first. */
    fun recentArrivals(seen: Map<String, Long>, nowMs: Long): List<String> =
        seen.filter { (_, at) -> at > 0L && nowMs - at <= ARRIVAL_DAYS * DAY_MS }
            .entries.sortedByDescending { it.value }.map { it.key }

    fun watchlistOnApps(media: List<MediaEntity>, matches: (MediaEntity) -> Boolean): Set<String> =
        media.filter { it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH && matches(it) }.map { it.id }.toSet()

    /** Episodes first, then arrivals and new seasons; one card per title. */
    fun merge(vararg groups: List<TodayItem>): List<TodayItem> =
        groups.toList().flatten().distinctBy { it.mediaId }.take(MAX_ITEMS)
}
