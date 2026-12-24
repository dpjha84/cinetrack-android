package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus

/** What a tick on "Tap a few you've enjoyed" or "Seen any of these?" saves (unit tested). */
object EnjoyedTitle {
    fun apply(media: MediaEntity, enjoyed: Boolean): MediaEntity {
        val updated = media.copy(isFavorite = enjoyed)
        if (media.getMediaTypeEnum() != MediaType.MOVIE) return updated
        val status = media.getWatchStatusEnum()
        return when {
            enjoyed && status == WatchStatus.NONE -> updated.copy(
                status = WatchStatus.COMPLETED.name,
                completedOn = CompletionDate.UNKNOWN,
                watchedEpisodes = media.totalEpisodes
            )
            // Unticked: only what the tick itself had marked goes back.
            !enjoyed && status == WatchStatus.COMPLETED && media.completedOn == CompletionDate.UNKNOWN ->
                updated.copy(status = WatchStatus.NONE.name, completedOn = null, watchedEpisodes = 0)
            else -> updated
        }
    }
}
