package com.example.util

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/**
 * Google's User Messaging Platform (a certified CMP). Ads must not start until [gather] says so.
 * The consent message itself is configured in AdMob under "Privacy & messaging".
 */
object AdsConsentManager {
    private const val TAG = "AdsConsent"

    /** [onCanRequestAds] runs on the main thread, possibly twice; initialising ads is idempotent. */
    fun gather(activity: Activity, onCanRequestAds: () -> Unit) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        val startIfAllowed = { if (info.canRequestAds()) onCanRequestAds() }

        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent form: ${error.message}")
                    startIfAllowed()
                }
            },
            { error ->
                Log.w(TAG, "Consent info update failed: ${error.message}")
                startIfAllowed()
            }
        )
        // Consent from an earlier session is usable straight away.
        startIfAllowed()
    }

    fun isPrivacyOptionsRequired(context: Context): Boolean =
        UserMessagingPlatform.getConsentInformation(context).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options form: ${error.message}")
        }
    }
}
