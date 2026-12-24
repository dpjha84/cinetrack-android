package com.example.util

import android.content.Context
import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchAlertEvent
import com.example.data.model.WatchAlertType
import com.example.data.model.WatchStatus
import com.example.data.repository.MediaRepository
import com.example.data.repository.TrackingRules
import org.json.JSONArray
import org.json.JSONObject

data class WatchAlertSnapshot(
    val knownSeasons: Int,
    val wasOnMyApps: Boolean
)

/**
 * Pure Kotlin alert diffing & notification helper for WatchPilot Pro
 * "Streaming Availability & New-Season Alerts".
 */
object WatchAlertsManager {

    private const val PREFS_NAME = "watchpilot_alerts_prefs"
    // v2: baselines come from freshly fetched data. Older ones could hold placeholder season counts.
    private const val KEY_SNAPSHOTS_JSON = "tracked_snapshots_v2_json"
    private const val KEY_CHECK_CURSOR = "check_cursor"
    private const val KEY_RECENT_ALERTS_JSON = "recent_alerts_json"
    private const val CHANNEL_ID = "watchpilot_pro_alerts"

    /**
     * Compares current tracked watchlist/watching titles against stored snapshots.
     * Pure JVM-safe function (unit tested without Android Context).
     */
    fun detectWatchAlerts(
        trackedMedia: List<MediaEntity>,
        previousSnapshots: Map<String, WatchAlertSnapshot>,
        subscribedProviders: Set<String>,
        regionCode: String,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<List<WatchAlertEvent>, Map<String, WatchAlertSnapshot>> {
        val nextSnapshots = LinkedHashMap<String, WatchAlertSnapshot>(previousSnapshots)
        val newAlerts = mutableListOf<WatchAlertEvent>()

        val canonicalSubs = subscribedProviders
            .map { OttMoneySaverCalculator.canonicalizeProvider(it) }
            .filter { it.isNotBlank() }
            .toSet()

        val activeTracked = trackedMedia.filter { TrackingRules.canRaiseAlert(it) }

        for (item in activeTracked) {
            val streamProviders = item.getProvidersForRegion(regionCode)
                .map { OttMoneySaverCalculator.canonicalizeProvider(it) }
                .filter { it.isNotBlank() }
                .distinct()

            val matchingApps = if (canonicalSubs.isEmpty()) {
                emptyList()
            } else {
                streamProviders.filter { it in canonicalSubs }
            }
            val isNowOnMyApps = matchingApps.isNotEmpty()
            val prev = previousSnapshots[item.id]

            if (prev != null) {
                val alreadyFinished = item.getWatchStatusEnum() == WatchStatus.COMPLETED && !item.isFavorite
                if (!prev.wasOnMyApps && isNowOnMyApps && !alreadyFinished) {
                    newAlerts += WatchAlertEvent(
                        id = "stream_${item.id}_${nowMs}",
                        mediaId = item.id,
                        title = item.title,
                        posterUrl = item.posterUrl,
                        alertType = WatchAlertType.NOW_ON_MY_APPS,
                        detailMessage = NotificationCopy.feedNowOnMyApps(matchingApps),
                        detectedAtMs = nowMs,
                        backdropUrl = item.backdropUrl,
                        apps = matchingApps
                    )
                }

                if (
                    item.getMediaTypeEnum() == MediaType.TV_SHOW &&
                    prev.knownSeasons > 0 &&
                    item.totalSeasons > prev.knownSeasons
                ) {
                    newAlerts += WatchAlertEvent(
                        id = "season_${item.id}_s${item.totalSeasons}",
                        mediaId = item.id,
                        title = item.title,
                        posterUrl = item.posterUrl,
                        alertType = WatchAlertType.NEW_SEASON,
                        detailMessage = NotificationCopy.feedNewSeason(item.totalSeasons),
                        detectedAtMs = nowMs,
                        backdropUrl = item.backdropUrl,
                        seasonNumber = item.totalSeasons
                    )
                }
            }

            nextSnapshots[item.id] = WatchAlertSnapshot(
                knownSeasons = item.totalSeasons.coerceAtLeast(0),
                wasOnMyApps = isNowOnMyApps
            )
        }

        return newAlerts to nextSnapshots
    }

    /**
     * Also surfaces active actionable availability highlights for Pro users
     * (titles in Plan to Watch / Watching that match their subscribed OTT apps)
     * so the Alerts Feed is immediately helpful on first opt-in.
     */
    fun buildInstantAvailabilityHighlights(
        trackedMedia: List<MediaEntity>,
        subscribedProviders: Set<String>,
        regionCode: String
    ): List<WatchAlertEvent> {
        if (subscribedProviders.isEmpty()) return emptyList()
        val canonicalSubs = subscribedProviders
            .map { OttMoneySaverCalculator.canonicalizeProvider(it) }
            .filter { it.isNotBlank() }
            .toSet()

        return trackedMedia
            .asSequence()
            .filter {
                val st = it.getWatchStatusEnum()
                st == WatchStatus.PLAN_TO_WATCH || st == WatchStatus.WATCHING
            }
            .mapNotNull { item ->
                val matches = item.getProvidersForRegion(regionCode)
                    .map { OttMoneySaverCalculator.canonicalizeProvider(it) }
                    .filter { it in canonicalSubs }
                    .distinct()
                if (matches.isEmpty()) null else WatchAlertEvent(
                    id = "ready_${item.id}",
                    mediaId = item.id,
                    title = item.title,
                    posterUrl = item.posterUrl,
                    alertType = WatchAlertType.NOW_ON_MY_APPS,
                    detailMessage = "Ready to stream on ${matches.take(2).joinToString(" • ")}",
                    detectedAtMs = System.currentTimeMillis()
                )
            }
            .take(5)
            .toList()
    }

    /** A check has run here, so the alerts were on at some point: "off" since then is the person's choice. */
    fun everChecked(context: Context): Boolean = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).contains(KEY_SNAPSHOTS_JSON)

    fun loadRecentAlerts(context: Context): List<WatchAlertEvent> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RECENT_ALERTS_JSON, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val type = runCatching {
                        WatchAlertType.valueOf(o.optString("type", WatchAlertType.NOW_ON_MY_APPS.name))
                    }.getOrDefault(WatchAlertType.NOW_ON_MY_APPS)
                    add(
                        WatchAlertEvent(
                            id = o.optString("id"),
                            mediaId = o.optString("mediaId"),
                            title = o.optString("title"),
                            posterUrl = o.optString("posterUrl"),
                            alertType = type,
                            detailMessage = o.optString("detail"),
                            detectedAtMs = o.optLong("ts", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    /**
     * [episodeAlertShows] already get new-episode alerts, which announce a new season themselves
     * (episode 1), so their season alerts stay in the feed but do not notify a second time.
     */
    suspend fun evaluateAndDispatch(
        context: Context,
        trackedMedia: List<MediaEntity>,
        subscribedProviders: Set<String>,
        regionCode: String,
        alertsEnabled: Boolean,
        episodeAlertShows: Set<String> = emptySet()
    ): List<WatchAlertEvent> {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevSnapshots = loadSnapshots(prefs.getString(KEY_SNAPSHOTS_JSON, "").orEmpty())

        val (newlyDetected, updatedSnapshots) = detectWatchAlerts(
            trackedMedia = trackedMedia,
            previousSnapshots = prevSnapshots,
            subscribedProviders = subscribedProviders,
            regionCode = regionCode
        )
        saveSnapshots(prefs, updatedSnapshots)

        val existing = loadRecentAlerts(appContext)
        val combined = if (newlyDetected.isNotEmpty()) {
            (newlyDetected + existing).distinctBy { it.mediaId + "_" + it.alertType.name }.take(15)
        } else if (existing.isEmpty() && alertsEnabled) {
            buildInstantAvailabilityHighlights(trackedMedia, subscribedProviders, regionCode)
        } else {
            existing
        }
        saveRecentAlerts(prefs, combined)

        val toNotify = newlyDetected.filterNot {
            it.alertType == WatchAlertType.NEW_SEASON && it.mediaId in episodeAlertShows
        }
        if (alertsEnabled && toNotify.isNotEmpty()) {
            dispatchSystemNotification(appContext, toNotify)
        }
        return combined
    }

    /** Fetches current data, records what changed and notifies. Used by the app and the daily job. */
    suspend fun checkNow(
        context: Context,
        repository: MediaRepository,
        subscribedProviders: Set<String>,
        regionCode: String,
        apiKey: String,
        episodeAlertShows: Set<String> = emptySet()
    ): List<WatchAlertEvent> {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cursor = prefs.getInt(KEY_CHECK_CURSOR, 0)
        val fresh = repository.fetchFreshAlertCandidates(regionCode, apiKey, startIndex = cursor)
        if (fresh.isEmpty()) return loadRecentAlerts(appContext)
        prefs.edit().putInt(KEY_CHECK_CURSOR, cursor + fresh.size).apply()
        return evaluateAndDispatch(
            appContext, fresh, subscribedProviders, regionCode,
            alertsEnabled = true, episodeAlertShows = episodeAlertShows
        )
    }

    fun dismissAlert(context: Context, alertId: String): List<WatchAlertEvent> {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val next = loadRecentAlerts(appContext).filterNot { it.id == alertId }
        saveRecentAlerts(prefs, next)
        return next
    }

    fun clearAllAlerts(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_RECENT_ALERTS_JSON).apply()
    }

    private suspend fun dispatchSystemNotification(context: Context, alerts: List<WatchAlertEvent>) {
        val first = alerts.firstOrNull() ?: return
        fun textFor(a: WatchAlertEvent) = when (a.alertType) {
            WatchAlertType.NOW_ON_MY_APPS -> NotificationCopy.nowOnMyApps(a.title, a.apps)
            WatchAlertType.NEW_SEASON -> NotificationCopy.newSeason(a.title, a.seasonNumber)
        }
        val text = if (alerts.size == 1) textFor(first)
        else NotificationCopy.manyWatchlistUpdates(alerts.take(4).map { "${it.title}: ${it.detailMessage}" })
        RichNotifications.post(
            context = context,
            channelId = CHANNEL_ID,
            channelName = "WatchPilot Streaming & Season Alerts",
            channelDescription = "Notifies you when tracked titles arrive on your streaming apps or release new seasons.",
            notificationId = 5101,
            content = RichNotifications.Content(
                title = text.title,
                body = text.body,
                pictureUrl = first.backdropUrl,
                thumbnailUrl = first.posterUrl,
                // One title: open it. Several: open the app.
                openMediaId = first.mediaId.takeIf { alerts.size == 1 },
                type = if (alerts.size == 1 && first.alertType == WatchAlertType.NEW_SEASON) "new_season" else "watch_alert"
            )
        )
    }

    private fun loadSnapshots(raw: String): Map<String, WatchAlertSnapshot> {
        if (raw.isBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { key ->
                    val entry = obj.optJSONObject(key) ?: return@forEach
                    put(
                        key,
                        WatchAlertSnapshot(
                            knownSeasons = entry.optInt("s", 0),
                            wasOnMyApps = entry.optBoolean("o", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun saveSnapshots(
        prefs: android.content.SharedPreferences,
        snapshots: Map<String, WatchAlertSnapshot>
    ) {
        val obj = JSONObject()
        snapshots.forEach { (id, snap) ->
            obj.put(id, JSONObject().apply {
                put("s", snap.knownSeasons)
                put("o", snap.wasOnMyApps)
            })
        }
        prefs.edit().putString(KEY_SNAPSHOTS_JSON, obj.toString()).apply()
    }

    private fun saveRecentAlerts(
        prefs: android.content.SharedPreferences,
        alerts: List<WatchAlertEvent>
    ) {
        val arr = JSONArray()
        alerts.forEach { a ->
            arr.put(JSONObject().apply {
                put("id", a.id)
                put("mediaId", a.mediaId)
                put("title", a.title)
                put("posterUrl", a.posterUrl)
                put("type", a.alertType.name)
                put("detail", a.detailMessage)
                put("ts", a.detectedAtMs)
            })
        }
        prefs.edit().putString(KEY_RECENT_ALERTS_JSON, arr.toString()).apply()
    }
}
