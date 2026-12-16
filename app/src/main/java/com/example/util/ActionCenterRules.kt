package com.example.util

/**
 * The bell on Home (unit tested). Its badge counts:
 * - each setup step still left (apps, taste, titles, and signing in once a guest has titles to
 *   lose), so it matches "Finish setting up · x of y done"
 *   on Home and drops by one as each step is done. Opening the bell does not clear them; "Not now"
 *   on the Home line hides them from both (2 days, then 7, then for good). Not on the day the app was installed: a
 *   first-time user should look around before the app hands them a to-do count (the Home line
 *   still shows the steps);
 * - updates (alerts) that arrived since the action center was last opened.
 */
object ActionCenterRules {
    const val FIRST_DAY_MS = 24L * 60 * 60 * 1000

    fun badgeCount(
        missingSteps: List<SetupChecklist.Step>,
        setupSnoozed: Boolean,
        updateTimesMs: List<Long>,
        lastOpenedMs: Long,
        installedMs: Long = 0L,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        val installDay = installedMs > 0L && nowMs - installedMs in 0 until FIRST_DAY_MS
        val stepsLeft = if (setupSnoozed || installDay) 0 else missingSteps.size
        val newUpdates = updateTimesMs.count { it > lastOpenedMs }
        return stepsLeft + newUpdates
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
