package com.example.util

/** Pure rules for new episode alerts (unit tested). */
object EpisodeAlertRules {
    const val FREE_SHOW_LIMIT = 3

    enum class ToggleResult { ADDED, REMOVED, LIMIT_REACHED }

    fun toggle(selected: List<String>, showId: String, isPro: Boolean): Pair<List<String>, ToggleResult> = when {
        showId in selected -> (selected - showId) to ToggleResult.REMOVED
        !isPro && selected.size >= FREE_SHOW_LIMIT -> selected to ToggleResult.LIMIT_REACHED
        else -> (selected + showId) to ToggleResult.ADDED
    }

    /**
     * Shows to check: the ones the user picked (first three on Free, so a lapsed Pro keeps
     * some), plus every show being watched when Pro alerts are switched on.
     */
    fun showsToCheck(
        selected: List<String>,
        watching: List<String>,
        isPro: Boolean,
        proAlertsOn: Boolean
    ): List<String> {
        val picked = if (isPro) selected else selected.take(FREE_SHOW_LIMIT)
        return if (isPro && proAlertsOn) (picked + watching).distinct() else picked
    }

    /** Orders episodes so a later one always has a larger key. */
    fun episodeKey(season: Int, episode: Int): Long = season * 100_000L + episode

    /** The first look at a show only records where it is; later episodes notify. */
    fun isNewEpisode(previousKey: Long?, latestKey: Long): Boolean =
        previousKey != null && latestKey > previousKey

    /**
     * First episode number, in [season], that came out since [previousKey]. Shows that drop several
     * episodes at once (E13 to E16 on one day) are reported as one range, not just the last one.
     * A new season counts from its first episode.
     */
    fun firstNewEpisode(previousKey: Long, season: Int, episode: Int): Int {
        val previousSeason = (previousKey / 100_000L).toInt()
        val previousEpisode = (previousKey % 100_000L).toInt()
        val first = if (previousSeason == season) previousEpisode + 1 else 1
        return first.coerceIn(1, episode.coerceAtLeast(1))
    }
}
