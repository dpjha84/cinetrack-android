package com.example.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase
import com.example.data.model.WatchStatus
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Opt-in Friday 6pm reminder that opens the Tonight picker. It names no title, so it states nothing unverified. */
class TonightNudgeWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!isEnabled(context)) return Result.success()
        notify(context)
        return Result.success()
    }

    private suspend fun notify(context: Context) {
        // A backdrop from the person's own watchlist sets the mood; the text names no title.
        val mood = runCatching {
            AppDatabase.getDatabase(context).mediaDao().getAllMediaList()
                .filter { it.getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH && it.backdropUrl.isNotBlank() }
                .maxByOrNull { it.createdAt }
        }.getOrNull()
        RichNotifications.post(
            context = context,
            channelId = CHANNEL_ID,
            channelName = "Friday night pick",
            channelDescription = "A Friday evening nudge to pick something to watch.",
            notificationId = NOTIFICATION_ID,
            content = RichNotifications.Content(
                title = TonightNudgeRules.TITLE,
                body = TonightNudgeRules.MESSAGE,
                pictureUrl = mood?.backdropUrl.orEmpty(),
                openExtra = EXTRA_OPEN_TONIGHT
            )
        )
    }

    companion object {
        const val EXTRA_OPEN_TONIGHT = "watchpilot_open_tonight"
        private const val PREFS = "watchpilot_tonight_nudge"
        private const val KEY_ENABLED = "enabled"
        private const val WORK_NAME = "watchpilot_tonight_nudge"
        private const val CHANNEL_ID = "watchpilot_tonight_nudge"
        private const val NOTIFICATION_ID = 5402

        fun isEnabled(context: Context): Boolean =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

        fun setEnabled(context: Context, enabled: Boolean) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ENABLED, enabled).apply()
            AnalyticsTracker.logEvent(if (enabled) "tonight_nudge_on" else "tonight_nudge_off")
            AlertChoices.markChangedNow(context)
            AlertChoices.onLocalChange?.invoke()
            runCatching {
                val workManager = WorkManager.getInstance(context.applicationContext)
                if (enabled) {
                    val request = PeriodicWorkRequestBuilder<TonightNudgeWorker>(7, TimeUnit.DAYS)
                        .setInitialDelay(
                            TonightNudgeRules.delayUntilFridayEvening(Calendar.getInstance()),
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
