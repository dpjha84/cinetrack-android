package com.example.util

/**
 * Which onboarding or win-back reminder, if any, takes the evening slot (unit tested).
 * New people get three, one each on day 1, 3 and 6: tonight's picks while they have few titles,
 * the upcoming calendar, then a pick for tonight. People who stop opening the app
 * get one reminder after a week away and one after two weeks, then nothing more until they return.
 */
object LifecycleNudgeRules {

    enum class Kind(val analyticsType: String) {
        BUILD_LIBRARY("lifecycle_day1"),
        CALENDAR("lifecycle_day3"),
        TONIGHT("lifecycle_day6"),
        WIN_BACK_WEEK("winback_7"),
        WIN_BACK_FORTNIGHT("winback_14")
    }

    /** Where a tap leads. */
    enum class Destination { HOME, CALENDAR, TONIGHT }

    data class Input(
        val daysSinceInstall: Int,
        val daysSinceOpen: Int,
        val trackedCount: Int,
        val watchingCount: Int,
        val watchlistCount: Int,
        val signedIn: Boolean,
        /** Early reminders already sent; each is sent once per install. */
        val sent: Set<Kind>,
        /** Win-back reminders already sent since the last visit: 0, 1 (a week) or 2 (two weeks). */
        val winBackStage: Int
    )

    data class Copy(val title: String, val body: String, val destination: Destination)

    const val WIN_BACK_WEEK_DAYS = 7
    const val WIN_BACK_FORTNIGHT_DAYS = 14

    fun pick(input: Input): Kind? {
        with(input) {
            if (daysSinceOpen >= WIN_BACK_FORTNIGHT_DAYS && winBackStage < 2) return Kind.WIN_BACK_FORTNIGHT
            if (daysSinceOpen >= WIN_BACK_WEEK_DAYS && winBackStage < 1) return Kind.WIN_BACK_WEEK
            if (daysSinceInstall in 1..2 && Kind.BUILD_LIBRARY !in sent && trackedCount < OnboardingTitleGoal.TARGET) {
                return Kind.BUILD_LIBRARY
            }
            if (daysSinceInstall in 3..5 && Kind.CALENDAR !in sent && trackedCount > 0) return Kind.CALENDAR
            if (daysSinceInstall in 6..8 && Kind.TONIGHT !in sent && signedIn) return Kind.TONIGHT
        }
        return null
    }

    /** The win-back stage to store after sending [kind]; unchanged for early reminders. */
    fun stageAfter(kind: Kind, currentStage: Int): Int = when (kind) {
        Kind.WIN_BACK_WEEK -> maxOf(currentStage, 1)
        Kind.WIN_BACK_FORTNIGHT -> 2
        else -> currentStage
    }

    /** [canOpenTonight]: false for a guest with no free Tonight sessions left, who would only be asked to sign in. */
    fun copy(
        kind: Kind,
        trackedCount: Int,
        watchingCount: Int,
        watchlistCount: Int,
        canOpenTonight: Boolean
    ): Copy = when (kind) {
        Kind.BUILD_LIBRARY -> if (canOpenTonight) Copy(
            "What to watch tonight?",
            "Pick a mood and time, and get 3 picks for tonight.",
            Destination.TONIGHT
        ) else Copy("Something new to watch", TRENDING_BODY, Destination.HOME)
        Kind.CALENDAR -> Copy(
            "Your week ahead",
            "See when new episodes and releases from your list arrive, all in one calendar.",
            Destination.CALENDAR
        )
        Kind.TONIGHT -> Copy(
            "Can't decide what to watch?",
            "Pick a mood and how much time you have. WatchPilot finds something on your apps.",
            Destination.TONIGHT
        )
        Kind.WIN_BACK_WEEK, Kind.WIN_BACK_FORTNIGHT -> Copy(
            if (kind == Kind.WIN_BACK_WEEK) "Catch up on your list" else "We saved your spot",
            winBackBody(watchingCount, watchlistCount),
            if (trackedCount > 0) Destination.CALENDAR else Destination.HOME
        )
    }

    private fun winBackBody(watchingCount: Int, watchlistCount: Int): String = when {
        watchingCount == 1 -> "New episodes may be out for the show you're watching. See what's coming this week."
        watchingCount > 1 -> "New episodes may be out for the $watchingCount shows you're watching. See what's coming this week."
        watchlistCount == 1 -> "1 title is waiting on your watchlist. See what's coming this week."
        watchlistCount > 1 -> "$watchlistCount titles are waiting on your watchlist. See what's coming this week."
        else -> TRENDING_BODY
    }

    private const val TRENDING_BODY = "See what's new and trending this week, picked for your taste."
}
