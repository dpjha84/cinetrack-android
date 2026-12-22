package com.example.util

import android.content.Context

/**
 * Titles Tonight has shown in the last [DAYS] days, on this phone only. They go behind equally good
 * titles the next time, so opening Tonight again gives new ideas instead of the same three.
 */
object TonightHistory {
    const val DAYS = 7
    private const val MAX = 300
    private const val DAY_MS = 24L * 60 * 60 * 1000
    private const val PREFS = "watchpilot_tonight_history"
    private const val KEY = "shown"

    /** [entries] ("id|time") with [ids] added at [now]; old ones dropped, newest kept. */
    fun updated(entries: Set<String>, ids: List<String>, now: Long): Set<String> =
        (parse(entries, now) + ids.associateWith { now }).entries
            .sortedByDescending { it.value }.take(MAX).mapTo(HashSet()) { "${it.key}|${it.value}" }

    fun parse(entries: Set<String>, now: Long): Map<String, Long> = entries.mapNotNull { e ->
        val at = e.substringAfterLast('|').toLongOrNull() ?: return@mapNotNull null
        e.substringBeforeLast('|').takeIf { it.isNotBlank() && now - at in 0 until DAYS * DAY_MS }?.let { it to at }
    }.toMap()

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun recent(context: Context, now: Long = System.currentTimeMillis()): Set<String> =
        parse(prefs(context).getStringSet(KEY, emptySet()).orEmpty(), now).keys

    fun record(context: Context, ids: List<String>, now: Long = System.currentTimeMillis()) {
        if (ids.isEmpty()) return
        prefs(context).edit().putStringSet(KEY, updated(prefs(context).getStringSet(KEY, emptySet()).orEmpty(), ids, now)).apply()
    }
}
