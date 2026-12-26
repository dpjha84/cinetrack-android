package com.example.util

import android.content.Context

/**
 * Questions asked where the answer helps, instead of all at once in setup (unit tested). At most one
 * per visit, always inside the screen or a message, never over what the person is doing. "No" (or
 * letting the message pass) is respected: quiet for 2 days, then 7, then for good.
 */
object MomentAsk {
    enum class Question(
        val key: String,
        /** Asked until answered once; the others come back while the answer still helps. */
        val once: Boolean
    ) {
        SEEN("seen", once = false),
        LIKED("liked", once = false),
        EPISODES("episodes", once = true),
        /** After saving a title: "Remind you tomorrow evening?" (see SavedReminder). */
        REMINDER("reminder", once = true),
        /** Back from a streaming app: "Watching it?" or "Watched it?" (see OpenedInApp). */
        STARTED("started", once = false)
    }

    data class Answers(val noCount: Int = 0, val lastNoAt: Long = 0L, val saidYes: Boolean = false)

    /** Away for this long, coming back is a new visit. */
    const val VISIT_GAP_MS = 30L * 60 * 1000

    fun isNewVisit(leftAt: Long, now: Long): Boolean = leftAt > 0L && now - leftAt >= VISIT_GAP_MS

    fun mayAsk(question: Question, answers: Answers, askedThisVisit: Boolean, now: Long): Boolean =
        !askedThisVisit &&
            !(question.once && answers.saidYes) &&
            !SetupChecklist.isSnoozed(answers.lastNoAt, answers.noCount, now)

    private const val PREFS = "watchpilot_moment_ask"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun answers(context: Context, question: Question): Answers = prefs(context).let {
        Answers(
            noCount = it.getInt("${question.key}_no_count", 0),
            lastNoAt = it.getLong("${question.key}_no_at", 0L),
            saidYes = it.getBoolean("${question.key}_yes", false)
        )
    }

    fun recordNo(context: Context, question: Question, now: Long = System.currentTimeMillis()) {
        val count = answers(context, question).noCount + 1
        prefs(context).edit().putInt("${question.key}_no_count", count).putLong("${question.key}_no_at", now).apply()
    }

    fun recordYes(context: Context, question: Question) {
        // A "yes" starts the waiting times over.
        prefs(context).edit().putBoolean("${question.key}_yes", true)
            .remove("${question.key}_no_count").remove("${question.key}_no_at").apply()
    }
}
