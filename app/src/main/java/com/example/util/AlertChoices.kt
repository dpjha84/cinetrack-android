package com.example.util

import android.content.Context
import com.example.data.billing.MonetizationManager

/** The three alert switches, and when the person last changed them, so they can follow the account across devices. */
object AlertChoices {
    private const val PREFS = "watchpilot_alert_sync"
    private const val KEY_CHANGED_AT = "changed_at"
    private const val KEY_ON_BY_DEFAULT = "on_by_default_v59"
    private const val KEY_CLOUD_OFF_IS_OLD_DEFAULT = "cloud_off_is_old_default"

    /** Set by the app so a local change is uploaded; null in tests. */
    @Volatile var onLocalChange: (() -> Unit)? = null

    data class Cloud(val weeklySummary: Boolean?, val tonightNudge: Boolean?, val updatedAtMs: Long)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * Every alert is on by default since 5.9 (Android still asks before anything is shown). Called at
     * each start, does its work once. Whoever switched one off keeps it off.
     */
    fun turnOnByDefaultOnce(context: Context) {
        if (prefs(context).getBoolean(KEY_ON_BY_DEFAULT, false)) return
        val updated = MonetizationManager.turnOnAlertsByDefault(context, WatchAlertsManager.everChecked(context))
        prefs(context).edit().putBoolean(KEY_ON_BY_DEFAULT, true)
            .putBoolean(KEY_CLOUD_OFF_IS_OLD_DEFAULT, updated).apply()
    }

    /**
     * True once after the update to 5.9: this phone's own upload of the old "off" default is still in
     * the account, and must not switch the alerts off again.
     */
    fun takeCloudOffIsOldDefault(context: Context): Boolean {
        if (!prefs(context).getBoolean(KEY_CLOUD_OFF_IS_OLD_DEFAULT, false)) return false
        prefs(context).edit().remove(KEY_CLOUD_OFF_IS_OLD_DEFAULT).apply()
        return true
    }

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
