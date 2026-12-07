package com.example.util

/**
 * What a user skipped in onboarding and should still be asked for: their apps (what they can watch
 * now), their taste (better picks), a few titles they watch (library and suggestions) and, for
 * guests, signing in so their library is backed up.
 */
object SetupChecklist {

    enum class Step { APPS, TASTE, TITLES, SIGN_IN }

    data class Progress(val missing: List<Step>, val total: Int) {
        val done: Int get() = total - missing.size
    }

    const val TITLES_NEEDED = 3
    const val SNOOZE_MS = 7L * 24 * 60 * 60 * 1000

    /**
     * Missing steps, most useful first; empty when setup is complete. Signing in only counts for
     * guests, so a signed-in user's total is one less.
     */
    fun progress(hasApps: Boolean, hasTaste: Boolean, titlesAdded: Int, isSignedIn: Boolean): Progress {
        val missing = buildList {
            if (!hasApps) add(Step.APPS)
            if (!hasTaste) add(Step.TASTE)
            if (titlesAdded < TITLES_NEEDED) add(Step.TITLES)
            if (!isSignedIn) add(Step.SIGN_IN)
        }
        return Progress(missing, total = if (isSignedIn) Step.entries.size - 1 else Step.entries.size)
    }

    /** "Not now" hides the card for a week; 0 means never dismissed. */
    fun isSnoozed(dismissedAt: Long, now: Long): Boolean = dismissedAt > 0 && now - dismissedAt < SNOOZE_MS
}
