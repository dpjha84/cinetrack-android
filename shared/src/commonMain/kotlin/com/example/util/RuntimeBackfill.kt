package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.WatchStatus

/**
 * Decides which tracked titles need their real runtime fetched from TMDB.
 *
 * Titles added from list rows never had their details loaded. Before 5.5 they were saved with a made-up
 * runtime (120 min for movies, 50 for series); from 5.5 they are saved with 0 (unknown). Both make
 * "time watched" and Wrapped wrong, so these titles are refreshed with the runtime TMDB actually reports.
 */
object RuntimeBackfill {
    /** Director/creator values written by the list mappers, meaning the details were never loaded. */
    private val placeholderCredits = setOf("", "TMDB Creator", "Official Studio", "Unknown Director", "Unknown Creator")

    fun needsRuntime(m: MediaEntity): Boolean {
        if (m.isCustom || !(m.id.startsWith("tmdb_m_") || m.id.startsWith("tmdb_tv_"))) return false
        if (m.runtimeMinutes <= 0) return true
        if (m.getMediaTypeEnum() != MediaType.MOVIE && m.totalEpisodes <= 0) return true
        val placeholder = if (m.getMediaTypeEnum() == MediaType.MOVIE) 120 else 50
        return m.runtimeMinutes == placeholder && m.directorOrCreator in placeholderCredits
    }

    /**
     * Tracked titles to refresh, the ones that count toward watch time first
     * (completed movies, series with watched episodes), capped at [limit].
     */
    fun candidates(items: List<MediaEntity>, alreadyTried: Set<String>, limit: Int): List<MediaEntity> =
        items.asSequence()
            .filter { it.id !in alreadyTried && needsRuntime(it) }
            .sortedByDescending { countsTowardWatchTime(it) }
            .take(limit)
            .toList()

    private fun countsTowardWatchTime(m: MediaEntity): Boolean =
        if (m.getMediaTypeEnum() == MediaType.MOVIE) m.getWatchStatusEnum() == WatchStatus.COMPLETED
        else m.watchedEpisodes > 0

    /** A series' typical episode length: TMDB's listed run time, else the latest episode's, else unknown (0). */
    fun seriesRuntime(episodeRunTime: List<Int>?, lastEpisodeRuntime: Int?): Int =
        episodeRunTime?.firstOrNull { it > 0 } ?: lastEpisodeRuntime?.takeIf { it > 0 } ?: 0
}
