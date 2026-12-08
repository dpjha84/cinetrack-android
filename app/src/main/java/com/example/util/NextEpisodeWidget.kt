package com.example.util

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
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

    companion object {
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
            val entry = runCatching {
                val db = AppDatabase.getDatabase(context)
                NextEpisodeRules.pick(db.mediaDao().getAllMediaList(), db.tvProgressDao().getAllProgressList())
            }.getOrNull()
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_next_episode)
                if (entry == null) {
                    views.setTextViewText(R.id.widget_title, "Nothing in progress")
                    views.setViewVisibility(R.id.widget_next, View.GONE)
                } else {
                    views.setTextViewText(R.id.widget_title, entry.title)
                    if (entry.upNext != null) {
                        views.setTextViewText(R.id.widget_next, entry.upNext)
                        views.setViewVisibility(R.id.widget_next, View.VISIBLE)
                    } else {
                        views.setViewVisibility(R.id.widget_next, View.GONE)
                    }
                }
                val open = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    entry?.let { putExtra(EpisodeAlerts.EXTRA_OPEN_MEDIA_ID, it.mediaId) }
                }
                views.setOnClickPendingIntent(
                    R.id.widget_root,
                    PendingIntent.getActivity(
                        context, id, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
                manager.updateAppWidget(id, views)
            }
        }
    }
}
