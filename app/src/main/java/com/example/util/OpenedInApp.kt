package com.example.util

import android.content.Context
import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus

/**
 * The title last opened in a streaming app from here, to ask "Watching it?" or "Watched it?" once the
 * person is back (unit tested). Kept on the phone, because Android may close the app during a film.
 */
object OpenedInApp {
    data class Opened(val mediaId: String, val at: Long)

    enum class Next { ASK, WAIT, DROP }

    private const val MINUTE_MS = 60_000L
    /** Back sooner was only a look. */
    const val SERIES_AFTER_MS = 10 * MINUTE_MS
    const val MOVIE_AFTER_MS = 60 * MINUTE_MS
    const val EXPIRES_MS = 2L * 24 * 60 * MINUTE_MS

    /** A film counts as watched after most of its running time. */
    fun askAfter(media: MediaEntity): Long = when {
        media.getMediaTypeEnum() != MediaType.MOVIE -> SERIES_AFTER_MS
        media.runtimeMinutes > 0 -> media.runtimeMinutes * MINUTE_MS * 7 / 10
        else -> MOVIE_AFTER_MS
    }

    fun next(opened: Opened, media: MediaEntity?, now: Long): Next = when {
        media == null || now - opened.at > EXPIRES_MS || now < opened.at -> Next.DROP
        media.getWatchStatusEnum() in setOf(WatchStatus.WATCHING, WatchStatus.COMPLETED, WatchStatus.DROPPED) -> Next.DROP
        now - opened.at < askAfter(media) -> Next.WAIT
        else -> Next.ASK
    }

    private const val PREFS = "watchpilot_opened_in_app"
    private const val KEY_ID = "media_id"
    private const val KEY_AT = "opened_at"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(context: Context, mediaId: String, now: Long = System.currentTimeMillis()) {
        prefs(context).edit().putString(KEY_ID, mediaId).putLong(KEY_AT, now).apply()
    }

    fun get(context: Context): Opened? = prefs(context).let { p ->
        p.getString(KEY_ID, null)?.let { Opened(it, p.getLong(KEY_AT, 0L)) }
    }

    fun clear(context: Context) = prefs(context).edit().clear().apply()
}
