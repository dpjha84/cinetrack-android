package com.example.util

/**
 * What a user skipped in onboarding and should still be asked for: their apps (what they can watch
 * now), their taste (better picks) and a few titles they watch (library and suggestions). Guests get
 * the same steps as everyone, kept on the phone; signing in is added only once they have titles to
 * lose (the first guest backup milestone), never at 0 titles.
 */
object SetupChecklist {

    enum class Step { SIGN_IN, APPS, TASTE, TITLES }

    data class Progress(val missing: List<Step>, val total: Int) {
        val done: Int get() = total - missing.size
    }

    const val TITLES_NEEDED = 3

    /** A guest is asked to save their library from this many titles; the same as the first backup prompt. */
    val SIGN_IN_AFTER_TITLES: Int = GuestBackupRules.MILESTONES.first()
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
        val askSignIn = !isSignedIn && titlesAdded >= SIGN_IN_AFTER_TITLES
        val missing = buildList {
            if (!hasApps) add(Step.APPS)
            if (!pickedGenresOrPeople && titlesAdded < TITLES_NEEDED) add(Step.TASTE)
            if (titlesAdded < TITLES_NEEDED) add(Step.TITLES)
            if (askSignIn) add(Step.SIGN_IN)
        }
        return Progress(missing, total = if (askSignIn) 4 else 3)
    }

    /** "Not now" hides the card for a week; 0 means never dismissed. */
    fun isSnoozed(dismissedAt: Long, now: Long): Boolean = dismissedAt > 0 && now - dismissedAt < SNOOZE_MS
}
