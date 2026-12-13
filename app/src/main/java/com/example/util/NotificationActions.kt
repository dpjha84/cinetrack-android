package com.example.util

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.model.TvWatchStatus
import com.example.data.remote.firebase.FirestoreSyncManager
import com.example.data.repository.EarlierStatusStore
import com.example.data.repository.MediaRepository
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The episode a notification is about, so it can offer "✓ Watched" and "Remind me tonight". */
data class EpisodeRef(val showId: String, val season: Int, val episode: Int)

/** Buttons on episode notifications, handled without opening the app. */
object NotificationActions {
    const val ACTION_WATCHED = "com.example.action.EPISODE_WATCHED"
    const val ACTION_REMIND = "com.example.action.REMIND_TONIGHT"
    private const val EXTRA_NOTIFICATION_ID = "notification_id"
    private const val EXTRA_CHANNEL = "channel"
    private const val EXTRA_SHOW = "show"
    private const val EXTRA_SEASON = "season"
    private const val EXTRA_EPISODE = "episode"
    private const val EXTRA_TITLE = "title"
    private const val EXTRA_BODY = "body"
    private const val EXTRA_PICTURE = "picture"
    private const val EXTRA_THUMB = "thumb"

    /** Shortest wait for a reminder when the evening has already started. */
    private const val LATER_MS = 2L * 60 * 60 * 1000

    /** Ids 6,000,000–6,999,999 are reminders, one per episode, clear of the fixed alert ids (51xx/54xx). */
    private const val REMINDER_ID_BASE = 6_000_000

    fun reminderNotificationId(ref: EpisodeRef): Int = REMINDER_ID_BASE + Math.floorMod(ref.hashCode(), 1_000_000)

    /** "Remind me tonight" before the evening pick hour; "Remind me later" after it. */
    fun remindLabel(nowHour: Int, eveningHour: Int): String =
        if (nowHour < eveningHour) "Remind me tonight" else "Remind me later"

    fun remindDelayMs(now: Calendar, eveningHour: Int): Long =
        if (now.get(Calendar.HOUR_OF_DAY) < eveningHour) EveningPickRules.delayUntil(eveningHour, now) else LATER_MS

    fun addTo(
        builder: NotificationCompat.Builder,
        context: Context,
        notificationId: Int,
        channelId: String,
        content: RichNotifications.Content,
        ref: EpisodeRef
    ) {
        fun intent(action: String) = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_CHANNEL, channelId)
            putExtra(EXTRA_SHOW, ref.showId)
            putExtra(EXTRA_SEASON, ref.season)
            putExtra(EXTRA_EPISODE, ref.episode)
            putExtra(EXTRA_TITLE, content.title)
            putExtra(EXTRA_BODY, content.body)
            putExtra(EXTRA_PICTURE, content.pictureUrl)
            putExtra(EXTRA_THUMB, content.thumbnailUrl)
        }
        fun pending(action: String, code: Int) = PendingIntent.getBroadcast(
            context, notificationId * 10 + code, intent(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        builder.addAction(R.drawable.ic_watchpilot_alert, "✓ Watched", pending(ACTION_WATCHED, 1))
        builder.addAction(
            R.drawable.ic_watchpilot_alert,
            remindLabel(hour, TonightNudgeWorker.hour(context)),
            pending(ACTION_REMIND, 2)
        )
    }

    /** [done] is called once any background work started here has finished. */
    internal fun handle(context: Context, intent: Intent, done: () -> Unit = {}) {
        val id = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0)
        NotificationManagerCompat.from(context).cancel(id)
        val ref = EpisodeRef(
            intent.getStringExtra(EXTRA_SHOW) ?: return done(),
            intent.getIntExtra(EXTRA_SEASON, 0),
            intent.getIntExtra(EXTRA_EPISODE, 0)
        )
        when (intent.action) {
            ACTION_WATCHED -> {
                AnalyticsTracker.logEvent("notif_action_watched")
                markWatched(context, ref, done)
                return
            }
            ACTION_REMIND -> {
                AnalyticsTracker.logEvent("notif_action_remind")
                val data = workDataOf(
                    EXTRA_NOTIFICATION_ID to id,
                    EXTRA_CHANNEL to intent.getStringExtra(EXTRA_CHANNEL),
                    EXTRA_SHOW to ref.showId,
                    EXTRA_SEASON to ref.season,
                    EXTRA_EPISODE to ref.episode,
                    EXTRA_TITLE to intent.getStringExtra(EXTRA_TITLE),
                    EXTRA_BODY to intent.getStringExtra(EXTRA_BODY),
                    EXTRA_PICTURE to intent.getStringExtra(EXTRA_PICTURE),
                    EXTRA_THUMB to intent.getStringExtra(EXTRA_THUMB)
                )
                val delay = remindDelayMs(Calendar.getInstance(), TonightNudgeWorker.hour(context))
                runCatching {
                    WorkManager.getInstance(context).enqueue(
                        OneTimeWorkRequestBuilder<RemindWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).setInputData(data).build()
                    )
                }
            }
        }
        done()
    }

    private suspend fun markWatchedNow(context: Context, ref: EpisodeRef) {
        val db = AppDatabase.getDatabase(context)
        // Same wiring as the app, so the tick is uploaded for signed-in users and the earlier status is kept.
        val repository = MediaRepository(
            db.mediaDao(), db.preferencesDao(), db.searchHistoryDao(),
            db.customCollectionDao(), db.tvProgressDao(), db.favoritePersonDao(),
            firestoreSyncManager = FirestoreSyncManager(context),
            tvEpisodeCacheDao = db.tvEpisodeCacheDao(),
            earlierStatusStore = EarlierStatusStore(context)
        )
        val media = repository.getMediaByIdDirect(ref.showId) ?: return
        repository.setEpisodeWatchStatus(media, ref.season, ref.episode, TvWatchStatus.WATCHED)
        NextEpisodeWidget.requestUpdate(context)
    }

    private fun markWatched(context: Context, ref: EpisodeRef, done: () -> Unit) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                runCatching { markWatchedNow(context, ref) }
            } finally {
                done()
            }
        }
    }

    /** True when the episode is already marked watched, so a reminder about it is not needed. */
    private suspend fun isWatched(context: Context, ref: EpisodeRef): Boolean = runCatching {
        AppDatabase.getDatabase(context).tvProgressDao().getProgressForMediaDirect(ref.showId).any {
            it.seasonNumber == ref.season && it.episodeNumber == ref.episode && it.status == TvWatchStatus.WATCHED.name
        }
    }.getOrDefault(false)

    /** Posts the same notification again, buttons included. */
    class RemindWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val d = inputData
            val ref = EpisodeRef(d.getString(EXTRA_SHOW) ?: return Result.success(), d.getInt(EXTRA_SEASON, 0), d.getInt(EXTRA_EPISODE, 0))
            // Watched in the meantime: no reminder.
            if (isWatched(applicationContext, ref)) return Result.success()
            val channelId = d.getString(EXTRA_CHANNEL) ?: "watchpilot_tonight_nudge"
            // Re-posting recreates the channel; keep the name the person already sees in Settings.
            val existing = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching {
                    (applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                        ?.getNotificationChannel(channelId)
                }.getOrNull()
            } else null
            RichNotifications.post(
                context = applicationContext,
                channelId = channelId,
                channelName = existing?.name?.toString()?.takeIf { it.isNotBlank() } ?: "Reminders",
                channelDescription = existing?.description ?: "Reminders you asked for from a notification.",
                // Its own id: a newer alert or nudge reusing the original id must not replace it.
                notificationId = reminderNotificationId(ref),
                content = RichNotifications.Content(
                    title = d.getString(EXTRA_TITLE).orEmpty(),
                    body = d.getString(EXTRA_BODY).orEmpty(),
                    pictureUrl = d.getString(EXTRA_PICTURE).orEmpty(),
                    thumbnailUrl = d.getString(EXTRA_THUMB).orEmpty(),
                    openMediaId = ref.showId,
                    episode = ref,
                    type = "reminder"
                )
            )
            return Result.success()
        }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // goAsync keeps the process alive until the episode is saved.
        val pending = goAsync()
        NotificationActions.handle(context.applicationContext, intent) { pending.finish() }
    }
}
