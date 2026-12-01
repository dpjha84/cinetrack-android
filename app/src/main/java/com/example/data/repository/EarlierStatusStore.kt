package com.example.data.repository

import android.content.Context
import com.example.data.model.WatchStatus

/** Remembers, on this device, a show's status from before its first episode was ticked. */
class EarlierStatusStore(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("watchpilot_earlier_status", Context.MODE_PRIVATE)

    fun remember(mediaId: String, status: WatchStatus) {
        prefs.edit().putString(mediaId, status.name).apply()
    }

    /** Returns the remembered status, if any, and forgets it. */
    fun take(mediaId: String): WatchStatus? {
        val name = prefs.getString(mediaId, null) ?: return null
        prefs.edit().remove(mediaId).apply()
        return WatchStatus.entries.firstOrNull { it.name == name }
    }

    fun clear() {
        prefs.edit().clear().apply()
    }
}
