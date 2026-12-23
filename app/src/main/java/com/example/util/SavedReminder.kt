package com.example.util

import android.content.Context
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus

/**
 * The reminder someone asked for after saving a title ("Remind you tomorrow evening?"): one title, once,
 * at the evening pick's hour (unit tested). Sent even if the app was opened that day, because it was promised.
 */
object SavedReminder {
    data class Asked(val mediaId: String, val at: Long)

    enum class Next { WAIT, SEND, DROP }

    /** A reminder that couldn't go out for this long (phone off, notifications blocked) has lost its point. */
    const val EXPIRES_MS = 4L * 24 * 60 * 60 * 1000

    fun next(asked: Asked, media: MediaEntity?, now: Long): Next = when {
        // Watched, started or removed since: nothing left to remind about.
        media?.getWatchStatusEnum() != WatchStatus.PLAN_TO_WATCH -> Next.DROP
        now - asked.at > EXPIRES_MS -> Next.DROP
        // The same evening isn't "tomorrow"; a day starts at 4 am, as for the evening pick.
        EveningPickRules.openedToday(asked.at, now) -> Next.WAIT
        else -> Next.SEND
    }

    fun title(title: String): String = "Still up for $title?"
    const val BODY = "You asked for a reminder. Tap to see where to watch it."

    private const val PREFS = "watchpilot_saved_reminder"
    private const val KEY_ID = "media_id"
    private const val KEY_AT = "asked_at"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(context: Context, mediaId: String, now: Long = System.currentTimeMillis()) {
        prefs(context).edit().putString(KEY_ID, mediaId).putLong(KEY_AT, now).apply()
    }

    fun get(context: Context): Asked? = prefs(context).let { p ->
        p.getString(KEY_ID, null)?.let { Asked(it, p.getLong(KEY_AT, 0L)) }
    }

    fun clear(context: Context) = prefs(context).edit().clear().apply()
}
