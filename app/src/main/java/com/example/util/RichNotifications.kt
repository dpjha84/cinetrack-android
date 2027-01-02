package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import coil3.request.allowHardware
import coil3.toBitmap
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.example.MainActivity
import com.example.R

/**
 * One look for every WatchPilot notification: the title's poster as the thumbnail, a wide still or
 * backdrop when expanded, the brand gold accent, and a tap that opens the title itself.
 * Images are optional; without them the notification falls back to expandable text.
 */
object RichNotifications {
    /** Brand gold, used as the notification accent colour. */
    private const val ACCENT = 0xFFFFB800.toInt()

    private const val TMDB = "https://image.tmdb.org/t/p/"

    /** Full TMDB image URL for a path such as "/abc.jpg"; empty when there is no path. */
    fun tmdbImage(path: String?, size: String): String =
        path?.takeIf { it.isNotBlank() }?.let { if (it.startsWith("http")) it else "$TMDB$size$it" }.orEmpty()

    fun poster(path: String?) = tmdbImage(path, "w342")
    fun wide(path: String?) = tmdbImage(path, "w780")

    data class Content(
        val title: String,
        val body: String,
        /** Shown expanded: an episode still or backdrop (wide). */
        val pictureUrl: String = "",
        /** Shown collapsed on the right: the poster. */
        val thumbnailUrl: String = "",
        /** Title to open when tapped; null opens the app. */
        val openMediaId: String? = null,
        /** Extra intent flag, e.g. open the Tonight picker. */
        val openExtra: String? = null,
        /** One episode: adds "✓ Watched" and "Remind me tonight" buttons. */
        val episode: EpisodeRef? = null,
        /** Analytics label, e.g. "new_episode" or "lifecycle_day1"; sent again when tapped. */
        val type: String = ""
    )

    /** Intent extra carrying [Content.type] to MainActivity. */
    const val EXTRA_NOTIF_TYPE = "watchpilot_notif_type"

    suspend fun loadBitmap(context: Context, url: String, width: Int, height: Int): Bitmap? {
        if (url.isBlank()) return null
        return runCatching {
            val request = ImageRequest.Builder(context).data(url).size(width, height).allowHardware(false).build()
            (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()
        }.getOrNull()
    }

    /**
     * True when a notification would actually be shown: the permission is granted (Android 13+),
     * the app's notifications are on in system settings, and [channelId] (when given) is not blocked.
     */
    fun canPost(context: Context, channelId: String? = null): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        if (!runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(true)) return false
        if (channelId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = (context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)
                ?.getNotificationChannel(channelId)
            if (channel?.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        return true
    }

    /** The system screen where the person can turn WatchPilot's notifications back on. */
    fun settingsIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(android.net.Uri.fromParts("package", context.packageName, null))
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Builds and posts. Loads images first, so call it from a background coroutine. */
    @android.annotation.SuppressLint("MissingPermission") // canPost() checks POST_NOTIFICATIONS first
    suspend fun post(
        context: Context,
        channelId: String,
        channelName: String,
        channelDescription: String,
        notificationId: Int,
        content: Content
    ) {
        val app = context.applicationContext
        if (!canPost(app)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.createNotificationChannel(
                NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = channelDescription }
            )
        }
        val picture = loadBitmap(app, content.pictureUrl, 780, 439)
        val thumbnail = loadBitmap(app, content.thumbnailUrl, 200, 300)

        val open = PendingIntent.getActivity(
            app,
            notificationId,
            Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                content.openMediaId?.let { putExtra(EpisodeAlerts.EXTRA_OPEN_MEDIA_ID, it) }
                content.openExtra?.let { putExtra(it, true) }
                putExtra(EXTRA_NOTIF_TYPE, content.type.ifBlank { "other" })
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(app, channelId)
            .setSmallIcon(R.drawable.ic_watchpilot_alert)
            .setColor(ACCENT)
            .setContentTitle(content.title)
            .setContentText(content.body)
            .setAutoCancel(true)
            .setContentIntent(open)
        thumbnail?.let { builder.setLargeIcon(it) }
        content.episode?.let { NotificationActions.addTo(builder, app, notificationId, channelId, content, it) }
        if (picture != null) {
            // Expanded: the wide picture with the full text; the poster thumbnail steps aside.
            builder.setStyle(
                NotificationCompat.BigPictureStyle()
                    .bigPicture(picture)
                    .bigLargeIcon(null as Bitmap?)
                    .setBigContentTitle(content.title)
                    .setSummaryText(content.body)
            )
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(content.body))
        }
        runCatching {
            NotificationManagerCompat.from(app).notify(notificationId, builder.build())
            AnalyticsTracker.logNotificationPosted(content.type)
        }
    }
}
