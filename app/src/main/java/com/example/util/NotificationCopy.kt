package com.example.util

/**
 * What WatchPilot notifications say (unit tested). Friendly, short, and only claims what the data
 * proves: an episode or season is out, or a saved title now streams on one of the user's apps.
 */
object NotificationCopy {
    data class Text(val title: String, val body: String)

    /** New episodes of one show: [first]..[last] of [season]. [dateLabel] like "9 Dec", or null. */
    fun newEpisodes(
        show: String,
        season: Int,
        first: Int,
        last: Int,
        lastEpisodeName: String,
        dateLabel: String?,
        isToday: Boolean
    ): Text {
        val count = (last - first + 1).coerceAtLeast(1)
        val name = lastEpisodeName.trim().takeIf { it.isNotBlank() && !it.matches(Regex("(?i)episode \\d+")) }
        val premiere = first == 1
        val whenText = when {
            isToday -> "today"
            dateLabel != null -> "on $dateLabel"
            else -> null
        }
        // One episode: "is out today", "came out on 9 Dec", or just "is out".
        val out = if (!isToday && dateLabel != null) "came out on $dateLabel" else "is out" + (whenText?.let { " $it" } ?: "")
        return if (premiere && season > 1) {
            Text(
                title = "🎬 $show Season $season is here",
                body = if (count == 1) {
                    "Episode 1" + (name?.let { " “$it”" } ?: "") + " $out" + ". Ready to dive back in?"
                } else {
                    "Episodes 1–$last dropped" + (whenText?.let { " $it" } ?: "") + ". Clear your evening?"
                }
            )
        } else if (count == 1) {
            Text(
                title = "🍿 New episode of $show",
                body = "S$season E$last" + (name?.let { " “$it”" } ?: "") + " $out" + ". Ready when you are."
            )
        } else {
            Text(
                title = "🍿 $count new episodes of $show",
                body = "S$season E$first–E$last dropped" + (whenText?.let { " $it" } ?: "") + ". Binge time?"
            )
        }
    }

    /** Several shows at once. [lines] are "Show: S1 E13–E16". */
    fun newEpisodesManyShows(lines: List<String>): Text =
        Text(title = "🍿 New episodes on ${lines.size} of your shows", body = lines.joinToString("\n"))

    /** A saved title now streams on one of the user's apps. */
    fun nowOnMyApps(title: String, apps: List<String>): Text {
        val where = apps.take(2).joinToString(" & ").ifBlank { "your apps" }
        return Text(title = "🎉 $title is now on $where", body = "You saved it, now you can stream it. Tonight's plan, sorted.")
    }

    /** A show the user follows started a new season (episode 1 has aired). */
    fun newSeason(title: String, season: Int): Text =
        Text(title = "🎬 Season $season of $title is out", body = "Episode 1 is streaming now. Ready to dive back in?")

    fun manyWatchlistUpdates(lines: List<String>): Text =
        Text(title = "✨ ${lines.size} updates from your watchlist", body = lines.joinToString("\n"))

    /** In-app Alerts feed lines (no emoji, shorter). */
    fun feedNowOnMyApps(apps: List<String>) = "Now streaming on ${apps.take(2).joinToString(" & ")}"
    fun feedNewSeason(season: Int) = "Season $season is out now"
}
