package com.example.data.repository

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus

/** Pure rules about a title's tracking state. */
object TrackingRules {

    fun hasTvProgress(media: MediaEntity, progress: List<TvProgressEntity>): Boolean =
        media.watchedEpisodes > 0 || progress.any { it.status == "WATCHED" }

    /** A show re-added after being removed returns to where the user had got to. */
    fun statusWhenReAdded(media: MediaEntity): WatchStatus = when {
        media.getMediaTypeEnum() != MediaType.TV_SHOW || media.watchedEpisodes <= 0 -> WatchStatus.PLAN_TO_WATCH
        media.totalEpisodes > 0 && media.watchedEpisodes >= media.totalEpisodes -> WatchStatus.COMPLETED
        else -> WatchStatus.WATCHING
    }

    /** Finished shows still count: a new season is the alert their viewers want most. */
    fun canRaiseAlert(media: MediaEntity): Boolean {
        val status = media.getWatchStatusEnum()
        return status == WatchStatus.PLAN_TO_WATCH ||
            status == WatchStatus.WATCHING ||
            media.isFavorite ||
            (status == WatchStatus.COMPLETED && media.getMediaTypeEnum() == MediaType.TV_SHOW)
    }

    /** Seasons that have started airing. Specials (season 0) and announced seasons are ignored. */
    fun airedSeasonCount(seasons: List<Pair<Int, String?>>, today: String): Int =
        seasons.count { (number, airDate) -> number > 0 && !airDate.isNullOrBlank() && airDate <= today }
}
