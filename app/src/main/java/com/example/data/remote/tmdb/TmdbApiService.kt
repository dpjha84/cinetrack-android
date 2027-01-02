package com.example.data.remote.tmdb

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** [TmdbApi] over Retrofit, for phones and TVs. Left-out values are decided in [TmdbApi]. */
interface TmdbApiService : TmdbApi {

    @GET("trending/all/day")
    override suspend fun getTrendingAllDay(
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("trending/all/week")
    override suspend fun getTrendingAllWeek(
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("movie/now_playing")
    override suspend fun getNowPlayingMovies(
        @Query("api_key") apiKey: String,
        @Query("region") region: String?,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("movie/upcoming")
    override suspend fun getUpcomingMovies(
        @Query("api_key") apiKey: String,
        @Query("region") region: String?,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("tv/on_the_air")
    override suspend fun getOnTheAirTv(
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("tv/airing_today")
    override suspend fun getAiringTodayTv(
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("search/multi")
    override suspend fun searchMulti(
        @Query("api_key") apiKey: String,
        @Query("query") query: String,
        @Query("language") language: String?,
        @Query("region") region: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("search/person")
    override suspend fun searchPerson(
        @Query("api_key") apiKey: String,
        @Query("query") query: String,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("movie/popular")
    override suspend fun getPopularMovies(
        @Query("api_key") apiKey: String,
        @Query("region") region: String?,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("tv/popular")
    override suspend fun getPopularTv(
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("movie/top_rated")
    override suspend fun getTopRatedMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("region") region: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("tv/top_rated")
    override suspend fun getTopRatedTv(
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("person/popular")
    override suspend fun getPopularPeople(
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("discover/movie")
    override suspend fun discoverMovies(
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("region") region: String?,
        @Query("watch_region") watchRegion: String?,
        @Query("with_origin_country") withOriginCountry: String?,
        @Query("with_original_language") withLanguage: String?,
        @Query("with_genres") withGenres: String?,
        @Query("with_people") withPeople: String?,
        @Query("with_cast") withCast: String?,
        @Query("with_crew") withCrew: String?,
        @Query("primary_release_date.gte") primaryReleaseDateGte: String?,
        @Query("primary_release_date.lte") primaryReleaseDateLte: String?,
        @Query("sort_by") sortBy: String,
        @Query("page") page: Int,
        @Query("with_watch_providers") withWatchProviders: String?,
        @Query("with_watch_monetization_types") withMonetizationTypes: String?,
        @Query("vote_count.gte") voteCountGte: Int?,
        @Query("vote_average.gte") voteAverageGte: Double?,
        @Query("with_runtime.lte") runtimeLte: Int?
    ): TmdbSearchResponse

    @GET("discover/tv")
    override suspend fun discoverTv(
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("watch_region") region: String?,
        @Query("with_origin_country") withOriginCountry: String?,
        @Query("with_original_language") withLanguage: String?,
        @Query("with_genres") withGenres: String?,
        @Query("first_air_date.gte") firstAirDateGte: String?,
        @Query("first_air_date.lte") firstAirDateLte: String?,
        @Query("sort_by") sortBy: String,
        @Query("page") page: Int,
        @Query("with_watch_providers") withWatchProviders: String?,
        @Query("with_watch_monetization_types") withMonetizationTypes: String?,
        @Query("air_date.gte") airDateGte: String?,
        @Query("vote_count.gte") voteCountGte: Int?,
        @Query("vote_average.gte") voteAverageGte: Double?,
        @Query("air_date.lte") airDateLte: String?,
        @Query("without_genres") withoutGenres: String?,
        @Query("with_keywords") withKeywords: String?,
        /** 2 = miniseries. */
        @Query("with_type") withType: String?,
        @Query("with_runtime.lte") runtimeLte: Int?
    ): TmdbSearchResponse

    @GET("movie/{movie_id}")
    override suspend fun getMovieDetails(
        @Path("movie_id") movieId: Long,
        @Query("api_key") apiKey: String,
        @Query("append_to_response") appendToResponse: String
    ): TmdbMovieDetailDto

    @GET("tv/{series_id}")
    override suspend fun getTvDetails(
        @Path("series_id") seriesId: Long,
        @Query("api_key") apiKey: String,
        @Query("append_to_response") appendToResponse: String
    ): TmdbTvDetailDto

    @GET("person/{person_id}")
    override suspend fun getPersonDetails(
        @Path("person_id") personId: Long,
        @Query("api_key") apiKey: String,
        @Query("append_to_response") appendToResponse: String
    ): TmdbPersonDetailDto

    @GET("watch/providers/movie")
    override suspend fun getMovieProviderList(
        @Query("watch_region") region: String?,
        @Query("api_key") apiKey: String
    ): TmdbProviderListResponse

    @GET("watch/providers/tv")
    override suspend fun getTvProviderList(
        @Query("watch_region") region: String?,
        @Query("api_key") apiKey: String
    ): TmdbProviderListResponse

    @GET("movie/{movie_id}/watch/providers")
    override suspend fun getMovieWatchProviders(
        @Path("movie_id") movieId: Long,
        @Query("api_key") apiKey: String
    ): TmdbWatchProvidersResponse

    @GET("tv/{series_id}/watch/providers")
    override suspend fun getTvWatchProviders(
        @Path("series_id") seriesId: Long,
        @Query("api_key") apiKey: String
    ): TmdbWatchProvidersResponse

    @GET("movie/{movie_id}/videos")
    override suspend fun getMovieVideos(
        @Path("movie_id") movieId: Long,
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("include_video_language") includeVideoLanguage: String?
    ): TmdbVideosResponse

    @GET("tv/{series_id}/videos")
    override suspend fun getTvVideos(
        @Path("series_id") seriesId: Long,
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("include_video_language") includeVideoLanguage: String?
    ): TmdbVideosResponse

    @GET("tv/{series_id}/season/{season_number}")
    override suspend fun getSeasonDetails(
        @Path("series_id") seriesId: Long,
        @Path("season_number") seasonNumber: Int,
        @Query("api_key") apiKey: String,
        @Query("language") language: String?
    ): TmdbSeasonDetailDto

    @GET("movie/{movie_id}/recommendations")
    override suspend fun getMovieRecommendations(
        @Path("movie_id") movieId: Long,
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("tv/{series_id}/recommendations")
    override suspend fun getTvRecommendations(
        @Path("series_id") seriesId: Long,
        @Query("api_key") apiKey: String,
        @Query("language") language: String?,
        @Query("page") page: Int
    ): TmdbSearchResponse

    @GET("movie/{movie_id}/reviews")
    override suspend fun getMovieReviews(
        @Path("movie_id") movieId: Long,
        @Query("api_key") apiKey: String,
        @Query("page") page: Int
    ): TmdbReviewsResponse

    @GET("tv/{series_id}/reviews")
    override suspend fun getTvReviews(
        @Path("series_id") seriesId: Long,
        @Query("api_key") apiKey: String,
        @Query("page") page: Int
    ): TmdbReviewsResponse

    @GET("movie/{movie_id}/images")
    override suspend fun getMovieImages(
        @Path("movie_id") movieId: Long,
        @Query("api_key") apiKey: String,
        @Query("include_image_language") imageLanguage: String
    ): TmdbImagesResponse

    @GET("tv/{series_id}/images")
    override suspend fun getTvImages(
        @Path("series_id") seriesId: Long,
        @Query("api_key") apiKey: String,
        @Query("include_image_language") imageLanguage: String
    ): TmdbImagesResponse
}
