package com.example.util

import android.content.Context
import com.android.installreferrer.api.InstallReferrerClient
import com.android.installreferrer.api.InstallReferrerStateListener

/**
 * Reads the Play Store install referrer once, so someone who installed WatchPilot from a
 * Swipe Match invite link lands straight in that room's join screen.
 */
object InstallReferrerReader {
    private const val PREFS = "watchpilot_install_referrer"
    private const val KEY_CHECKED = "checked"
    private const val KEY_PENDING_CODE = "pending_match_code"

    fun wasChecked(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_CHECKED, false)

    fun pendingCode(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PENDING_CODE, null)

    fun clearPendingCode(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_PENDING_CODE).apply()
    }

    /** Calls [onResult] on the main thread with an invite room code, or null when there is none. */
    fun readOnce(context: Context, onResult: (String?) -> Unit) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val client = try {
            InstallReferrerClient.newBuilder(appContext).build()
        } catch (_: Throwable) {
            return
        }
        try {
            client.startConnection(object : InstallReferrerStateListener {
                override fun onInstallReferrerSetupFinished(responseCode: Int) {
                    var code: String? = null
                    try {
                        when (responseCode) {
                            InstallReferrerClient.InstallReferrerResponse.OK -> {
                                val details = client.installReferrer
                                AnalyticsTracker.setInstallSourceUserProperties(details.installReferrer)
                                val installedAgoMs = System.currentTimeMillis() - details.installBeginTimestampSeconds * 1000
                                if (installedAgoMs in 0..MatchRoomRules.INVITE_MAX_AGE_MS) {
                                    code = MatchRoomRules.inviteCodeFromReferrer(details.installReferrer)
                                }
                                markChecked(prefs, code)
                            }
                            // These will not change on a later launch, so do not ask again.
                            InstallReferrerClient.InstallReferrerResponse.FEATURE_NOT_SUPPORTED,
                            InstallReferrerClient.InstallReferrerResponse.DEVELOPER_ERROR -> markChecked(prefs, null)
                            // Play Store busy or missing right now: try again next launch.
                            else -> Unit
                        }
                    } catch (_: Throwable) {
                        // A failed read is retried on the next launch.
                    } finally {
                        runCatching { client.endConnection() }
                    }
                    if (code != null) AnalyticsTracker.logEvent("match_invite_install")
                    onResult(code)
                }

                override fun onInstallReferrerServiceDisconnected() = Unit
            })
        } catch (_: Throwable) {
            runCatching { client.endConnection() }
        }
    }

    private fun markChecked(prefs: android.content.SharedPreferences, code: String?) {
        prefs.edit().apply {
            putBoolean(KEY_CHECKED, true)
            if (code != null) putString(KEY_PENDING_CODE, code)
        }.apply()
    }
}
