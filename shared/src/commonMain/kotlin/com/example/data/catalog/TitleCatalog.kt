package com.example.data.catalog

import com.example.data.local.MediaEntity
import com.example.data.model.CastMemberItem
import com.example.data.model.RegionalDefaults
import com.example.data.model.SeasonItem
import com.example.data.model.TitleImages
import com.example.data.model.TitleReview
import com.example.data.model.TmdbSearchResultItem
import com.example.data.model.WatchProviderItem
import com.example.data.model.WatchProviderType
import com.example.data.model.WatchProvidersInfo
import com.example.data.remote.tmdb.*
import com.example.platform.ioDispatcher
import com.example.platform.sharedMapOf
import com.example.util.ReviewText
import com.example.util.SearchRanking
import com.example.util.TrailerPick
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

/** Search, and what a title's page shows, straight from TMDB. Keeping any of it is up to the caller. */
class TitleCatalog(
    private val api: TmdbApi,
    /** Whether a YouTube video still plays. */
    private val isPlayable: suspend (videoKey: String) -> Boolean
) {
    /** Titles and people by name, best match first. */
    suspend fun search(query: String, apiKey: String, language: String?, region: String?): List<TmdbSearchResultItem> {
        val response = api.searchMulti(
            apiKey = apiKey,
            query = query.trim(),
            language = textLanguage(language),
            region = country(region)
        )

        val hits = mutableListOf<SearchRanking.Hit<TmdbSearchResultItem>>()

        response.results.forEach { dto ->
            if (dto.mediaType == "person") {
                val profile = dto.profilePath?.let { "https://image.tmdb.org/t/p/w500$it" }
                val knownForEntities = dto.knownFor?.map { TmdbMapping.knownForToEntity(it) } ?: emptyList()
                val person = TmdbSearchResultItem.Person(
                    id = dto.id,
                    name = dto.name ?: "Unknown Person",
                    profileUrl = profile,
                    department = dto.knownForDepartment ?: "Acting",
                    knownFor = knownForEntities,
                    popularity = dto.popularity ?: 0.0
                )
                hits.add(SearchRanking.Hit(person, person.name, isPerson = true, popularity = person.popularity, votes = 0))
            } else {
                val isMovie = dto.mediaType == "movie" || dto.title != null
                val entity = TmdbMapping.toMediaEntity(dto)
                hits.add(
                    SearchRanking.Hit(
                        TmdbSearchResultItem.Media(entity = entity, isMovie = isMovie),
                        entity.title,
                        isPerson = false,
                        popularity = dto.popularity ?: 0.0,
                        votes = dto.voteCount ?: 0
                    )
                )
            }
        }

        return SearchRanking.order(query.trim(), hits)
    }

    /** Popular films and series of a genre, taking turns. */
    suspend fun ofGenre(genre: String, apiKey: String, language: String?, region: String?): List<TmdbSearchResultItem> {
        val (movieGenreId, tvGenreId) = when (genre.lowercase()) {
            "action" -> "28" to "10759"
            "adventure" -> "12" to "10759"
            "animation" -> "16" to "16"
            "comedy" -> "35" to "35"
            "crime" -> "80" to "80"
            "documentary" -> "99" to "99"
            "drama" -> "18" to "18"
            "family" -> "10751" to "10751"
            "fantasy" -> "14" to "10765"
            "history" -> "36" to null
            "horror" -> "27" to null
            "music" -> "10402" to null
            "mystery" -> "9648" to "9648"
            "romance" -> "10749" to null
            "sci-fi", "science fiction" -> "878" to "10765"
            "thriller" -> "53" to "80|9648"
            "war" -> "10752" to "10768"
            "western" -> "37" to "37"
            else -> null to null
        }

        if (movieGenreId == null && tvGenreId == null) return emptyList()
        val (movieResults, tvResults) = coroutineScope {
            val moviesDeferred = async {
                if (movieGenreId != null) {
                    try {
                        api.discoverMovies(
                            apiKey = apiKey,
                            language = textLanguage(language),
                            region = country(region),
                            withGenres = movieGenreId,
                            sortBy = "popularity.desc"
                        ).results.map { dto ->
                            TmdbMapping.toMediaEntity(dto.copy(mediaType = "movie"))
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                } else emptyList()
            }
            val tvDeferred = async {
                if (tvGenreId != null) {
                    try {
                        api.discoverTv(
                            apiKey = apiKey,
                            language = textLanguage(language),
                            region = country(region),
                            withGenres = tvGenreId,
                            sortBy = "popularity.desc"
                        ).results.map { dto ->
                            TmdbMapping.toMediaEntity(dto.copy(mediaType = "tv"))
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        emptyList()
                    }
                } else emptyList()
            }
            moviesDeferred.await() to tvDeferred.await()
        }

        // Interleave Movies and TV Series so both appear cleanly in the "All" tab
        val combined = mutableListOf<TmdbSearchResultItem>()
        val maxSize = maxOf(movieResults.size, tvResults.size)
        for (i in 0 until maxSize) {
            if (i < movieResults.size) {
                val m = movieResults[i]
                combined.add(TmdbSearchResultItem.Media(entity = m, isMovie = true))
            }
            if (i < tvResults.size) {
                val tv = tvResults[i]
                combined.add(TmdbSearchResultItem.Media(entity = tv, isMovie = false))
            }
        }

        return combined.distinctBy { (it as TmdbSearchResultItem.Media).entity.id }
    }

    /** The 10 best-rated ever, among those with plenty of votes so a handful of 10s doesn't rank. */
    suspend fun bestRated(isMovie: Boolean, apiKey: String, language: String?): List<MediaEntity> {
        val results = if (isMovie) {
            api.discoverMovies(apiKey = apiKey, language = textLanguage(language), sortBy = "vote_average.desc", voteCountGte = 5000).results
        } else {
            api.discoverTv(apiKey = apiKey, language = textLanguage(language), sortBy = "vote_average.desc", voteCountGte = 2000).results
        }
        return results.take(10).map { TmdbMapping.toMediaEntity(it.copy(mediaType = if (isMovie) "movie" else "tv")) }
    }

    fun cast(credits: TmdbCreditsDto?): List<CastMemberItem> = credits?.cast?.take(12)?.map { dto ->
        CastMemberItem(
            id = dto.id ?: 0L,
            name = dto.name,
            character = dto.character?.takeIf { it.isNotBlank() },
            profileUrl = dto.profilePath?.let { "${TmdbMapping.IMAGE_BASE_URL}$it" }
        )
    }.orEmpty()

    fun seasons(found: List<TmdbSeasonSummaryDto>, series: MediaEntity): List<SeasonItem> = found.map { s ->
        val sNum = s.seasonNumber ?: 1
        val poster = s.posterPath?.let { "${TmdbMapping.IMAGE_BASE_URL}$it" } ?: series.posterUrl
        SeasonItem(
            seriesId = series.id,
            seriesTitle = series.title,
            seasonNumber = sNum,
            name = s.name ?: "Season $sNum",
            overview = s.overview.orEmpty().ifBlank { series.overview },
            posterUrl = poster,
            backdropUrl = series.backdropUrl,
            // Unknown season details stay empty; nothing is filled in from the series.
            episodeCount = (s.episodeCount ?: 0).coerceAtLeast(0),
            releaseYear = s.airDate.orEmpty().take(4).toIntOrNull() ?: 0,
            airDate = s.airDate.orEmpty(),
            rating = (s.voteAverage?.toFloat() ?: series.communityRating)
        )
    }

    fun providersInfo(regionData: TmdbCountryProvidersDto, regionCode: String): WatchProvidersInfo {
        val regionLabel = RegionalDefaults.getRegionLabel(regionCode)
        val streamItems = (regionData.flatrate.orEmpty()).mapIndexed { idx, p ->
            WatchProviderItem(
                id = p.providerId ?: (idx + 1),
                name = p.providerName,
                logoUrl = p.logoPath?.let { "https://image.tmdb.org/t/p/w154$it" },
                type = WatchProviderType.STREAM,
                webLink = regionData.link
            )
        }
        val freeItems = (regionData.free.orEmpty() + regionData.ads.orEmpty()).mapIndexed { idx, p ->
            WatchProviderItem(
                id = p.providerId ?: (idx + 100),
                name = p.providerName,
                logoUrl = p.logoPath?.let { "https://image.tmdb.org/t/p/w154$it" },
                type = WatchProviderType.FREE,
                webLink = regionData.link
            )
        }
        val rentItems = regionData.rent.orEmpty().mapIndexed { idx, p ->
            WatchProviderItem(
                id = p.providerId ?: (idx + 200),
                name = p.providerName,
                logoUrl = p.logoPath?.let { "https://image.tmdb.org/t/p/w154$it" },
                type = WatchProviderType.RENT,
                webLink = regionData.link
            )
        }
        val buyItems = regionData.buy.orEmpty().mapIndexed { idx, p ->
            WatchProviderItem(
                id = p.providerId ?: (idx + 300),
                name = p.providerName,
                logoUrl = p.logoPath?.let { "https://image.tmdb.org/t/p/w154$it" },
                type = WatchProviderType.BUY,
                webLink = regionData.link
            )
        }

        return WatchProvidersInfo(
            regionCode = regionCode,
            regionLabel = regionLabel,
            stream = streamItems,
            free = freeItems,
            rent = rentItems,
            buy = buyItems,
            justWatchLink = regionData.link
        )
    }

    /** Public reviews for a title, longest first so the most useful ones lead. */
    suspend fun fetchTitleReviews(mediaId: String, apiKey: String): List<TitleReview> =
        withContext(ioDispatcher) {
            if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
            runCatching {
                val response = when {
                    mediaId.startsWith("tmdb_m_") ->
                        mediaId.removePrefix("tmdb_m_").toLongOrNull()?.let { api.getMovieReviews(it, apiKey) }
                    mediaId.startsWith("tmdb_tv_") ->
                        mediaId.removePrefix("tmdb_tv_").toLongOrNull()?.let { api.getTvReviews(it, apiKey) }
                    else -> null
                } ?: return@runCatching emptyList()
                val cleaned = response.results
                    .mapNotNull { dto ->
                        val text = ReviewText.clean(dto.content.orEmpty())
                        if (text.length < 40) return@mapNotNull null
                        TitleReview(
                            author = dto.author?.takeIf { it.isNotBlank() } ?: "Anonymous",
                            rating = dto.authorDetails?.rating?.toFloat(),
                            text = text,
                            date = dto.createdAt?.take(10).orEmpty()
                        )
                    }
                ReviewText.order(cleaned).take(10)
            }.getOrDefault(emptyList())
        }

    /** Posters and backdrops for a title, best-rated first, as full-size image URLs. */
    suspend fun fetchTitleImages(mediaId: String, apiKey: String): TitleImages =
        withContext(ioDispatcher) {
            val empty = TitleImages(emptyList(), emptyList())
            if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext empty
            runCatching {
                val r = when {
                    mediaId.startsWith("tmdb_m_") ->
                        mediaId.removePrefix("tmdb_m_").toLongOrNull()?.let { api.getMovieImages(it, apiKey) }
                    mediaId.startsWith("tmdb_tv_") ->
                        mediaId.removePrefix("tmdb_tv_").toLongOrNull()?.let { api.getTvImages(it, apiKey) }
                    else -> null
                } ?: return@runCatching empty
                fun List<TmdbImageDto>?.urls(limit: Int) = orEmpty()
                    .filter { !it.filePath.isNullOrBlank() }
                    .sortedByDescending { it.voteAverage ?: 0.0 }
                    .take(limit)
                    .map { "https://image.tmdb.org/t/p/original${it.filePath}" }
                TitleImages(r.posters.urls(20), r.backdrops.urls(30))
            }.getOrDefault(empty)
        }

    /** "More like this" for a title page, from TMDB's recommendations. */
    suspend fun fetchSimilarTitles(mediaId: String, apiKey: String, language: String?): List<MediaEntity> =
        withContext(ioDispatcher) {
            if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
            val safeLanguage = if (language != null && !language.equals("all", ignoreCase = true)) language else null
            runCatching {
                when {
                    mediaId.startsWith("tmdb_m_") ->
                        mediaId.removePrefix("tmdb_m_").toLongOrNull()?.let { id ->
                            api.getMovieRecommendations(id, apiKey, safeLanguage).results
                                .map { TmdbMapping.toMediaEntity(it.copy(mediaType = "movie")) }
                        }
                    mediaId.startsWith("tmdb_tv_") ->
                        mediaId.removePrefix("tmdb_tv_").toLongOrNull()?.let { id ->
                            api.getTvRecommendations(id, apiKey, safeLanguage).results
                                .map { TmdbMapping.toMediaEntity(it.copy(mediaType = "tv")) }
                        }
                    else -> null
                }.orEmpty()
                    .filter { it.id != mediaId && !it.posterUrl.isNullOrBlank() }
                    .distinctBy { it.id }
                    .take(15)
            }.getOrDefault(emptyList())
        }

    /** Trailers already looked up for title pages, so going back to a page doesn't ask again. */
    private val titleTrailers = sharedMapOf<String, TmdbVideoDto>()

    /** The trailer (or teaser) to play from a title's page, or null when it has none. */
    suspend fun fetchTitleTrailer(
        mediaId: String,
        apiKey: String,
        language: String?,
        originalLanguage: String?
    ): TmdbVideoDto? = withContext(ioDispatcher) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext null
        val cacheKey = "$mediaId|$language"
        titleTrailers[cacheKey]?.let { return@withContext it }
        try {
            val include = TrailerPick.languagesToAsk(language, originalLanguage)
            val ask = include.substringBefore(',')
            val videos = when {
                mediaId.startsWith("tmdb_m_") -> mediaId.removePrefix("tmdb_m_").toLongOrNull()
                    ?.let { api.getMovieVideos(it, apiKey, language = ask, includeVideoLanguage = include) }
                mediaId.startsWith("tmdb_tv_") -> mediaId.removePrefix("tmdb_tv_").toLongOrNull()
                    ?.let { api.getTvVideos(it, apiKey, language = ask, includeVideoLanguage = include) }
                else -> null
            } ?: return@withContext null
            TrailerPick.ranked(videos.results, language, originalLanguage)
                .take(3)
                .firstOrNull { isPlayable(it.key) }
                ?.also { titleTrailers[cacheKey] = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun textLanguage(language: String?) = language?.takeIf { it.isNotBlank() && !it.equals("all", ignoreCase = true) }

    private fun country(region: String?) = region?.takeIf { it.length == 2 }?.uppercase()
}
