package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus
import java.util.Calendar

/**
 * The one evening notification a day (unit tested). In order of preference:
 * 1. Pick up a show: one being watched, idle 3+ days, whose next episode has aired.
 * 2. A watchlist title that streams on one of the person's apps.
 * 3. A plain "what's on tonight" that opens the Tonight picker (signed-in people only).
 */
object EveningPickRules {
    const val DEFAULT_HOUR = 19
    val HOURS = listOf(18, 19, 20, 21)

    private const val DAY_MS = 24L * 60 * 60 * 1000
    const val IDLE_DAYS = 3
    const val MAX_IDLE_DAYS = 60
    const val RENUDGE_DAYS = 7
    const val WATCHLIST_REPEAT_DAYS = 14

    /** Milliseconds from [now] until the next [hour]:00 on the device clock. */
    fun delayUntil(hour: Int, now: Calendar): Long {
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis) add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis - now.timeInMillis
    }

    /** "7 pm" style label for [hour]. */
    fun hourLabel(hour: Int): String = when {
        hour == 0 -> "12 am"
        hour < 12 -> "$hour am"
        hour == 12 -> "12 pm"
        else -> "${hour - 12} pm"
    }

    /** Shows to offer for picking up, best first: watched recently but not in the last 3 days. */
    fun pickUpCandidates(media: List<MediaEntity>, nowMs: Long, lastNudgedMs: (String) -> Long): List<MediaEntity> =
        media.filter { show ->
            val last = show.lastWatchedDate ?: return@filter false
            val idle = nowMs - last
            show.getMediaTypeEnum() == MediaType.TV_SHOW &&
                show.getWatchStatusEnum() == WatchStatus.WATCHING &&
                idle >= IDLE_DAYS * DAY_MS && idle <= MAX_IDLE_DAYS * DAY_MS &&
                nowMs - lastNudgedMs(show.id) >= RENUDGE_DAYS * DAY_MS
        }.sortedByDescending { it.lastWatchedDate ?: 0L }

    /** The last episode marked watched, as (season, episode), or null. Specials are ignored. */
    fun lastWatched(progress: List<TvProgressEntity>): Pair<Int, Int>? =
        progress.filter { it.status == "WATCHED" && it.seasonNumber > 0 && it.episodeNumber > 0 }
            .maxWithOrNull(compareBy({ it.seasonNumber }, { it.episodeNumber }))
            ?.let { it.seasonNumber to it.episodeNumber }

    /** The episode after [last]; [episodesIn] gives a season's episode count when known. */
    fun nextEpisode(last: Pair<Int, Int>, episodesIn: (Int) -> Int?): Pair<Int, Int> {
        val (season, episode) = last
        val count = episodesIn(season)
        return if (count != null && episode >= count) (season + 1) to 1 else season to (episode + 1)
    }

    /** True when [next] has aired, given the latest aired episode [lastAired]. */
    fun hasAired(next: Pair<Int, Int>, lastAired: Pair<Int, Int>?): Boolean {
        lastAired ?: return false
        return next.first < lastAired.first || (next.first == lastAired.first && next.second <= lastAired.second)
    }

    /** A watchlist title on one of the person's apps, not suggested in the last two weeks. */
    fun watchlistPick(
        media: List<MediaEntity>,
        onMyApps: (MediaEntity) -> Boolean,
        nowMs: Long,
        lastSuggestedMs: (String) -> Long
    ): MediaEntity? =
        media.filter {
            it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH &&
                nowMs - lastSuggestedMs(it.id) >= WATCHLIST_REPEAT_DAYS * DAY_MS &&
                onMyApps(it)
        }.maxByOrNull { it.createdAt }

    /** True when the app was opened since 4 am today; no reminder is needed then. */
    fun openedToday(lastOpenedMs: Long, nowMs: Long): Boolean {
        if (lastOpenedMs <= 0L) return false
        val dayStart = Calendar.getInstance().apply {
            timeInMillis = nowMs
            if (get(Calendar.HOUR_OF_DAY) < 4) add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, 4); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return lastOpenedMs >= dayStart
    }

    /** The plain "what is on tonight" reminder only goes out on Friday and Saturday. */
    fun isWeekendEvening(now: Calendar): Boolean =
        now.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY || now.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY

    fun pickUpTitle(show: String, season: Int, episode: Int): String = "▶️ $show: S$season E$episode is waiting"

    fun pickUpBody(idleDays: Int): String =
        if (idleDays >= 7) "It has been a while. Pick up where you left off tonight?"
        else "You stopped $idleDays days ago. Pick up where you left off tonight?"

    fun watchlistTitle(title: String): String = "🍿 Tonight: $title?"
    const val WATCHLIST_BODY = "It is on your watchlist and streaming on your apps. Tap to see where."

    fun idleDays(show: MediaEntity, nowMs: Long): Int = (((nowMs - (show.lastWatchedDate ?: nowMs)) / DAY_MS)).toInt()
}
