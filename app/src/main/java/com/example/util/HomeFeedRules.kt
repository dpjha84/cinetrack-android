package com.example.util

import com.example.data.local.HomeFeedEntryEntity
import com.example.data.local.MediaEntity
import com.example.data.model.MediaType

/** The order of Home's "In cinemas & new episodes" and "Upcoming" lists (unit tested). */
object HomeFeedRules {
    /** A title TMDB hasn't listed for this long has left the list. */
    const val LEAVES_AFTER_MS = 12L * 60 * 60 * 1000

    /**
     * Titles that clear [CatalogQuality] first, the user's country and languages before others, then
     * the most popular films and the newest series. The rest follow by a rating weighed by its votes, so a 10.0 from two votes
     * can't lead. Films and series take turns.
     */
    fun inCinemas(
        items: List<MediaEntity>,
        entries: Map<String, HomeFeedEntryEntity>,
        isLocal: (MediaEntity) -> Boolean
    ): List<MediaEntity> {
        val (good, rest) = items.filter { it.id in entries }.partition {
            val e = entries.getValue(it.id)
            CatalogQuality.worthShowing(e.rating, e.votes, null, "")
        }
        val localFirst = compareByDescending<MediaEntity> { isLocal(it) }
        // Series go by year first: popularity alone fills the row with shows that have run for decades.
        fun year(m: MediaEntity) = if (m.getMediaTypeEnum() == MediaType.MOVIE) 0 else m.releaseYear
        return takeTurns(good.sortedWith(localFirst.thenByDescending(::year).thenByDescending { entries.getValue(it.id).popularity })) +
            takeTurns(rest.sortedWith(localFirst.thenByDescending {
                val e = entries.getValue(it.id)
                CatalogQuality.score(e.rating, e.votes, null, "")
            }))
    }

    /** Nearest date first; no date yet goes last; anything already out is left out. */
    fun upcoming(
        items: List<MediaEntity>,
        entries: Map<String, HomeFeedEntryEntity>,
        today: String,
        isLocal: (MediaEntity) -> Boolean
    ): List<MediaEntity> =
        items.filter { m -> entries[m.id]?.let { it.date.isBlank() || it.date >= today } == true }
            .sortedWith(
                compareBy<MediaEntity> { entries.getValue(it.id).date.ifBlank { "9999" } }
                    .thenByDescending { isLocal(it) }
                    .thenByDescending { entries.getValue(it.id).popularity }
            )

    private fun takeTurns(items: List<MediaEntity>): List<MediaEntity> {
        val (films, series) = items.partition { it.getMediaTypeEnum() == MediaType.MOVIE }
        return TrendingRankPolicy.interleave(listOf(films, series))
    }
}
