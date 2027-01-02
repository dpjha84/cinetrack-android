package com.example.util

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import coil3.request.allowHardware
import coil3.toBitmap
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Home-screen widget: the show you are watching and where you are up to. Tap to open it. */
class NextEpisodeWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                refresh(context, manager, ids)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context, manager: AppWidgetManager, id: Int, newOptions: android.os.Bundle
    ) {
        requestUpdate(context)
    }

    companion object {
        private val rows = listOf(
            intArrayOf(R.id.widget_row1, R.id.widget_poster1, R.id.widget_title1, R.id.widget_next1),
            intArrayOf(R.id.widget_row2, R.id.widget_poster2, R.id.widget_title2, R.id.widget_next2),
            intArrayOf(R.id.widget_row3, R.id.widget_poster3, R.id.widget_title3, R.id.widget_next3)
        )

        /** How many shows fit: one for a short widget (about 2 cells), two at 3 cells, three at 4 cells. */
        fun rowsFor(minHeightDp: Int): Int = (1 + (minHeightDp - 104) / 66).coerceIn(1, 3)

        private suspend fun poster(context: Context, url: String): Bitmap? {
            if (url.isBlank()) return null
            return runCatching {
                val request = ImageRequest.Builder(context).data(url).size(160, 240).allowHardware(false).build()
                (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()
            }.getOrNull()
        }

        /** Call after progress changes so the widget stays current. Safe when no widget is placed. */
        fun requestUpdate(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, NextEpisodeWidget::class.java))
                if (ids.isEmpty()) return
                CoroutineScope(Dispatchers.IO).launch { refresh(context.applicationContext, manager, ids) }
            }
        }

        private suspend fun refresh(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val entries = runCatching {
                val db = AppDatabase.getDatabase(context)
                NextEpisodeRules.pickAll(db.mediaDao().getAllMediaList(), db.tvProgressDao().getAllProgressList())
            }.getOrDefault(emptyList())
            val posters = entries.map { poster(context, it.posterUrl) }
            val backdrop = entries.firstOrNull()?.backdropUrl?.let {
                RichNotifications.loadBitmap(context, it, 640, 360)
            }
            ids.forEach { id ->
                val minHeight = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
                val visible = rowsFor(minHeight)
                val views = RemoteViews(context.packageName, R.layout.widget_next_episode)
                if (backdrop != null) {
                    views.setImageViewBitmap(R.id.widget_backdrop, backdrop)
                    views.setViewVisibility(R.id.widget_backdrop, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_scrim, View.VISIBLE)
                } else {
                    views.setViewVisibility(R.id.widget_backdrop, View.GONE)
                    views.setViewVisibility(R.id.widget_scrim, View.GONE)
                }
                rows.forEachIndexed { i, r ->
                    val entry = entries.getOrNull(i)
                    val show = i < visible && (entry != null || i == 0)
                    views.setViewVisibility(r[0], if (show) View.VISIBLE else View.GONE)
                    if (!show) return@forEachIndexed
                    if (entry == null) {
                        views.setTextViewText(r[2], "Start a show to see it here")
                        views.setViewVisibility(r[1], View.GONE)
                        views.setViewVisibility(r[3], View.GONE)
                    } else {
                        views.setTextViewText(r[2], entry.title)
                        val bmp = posters[i]
                        if (bmp != null) {
                            views.setImageViewBitmap(r[1], bmp)
                            views.setViewVisibility(r[1], View.VISIBLE)
                        } else {
                            views.setViewVisibility(r[1], View.GONE)
                        }
                        if (entry.upNext != null) {
                            views.setTextViewText(r[3], entry.upNext)
                            views.setViewVisibility(r[3], View.VISIBLE)
                        } else {
                            views.setViewVisibility(r[3], View.GONE)
                        }
                        views.setOnClickPendingIntent(r[0], open(context, id * 10 + i + 1, entry.mediaId))
                    }
                }
                views.setOnClickPendingIntent(R.id.widget_root, open(context, id * 10, entries.firstOrNull()?.mediaId))
                manager.updateAppWidget(id, views)
            }
        }

        private fun open(context: Context, requestCode: Int, mediaId: String?): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                mediaId?.let { putExtra(EpisodeAlerts.EXTRA_OPEN_MEDIA_ID, it) }
            }
            return PendingIntent.getActivity(
                context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
