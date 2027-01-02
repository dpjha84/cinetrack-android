package com.example.web

import com.example.data.remote.tmdb.*
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Asks TMDB through WatchPilot's own proxy at [base], which adds the key: whatever a web page holds, anyone
 * can read, so no key may be in it. The apiKey every question carries is therefore left out here.
 */
class WebTmdbApi(private val base: String, private val client: HttpClient) : TmdbApi {
    /** A browser queues more than a few requests to one address anyway; this keeps the newest from waiting last. */
    private val atOnce = Semaphore(8)

    private suspend inline fun <reified T> get(path: String, vararg query: Pair<String, Any?>): T = atOnce.withPermit {
        var wait = 500L
        while (true) {
            val answer = client.get("$base/$path") {
                query.forEach { (name, value) ->
                    // TMDB writes about titles in one language; which one is the same choice as on the phone.
                    val sent = if (name == "language") TmdbTextLanguage.forRequest(value as String?) else value
                    if (sent != null) parameter(name, sent)
                }
            }
            if (answer.status.isSuccess()) return@withPermit TmdbJson.decodeFromString<T>(answer.bodyAsText())
            // Asked too fast, or a passing fault: once more after a moment.
            if (wait > 1_000L || (answer.status.value != 429 && answer.status.value < 500)) error("TMDB ${answer.status.value}: $path")
            delay(wait)
            wait *= 3
        }
        error("unreachable")
    }

    override suspend fun getTrendingAllDay(
        apiKey: String, language: String?, page: Int
    ): TmdbSearchResponse = get("trending/all/day",
        "language" to language, "page" to page)

    override suspend fun getTrendingAllWeek(
        apiKey: String, language: String?, page: Int
    ): TmdbSearchResponse = get("trending/all/week",
        "language" to language, "page" to page)

    override suspend fun getNowPlayingMovies(
        apiKey: String, region: String?, language: String?, page: Int
    ): TmdbSearchResponse = get("movie/now_playing",
        "region" to region, "language" to language, "page" to page)

    override suspend fun getUpcomingMovies(
        apiKey: String, region: String?, language: String?, page: Int
    ): TmdbSearchResponse = get("movie/upcoming",
        "region" to region, "language" to language, "page" to page)

    override suspend fun getOnTheAirTv(
        apiKey: String, language: String?, page: Int
    ): TmdbSearchResponse = get("tv/on_the_air",
        "language" to language, "page" to page)

    override suspend fun getAiringTodayTv(
        apiKey: String, language: String?, page: Int
    ): TmdbSearchResponse = get("tv/airing_today",
        "language" to language, "page" to page)

    override suspend fun searchMulti(
        apiKey: String, query: String, language: String?, region: String?, page: Int
    ): TmdbSearchResponse = get("search/multi",
        "query" to query, "language" to language, "region" to region, "page" to page)

    override suspend fun searchPerson(
        apiKey: String, query: String, language: String?, page: Int
    ): TmdbSearchResponse = get("search/person",
        "query" to query, "language" to language, "page" to page)

    override suspend fun getPopularMovies(
        apiKey: String, region: String?, language: String?, page: Int
    ): TmdbSearchResponse = get("movie/popular",
        "region" to region, "language" to language, "page" to page)

    override suspend fun getPopularTv(
        apiKey: String, language: String?, page: Int
    ): TmdbSearchResponse = get("tv/popular",
        "language" to language, "page" to page)

    override suspend fun getTopRatedMovies(
        apiKey: String, language: String?, region: String?, page: Int
    ): TmdbSearchResponse = get("movie/top_rated",
        "language" to language, "region" to region, "page" to page)

    override suspend fun getTopRatedTv(
        apiKey: String, language: String?, page: Int
    ): TmdbSearchResponse = get("tv/top_rated",
        "language" to language, "page" to page)

    override suspend fun getPopularPeople(
        apiKey: String, language: String?, page: Int
    ): TmdbSearchResponse = get("person/popular",
        "language" to language, "page" to page)

    override suspend fun discoverMovies(
        apiKey: String, language: String?, region: String?, watchRegion: String?, withOriginCountry: String?,
        withLanguage: String?, withGenres: String?, withPeople: String?, withCast: String?, withCrew: String?,
        primaryReleaseDateGte: String?, primaryReleaseDateLte: String?, sortBy: String, page: Int,
        withWatchProviders: String?, withMonetizationTypes: String?, voteCountGte: Int?, voteAverageGte: Double?,
        runtimeLte: Int?
    ): TmdbSearchResponse = askPerLanguage(withLanguage, sortBy) { one -> get("discover/movie",
        "language" to language, "region" to region, "watch_region" to watchRegion,
        "with_origin_country" to withOriginCountry, "with_original_language" to one,
        "with_genres" to withGenres, "with_people" to withPeople, "with_cast" to withCast,
        "with_crew" to withCrew, "primary_release_date.gte" to primaryReleaseDateGte,
        "primary_release_date.lte" to primaryReleaseDateLte, "sort_by" to sortBy, "page" to page,
        "with_watch_providers" to withWatchProviders, "with_watch_monetization_types" to withMonetizationTypes,
        "vote_count.gte" to voteCountGte, "vote_average.gte" to voteAverageGte, "with_runtime.lte" to runtimeLte) }

    override suspend fun discoverTv(
        apiKey: String, language: String?, region: String?, withOriginCountry: String?, withLanguage: String?,
        withGenres: String?, firstAirDateGte: String?, firstAirDateLte: String?, sortBy: String, page: Int,
        withWatchProviders: String?, withMonetizationTypes: String?, airDateGte: String?, voteCountGte: Int?,
        voteAverageGte: Double?, airDateLte: String?, withoutGenres: String?, withKeywords: String?,
        withType: String?, runtimeLte: Int?
    ): TmdbSearchResponse = askPerLanguage(withLanguage, sortBy) { one -> get("discover/tv",
        "language" to language, "watch_region" to region, "with_origin_country" to withOriginCountry,
        "with_original_language" to one, "with_genres" to withGenres,
        "first_air_date.gte" to firstAirDateGte, "first_air_date.lte" to firstAirDateLte, "sort_by" to sortBy,
        "page" to page, "with_watch_providers" to withWatchProviders,
        "with_watch_monetization_types" to withMonetizationTypes, "air_date.gte" to airDateGte,
        "vote_count.gte" to voteCountGte, "vote_average.gte" to voteAverageGte, "air_date.lte" to airDateLte,
        "without_genres" to withoutGenres, "with_keywords" to withKeywords, "with_type" to withType,
        "with_runtime.lte" to runtimeLte) }

    override suspend fun getMovieDetails(
        movieId: Long, apiKey: String, appendToResponse: String
    ): TmdbMovieDetailDto = get("movie/$movieId",
        "append_to_response" to appendToResponse)

    override suspend fun getTvDetails(
        seriesId: Long, apiKey: String, appendToResponse: String
    ): TmdbTvDetailDto = get("tv/$seriesId",
        "append_to_response" to appendToResponse)

    override suspend fun getPersonDetails(
        personId: Long, apiKey: String, appendToResponse: String
    ): TmdbPersonDetailDto = get("person/$personId",
        "append_to_response" to appendToResponse)

    override suspend fun getMovieProviderList(
        region: String?, apiKey: String
    ): TmdbProviderListResponse = get("watch/providers/movie",
        "watch_region" to region)

    override suspend fun getTvProviderList(
        region: String?, apiKey: String
    ): TmdbProviderListResponse = get("watch/providers/tv",
        "watch_region" to region)

    override suspend fun getMovieWatchProviders(
        movieId: Long, apiKey: String
    ): TmdbWatchProvidersResponse = get("movie/$movieId/watch/providers")

    override suspend fun getTvWatchProviders(
        seriesId: Long, apiKey: String
    ): TmdbWatchProvidersResponse = get("tv/$seriesId/watch/providers")

    override suspend fun getMovieVideos(
        movieId: Long, apiKey: String, language: String?, includeVideoLanguage: String?
    ): TmdbVideosResponse = get("movie/$movieId/videos",
        "language" to language, "include_video_language" to includeVideoLanguage)

    override suspend fun getTvVideos(
        seriesId: Long, apiKey: String, language: String?, includeVideoLanguage: String?
    ): TmdbVideosResponse = get("tv/$seriesId/videos",
        "language" to language, "include_video_language" to includeVideoLanguage)

    override suspend fun getSeasonDetails(
        seriesId: Long, seasonNumber: Int, apiKey: String, language: String?
    ): TmdbSeasonDetailDto = get("tv/$seriesId/season/$seasonNumber",
        "language" to language)

    override suspend fun getMovieRecommendations(
        movieId: Long, apiKey: String, language: String?, page: Int
    ): TmdbSearchResponse = get("movie/$movieId/recommendations",
        "language" to language, "page" to page)

    override suspend fun getTvRecommendations(
        seriesId: Long, apiKey: String, language: String?, page: Int
    ): TmdbSearchResponse = get("tv/$seriesId/recommendations",
        "language" to language, "page" to page)

    override suspend fun getMovieReviews(
        movieId: Long, apiKey: String, page: Int
    ): TmdbReviewsResponse = get("movie/$movieId/reviews",
        "page" to page)

    override suspend fun getTvReviews(
        seriesId: Long, apiKey: String, page: Int
    ): TmdbReviewsResponse = get("tv/$seriesId/reviews",
        "page" to page)

    override suspend fun getMovieImages(
        movieId: Long, apiKey: String, imageLanguage: String
    ): TmdbImagesResponse = get("movie/$movieId/images",
        "include_image_language" to imageLanguage)

    override suspend fun getTvImages(
        seriesId: Long, apiKey: String, imageLanguage: String
    ): TmdbImagesResponse = get("tv/$seriesId/images",
        "include_image_language" to imageLanguage)
}
