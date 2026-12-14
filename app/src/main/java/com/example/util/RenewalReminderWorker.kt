package com.example.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.billing.MonetizationManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Daily check that reminds Pro members to pause an app before a renewal their Autopilot plan does not need. */
class RenewalReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!MonetizationManager.isProCached(context)) return Result.success()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val snapshot = RenewalReminderRules.decode(prefs.getString(KEY_SNAPSHOT, null))
        val sent = prefs.getStringSet(KEY_SENT, emptySet()).orEmpty()
        val due = RenewalReminderRules.due(snapshot, Calendar.getInstance(), sent)
        if (due.isEmpty() || !RichNotifications.canPost(context, CHANNEL_ID)) return Result.success()
        RichNotifications.post(
            context = context,
            channelId = CHANNEL_ID,
            channelName = "Renewal reminders",
            channelDescription = "A heads-up before a streaming app renews when your Autopilot plan doesn't need it.",
            notificationId = NOTIFICATION_ID,
            content = RichNotifications.Content(
                title = RenewalReminderRules.title(due),
                body = RenewalReminderRules.body(due),
                openExtra = EXTRA_OPEN_MONEY_SAVER,
                type = "autopilot_renewal"
            )
        )
        // Keep the most recent keys only; old renewal dates never come back.
        val updated = (sent + due.map { it.dedupeKey }).sorted().takeLast(MAX_SENT_KEYS).toSet()
        prefs.edit().putStringSet(KEY_SENT, updated).apply()
        AnalyticsTracker.logEvent("autopilot_reminder_sent", mapOf("apps" to due.size.toString()))
        return Result.success()
    }

    companion object {
        const val EXTRA_OPEN_MONEY_SAVER = "watchpilot_open_money_saver"
        private const val PREFS = "watchpilot_autopilot"
        private const val KEY_SNAPSHOT = "renewal_snapshot"
        private const val KEY_SENT = "renewal_sent"
        private const val WORK_NAME = "watchpilot_renewal_reminders"
        private const val CHANNEL_ID = "watchpilot_renewal_reminders"
        private const val NOTIFICATION_ID = 5403
        private const val MAX_SENT_KEYS = 40

        /** Saves the plan the reminders follow and starts (or stops) the daily check. Null stops it. */
        fun update(context: Context, snapshot: RenewalReminderRules.Snapshot?) {
            val app = context.applicationContext
            val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val active = snapshot?.takeIf { it.entries.isNotEmpty() }
            if (active != null) prefs.edit().putString(KEY_SNAPSHOT, RenewalReminderRules.encode(active)).apply()
            else prefs.edit().remove(KEY_SNAPSHOT).apply()
            // WorkManager is not initialised in local unit tests.
            runCatching {
                val workManager = WorkManager.getInstance(app)
                if (active != null) {
                    val request = PeriodicWorkRequestBuilder<RenewalReminderWorker>(1, TimeUnit.DAYS).build()
                    workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
                } else {
                    workManager.cancelUniqueWork(WORK_NAME)
                }
            }
        }

        fun clear(context: Context) {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
            runCatching { WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME) }
        }
    }
}
