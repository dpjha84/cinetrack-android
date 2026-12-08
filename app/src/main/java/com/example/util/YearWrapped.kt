package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.local.TvProgressEntity
import com.example.data.model.DecadeStat
import com.example.data.model.GenreStat
import com.example.data.model.MediaType
import com.example.data.model.ViewingStats
import com.example.data.model.WatchStatus
import java.util.Calendar
import java.util.TimeZone

/**
 * Viewing stats for one calendar year. Movies count by the date they were marked watched,
 * episodes by the date each one was logged.
 */
object YearWrapped {
    /** More episodes than this logged in the same instant count as a bulk mark. */
    const val BULK_MARK_EPISODES = 30

    /** In January the year people want to share is the one that just ended. */
    fun wrappedYear(now: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): Int {
        val calendar = Calendar.getInstance(zone).apply { timeInMillis = now }
        val year = calendar.get(Calendar.YEAR)
        return if (calendar.get(Calendar.MONTH) == Calendar.JANUARY) year - 1 else year
    }

    /** Wrapped is promoted on Home in December and January. */
    fun isSeason(now: Long = System.currentTimeMillis(), zone: TimeZone = TimeZone.getDefault()): Boolean {
        val month = Calendar.getInstance(zone).apply { timeInMillis = now }.get(Calendar.MONTH)
        return month == Calendar.DECEMBER || month == Calendar.JANUARY
    }

    fun hasActivity(stats: ViewingStats): Boolean =
        stats.completedMoviesCount > 0 || stats.completedShowsCount > 0 || stats.totalEpisodesLogged > 0

    fun statsFor(
        year: Int,
        items: List<MediaEntity>,
        progress: List<TvProgressEntity>,
        zone: TimeZone = TimeZone.getDefault()
    ): ViewingStats {
        val calendar = Calendar.getInstance(zone)
        fun inYear(time: Long?): Boolean {
            if (time == null || time <= 0L) return false
            calendar.timeInMillis = time
            return calendar.get(Calendar.YEAR) == year
        }

        // Marking a whole show watched, such as when setting up the library, stamps every
        // episode in the same instant. That is catching up on the past, not a year of viewing.
        val thisYear = progress.filter { it.episodeNumber > 0 && it.status == "WATCHED" && inYear(it.updatedAt) }
        val bulkMarked = thisYear
            .groupingBy { it.mediaId to it.updatedAt }.eachCount()
            .filterValues { it > BULK_MARK_EPISODES }.keys
        val episodesByShow = thisYear
            .filterNot { (it.mediaId to it.updatedAt) in bulkMarked }
            .groupingBy { it.mediaId }
            .eachCount()

        val movies = items.filter {
            it.getMediaTypeEnum() == MediaType.MOVIE &&
                it.getWatchStatusEnum() == WatchStatus.COMPLETED &&
                inYear(CompletionDate.finishedAt(it))
        }
        val shows = items.filter { it.getMediaTypeEnum() != MediaType.MOVIE && it.id in episodesByShow }
        val finishedShows = shows.count {
            it.getWatchStatusEnum() == WatchStatus.COMPLETED && inYear(CompletionDate.finishedAt(it))
        }
        val watched = movies + shows

        val minutes = movies.sumOf { it.runtimeMinutes.toLong() } +
            shows.sumOf { (episodesByShow[it.id] ?: 0).toLong() * it.runtimeMinutes }
        val rated = watched.filter { it.userRating > 0f }
        val share = { count: Int -> if (watched.isEmpty()) 0f else count.toFloat() / watched.size }

        val genres = watched.flatMap { it.getGenreList() }
            .groupingBy { it }.eachCount().entries
            .sortedByDescending { it.value }.take(5)
            .map { GenreStat(it.key, it.value, share(it.value)) }
        val decades = watched
            .filter { it.releaseYear > 0 }
            .groupingBy {
                when {
                    it.releaseYear >= 2020 -> "2020s"
                    it.releaseYear >= 2010 -> "2010s"
                    it.releaseYear >= 2000 -> "2000s"
                    it.releaseYear >= 1990 -> "1990s"
                    else -> "Classics"
                }
            }
            .eachCount().entries
            .sortedByDescending { it.value }
            .map { DecadeStat(it.key, it.value, share(it.value)) }

        // Thresholds are for a single year, so lower than the all-time ranks.
        val (rank, badge) = when {
            minutes >= 10000 -> "Cinema Legend" to "🏆"
            minutes >= 5000 -> "Master Cinephile" to "🌟"
            minutes >= 2500 -> "Binge Specialist" to "🍿"
            minutes >= 750 -> "Movie Buff" to "🎞️"
            else -> "Film Explorer" to "🎬"
        }

        return ViewingStats(
            totalTimeMinutes = minutes,
            completedMoviesCount = movies.size,
            completedShowsCount = finishedShows,
            totalEpisodesLogged = episodesByShow.values.sum(),
            averageUserRating = if (rated.isEmpty()) 0f else rated.map { it.userRating }.average().toFloat(),
            ratedItemsCount = rated.size,
            topGenres = genres,
            decadeBreakdown = decades,
            cinephileRank = rank,
            cinephileBadge = badge
        )
    }
}
