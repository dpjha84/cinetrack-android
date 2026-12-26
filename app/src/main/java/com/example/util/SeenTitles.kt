package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Titles most people have probably seen, for "Tap a few you've enjoyed" and "Seen any of these?"
 * (unit tested). Popularity gave films that are only just out and daily talk shows; the number of
 * votes on TMDB says how many people have watched something.
 */
object SeenTitles {
    const val MIN_VOTES = 20
    const val MIN_RATING = 6.5

    /** TMDB TV genres left out: news, soap, talk. */
    const val WITHOUT_TV_GENRES = "10763,10766,10767"

    const val LIMIT = 60

    /** How many titles "Seen any of these?" shows at once. */
    const val SLOTS = 3

    /** From this many titles in the library the taste is known, and "Seen any of these?" stops. */
    const val ENOUGH_TITLES = 10

    /** The latest release date offered, "yyyy-MM-dd": a year ago, so there was time to watch it. */
    fun releasedBy(nowMs: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = nowMs; add(Calendar.YEAR, -1) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(c.timeInMillis))
    }

    /**
     * One list from the lists asked for (movies and series per language, first language first), taking
     * one title from each in turn, so no language or kind fills the first screen.
     */
    fun mix(lists: List<List<MediaEntity>>, limit: Int = LIMIT): List<MediaEntity> {
        val longest = lists.maxOfOrNull { it.size } ?: 0
        return (0 until longest).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }
            .filter { it.posterUrl.isNotBlank() }
            .distinctBy { it.id }
            .take(limit)
    }

    private fun known(library: List<MediaEntity>): Set<String> =
        library.filter { it.isFavorite || it.userRating > 0f || it.getWatchStatusEnum() != WatchStatus.NONE }
            .mapTo(HashSet()) { it.id }

    /** The first titles to ask about: not in the library and not among the picks on screen. */
    fun first(pool: List<MediaEntity>, library: List<MediaEntity>, picks: Set<String>): List<MediaEntity> {
        val skip = known(library) + picks
        return pool.filter { it.id !in skip }.take(SLOTS)
    }

    /**
     * [slots] after [tapped] was saved: another title takes its place, the others don't move. The
     * place closes when nothing is left. [shown] holds every title offered so far.
     */
    fun replace(
        slots: List<MediaEntity>, tapped: String, pool: List<MediaEntity>,
        library: List<MediaEntity>, shown: Set<String>
    ): List<MediaEntity> {
        val skip = known(library) + shown + slots.map { it.id } + tapped
        val next = pool.firstOrNull { it.id !in skip }
        return slots.mapNotNull { if (it.id == tapped) next else it }
    }
}
