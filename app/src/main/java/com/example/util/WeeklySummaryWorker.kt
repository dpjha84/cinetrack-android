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
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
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
        notify(context, body)
        return Result.success()
    }

    private fun notify(context: Context, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Weekly summary", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            NotificationManagerCompat.from(context).notify(
                NOTIFICATION_ID,
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_watchpilot_alert)
                    .setContentTitle("Your week on WatchPilot")
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setContentIntent(open)
                    .build()
            )
        }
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
