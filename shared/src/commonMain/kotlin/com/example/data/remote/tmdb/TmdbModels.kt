package com.example.data.remote.tmdb

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** How TMDB answers are read: what the app doesn't use is skipped, and an empty value counts as left out. */
val TmdbJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
}

@Serializable
data class TmdbSearchResponse(
    val page: Int = 1,
    val results: List<TmdbMediaDto> = emptyList(),
    @SerialName("total_pages") val totalPages: Int = 1,
    @SerialName("total_results") val totalResults: Int = 0
)

@Serializable
data class TmdbMediaDto(
    val id: Long,
    val title: String? = null,
    val name: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    @SerialName("known_for_department") val knownForDepartment: String? = null,
    @SerialName("known_for") val knownFor: List<TmdbKnownForDto>? = null,
    val popularity: Double? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    @SerialName("genre_ids") val genreIds: List<Int>? = null,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("origin_country") val originCountry: List<String>? = null
)

@Serializable
data class TmdbKnownForDto(
    val id: Long,
    val title: String? = null,
    val name: String? = null,
    @SerialName("media_type") val mediaType: String? = null,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    @SerialName("genre_ids") val genreIds: List<Int>? = null,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("origin_country") val originCountry: List<String>? = null,
    /** Person credits only: the crew department ("Directing", "Production"…); null for acting roles. */
    val department: String? = null,
    val job: String? = null
)

@Serializable
data class TmdbPersonDetailDto(
    val id: Long,
    val name: String,
    val biography: String? = null,
    val birthday: String? = null,
    @SerialName("place_of_birth") val placeOfBirth: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    @SerialName("known_for_department") val knownForDepartment: String? = null,
    @SerialName("combined_credits") val combinedCredits: TmdbPersonCombinedCreditsDto? = null,
    val images: TmdbImagesResponse? = null
)

@Serializable
data class TmdbPersonCombinedCreditsDto(
    val cast: List<TmdbKnownForDto>? = null,
    val crew: List<TmdbKnownForDto>? = null
)

@Serializable
data class TmdbExternalIdsDto(
    @SerialName("imdb_id") val imdbId: String? = null
)

@Serializable
data class TmdbMovieDetailDto(
    val id: Long,
    val title: String,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    val runtime: Int? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    val genres: List<TmdbGenreDto>? = null,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("production_countries") val productionCountries: List<TmdbCountryDto>? = null,
    @SerialName("imdb_id") val imdbId: String? = null,
    @SerialName("external_ids") val externalIds: TmdbExternalIdsDto? = null,
    val credits: TmdbCreditsDto? = null,
    @SerialName("release_dates") val releaseDates: TmdbReleaseDatesDto? = null,
    @SerialName("watch/providers") val watchProviders: TmdbWatchProvidersResponse? = null
)

@Serializable
data class TmdbReleaseDatesDto(val results: List<TmdbCountryReleasesDto>? = null) {
    fun certificates(): List<Pair<String, String?>> =
        results.orEmpty().flatMap { c -> c.releaseDates.orEmpty().map { c.country to it.certification } }
}

@Serializable
data class TmdbCountryReleasesDto(
    @SerialName("iso_3166_1") val country: String,
    @SerialName("release_dates") val releaseDates: List<TmdbReleaseDto>? = null
)

@Serializable
data class TmdbReleaseDto(val certification: String? = null)

@Serializable
data class TmdbContentRatingsDto(val results: List<TmdbContentRatingDto>? = null) {
    fun certificates(): List<Pair<String, String?>> = results.orEmpty().map { it.country to it.rating }
}

@Serializable
data class TmdbContentRatingDto(
    @SerialName("iso_3166_1") val country: String,
    val rating: String? = null
)

@Serializable
data class TmdbTvDetailDto(
    val id: Long,
    val name: String,
    val overview: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("backdrop_path") val backdropPath: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("episode_run_time") val episodeRunTime: List<Int>? = null,
    @SerialName("number_of_seasons") val numberOfSeasons: Int? = null,
    @SerialName("number_of_episodes") val numberOfEpisodes: Int? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    val genres: List<TmdbGenreDto>? = null,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("origin_country") val originCountry: List<String>? = null,
    @SerialName("external_ids") val externalIds: TmdbExternalIdsDto? = null,
    val seasons: List<TmdbSeasonSummaryDto>? = null,
    @SerialName("last_episode_to_air") val lastEpisodeToAir: TmdbEpisodeDto? = null,
    @SerialName("next_episode_to_air") val nextEpisodeToAir: TmdbEpisodeDto? = null,
    /** "Returning Series", "Ended", "Canceled", … */
    @SerialName("status") val showStatus: String? = null,
    @SerialName("content_ratings") val contentRatings: TmdbContentRatingsDto? = null,
    val credits: TmdbCreditsDto? = null,
    @SerialName("watch/providers") val watchProviders: TmdbWatchProvidersResponse? = null
)

@Serializable
data class TmdbCreditsDto(
    val cast: List<TmdbCastDto>? = null,
    val crew: List<TmdbCrewDto>? = null
)

@Serializable
data class TmdbCastDto(
    val id: Long? = null,
    val name: String,
    val character: String? = null,
    @SerialName("profile_path") val profilePath: String? = null,
    @SerialName("known_for_department") val knownForDepartment: String? = null,
    val popularity: Double? = null
)

@Serializable
data class TmdbCrewDto(
    val name: String,
    val job: String? = null
)

@Serializable
data class TmdbGenreDto(
    val id: Int,
    val name: String
)

@Serializable
data class TmdbCountryDto(
    @SerialName("iso_3166_1") val isoCode: String,
    val name: String
)

@Serializable
data class TmdbWatchProvidersResponse(
    val results: Map<String, TmdbCountryProvidersDto>? = null
)

@Serializable
data class TmdbProviderListResponse(
    val results: List<TmdbProviderDto> = emptyList()
)

@Serializable
data class TmdbCountryProvidersDto(
    val link: String? = null,
    val flatrate: List<TmdbProviderDto>? = null,
    val rent: List<TmdbProviderDto>? = null,
    val buy: List<TmdbProviderDto>? = null,
    val free: List<TmdbProviderDto>? = null,
    val ads: List<TmdbProviderDto>? = null
)

@Serializable
data class TmdbProviderDto(
    @SerialName("provider_id") val providerId: Int? = null,
    @SerialName("provider_name") val providerName: String,
    @SerialName("logo_path") val logoPath: String? = null,
    @SerialName("display_priority") val displayPriority: Int? = null,
    @SerialName("display_priorities") val displayPriorities: Map<String, Int>? = null
)

@Serializable
data class TmdbVideosResponse(
    val id: Long? = null,
    val results: List<TmdbVideoDto> = emptyList()
)

@Serializable
data class TmdbVideoDto(
    val id: String? = null,
    val key: String,
    val name: String,
    val site: String? = null,
    val size: Int? = null,
    val type: String? = null,
    val official: Boolean? = true,
    @SerialName("iso_639_1") val iso6391: String? = null,
    @SerialName("published_at") val publishedAt: String? = null
)

@Serializable
data class TmdbSeasonSummaryDto(
    val id: Long? = null,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("air_date") val airDate: String? = null,
    @SerialName("episode_count") val episodeCount: Int? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("season_number") val seasonNumber: Int? = null,
    @SerialName("vote_average") val voteAverage: Double? = null
)

@Serializable
data class TmdbSeasonDetailDto(
    val id: Long? = null,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("air_date") val airDate: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("season_number") val seasonNumber: Int? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    val episodes: List<TmdbEpisodeDto> = emptyList()
)

@Serializable
data class TmdbEpisodeDto(
    val id: Long? = null,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("air_date") val airDate: String? = null,
    @SerialName("episode_number") val episodeNumber: Int,
    @SerialName("season_number") val seasonNumber: Int,
    val runtime: Int? = null,
    @SerialName("still_path") val stillPath: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    @SerialName("vote_count") val voteCount: Int? = null
)


@Serializable
data class TmdbReviewsResponse(
    val results: List<TmdbReviewDto> = emptyList()
)

@Serializable
data class TmdbReviewDto(
    val author: String? = null,
    val content: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("author_details") val authorDetails: TmdbReviewAuthorDto? = null
)

@Serializable
data class TmdbReviewAuthorDto(
    val rating: Double? = null
)


@Serializable
data class TmdbImagesResponse(
    val posters: List<TmdbImageDto>? = null,
    val backdrops: List<TmdbImageDto>? = null,
    val profiles: List<TmdbImageDto>? = null
)

@Serializable
data class TmdbImageDto(
    @SerialName("file_path") val filePath: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    val width: Int? = null,
    val height: Int? = null
)
