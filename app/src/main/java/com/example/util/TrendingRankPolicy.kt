package com.example.util

import com.example.data.local.MediaEntity

/**
 * Orders the Home "Trending" list by rank, not by chance: the sources are already sorted by
 * popularity, so this only merges them, removes duplicates, and moves titles the user has
 * finished to the end.
 */
object TrendingRankPolicy {

    const val DEFAULT_LIMIT = 40

    /** Takes one title from each list in turn, keeping each list's own order and skipping repeats. */
    fun interleave(lists: List<List<MediaEntity>>): List<MediaEntity> {
        val seen = HashSet<String>()
        val longest = lists.maxOfOrNull { it.size } ?: 0
        return buildList {
            for (i in 0 until longest) {
                lists.forEach { list -> list.getOrNull(i)?.let { if (seen.add(it.id)) add(it) } }
            }
        }
    }

    /**
     * Regional titles lead (they are what the user's own country is watching), global trending
     * follows in turn. Finished titles go last; rank is kept inside both groups.
     */
    fun blend(
        regional: List<MediaEntity>,
        global: List<MediaEntity>,
        watchedIds: Set<String> = emptySet(),
        limit: Int = DEFAULT_LIMIT
    ): List<MediaEntity> {
        val merged = interleave(listOf(regional, global))
        val (watched, unwatched) = merged.partition { it.id in watchedIds }
        return (unwatched + watched).take(limit)
    }
}
