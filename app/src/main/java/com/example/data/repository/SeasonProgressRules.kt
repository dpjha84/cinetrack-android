package com.example.data.repository

import com.example.data.model.TvWatchStatus
import com.example.data.model.WatchStatus

/** Pure rules for season and episode progress (unit tested). */
object SeasonProgressRules {
    private val isoDate = Regex("\\d{4}-\\d{2}-\\d{2}")

    /** An episode without a usable air date counts as aired. [today] is yyyy-MM-dd. */
    fun hasAired(airDate: String, today: String): Boolean =
        !isoDate.matches(airDate) || airDate <= today

    /** What a season shows: "Watched" only when every episode is ticked. */
    fun seasonStatus(stored: TvWatchStatus, watched: Int, total: Int): TvWatchStatus = when {
        total > 0 && watched >= total -> TvWatchStatus.WATCHED
        watched > 0 && (stored == TvWatchStatus.UNWATCHED || stored == TvWatchStatus.WATCHED) -> TvWatchStatus.WATCHING
        watched == 0 && stored == TvWatchStatus.WATCHED -> TvWatchStatus.UNWATCHED
        else -> stored
    }

    /**
     * The show's status once its last watched episode has been cleared. [earlier] is the status it
     * had before anything was ticked, or null when that is not known.
     */
    fun statusAfterClearing(current: WatchStatus, earlier: WatchStatus?): WatchStatus =
        if (current == WatchStatus.ON_HOLD || current == WatchStatus.DROPPED) current
        else earlier ?: WatchStatus.PLAN_TO_WATCH

    /** An episode by number and air date (yyyy-MM-dd, or blank when unknown). */
    data class EpisodeRef(val episodeNumber: Int, val airDate: String)

    /**
     * Every aired episode from the first season up to and including [targetSeason] x
     * [targetEpisode], as season to episode pairs. Specials (season 0) are left out.
     */
    fun episodesUpTo(
        seasons: Map<Int, List<EpisodeRef>>,
        targetSeason: Int,
        targetEpisode: Int,
        today: String
    ): List<Pair<Int, Int>> = seasons.keys
        .filter { it in 1..targetSeason }
        .sorted()
        .flatMap { season ->
            seasons.getValue(season)
                .filter { season < targetSeason || it.episodeNumber <= targetEpisode }
                .filter { it.episodeNumber > 0 && hasAired(it.airDate, today) }
                .map { season to it.episodeNumber }
                .distinct()
                .sortedBy { it.second }
        }
}
