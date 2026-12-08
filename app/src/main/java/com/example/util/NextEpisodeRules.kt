package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus

/** What the home-screen widget says. It only states what the person's own progress proves. */
object NextEpisodeRules {
    data class Entry(val mediaId: String, val title: String, val upNext: String?)

    fun pick(media: List<MediaEntity>, progress: List<TvProgressEntity>): Entry? {
        val show = media
            .filter { it.getMediaTypeEnum() == MediaType.TV_SHOW && it.getWatchStatusEnum() == WatchStatus.WATCHING }
            .maxByOrNull { it.lastWatchedDate ?: 0L } ?: return null
        return Entry(show.id, show.title, upNext(show, progress.filter { it.mediaId == show.id }))
    }

    fun upNext(show: MediaEntity, progress: List<TvProgressEntity>): String? {
        val unwatched = progress
            .filter { it.seasonNumber > 0 && it.episodeNumber > 0 && it.status != "WATCHED" }
            .minWithOrNull(compareBy({ it.seasonNumber }, { it.episodeNumber }))
        if (unwatched != null) return "Up next: S${unwatched.seasonNumber} E${unwatched.episodeNumber}"
        if (show.totalEpisodes > 0 && show.watchedEpisodes < show.totalEpisodes) {
            return "Up next: episode ${show.watchedEpisodes + 1} of ${show.totalEpisodes}"
        }
        return null
    }
}
