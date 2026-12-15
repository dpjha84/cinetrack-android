package com.example.util

/**
 * The bell on Home (unit tested). Its badge counts only things that take one tap and are new:
 * - setup steps (apps, taste, titles) until the person has looked at them, then again a week later,
 *   the same rhythm as the Home setup card's "Not now";
 * - updates (alerts) that arrived since the action center was last opened.
 * Signing in never adds to the badge.
 */
object ActionCenterRules {

    const val SETUP_REMIND_MS = SetupChecklist.SNOOZE_MS

    fun badgeCount(
        missingSteps: List<SetupChecklist.Step>,
        updateTimesMs: List<Long>,
        lastOpenedMs: Long,
        nowMs: Long
    ): Int {
        val oneTapSteps = missingSteps.count { it != SetupChecklist.Step.SIGN_IN }
        val setupDue = lastOpenedMs <= 0L || nowMs - lastOpenedMs >= SETUP_REMIND_MS
        val newUpdates = updateTimesMs.count { it > lastOpenedMs }
        return (if (setupDue) oneTapSteps else 0) + newUpdates
    }
}

/** When the action center was last opened, kept on the phone. */
object ActionCenterPrefs {
    private const val PREFS = "watchpilot_action_center"
    private const val KEY_LAST_OPENED = "last_opened_ms"

    fun lastOpened(context: android.content.Context): Long =
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getLong(KEY_LAST_OPENED, 0L)

    /** Records now as the last open and returns it. */
    fun markOpened(context: android.content.Context, nowMs: Long = System.currentTimeMillis()): Long {
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit().putLong(KEY_LAST_OPENED, nowMs).apply()
        return nowMs
    }
}
