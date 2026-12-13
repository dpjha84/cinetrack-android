package com.example.util

/** When the one-time "What's new" sheet is shown. */
object WhatsNewRules {
    /**
     * The build whose features the sheet describes. Raise it only when the sheet's content changes,
     * so a bug-fix release (5.5.1 and so on) does not show the same sheet again.
     */
    const val SHEET_VERSION = 1019

    /**
     * Only for someone who finished onboarding on an earlier version and has not seen this sheet.
     * A fresh install is marked as seen at its first launch, so it never gets the sheet.
     */
    fun shouldShow(onboardingCompleted: Boolean, seenVersion: Int, sheetVersion: Int = SHEET_VERSION): Boolean =
        onboardingCompleted && seenVersion < sheetVersion
}
