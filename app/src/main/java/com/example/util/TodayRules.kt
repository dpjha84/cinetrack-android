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
    /** The day's new episodes as text, to keep on the phone. */
    fun encodeEpisodes(items: List<TodayItem>): String = org.json.JSONArray(
        items.map { org.json.JSONArray(listOf(it.mediaId, it.title, it.posterUrl, it.detail)) }
    ).toString()

    /** Null when [raw] can't be read. */
    fun decodeEpisodes(raw: String?): List<TodayItem>? = runCatching {
        val array = org.json.JSONArray(raw ?: return null)
        (0 until array.length()).map { array.getJSONArray(it) }.map {
            TodayItem(it.getString(0), it.getString(1), it.getString(2), TodayItem.Kind.NEW_EPISODE, it.getString(3))
        }
    }.getOrNull()

    private const val DAY_MS = 24L * 60 * 60 * 1000
    const val ARRIVAL_DAYS = 7
    const val MAX_ITEMS = 8

    /** An episode counts as new on its air date and the day after (time zones differ). */
    fun isFreshEpisode(airDate: String, today: String, yesterday: String): Boolean =
        airDate.isNotBlank() && (airDate == today || airDate == yesterday)

    /** Tracked on the watchlist but not on any of the person's apps yet. */
    const val NOT_ON_APPS = -1L

    /**
     * Tracks when each watchlist title moved onto one of the person's apps.
     * [seen] maps id → state: [NOT_ON_APPS], 0 ("already on the apps when first seen", never shown as
     * new) or the time it arrived. [watchlist] maps each watchlist id → whether it is on the apps now,
     * or null when its availability hasn't been looked up yet (its state is kept, or it isn't tracked).
     * Only a title seen off the apps and later on them counts as an arrival; when [appsChanged] the
     * person's own app list changed, so such moves are not arrivals either. Titles that left the
     * watchlist are dropped.
     */
    fun updateArrivals(
        seen: Map<String, Long>,
        watchlist: Map<String, Boolean?>,
        nowMs: Long,
        appsChanged: Boolean = false
    ): Map<String, Long> = buildMap {
        watchlist.forEach { (id, onApps) ->
            val prev = seen[id]
            val next = when {
                onApps == null -> prev
                !onApps -> NOT_ON_APPS
                prev == null -> 0L
                prev == NOT_ON_APPS -> if (appsChanged) 0L else nowMs
                else -> prev
            }
            if (next != null) put(id, next)
        }
    }

    /** Watchlist titles that showed up on the person's apps in the last week, newest first. */
    fun recentArrivals(seen: Map<String, Long>, nowMs: Long): List<String> =
        seen.filter { (_, at) -> at > 0L && nowMs - at <= ARRIVAL_DAYS * DAY_MS }
            .entries.sortedByDescending { it.value }.map { it.key }

    /** Watchlist ids → on the person's apps now, or null when availability isn't known yet. */
    fun watchlistOnApps(
        media: List<MediaEntity>,
        isKnown: (MediaEntity) -> Boolean,
        matches: (MediaEntity) -> Boolean
    ): Map<String, Boolean?> =
        media.filter { it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH }
            .associate { it.id to if (isKnown(it)) matches(it) else null }

    /** Episodes first, then arrivals and new seasons; one card per title. */
    fun merge(vararg groups: List<TodayItem>): List<TodayItem> =
        groups.toList().flatten().distinctBy { it.mediaId }.take(MAX_ITEMS)
}
