package com.example.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Sends one summary a week to people who switched it on. */
class WeeklySummaryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!isEnabled(context)) return Result.success()
        val media = AppDatabase.getDatabase(context).mediaDao().getAllMediaList()
        val tracked = media.filter { it.getWatchStatusEnum() != WatchStatus.NONE }
        val since = System.currentTimeMillis() - WeeklySummaryRules.WEEK_MS
        val body = WeeklySummaryRules.message(
            activeThisWeek = tracked.count { (it.lastWatchedDate ?: 0L) >= since },
            watching = tracked.count { it.getWatchStatusEnum() == WatchStatus.WATCHING },
            onWatchlist = tracked.count { it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH }
        ) ?: return Result.success()
        // The title watched most recently this week leads the picture.
        val highlight = tracked
            .filter { (it.lastWatchedDate ?: 0L) >= since && it.backdropUrl.isNotBlank() }
            .maxByOrNull { it.lastWatchedDate ?: 0L }
        notify(context, body, highlight)
        return Result.success()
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
        private const val WORK_NAME = "watchpilot_weekly_summary"
        private const val CHANNEL_ID = "watchpilot_weekly_summary"
        private const val NOTIFICATION_ID = 5401

        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

        fun setEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, enabled).apply()
            AnalyticsTracker.logEvent(if (enabled) "weekly_summary_on" else "weekly_summary_off")
            AlertChoices.markChangedNow(context)
            AlertChoices.onLocalChange?.invoke()
            // WorkManager is not initialised in local unit tests.
            runCatching {
                val workManager = WorkManager.getInstance(context.applicationContext)
                if (enabled) {
                    val request = PeriodicWorkRequestBuilder<WeeklySummaryWorker>(7, TimeUnit.DAYS)
                        .setInitialDelay(
                            WeeklySummaryRules.delayUntilSundayEvening(Calendar.getInstance()),
                            TimeUnit.MILLISECONDS
                        )
                        .build()
                    workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
                } else {
                    workManager.cancelUniqueWork(WORK_NAME)
                }
            }
        }
    }
}
