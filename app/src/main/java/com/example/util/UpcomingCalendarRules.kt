package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * The upcoming calendar (unit tested): which library titles to look up, and how their next episode
 * or release dates are grouped into days. Dates are TMDB's "yyyy-MM-dd" strings, compared as text.
 */
object UpcomingCalendarRules {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** At most this many titles are looked up each time the calendar loads. */
    const val MAX_LOOKUPS = 40

    /** How far ahead the calendar reaches. */
    const val HORIZON_DAYS = 120

    data class Entry(
        val mediaId: String,
        val title: String,
        val posterUrl: String,
        val airDate: String,
        val isMovie: Boolean,
        val season: Int? = null,
        val episode: Int? = null,
        val episodeName: String? = null
    )

    data class Day(val date: String, val entries: List<Entry>)

    /**
     * Shows being watched first, then saved shows, saved or favourite movies that are not out yet,
     * then finished or favourite shows that may come back. Watched movies are left out.
     */
    fun candidates(media: List<MediaEntity>, currentYear: Int, limit: Int = MAX_LOOKUPS): List<MediaEntity> {
        fun rank(m: MediaEntity): Int? {
            val status = m.getWatchStatusEnum()
            val isShow = m.getMediaTypeEnum() == MediaType.TV_SHOW
            return when {
                isShow && status == WatchStatus.WATCHING -> 0
                isShow && status == WatchStatus.PLAN_TO_WATCH -> 1
                !isShow && status != WatchStatus.COMPLETED && (status == WatchStatus.PLAN_TO_WATCH || m.isFavorite) &&
                    (m.releaseYear == 0 || m.releaseYear >= currentYear) -> 2
                isShow && (status == WatchStatus.COMPLETED || status == WatchStatus.ON_HOLD || m.isFavorite) -> 3
                else -> null
            }
        }
        return media.mapNotNull { m -> rank(m)?.let { m to it } }
            .sortedWith(compareBy<Pair<MediaEntity, Int>> { it.second }.thenByDescending { it.first.lastWatchedDate ?: 0L })
            .map { it.first }
            .distinctBy { it.id }
            .take(limit)
    }

    /** Entries from [today] up to [horizonDays] ahead, one group per day in date order. */
    fun group(entries: List<Entry>, today: String, horizonDays: Int = HORIZON_DAYS): List<Day> {
        val last = addDays(today, horizonDays) ?: return emptyList()
        return entries
            .filter { isDate(it.airDate) && it.airDate >= today && it.airDate <= last }
            .distinctBy { Triple(it.mediaId, it.airDate, it.episode) }
            .sortedWith(compareBy<Entry>({ it.airDate }, { it.isMovie }, { it.title.lowercase() }))
            .groupBy { it.airDate }
            .map { (date, dayEntries) -> Day(date, dayEntries) }
    }

    /** Days from [today] to [date]; null when either is not a date. */
    fun daysUntil(date: String, today: String): Int? {
        val a = parse(today) ?: return null
        val b = parse(date) ?: return null
        return ((b - a) / DAY_MS).toInt()
    }

    /** "Today", "Tomorrow", a weekday within the week ("Friday"), or a date ("Sat, 14 Mar"). */
    fun dayLabel(date: String, today: String, locale: Locale = Locale.getDefault()): String {
        val days = daysUntil(date, today) ?: return date
        val ms = parse(date) ?: return date
        return when {
            days == 0 -> "Today"
            days == 1 -> "Tomorrow"
            days in 2..6 -> format("EEEE", ms, locale)
            else -> format("EEE, d MMM", ms, locale)
        }
    }

    /** "S2 E5 · Name", "Season 3 premiere", "Series premiere" or "Release day". */
    fun detailLabel(entry: Entry): String {
        if (entry.isMovie) return "Release day"
        val season = entry.season ?: return "New episode"
        val episode = entry.episode ?: return "Season $season"
        if (episode == 1) return if (season <= 1) "Series premiere" else "Season $season premiere"
        val name = entry.episodeName?.trim().orEmpty()
        val generic = name.isBlank() || name.equals("Episode $episode", ignoreCase = true)
        return if (generic) "S$season E$episode" else "S$season E$episode · $name"
    }

    /** How many entries land within the next [days] days (for the Home card). */
    fun countWithin(daysList: List<Day>, today: String, days: Int): Int =
        daysList.filter { (daysUntil(it.date, today) ?: Int.MAX_VALUE) in 0 until days }.sumOf { it.entries.size }

    fun todayString(nowMs: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = zone }.format(java.util.Date(nowMs))

    private fun isDate(value: String): Boolean = parse(value) != null

    private fun parse(value: String): Long? {
        if (value.length != 10) return null
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
                isLenient = false
            }.parse(value)?.time
        }.getOrNull()
    }

    private fun addDays(date: String, days: Int): String? {
        val ms = parse(date) ?: return null
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(java.util.Date(ms + days * DAY_MS))
    }

    private fun format(pattern: String, ms: Long, locale: Locale): String =
        SimpleDateFormat(pattern, locale).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(java.util.Date(ms))
}
