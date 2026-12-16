package com.example.util

/**
 * The bell on Home (unit tested):
 * - a number for updates (alerts) that arrived since the action center was last opened: news only;
 * - otherwise a plain dot while setup is unfinished, so people know something is waiting without
 *   being handed a to-do count. Opening the bell clears the dot. It comes back when a step appears
 *   that was not there at the last open (sign-in once a guest has titles to lose, or a step undone),
 *   or when a "Not now" snooze on the Home line runs out after that open.
 */
object ActionCenterRules {

    fun updateCount(updateTimesMs: List<Long>, lastOpenedMs: Long): Int =
        updateTimesMs.count { it > lastOpenedMs }

    fun showSetupDot(
        missingSteps: List<SetupChecklist.Step>,
        stepsSeenAtOpen: Set<SetupChecklist.Step>,
        lastOpenedMs: Long,
        /** When the current "Not now" snooze ends; null when never dismissed or stopped for good. */
        snoozeEndsMs: Long?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (missingSteps.isEmpty()) return false
        if (missingSteps.any { it !in stepsSeenAtOpen }) return true
        return snoozeEndsMs != null && nowMs >= snoozeEndsMs && lastOpenedMs < snoozeEndsMs
    }
}

/** When the action center was last opened, kept on the phone. */
object ActionCenterPrefs {
    private const val PREFS = "watchpilot_action_center"
    private const val KEY_LAST_OPENED = "last_opened_ms"
    private const val KEY_SETUP_SEEN = "setup_steps_seen"

    fun lastOpened(context: android.content.Context): Long =
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getLong(KEY_LAST_OPENED, 0L)

    /** Setup steps that were left when the bell was last opened. */
    fun setupStepsSeen(context: android.content.Context): Set<SetupChecklist.Step> =
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .getString(KEY_SETUP_SEEN, "").orEmpty().split(",")
            .mapNotNull { name -> SetupChecklist.Step.entries.firstOrNull { it.name == name } }.toSet()

    /** Records now as the last open, with the setup steps left then, and returns the time. */
    fun markOpened(
        context: android.content.Context,
        missingSteps: List<SetupChecklist.Step>,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        context.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_OPENED, nowMs)
            .putString(KEY_SETUP_SEEN, missingSteps.joinToString(",") { it.name })
            .apply()
        return nowMs
    }
}
