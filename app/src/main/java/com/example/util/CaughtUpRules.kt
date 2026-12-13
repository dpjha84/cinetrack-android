package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus

/**
 * "Caught up": the person has seen the latest aired episode of a show that is still going, so there is
 * nothing to watch until the next one. Those shows wait at the end of the Watching list with their next date
 * instead of looking unfinished next to shows that do have an episode ready.
 */
object CaughtUpRules {

    /** What TMDB says about a series' latest and next episode. */
    data class Airing(
        val lastSeason: Int,
        val lastEpisode: Int,
        val nextAirDate: String?,
        val nextSeason: Int?,
        val nextEpisode: Int?,
        val nextEpisodeName: String? = null
    )

    data class State(
        val caughtUp: Boolean,
        val nextAirDate: String?,
        val nextSeason: Int?,
        val nextEpisode: Int?
    )

    fun watchedEpisodes(progress: List<TvProgressEntity>): Set<Pair<Int, Int>> =
        progress
            .filter { it.seasonNumber > 0 && it.episodeNumber > 0 && it.status == "WATCHED" }
            .map { it.seasonNumber to it.episodeNumber }
            .toSet()

    /** Null when we can't tell (no TMDB answer, or the latest aired episode is a special). */
    fun stateFor(airing: Airing?, watched: Set<Pair<Int, Int>>): State? {
        if (airing == null || airing.lastSeason <= 0 || airing.lastEpisode <= 0) return null
        return State(
            caughtUp = (airing.lastSeason to airing.lastEpisode) in watched,
            nextAirDate = airing.nextAirDate?.takeIf { it.isNotBlank() },
            nextSeason = airing.nextSeason,
            nextEpisode = airing.nextEpisode
        )
    }

    fun isWatchingSeries(media: MediaEntity): Boolean =
        media.getMediaTypeEnum() == MediaType.TV_SHOW && media.getWatchStatusEnum() == WatchStatus.WATCHING

    /**
     * "Next episode" order: titles with something to watch now (most recent first), then caught-up shows by
     * their next air date (soonest first), then caught-up shows with no date yet.
     */
    fun sortByNextEpisode(items: List<MediaEntity>, states: Map<String, State>): List<MediaEntity> {
        val (waiting, ready) = items.partition { states[it.id]?.caughtUp == true }
        val readySorted = ready.sortedByDescending { it.lastWatchedDate ?: it.createdAt }
        val waitingSorted = waiting.sortedWith(
            compareBy<MediaEntity> { states[it.id]?.nextAirDate == null }
                .thenBy { states[it.id]?.nextAirDate.orEmpty() }
                .thenByDescending { it.lastWatchedDate ?: it.createdAt }
        )
        return readySorted + waitingSorted
    }
}
