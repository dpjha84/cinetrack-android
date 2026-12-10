package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.remote.tmdb.TmdbClient
import com.example.data.repository.SeasonProgressRules
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Stores which shows have episode alerts and notifies when a new episode has aired. */
object EpisodeAlerts {
    private const val PREFS_NAME = "watchpilot_episode_alerts"
    private const val KEY_SELECTED = "selected_show_ids"
    private const val KEY_LAST_PREFIX = "last_episode_"
    private const val CHANNEL_ID = "watchpilot_new_episodes"
    private const val NOTIFICATION_ID = 5102
    private const val MAX_SHOWS_PER_CHECK = 100
    private const val SHOW_ID_PREFIX = "tmdb_tv_"

    /** Episodes [firstEpisode]..[lastEpisode] of [season] came out (several when a show drops a batch). */
    private data class NewEpisode(
        val showId: String,
        val show: String,
        val season: Int,
        val firstEpisode: Int,
        val lastEpisode: Int,
        val lastEpisodeName: String,
        val airDate: String
    ) {
        val count: Int get() = lastEpisode - firstEpisode + 1

        /** "S1 E16 · Mr. Brain" for one episode, "S1 E13–E16" for several. */
        fun episodes(): String =
            if (count == 1) "S$season E$lastEpisode" + lastEpisodeName.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
            else "S$season E$firstEpisode–E$lastEpisode"
    }

    /** Intent extra holding the show to open when an alert is tapped. */
    const val EXTRA_OPEN_MEDIA_ID = "open_media_id"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun supports(showId: String): Boolean = showId.startsWith(SHOW_ID_PREFIX)

    fun selected(context: Context): List<String> =
        prefs(context).getString(KEY_SELECTED, "").orEmpty().split(",").filter { it.isNotBlank() }

    fun save(context: Context, selected: List<String>) {
        val removed = selected(context) - selected.toSet()
        prefs(context).edit().apply {
            putString(KEY_SELECTED, selected.joinToString(","))
            // Forget where a removed show was, so turning it on again starts fresh.
            removed.forEach { remove(KEY_LAST_PREFIX + it) }
        }.apply()
    }

    /** Fetches the latest aired episode of each show and notifies about new ones. */
    suspend fun check(context: Context, showIds: List<String>, apiKey: String) = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext
        val store = prefs(context)
        val found = mutableListOf<NewEpisode>()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        for (showId in showIds.filter(::supports).take(MAX_SHOWS_PER_CHECK)) {
            val tmdbId = showId.removePrefix(SHOW_ID_PREFIX).toLongOrNull() ?: continue
            try {
                val details = TmdbClient.api.getTvDetails(tmdbId, apiKey)
                val latest = details.lastEpisodeToAir ?: continue
                // TMDB dates follow the show's own country; wait until it is that day here too.
                if (!SeasonProgressRules.hasAired(latest.airDate.orEmpty(), today)) continue
                val key = EpisodeAlertRules.episodeKey(latest.seasonNumber, latest.episodeNumber)
                val previous = store.getLong(KEY_LAST_PREFIX + showId, -1L).takeIf { it >= 0 }
                if (previous != null && EpisodeAlertRules.isNewEpisode(previous, key)) {
                    found += NewEpisode(
                        showId = showId,
                        show = details.name,
                        season = latest.seasonNumber,
                        firstEpisode = EpisodeAlertRules.firstNewEpisode(previous, latest.seasonNumber, latest.episodeNumber),
                        lastEpisode = latest.episodeNumber,
                        lastEpisodeName = latest.name.orEmpty(),
                        airDate = latest.airDate.orEmpty()
                    )
                }
                if (previous == null || key > previous) {
                    store.edit().putLong(KEY_LAST_PREFIX + showId, key).apply()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.printStackTrace() // Try this show again on the next check.
            }
        }
        if (found.isNotEmpty()) notify(context.applicationContext, found)
    }

    private fun notify(context: Context, episodes: List<NewEpisode>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "New episodes", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Tells you when a new episode of a show you follow has aired." }
            )
        }

        val first = episodes.first()
        // Say plainly that these episodes have come out, and when, so it doesn't read like "next to watch".
        fun line(ep: NewEpisode): String {
            val date = shortDate(ep.airDate)
            return if (date == null) ep.episodes()
            else context.getString(R.string.alert_episode_released_on, ep.episodes(), date)
        }
        val title = when {
            episodes.size > 1 -> context.getString(R.string.alert_new_episodes_many_shows_title, episodes.size)
            first.count > 1 -> context.getString(R.string.alert_new_episodes_title, first.show, first.count)
            else -> context.getString(R.string.alert_new_episode_title, first.show)
        }
        val body = if (episodes.size == 1) line(first) else episodes.joinToString("\n") { "${it.show}: ${line(it)}" }
        val open = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                // One show: open it. Several: open the app.
                if (episodes.size == 1) putExtra(EXTRA_OPEN_MEDIA_ID, first.showId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            NotificationManagerCompat.from(context).notify(
                NOTIFICATION_ID,
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_watchpilot_alert)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setContentIntent(open)
                    .build()
            )
        }
    }

    /** "2026-12-09" -> "9 Dec" in the phone's language, or null when the date is unknown. */
    private fun shortDate(isoDate: String): String? = runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(isoDate)
        parsed?.let { SimpleDateFormat("d MMM", Locale.getDefault()).format(it) }
    }.getOrNull()
}
