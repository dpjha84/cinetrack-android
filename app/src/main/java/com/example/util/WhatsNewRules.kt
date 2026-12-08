package com.example.util

/** When the one-time "What's new" sheet is shown. */
object WhatsNewRules {
    /**
     * Only for someone who finished onboarding on an earlier version and has not seen this version's sheet.
     * A fresh install is marked as seen at its first launch, so it never gets the sheet.
     */
    fun shouldShow(onboardingCompleted: Boolean, seenVersion: Int, currentVersion: Int): Boolean =
        onboardingCompleted && seenVersion < currentVersion
}
