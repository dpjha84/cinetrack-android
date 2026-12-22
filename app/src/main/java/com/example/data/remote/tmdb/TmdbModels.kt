package com.example.data.remote.tmdb

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class TmdbSearchResponse(
    val page: Int = 1,
    val results: List<TmdbMediaDto> = emptyList(),
    @Json(name = "total_pages") val totalPages: Int = 1,
    @Json(name = "total_results") val totalResults: Int = 0
)

@JsonClass(generateAdapter = true)
data class TmdbMediaDto(
    val id: Long,
    val title: String? = null,
    val name: String? = null,
    @Json(name = "media_type") val mediaType: String? = null,
    val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "profile_path") val profilePath: String? = null,
    @Json(name = "known_for_department") val knownForDepartment: String? = null,
    @Json(name = "known_for") val knownFor: List<TmdbKnownForDto>? = null,
    val popularity: Double? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    @Json(name = "genre_ids") val genreIds: List<Int>? = null,
    @Json(name = "original_language") val originalLanguage: String? = null,
    @Json(name = "origin_country") val originCountry: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbKnownForDto(
    val id: Long,
    val title: String? = null,
    val name: String? = null,
    @Json(name = "media_type") val mediaType: String? = null,
    val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    @Json(name = "genre_ids") val genreIds: List<Int>? = null,
    @Json(name = "original_language") val originalLanguage: String? = null,
    @Json(name = "origin_country") val originCountry: List<String>? = null,
    /** Person credits only: the crew department ("Directing", "Production"…); null for acting roles. */
    val department: String? = null,
    val job: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbPersonDetailDto(
    val id: Long,
    val name: String,
    val biography: String? = null,
    val birthday: String? = null,
    @Json(name = "place_of_birth") val placeOfBirth: String? = null,
    @Json(name = "profile_path") val profilePath: String? = null,
    @Json(name = "known_for_department") val knownForDepartment: String? = null,
    @Json(name = "combined_credits") val combinedCredits: TmdbPersonCombinedCreditsDto? = null,
    val images: TmdbImagesResponse? = null
)

@JsonClass(generateAdapter = true)
data class TmdbPersonCombinedCreditsDto(
    val cast: List<TmdbKnownForDto>? = null,
    val crew: List<TmdbKnownForDto>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbExternalIdsDto(
    @Json(name = "imdb_id") val imdbId: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbMovieDetailDto(
    val id: Long,
    val title: String,
    val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "release_date") val releaseDate: String? = null,
    val runtime: Int? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    val genres: List<TmdbGenreDto>? = null,
    @Json(name = "original_language") val originalLanguage: String? = null,
    @Json(name = "production_countries") val productionCountries: List<TmdbCountryDto>? = null,
    @Json(name = "imdb_id") val imdbId: String? = null,
    @Json(name = "external_ids") val externalIds: TmdbExternalIdsDto? = null,
    val credits: TmdbCreditsDto? = null,
    @Json(name = "release_dates") val releaseDates: TmdbReleaseDatesDto? = null,
    @Json(name = "watch/providers") val watchProviders: TmdbWatchProvidersResponse? = null
)

@JsonClass(generateAdapter = true)
data class TmdbReleaseDatesDto(val results: List<TmdbCountryReleasesDto>? = null) {
    fun certificates(): List<Pair<String, String?>> =
        results.orEmpty().flatMap { c -> c.releaseDates.orEmpty().map { c.country to it.certification } }
}

@JsonClass(generateAdapter = true)
data class TmdbCountryReleasesDto(
    @Json(name = "iso_3166_1") val country: String,
    @Json(name = "release_dates") val releaseDates: List<TmdbReleaseDto>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbReleaseDto(val certification: String? = null)

@JsonClass(generateAdapter = true)
data class TmdbContentRatingsDto(val results: List<TmdbContentRatingDto>? = null) {
    fun certificates(): List<Pair<String, String?>> = results.orEmpty().map { it.country to it.rating }
}

@JsonClass(generateAdapter = true)
data class TmdbContentRatingDto(
    @Json(name = "iso_3166_1") val country: String,
    val rating: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbTvDetailDto(
    val id: Long,
    val name: String,
    val overview: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "backdrop_path") val backdropPath: String? = null,
    @Json(name = "first_air_date") val firstAirDate: String? = null,
    @Json(name = "episode_run_time") val episodeRunTime: List<Int>? = null,
    @Json(name = "number_of_seasons") val numberOfSeasons: Int? = null,
    @Json(name = "number_of_episodes") val numberOfEpisodes: Int? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null,
    val genres: List<TmdbGenreDto>? = null,
    @Json(name = "original_language") val originalLanguage: String? = null,
    @Json(name = "origin_country") val originCountry: List<String>? = null,
    @Json(name = "external_ids") val externalIds: TmdbExternalIdsDto? = null,
    val seasons: List<TmdbSeasonSummaryDto>? = null,
    @Json(name = "last_episode_to_air") val lastEpisodeToAir: TmdbEpisodeDto? = null,
    @Json(name = "next_episode_to_air") val nextEpisodeToAir: TmdbEpisodeDto? = null,
    /** "Returning Series", "Ended", "Canceled", … */
    @Json(name = "status") val showStatus: String? = null,
    @Json(name = "content_ratings") val contentRatings: TmdbContentRatingsDto? = null,
    val credits: TmdbCreditsDto? = null,
    @Json(name = "watch/providers") val watchProviders: TmdbWatchProvidersResponse? = null
)

@JsonClass(generateAdapter = true)
data class TmdbCreditsDto(
    val cast: List<TmdbCastDto>? = null,
    val crew: List<TmdbCrewDto>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbCastDto(
    val id: Long? = null,
    val name: String,
    val character: String? = null,
    @Json(name = "profile_path") val profilePath: String? = null,
    @Json(name = "known_for_department") val knownForDepartment: String? = null,
    val popularity: Double? = null
)

@JsonClass(generateAdapter = true)
data class TmdbCrewDto(
    val name: String,
    val job: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbGenreDto(
    val id: Int,
    val name: String
)

@JsonClass(generateAdapter = true)
data class TmdbCountryDto(
    @Json(name = "iso_3166_1") val isoCode: String,
    val name: String
)

@JsonClass(generateAdapter = true)
data class TmdbWatchProvidersResponse(
    val results: Map<String, TmdbCountryProvidersDto>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbProviderListResponse(
    val results: List<TmdbProviderDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbCountryProvidersDto(
    val link: String? = null,
    val flatrate: List<TmdbProviderDto>? = null,
    val rent: List<TmdbProviderDto>? = null,
    val buy: List<TmdbProviderDto>? = null,
    val free: List<TmdbProviderDto>? = null,
    val ads: List<TmdbProviderDto>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbProviderDto(
    @Json(name = "provider_id") val providerId: Int? = null,
    @Json(name = "provider_name") val providerName: String,
    @Json(name = "logo_path") val logoPath: String? = null,
    @Json(name = "display_priority") val displayPriority: Int? = null,
    @Json(name = "display_priorities") val displayPriorities: Map<String, Int>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbVideosResponse(
    val id: Long? = null,
    val results: List<TmdbVideoDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbVideoDto(
    val id: String? = null,
    val key: String,
    val name: String,
    val site: String? = null,
    val size: Int? = null,
    val type: String? = null,
    val official: Boolean? = true,
    @Json(name = "iso_639_1") val iso6391: String? = null,
    @Json(name = "published_at") val publishedAt: String? = null
)

@JsonClass(generateAdapter = true)
data class TmdbSeasonSummaryDto(
    val id: Long? = null,
    val name: String? = null,
    val overview: String? = null,
    @Json(name = "air_date") val airDate: String? = null,
    @Json(name = "episode_count") val episodeCount: Int? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "season_number") val seasonNumber: Int? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null
)

@JsonClass(generateAdapter = true)
data class TmdbSeasonDetailDto(
    val id: Long? = null,
    val name: String? = null,
    val overview: String? = null,
    @Json(name = "air_date") val airDate: String? = null,
    @Json(name = "poster_path") val posterPath: String? = null,
    @Json(name = "season_number") val seasonNumber: Int? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    val episodes: List<TmdbEpisodeDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbEpisodeDto(
    val id: Long? = null,
    val name: String? = null,
    val overview: String? = null,
    @Json(name = "air_date") val airDate: String? = null,
    @Json(name = "episode_number") val episodeNumber: Int,
    @Json(name = "season_number") val seasonNumber: Int,
    val runtime: Int? = null,
    @Json(name = "still_path") val stillPath: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    @Json(name = "vote_count") val voteCount: Int? = null
)


@JsonClass(generateAdapter = true)
data class TmdbReviewsResponse(
    val results: List<TmdbReviewDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TmdbReviewDto(
    val author: String? = null,
    val content: String? = null,
    @Json(name = "created_at") val createdAt: String? = null,
    @Json(name = "author_details") val authorDetails: TmdbReviewAuthorDto? = null
)

@JsonClass(generateAdapter = true)
data class TmdbReviewAuthorDto(
    val rating: Double? = null
)


@JsonClass(generateAdapter = true)
data class TmdbImagesResponse(
    val posters: List<TmdbImageDto>? = null,
    val backdrops: List<TmdbImageDto>? = null,
    val profiles: List<TmdbImageDto>? = null
)

@JsonClass(generateAdapter = true)
data class TmdbImageDto(
    @Json(name = "file_path") val filePath: String? = null,
    @Json(name = "vote_average") val voteAverage: Double? = null,
    val width: Int? = null,
    val height: Int? = null
)
