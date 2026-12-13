package com.example.util

import android.content.Context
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
    const val SHOW_ID_PREFIX = "tmdb_tv_"

    /** Episodes [firstEpisode]..[lastEpisode] of [season] came out (several when a show drops a batch). */
    private data class NewEpisode(
        val showId: String,
        val show: String,
        val season: Int,
        val firstEpisode: Int,
        val lastEpisode: Int,
        val lastEpisodeName: String,
        val airDate: String,
        /** The episode still, or the show backdrop when TMDB has no still. */
        val pictureUrl: String,
        val posterUrl: String
    )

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
                        airDate = latest.airDate.orEmpty(),
                        pictureUrl = RichNotifications.wide(latest.stillPath)
                            .ifBlank { RichNotifications.wide(details.backdropPath) },
                        posterUrl = RichNotifications.poster(details.posterPath)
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

    private suspend fun notify(context: Context, episodes: List<NewEpisode>) {
        val first = episodes.first()
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val text = if (episodes.size == 1) {
            NotificationCopy.newEpisodes(
                show = first.show,
                season = first.season,
                first = first.firstEpisode,
                last = first.lastEpisode,
                lastEpisodeName = first.lastEpisodeName,
                dateLabel = shortDate(first.airDate),
                isToday = first.airDate == today
            )
        } else {
            NotificationCopy.newEpisodesManyShows(
                episodes.map {
                    val range = if (it.firstEpisode == it.lastEpisode) "S${it.season} E${it.lastEpisode}"
                    else "S${it.season} E${it.firstEpisode}–E${it.lastEpisode}"
                    "${it.show}: $range"
                }
            )
        }
        RichNotifications.post(
            context = context,
            channelId = CHANNEL_ID,
            channelName = "New episodes",
            channelDescription = "Tells you when a new episode of a show you follow has aired.",
            notificationId = NOTIFICATION_ID,
            content = RichNotifications.Content(
                title = text.title,
                body = text.body,
                pictureUrl = first.pictureUrl,
                thumbnailUrl = first.posterUrl,
                // One show: open it. Several: open the app.
                openMediaId = first.showId.takeIf { episodes.size == 1 },
                // Buttons only when the notification is about exactly one episode.
                episode = EpisodeRef(first.showId, first.season, first.lastEpisode)
                    .takeIf { episodes.size == 1 && first.firstEpisode == first.lastEpisode },
                type = "new_episode"
            )
        )
    }

    /** "2026-12-09" -> "9 Dec" in the phone's language, or null when the date is unknown. */
    private fun shortDate(isoDate: String): String? = runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(isoDate)
        parsed?.let { SimpleDateFormat("d MMM", Locale.getDefault()).format(it) }
    }.getOrNull()
}
