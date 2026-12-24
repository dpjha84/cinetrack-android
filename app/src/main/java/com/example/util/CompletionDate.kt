package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus

/**
 * Keeps [MediaEntity.completedOn] truthful: set once when a title becomes Completed, kept while it
 * stays Completed (so rating or favouriting later never moves it), cleared when it leaves Completed.
 * Titles completed before this existed stay null and are dated by their last watch.
 */
object CompletionDate {
    /** Seen at some time in the past ("Tap a few you've enjoyed"): Completed, but not finished this year. */
    const val UNKNOWN = 0L

    fun apply(previous: MediaEntity?, updated: MediaEntity, now: Long): MediaEntity {
        if (updated.status != WatchStatus.COMPLETED.name) return updated.copy(completedOn = null)
        val wasCompleted = previous?.status == WatchStatus.COMPLETED.name
        return if (wasCompleted) updated.copy(completedOn = previous?.completedOn)
        else updated.copy(completedOn = updated.completedOn ?: now)
    }

    /** The date Wrapped counts a finished title in: when it was completed, else when it was last watched. */
    fun finishedAt(m: MediaEntity): Long? = m.completedOn ?: m.lastWatchedDate
}
