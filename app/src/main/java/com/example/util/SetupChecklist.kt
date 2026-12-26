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
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** How long each "Not now" lasts: 2 days, then 7; the third is for good. Also used by [MomentAsk]. */
    val SNOOZE_MS = listOf(2 * DAY_MS, 7 * DAY_MS)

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

    /**
     * Whether "Not now" still keeps a question away (and, from the setup line Home had until 5.8, the
     * bell's dot). [dismissCount] is how many times it was tapped, [dismissedAt] the last time (0 =
     * never). From the third "Not now" it stays away; the setup steps are still listed in the bell,
     * and each is asked for where it helps (apps in Tonight and on a title's Where to watch, taste
     * under Top picks, sign-in at library milestones).
     */
    fun isSnoozed(dismissedAt: Long, dismissCount: Int, now: Long): Boolean {
        if (dismissedAt <= 0L) return false
        val count = dismissCount.coerceAtLeast(1) // dismissed before counts were kept
        val snooze = SNOOZE_MS.getOrNull(count - 1) ?: return true
        return now - dismissedAt < snooze
    }

    /** When the current snooze ends: null when never dismissed, or after the last "Not now". */
    fun snoozeEndsAt(dismissedAt: Long, dismissCount: Int): Long? {
        if (dismissedAt <= 0L) return null
        val snooze = SNOOZE_MS.getOrNull(dismissCount.coerceAtLeast(1) - 1) ?: return null
        return dismissedAt + snooze
    }
}
