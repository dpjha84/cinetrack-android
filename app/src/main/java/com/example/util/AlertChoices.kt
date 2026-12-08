package com.example.util

import android.content.Context

/** The three alert switches, and when the person last changed them, so they can follow the account across devices. */
object AlertChoices {
    private const val PREFS = "watchpilot_alert_sync"
    private const val KEY_CHANGED_AT = "changed_at"

    /** Set by the app so a local change is uploaded; null in tests. */
    @Volatile var onLocalChange: (() -> Unit)? = null

    data class Cloud(val weeklySummary: Boolean?, val tonightNudge: Boolean?, val updatedAtMs: Long)

    fun markChangedNow(context: Context, now: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_CHANGED_AT, now).apply()
    }

    fun changedAt(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_CHANGED_AT, 0L)

    /** True when the cloud copy is newer than this device's last change, so it should be adopted. */
    fun shouldAdoptCloud(localChangedAt: Long, cloudUpdatedAt: Long): Boolean =
        cloudUpdatedAt > 0L && cloudUpdatedAt > localChangedAt

    /** Applies the cloud switches that exist; a switch the cloud never stored is left as it is. */
    fun adopt(context: Context, cloud: Cloud) {
        if (!shouldAdoptCloud(changedAt(context), cloud.updatedAtMs)) return
        cloud.weeklySummary?.let { if (it != WeeklySummaryWorker.isEnabled(context)) WeeklySummaryWorker.setEnabled(context, it) }
        cloud.tonightNudge?.let { if (it != TonightNudgeWorker.isEnabled(context)) TonightNudgeWorker.setEnabled(context, it) }
        markChangedNow(context, cloud.updatedAtMs)
    }
}
