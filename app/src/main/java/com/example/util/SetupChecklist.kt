package com.example.util

/**
 * What a user skipped in onboarding and should still be asked for: their apps (what they can watch
 * now), their taste (better picks) and a few titles they watch (library and suggestions). Guests
 * can only browse, so for them the one step is signing in; the rest follow once they have an account.
 */
object SetupChecklist {

    enum class Step { SIGN_IN, APPS, TASTE, TITLES }

    data class Progress(val missing: List<Step>, val total: Int) {
        val done: Int get() = total - missing.size
    }

    const val TITLES_NEEDED = 3
    const val SNOOZE_MS = 7L * 24 * 60 * 60 * 1000

    /**
     * Missing steps, most useful first; empty when setup is complete.
     * Taste counts as known from picked genres, followed people, or a library of [TITLES_NEEDED]
     * titles (Top picks and Tonight read taste from the library too), so long-time users are not
     * asked to pick genres.
     */
    fun progress(
        isSignedIn: Boolean,
        hasApps: Boolean,
        pickedGenresOrPeople: Boolean,
        titlesAdded: Int
    ): Progress {
        if (!isSignedIn) return Progress(listOf(Step.SIGN_IN), total = 1)
        val missing = buildList {
            if (!hasApps) add(Step.APPS)
            if (!pickedGenresOrPeople && titlesAdded < TITLES_NEEDED) add(Step.TASTE)
            if (titlesAdded < TITLES_NEEDED) add(Step.TITLES)
        }
        return Progress(missing, total = 3)
    }

    /** "Not now" hides the card for a week; 0 means never dismissed. */
    fun isSnoozed(dismissedAt: Long, now: Long): Boolean = dismissedAt > 0 && now - dismissedAt < SNOOZE_MS
}
