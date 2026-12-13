package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus

/**
 * The last onboarding step asks for a few titles, so Home, Today, alerts and the widget have
 * something to show on the first day instead of an empty library.
 */
object OnboardingTitleGoal {
    const val TARGET = 3

    /** Titles put in the library (any status) or hearted. */
    fun addedCount(media: List<MediaEntity>): Int =
        media.count { it.isFavorite || it.getWatchStatusEnum() != WatchStatus.NONE }

    fun progress(count: Int): Float = (count.toFloat() / TARGET).coerceIn(0f, 1f)

    fun reached(count: Int): Boolean = count >= TARGET

    /** Titles matching the picked genres come first; otherwise the original (popularity) order is kept. */
    fun rankForTaste(titles: List<MediaEntity>, genres: Set<String>): List<MediaEntity> {
        if (genres.isEmpty() || titles.size < 2) return titles
        val wanted = genres.map(::normalize).filter { it.isNotEmpty() }.toSet()
        if (wanted.isEmpty()) return titles
        return titles.withIndex()
            .sortedWith(
                compareByDescending<IndexedValue<MediaEntity>> { matches(it.value, wanted) }
                    .thenBy { it.index }
            )
            .map { it.value }
    }

    private fun matches(media: MediaEntity, wanted: Set<String>): Int =
        media.genres.split(',', '&')
            .map(::normalize)
            .filter { it.isNotEmpty() }
            .distinct()
            .count { it in wanted }

    // TMDB says "Science Fiction" for movies and "Sci-Fi & Fantasy" for shows; onboarding says "Sci-Fi".
    private fun normalize(genre: String): String {
        val letters = genre.lowercase().filter { it.isLetter() }
        return if (letters == "sciencefiction") "scifi" else letters
    }
}
