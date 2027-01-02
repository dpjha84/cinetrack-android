package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.MediaType
import com.example.data.model.RegionalDefaults
import com.example.data.model.WatchProviderItem
import com.example.data.model.WatchProviderType
import com.example.data.model.WatchProvidersInfo
import com.example.data.model.WatchStatus

@Entity(
    tableName = "media_items",
    indices = [
        Index("status"),
        Index("isFavorite"),
        Index("customWatchlist"),
        Index("lastWatchedDate"),
        Index("releaseYear")
    ]
)
data class MediaEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mediaType: String, // "MOVIE" or "TV_SHOW"
    val releaseYear: Int,
    val genres: String, // comma separated e.g. "Sci-Fi, Adventure"
    val posterUrl: String,
    val backdropUrl: String,
    val overview: String,
    val directorOrCreator: String,
    val cast: String, // comma separated
    val communityRating: Float,
    val runtimeMinutes: Int,
    val totalSeasons: Int = 0,
    val totalEpisodes: Int = 1,
    val networkOrStudio: String = "",
    val status: String = WatchStatus.NONE.name,
    val userRating: Float = 0f,
    val userReview: String = "",
    val isFavorite: Boolean = false,
    val lastWatchedDate: Long? = null,
    /** When the title was marked Completed; null when unknown (older titles), then lastWatchedDate is used; 0 = seen long ago, in no year (CompletionDate.UNKNOWN). */
    val completedOn: Long? = null,
    val watchedEpisodes: Int = 0,
    val watchedSeasons: Int = 0,
    val customWatchlist: String? = null,
    val isCustom: Boolean = false,
    val originalLanguage: String = "en", // "en", "ja", "ko", "es", "hi", "fr", "de"
    val originCountry: String = "US", // "US", "JP", "KR", "IN", "GB", "ES", "FR", "DE"
    val streamingProviders: String = "", // formatted: "US:Netflix,Prime|GB:BBC iPlayer|..."
    val createdAt: Long = com.example.platform.nowMs(),
    val feedTags: String = "" // comma-separated catalog feeds: POPULAR,NOW_PLAYING,UPCOMING
) {
    fun getMediaTypeEnum(): MediaType {
        return try {
            MediaType.valueOf(mediaType)
        } catch (_: Exception) {
            MediaType.MOVIE
        }
    }

    fun getWatchStatusEnum(): WatchStatus {
        return try {
            WatchStatus.valueOf(status)
        } catch (_: Exception) {
            WatchStatus.NONE
        }
    }

    fun hasFeedTag(tag: String): Boolean {
        if (feedTags.isBlank()) return false
        return feedTags.split(",").any { it.trim().equals(tag, ignoreCase = true) }
    }

    fun getGenreList(): List<String> {
        return if (genres.isBlank()) emptyList() else genres.split(",").map { it.trim() }
    }

    fun getCastList(): List<String> {
        return if (cast.isBlank()) emptyList() else cast.split(",").map { it.trim() }
    }

    val progressFraction: Float
        get() {
            if (getMediaTypeEnum() == MediaType.MOVIE) {
                return if (getWatchStatusEnum() == WatchStatus.COMPLETED) 1f else 0f
            }
            if (totalEpisodes <= 0) return 0f
            return (watchedEpisodes.toFloat() / totalEpisodes).coerceIn(0f, 1f)
        }

    fun getProvidersForRegion(regionCode: String): List<String> {
        // Older versions stored "GLOBAL:Netflix,Prime Video" for titles whose availability was never looked up.
        val blocks = streamingProviders.split("|").filterNot { it.trim().equals("GLOBAL:Netflix,Prime Video", ignoreCase = true) }
        if (blocks.all { it.isBlank() }) return emptyList()
        // The user's own region wins over GLOBAL, wherever each block sits in the string. An empty
        // region block ("IN:") means it was looked up and nothing streams there.
        val regionBlock = blocks.firstOrNull { it.trim().startsWith("${regionCode.trim()}:", ignoreCase = true) }
        val chosen = regionBlock ?: blocks.firstOrNull { it.trim().startsWith("GLOBAL:", ignoreCase = true) }
        return chosen?.substringAfter(":")?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
    }

    /** True when availability in [regionCode] was looked up, even if nothing streams there. */
    fun hasAvailabilityFor(regionCode: String): Boolean =
        regionCode.isNotBlank() &&
            streamingProviders.split("|").any { it.trim().startsWith("${regionCode.trim()}:", ignoreCase = true) }

    fun getWatchProvidersInfo(regionCode: String): WatchProvidersInfo {
        val regionLabel = RegionalDefaults.getRegionLabel(regionCode)
        val names = getProvidersForRegion(regionCode)
        val items = names.mapIndexed { index, name ->
            WatchProviderItem(
                id = index + 1,
                name = name,
                logoUrl = null,
                type = WatchProviderType.STREAM
            )
        }
        return WatchProvidersInfo(
            regionCode = regionCode,
            regionLabel = regionLabel,
            stream = items
        )
    }

    fun getLanguageFlagAndName(): String {
        return RegionalDefaults.getLanguageLabel(originalLanguage)
    }

    fun getOriginFlag(): String {
        // Any country a title comes from, not only the ones with where-to-watch data.
        return RegionalDefaults.flagFor(originCountry)
    }

    fun getUserRatingInStars(): Float {
        if (userRating <= 0f) return 0f
        return if (userRating > 5.0f) (userRating / 2f).coerceIn(0.5f, 5f) else userRating.coerceIn(0.5f, 5f)
    }

    /** The person's own rating as they gave it, 1 to 10; 0 when unrated. Stored in half stars. */
    fun getUserRatingOutOfTen(): Float = getUserRatingInStars() * 2f

    /** "9", or "8.5" when it isn't a whole number. */
    fun getUserRatingNumber(): String = getUserRatingOutOfTen().let { if (it % 1f == 0f) "${it.toInt()}" else com.example.platform.formatDecimals(it, 1, deviceStyle = true) }

    fun getFormattedUserRating(): String {
        if (userRating <= 0f) return "Unrated"
        return "${getUserRatingNumber()} / 10"
    }

    fun isInWatchlist(): Boolean {
        return getWatchStatusEnum() == WatchStatus.PLAN_TO_WATCH ||
                getWatchStatusEnum() != WatchStatus.NONE ||
                customWatchlist != null ||
                isFavorite
    }
}
