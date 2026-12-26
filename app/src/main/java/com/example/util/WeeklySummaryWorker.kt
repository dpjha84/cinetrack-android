package com.example.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Sends one summary a week, on Sunday evening, to people who switched it on. */
class WeeklySummaryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!isEnabled(context)) return Result.success()
        // Queue next Sunday first, so a failure below never ends the weekly chain.
        scheduleNext(context)
        if (!canDeliver(context)) return Result.success()
        // A run held back for days (phone off, battery saver) would arrive midweek; wait for Sunday.
        if (!WeeklySummaryRules.isSummaryWindow(Calendar.getInstance())) return Result.success()
        runCatching { summarize(context) }
        return Result.success()
    }

    private suspend fun summarize(context: Context) {
        val media = AppDatabase.getDatabase(context).mediaDao().getAllMediaList()
        val tracked = media.filter { it.getWatchStatusEnum() != WatchStatus.NONE }
        val since = System.currentTimeMillis() - WeeklySummaryRules.WEEK_MS
        val body = WeeklySummaryRules.message(
            activeThisWeek = tracked.count { (it.lastWatchedDate ?: 0L) >= since },
            watching = tracked.count { it.getWatchStatusEnum() == WatchStatus.WATCHING },
            onWatchlist = tracked.count { it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH }
        ) ?: return
        // The title watched most recently this week leads the picture.
        val highlight = tracked
            .filter { (it.lastWatchedDate ?: 0L) >= since && it.backdropUrl.isNotBlank() }
            .maxByOrNull { it.lastWatchedDate ?: 0L }
        notify(context, body, highlight)
    }

    private suspend fun notify(context: Context, body: String, highlight: MediaEntity?) {
        RichNotifications.post(
            context = context,
            channelId = CHANNEL_ID,
            channelName = "Weekly summary",
            channelDescription = "A short recap of your week every Sunday.",
            notificationId = NOTIFICATION_ID,
            content = RichNotifications.Content(
                title = WeeklySummaryRules.TITLE,
                body = body,
                pictureUrl = highlight?.backdropUrl.orEmpty(),
                thumbnailUrl = highlight?.posterUrl.orEmpty(),
                type = "weekly_summary"
            )
        )
    }

    companion object {
        private const val PREFS = "watchpilot_weekly_summary"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_ONE_TIME_SCHEDULE = "one_time_schedule_v1"
        private const val WORK_NAME = "watchpilot_weekly_summary"
        private const val CHANNEL_ID = "watchpilot_weekly_summary"
        private const val NOTIFICATION_ID = 5401

        private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

        /** On unless the person switched it off (off until chosen, before 5.9). */
        fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

        /** False when the system would hide the summary (permission, app or channel switched off). */
        fun canDeliver(context: Context): Boolean = RichNotifications.canPost(context, CHANNEL_ID)

        fun setEnabled(context: Context, enabled: Boolean) {
            prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
            AnalyticsTracker.logEvent(if (enabled) "weekly_summary_on" else "weekly_summary_off")
            AlertChoices.markChangedNow(context)
            AlertChoices.onLocalChange?.invoke()
            schedule(context, ExistingWorkPolicy.REPLACE)
        }

        /**
         * Makes sure the Sunday run exists (app start); keeps an existing schedule as it is.
         * Scheduled work is not part of a backup, so a restored "on" switch needs this to work again.
         */
        fun ensureScheduled(context: Context) = schedule(context, ExistingWorkPolicy.KEEP)

        private fun request() = OneTimeWorkRequestBuilder<WeeklySummaryWorker>()
            .setInitialDelay(WeeklySummaryRules.delayUntilSundayEvening(Calendar.getInstance()), TimeUnit.MILLISECONDS)
            .build()

        /**
         * One run at a time, each queueing the next for Sunday 18:00. A weekly periodic job drifts
         * later after every delayed run, until the summary no longer arrives on Sunday.
         */
        private fun schedule(context: Context, policy: ExistingWorkPolicy) {
            // WorkManager is not initialised in local unit tests.
            runCatching {
                val workManager = WorkManager.getInstance(context.applicationContext)
                if (isEnabled(context)) {
                    // Earlier versions used a periodic job with this name; replace it once.
                    val migrated = prefs(context).getBoolean(KEY_ONE_TIME_SCHEDULE, false)
                    workManager.enqueueUniqueWork(WORK_NAME, if (migrated) policy else ExistingWorkPolicy.REPLACE, request())
                    if (!migrated) prefs(context).edit().putBoolean(KEY_ONE_TIME_SCHEDULE, true).apply()
                } else {
                    workManager.cancelUniqueWork(WORK_NAME)
                }
            }
        }

        /** From a running job: the next run waits for this one to finish, then for Sunday evening. */
        private fun scheduleNext(context: Context) {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request())
            }
        }
    }
}