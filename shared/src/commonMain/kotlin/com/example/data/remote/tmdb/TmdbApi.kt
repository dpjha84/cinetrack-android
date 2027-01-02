package com.example.data.remote.tmdb

/** Every question the app asks TMDB. The phone and the web page each send them in their own way. */
interface TmdbApi {

    suspend fun getTrendingAllDay(
        apiKey: String,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getTrendingAllWeek(
        apiKey: String,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getNowPlayingMovies(
        apiKey: String,
        region: String? = null,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getUpcomingMovies(
        apiKey: String,
        region: String? = null,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getOnTheAirTv(
        apiKey: String,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getAiringTodayTv(
        apiKey: String,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun searchMulti(
        apiKey: String,
        query: String,
        language: String? = null,
        region: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun searchPerson(
        apiKey: String,
        query: String,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getPopularMovies(
        apiKey: String,
        region: String? = null,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getPopularTv(
        apiKey: String,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getTopRatedMovies(
        apiKey: String,
        language: String? = null,
        region: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getTopRatedTv(
        apiKey: String,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getPopularPeople(
        apiKey: String,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun discoverMovies(
        apiKey: String,
        language: String? = null,
        region: String? = null,
        watchRegion: String? = null,
        withOriginCountry: String? = null,
        withLanguage: String? = null,
        withGenres: String? = null,
        withPeople: String? = null,
        withCast: String? = null,
        withCrew: String? = null,
        primaryReleaseDateGte: String? = null,
        primaryReleaseDateLte: String? = null,
        sortBy: String = "popularity.desc",
        page: Int = 1,
        withWatchProviders: String? = null,
        withMonetizationTypes: String? = null,
        voteCountGte: Int? = null,
        voteAverageGte: Double? = null,
        runtimeLte: Int? = null
    ): TmdbSearchResponse

    suspend fun discoverTv(
        apiKey: String,
        language: String? = null,
        region: String? = null,
        withOriginCountry: String? = null,
        withLanguage: String? = null,
        withGenres: String? = null,
        firstAirDateGte: String? = null,
        firstAirDateLte: String? = null,
        sortBy: String = "popularity.desc",
        page: Int = 1,
        withWatchProviders: String? = null,
        withMonetizationTypes: String? = null,
        airDateGte: String? = null,
        voteCountGte: Int? = null,
        voteAverageGte: Double? = null,
        airDateLte: String? = null,
        withoutGenres: String? = null,
        withKeywords: String? = null,
        /** 2 = miniseries. */
        withType: String? = null,
        runtimeLte: Int? = null
    ): TmdbSearchResponse

    suspend fun getMovieDetails(
        movieId: Long,
        apiKey: String,
        appendToResponse: String = "credits,watch/providers,external_ids"
    ): TmdbMovieDetailDto

    suspend fun getTvDetails(
        seriesId: Long,
        apiKey: String,
        appendToResponse: String = "credits,watch/providers,external_ids"
    ): TmdbTvDetailDto

    suspend fun getPersonDetails(
        personId: Long,
        apiKey: String,
        appendToResponse: String = "combined_credits,images"
    ): TmdbPersonDetailDto

    suspend fun getMovieProviderList(
        region: String?,
        apiKey: String
    ): TmdbProviderListResponse

    suspend fun getTvProviderList(
        region: String?,
        apiKey: String
    ): TmdbProviderListResponse

    suspend fun getMovieWatchProviders(
        movieId: Long,
        apiKey: String
    ): TmdbWatchProvidersResponse

    suspend fun getTvWatchProviders(
        seriesId: Long,
        apiKey: String
    ): TmdbWatchProvidersResponse

    suspend fun getMovieVideos(
        movieId: Long,
        apiKey: String,
        language: String? = null,
        includeVideoLanguage: String? = null
    ): TmdbVideosResponse

    suspend fun getTvVideos(
        seriesId: Long,
        apiKey: String,
        language: String? = null,
        includeVideoLanguage: String? = null
    ): TmdbVideosResponse

    suspend fun getSeasonDetails(
        seriesId: Long,
        seasonNumber: Int,
        apiKey: String,
        language: String? = null
    ): TmdbSeasonDetailDto

    suspend fun getMovieRecommendations(
        movieId: Long,
        apiKey: String,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getTvRecommendations(
        seriesId: Long,
        apiKey: String,
        language: String? = null,
        page: Int = 1
    ): TmdbSearchResponse

    suspend fun getMovieReviews(
        movieId: Long,
        apiKey: String,
        page: Int = 1
    ): TmdbReviewsResponse

    suspend fun getTvReviews(
        seriesId: Long,
        apiKey: String,
        page: Int = 1
    ): TmdbReviewsResponse

    suspend fun getMovieImages(
        movieId: Long,
        apiKey: String,
        imageLanguage: String = "en,hi,null"
    ): TmdbImagesResponse

    suspend fun getTvImages(
        seriesId: Long,
        apiKey: String,
        imageLanguage: String = "en,hi,null"
    ): TmdbImagesResponse
}
