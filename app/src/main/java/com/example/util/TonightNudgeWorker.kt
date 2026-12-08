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

    private fun notify(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Friday night pick", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TONIGHT, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            NotificationManagerCompat.from(context).notify(
                NOTIFICATION_ID,
                NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_watchpilot_alert)
                    .setContentTitle("What to watch tonight?")
                    .setContentText(TonightNudgeRules.MESSAGE)
                    .setAutoCancel(true)
                    .setContentIntent(open)
                    .build()
            )
        }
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
