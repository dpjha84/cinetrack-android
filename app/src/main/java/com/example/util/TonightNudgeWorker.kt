package com.example.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.data.billing.MonetizationManager
import com.example.data.local.AppDatabase
import com.example.data.local.MediaEntity
import com.example.data.model.RegionalDefaults
import com.example.data.model.WatchStatus
import com.example.data.remote.tmdb.TmdbClient
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * The evening pick: at most one notification a day, on by default with one switch to turn it off.
 * It prefers a show the person stopped watching whose next episode is out, then a day 1/3/6
 * onboarding reminder or a win-back reminder after a week or two away ([LifecycleNudgeRules]),
 * then a watchlist title on their apps, then (Fridays and Saturdays, signed in) a plain
 * "what's on tonight". Nothing is sent on a day the app was already opened, except a reminder the
 * person asked for ([SavedReminder]), which comes before all others.
 */
class TonightNudgeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!isEnabled(context)) return Result.success()
        // Queue tomorrow's run first, anchored to the chosen hour, so a late run never shifts the time.
        scheduleNext(context)
        // Nothing is marked as sent while notifications are blocked (permission, app or channel).
        if (!canDeliver(context)) return Result.success()
        val now = System.currentTimeMillis()
        if (runCatching { postSavedReminder(context, now) }.getOrDefault(false)) return Result.success()
        if (EveningPickRules.openedToday(lastOpened(context), now)) return Result.success()
        runCatching { notify(context, now) }
        return Result.success()
    }

    /** The reminder asked for when saving a title; true when it was posted. */
    private suspend fun postSavedReminder(context: Context, now: Long): Boolean {
        val asked = SavedReminder.get(context) ?: return false
        val media = AppDatabase.getDatabase(context).mediaDao().getMediaByIdDirect(asked.mediaId)
        when (SavedReminder.next(asked, media, now)) {
            SavedReminder.Next.WAIT -> return false
            SavedReminder.Next.DROP -> { SavedReminder.clear(context); return false }
            SavedReminder.Next.SEND -> Unit
        }
        if (media == null) return false
        SavedReminder.clear(context)
        // It stands in for the general day-1 reminder, which would only repeat it a day later.
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_LIFECYCLE_PREFIX + LifecycleNudgeRules.Kind.BUILD_LIBRARY.name, true)
            .putLong(KEY_SUGGESTED_PREFIX + media.id, now).apply()
        AnalyticsTracker.logEvent("saved_reminder_sent")
        post(context, SavedReminder.title(media.title), SavedReminder.BODY, media, openMediaId = media.id, type = "saved_reminder")
        return true
    }

    private suspend fun notify(context: Context, now: Long) {
        val db = AppDatabase.getDatabase(context)
        val media = db.mediaDao().getAllMediaList()
        val store = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val preferences = db.preferencesDao().getPreferencesDirect()
        val apiKey = preferences?.customTmdbApiKey?.trim().orEmpty().ifBlank { BuildConfig.TMDB_API_KEY.trim() }

        // Once a year in December: Wrapped takes the evening slot.
        if (YearWrapped.isNotificationWindow(now)) {
            val year = YearWrapped.wrappedYear(now)
            if (store.getInt(KEY_WRAPPED_SENT, 0) != year) {
                val stats = YearWrapped.statsFor(year, media, db.tvProgressDao().getAllProgressList())
                if (YearWrapped.hasActivity(stats)) {
                    store.edit().putInt(KEY_WRAPPED_SENT, year).apply()
                    AnalyticsTracker.logEvent("wrapped_notification")
                    val mood = media.filter { it.backdropUrl.isNotBlank() && it.getWatchStatusEnum() == com.example.data.model.WatchStatus.COMPLETED }
                        .maxByOrNull { it.lastWatchedDate ?: 0L }
                    post(context, YearWrapped.notificationTitle(year), YearWrapped.notificationBody(stats), mood, type = "wrapped")
                    return
                }
            }
        }

        // 1. Pick up where you left off.
        val candidates = EveningPickRules.pickUpCandidates(media, now) { store.getLong(KEY_NUDGED_PREFIX + it, 0L) }
        for (show in candidates.take(3)) {
            val next = nextAiredEpisode(db, show, apiKey) ?: continue
            store.edit().putLong(KEY_NUDGED_PREFIX + show.id, now).apply()
            AnalyticsTracker.logEvent("evening_pick_pickup")
            post(
                context,
                EveningPickRules.pickUpTitle(show.title, next.first, next.second),
                EveningPickRules.pickUpBody(EveningPickRules.idleDays(show, now)),
                show,
                openMediaId = show.id,
                episode = EpisodeRef(show.id, next.first, next.second),
                type = "evening_pickup"
            )
            return
        }

        // 2. Onboarding reminders for new people, or a nudge back after a week or two away.
        if (postLifecycleNudge(context, store, media, now)) return

        // 3. Something from the watchlist that streams on their apps.
        val region = if (preferences == null || preferences.autoDetect || preferences.regionCode.equals("AUTO", true)) {
            RegionalDefaults.detectDeviceRegion().code
        } else preferences.regionCode
        val apps = MonetizationManager.subscribedProviders(context)
        val pick = EveningPickRules.watchlistPick(
            media,
            onMyApps = { apps.isNotEmpty() && OttMoneySaverCalculator.matchesAnySubscribedApp(it, region, apps) },
            nowMs = now,
            lastSuggestedMs = { store.getLong(KEY_SUGGESTED_PREFIX + it, 0L) }
        )
        if (pick != null) {
            store.edit().putLong(KEY_SUGGESTED_PREFIX + pick.id, now).apply()
            AnalyticsTracker.logEvent("evening_pick_watchlist")
            post(context, EveningPickRules.watchlistTitle(pick.title), EveningPickRules.WATCHLIST_BODY, pick, openMediaId = pick.id, type = "evening_watchlist")
            return
        }

        // 4. Weekend evenings only: open the Tonight picker (it needs an account).
        val signedIn = isSignedIn()
        if (signedIn && EveningPickRules.isWeekendEvening(Calendar.getInstance())) {
            val mood = media.filter { it.backdropUrl.isNotBlank() }.maxByOrNull { it.createdAt }
            AnalyticsTracker.logEvent("evening_pick_generic")
            post(context, TonightNudgeRules.TITLE, TonightNudgeRules.MESSAGE, mood, openExtra = EXTRA_OPEN_TONIGHT, type = "evening_generic")
        }
    }

    private fun isSignedIn(): Boolean =
        runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser != null }.getOrDefault(false)

    /** Day 1/3/6 reminders and win-back reminders; true when one was posted. */
    private suspend fun postLifecycleNudge(
        context: Context,
        store: android.content.SharedPreferences,
        media: List<MediaEntity>,
        now: Long
    ): Boolean {
        val installMs = AdPolicy.firstInstallMs(context)
        val lastOpened = lastOpened(context)
        val tracked = media.filter { it.getWatchStatusEnum() != WatchStatus.NONE || it.isFavorite }
        val watching = tracked.filter { it.getWatchStatusEnum() == WatchStatus.WATCHING }
        val watchlist = tracked.filter { it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH }
        // The win-back stage belongs to one absence: a new visit starts it again.
        val stage = if (store.getLong(KEY_WINBACK_FOR_OPEN, -1L) == lastOpened) store.getInt(KEY_WINBACK_STAGE, 0) else 0
        val sent = LifecycleNudgeRules.Kind.entries.filter { store.getBoolean(KEY_LIFECYCLE_PREFIX + it.name, false) }.toSet()
        val input = LifecycleNudgeRules.Input(
            daysSinceInstall = AppOpenRules.dayIndex(installMs, now),
            daysSinceOpen = AppOpenRules.dayIndex(if (lastOpened > 0L) lastOpened else installMs, now),
            trackedCount = tracked.size,
            watchingCount = watching.size,
            watchlistCount = watchlist.size,
            signedIn = isSignedIn(),
            sent = sent,
            winBackStage = stage
        )
        val kind = LifecycleNudgeRules.pick(input) ?: return false
        store.edit()
            .putBoolean(KEY_LIFECYCLE_PREFIX + kind.name, true)
            .putLong(KEY_WINBACK_FOR_OPEN, lastOpened)
            .putInt(KEY_WINBACK_STAGE, LifecycleNudgeRules.stageAfter(kind, stage))
            .apply()
        val copy = LifecycleNudgeRules.copy(
            kind, tracked.size, watching.size, watchlist.size,
            canOpenTonight = GuestTonightTrial.canOpen(input.signedIn, GuestTonightTrial.used(context))
        )
        val picture = (watching + watchlist + tracked).firstOrNull { it.backdropUrl.isNotBlank() }
        val openExtra = when (copy.destination) {
            LifecycleNudgeRules.Destination.CALENDAR -> EXTRA_OPEN_CALENDAR
            LifecycleNudgeRules.Destination.TONIGHT -> EXTRA_OPEN_TONIGHT
            LifecycleNudgeRules.Destination.HOME -> null
        }
        post(context, copy.title, copy.body, picture, openExtra = openExtra, type = kind.analyticsType)
        return true
    }

    /** The next episode after the last one watched, if it has aired. */
    private suspend fun nextAiredEpisode(db: AppDatabase, show: MediaEntity, apiKey: String): Pair<Int, Int>? {
        if (apiKey.isBlank() || !EpisodeAlerts.supports(show.id)) return null
        val last = EveningPickRules.lastWatched(db.tvProgressDao().getProgressForMediaDirect(show.id)) ?: return null
        val tmdbId = show.id.removePrefix(EpisodeAlerts.SHOW_ID_PREFIX).toLongOrNull() ?: return null
        val details = runCatching { TmdbClient.api.getTvDetails(tmdbId, apiKey) }.getOrNull() ?: return null
        val counts = details.seasons.orEmpty().associate { (it.seasonNumber ?: -1) to it.episodeCount }
        val next = EveningPickRules.nextEpisode(last) { counts[it] }
        val latest = details.lastEpisodeToAir
        val aired = latest?.let { it.seasonNumber to it.episodeNumber }
        if (!EveningPickRules.hasAired(next, aired)) return null
        // TMDB dates follow the show's own country; the latest episode must be out here too.
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        if (next == aired && !com.example.data.repository.SeasonProgressRules.hasAired(latest?.airDate.orEmpty(), today)) return null
        return next
    }

    private suspend fun post(
        context: Context,
        title: String,
        body: String,
        media: MediaEntity?,
        openMediaId: String? = null,
        openExtra: String? = null,
        episode: EpisodeRef? = null,
        type: String = ""
    ) {
        RichNotifications.post(
            context = context,
            channelId = CHANNEL_ID,
            channelName = "Evening pick",
            channelDescription = "One idea a day for what to watch tonight.",
            notificationId = NOTIFICATION_ID,
            content = RichNotifications.Content(
                title = title,
                body = body,
                pictureUrl = media?.backdropUrl.orEmpty(),
                thumbnailUrl = media?.posterUrl.orEmpty(),
                openMediaId = openMediaId,
                openExtra = openExtra,
                episode = episode,
                type = type
            )
        )
    }

    companion object {
        const val EXTRA_OPEN_TONIGHT = "watchpilot_open_tonight"
        const val EXTRA_OPEN_CALENDAR = "watchpilot_open_calendar"
        private const val PREFS = "watchpilot_tonight_nudge"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_HOUR = "hour"
        private const val KEY_LAST_OPENED = "last_opened"
        private const val KEY_WRAPPED_SENT = "wrapped_sent_year"
        private const val KEY_LIFECYCLE_PREFIX = "lifecycle_sent_"
        private const val KEY_WINBACK_FOR_OPEN = "winback_for_open"
        private const val KEY_WINBACK_STAGE = "winback_stage"
        private const val KEY_NUDGED_PREFIX = "nudged_"
        private const val KEY_SUGGESTED_PREFIX = "suggested_"
        private const val KEY_ONE_TIME_SCHEDULE = "one_time_schedule_v3"
        private const val WORK_NAME = "watchpilot_tonight_nudge"
        private const val CHANNEL_ID = "watchpilot_tonight_nudge"
        private const val NOTIFICATION_ID = 5402

        private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        /** On unless the person switched it off. */
        fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

        fun hour(context: Context): Int = prefs(context).getInt(KEY_HOUR, EveningPickRules.DEFAULT_HOUR)

        fun lastOpened(context: Context): Long = prefs(context).getLong(KEY_LAST_OPENED, 0L)

        /** False when the system would hide the evening pick (permission, app or channel switched off). */
        fun canDeliver(context: Context): Boolean = RichNotifications.canPost(context, CHANNEL_ID)

        /** Called when the app comes to the front, so no reminder is sent that day. */
        fun noteAppOpened(context: Context) {
            prefs(context).edit().putLong(KEY_LAST_OPENED, System.currentTimeMillis()).apply()
        }

        fun setEnabled(context: Context, enabled: Boolean) {
            prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
            AnalyticsTracker.logEvent(if (enabled) "tonight_nudge_on" else "tonight_nudge_off")
            AlertChoices.markChangedNow(context)
            AlertChoices.onLocalChange?.invoke()
            schedule(context, ExistingWorkPolicy.REPLACE)
        }

        fun setHour(context: Context, hour: Int) {
            prefs(context).edit().putInt(KEY_HOUR, hour).apply()
            schedule(context, ExistingWorkPolicy.REPLACE)
        }

        /** Makes sure the daily run exists (app start); keeps an existing schedule as it is. */
        fun ensureScheduled(context: Context) = schedule(context, ExistingWorkPolicy.KEEP)

        private fun request(context: Context) = OneTimeWorkRequestBuilder<TonightNudgeWorker>()
            .setInitialDelay(EveningPickRules.delayUntil(hour(context), Calendar.getInstance()), TimeUnit.MILLISECONDS)
            .build()

        /**
         * One run at a time, each queueing the next for the chosen hour. A daily periodic job would
         * drift later after every delayed run and would not move when the hour changes.
         */
        private fun schedule(context: Context, policy: ExistingWorkPolicy) {
            runCatching {
                val workManager = WorkManager.getInstance(context.applicationContext)
                if (isEnabled(context)) {
                    // Earlier versions used a periodic job with this name; replace it once.
                    val migrated = prefs(context).getBoolean(KEY_ONE_TIME_SCHEDULE, false)
                    workManager.enqueueUniqueWork(WORK_NAME, if (migrated) policy else ExistingWorkPolicy.REPLACE, request(context))
                    if (!migrated) prefs(context).edit().putBoolean(KEY_ONE_TIME_SCHEDULE, true).apply()
                } else {
                    workManager.cancelUniqueWork(WORK_NAME)
                }
            }
        }

        /** From a running job: the next run waits for this one to finish, then for the chosen hour. */
        private fun scheduleNext(context: Context) {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request(context))
            }
        }
    }
}
