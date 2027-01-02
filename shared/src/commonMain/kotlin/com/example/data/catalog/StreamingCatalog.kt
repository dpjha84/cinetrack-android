package com.example.data.catalog

import com.example.data.local.MediaEntity
import com.example.data.remote.tmdb.TmdbApi
import com.example.data.remote.tmdb.TmdbCountryProvidersDto
import com.example.data.remote.tmdb.TmdbCreditsDto
import com.example.data.remote.tmdb.TmdbMapping
import com.example.data.remote.tmdb.TmdbProviderDto
import com.example.data.remote.tmdb.rankedByQuality
import com.example.platform.ioDispatcher
import com.example.platform.isoDay
import com.example.platform.nowMs
import com.example.platform.sharedMapOf
import com.example.util.AgeRating
import com.example.util.LanguageFallbackRules
import com.example.util.OttAdviceRules
import com.example.util.TonightFacts
import com.example.util.TonightPicker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * What TMDB knows about titles and the apps they stream on, for Tonight and the rows by app.
 * [waitingApi] is for what someone is waiting for on screen; [api] for everything else.
 */
class StreamingCatalog(private val waitingApi: TmdbApi, private val api: TmdbApi) {

    private val providerListLock = Mutex()
    private val providerLists = mutableMapOf<String, List<TmdbProviderDto>>()

    /** The country's streaming apps as TMDB lists them, for screens someone is waiting on; asked once per app run. */
    suspend fun providerList(region: String, apiKey: String) = providerListLock.withLock {
        providerLists[region] ?: coroutineScope {
            val movie = async { runCatching { waitingApi.getMovieProviderList(region, apiKey).results } }
            val tv = async { runCatching { waitingApi.getTvProviderList(region, apiKey).results } }
            val (m, t) = movie.await() to tv.await()
            // Half an answer is used but not kept, so the other half is asked for again next time.
            (m.getOrDefault(emptyList()) + t.getOrDefault(emptyList()))
                .also { if (m.isSuccess && t.isSuccess && it.isNotEmpty()) providerLists[region] = it }
        }
    }

    /** Logos of the streaming apps we know, by canonical name. */
    suspend fun appLogos(regionCode: String, apiKey: String): Map<String, String> =
        OttAdviceRules.pickLogos(providerList(regionCode.uppercase(), apiKey).mapNotNull { p -> p.logoPath?.let { p.providerName to it } })
            .mapValues { "https://image.tmdb.org/t/p/w154${it.value}" }

    /**
     * TMDB ids of the streaming apps we know, by canonical name: the ids of [fetchProviderCatalog],
     * without its wait behind Home's requests and, outside India, for the count of every app's titles.
     */
    suspend fun fetchProviderIds(regionCode: String, apiKey: String): Map<String, Int> = withContext(ioDispatcher) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyMap()
        OttAdviceRules.pickBest(providerList(regionCode.uppercase(), apiKey).mapNotNull { p -> p.providerId?.let { p.providerName to it } })
    }

    /**
     * Titles of a mood's genres in [language] streaming on one app, any year, most popular first,
     * with at least [minVotes] votes. For Tonight moods that recent titles in the language don't cover.
     */
    suspend fun fetchMoodTitlesOnProvider(
        providerId: Int,
        regionCode: String,
        apiKey: String,
        language: String,
        movieGenres: String?,
        tvGenres: String?,
        minVotes: Int,
        /** Someone is looking at the screen this is for: don't stand behind Home's requests. */
        waiting: Boolean = false
    ): List<MediaEntity> = withContext(ioDispatcher) {
        val region = regionCode.uppercase()
        val api = if (waiting) waitingApi else this@StreamingCatalog.api
        coroutineScope {
            val movies = movieGenres?.let { genres ->
                async {
                    runCatching {
                        api.discoverMovies(
                            apiKey = apiKey, watchRegion = region, withLanguage = language, withGenres = genres,
                            withWatchProviders = providerId.toString(), withMonetizationTypes = "flatrate", voteCountGte = minVotes
                        ).results.map { TmdbMapping.toMediaEntity(it.copy(mediaType = "movie")) }
                    }.getOrDefault(emptyList())
                }
            }
            val tv = tvGenres?.let { genres ->
                async {
                    runCatching {
                        api.discoverTv(
                            apiKey = apiKey, region = region, withLanguage = language, withGenres = genres,
                            withWatchProviders = providerId.toString(), withMonetizationTypes = "flatrate", voteCountGte = minVotes
                        ).results.map { TmdbMapping.toMediaEntity(it.copy(mediaType = "tv")) }
                    }.getOrDefault(emptyList())
                }
            }
            movies?.await().orEmpty() + tv?.await().orEmpty()
        }
    }

    /** Recent titles streaming on one app in a region, newest and most popular first. */
    suspend fun fetchTitlesOnProvider(
        providerId: Int,
        regionCode: String,
        apiKey: String,
        originalLanguage: String?,
        /** Someone is looking at the screen this is for: don't stand behind Home's requests. */
        waiting: Boolean = false
    ): LanguageFallbackRules.Mix = withContext(ioDispatcher) {
        val region = regionCode.uppercase()
        val api = if (waiting) waitingApi else this@StreamingCatalog.api
        fun daysAgo(d: Int): String = isoDay(nowMs() - d * 86_400_000L)
        // Titles that are on the app and recent: movies released in the last year, series with an
        // episode aired in the last year. (Filtering series by their first air date hid returning
        // hits such as Panchayat, whose first season was years ago.)
        val movieSince = daysAgo(365)
        val tvSince = daysAgo(365)
        suspend fun load(language: String?): List<MediaEntity> = coroutineScope {
            val movies = async {
                (1..2).map { page ->
                    async {
                        runCatching {
                            api.discoverMovies(
                                apiKey = apiKey, watchRegion = region, withLanguage = language,
                                primaryReleaseDateGte = movieSince, withWatchProviders = providerId.toString(),
                                withMonetizationTypes = "flatrate", page = page
                            ).results.rankedByQuality().map { TmdbMapping.toMediaEntity(it.copy(mediaType = "movie")) }
                        }.getOrDefault(emptyList())
                    }
                }.flatMap { it.await() }
            }
            val tv = async {
                (1..2).map { page ->
                    async {
                        runCatching {
                            api.discoverTv(
                                apiKey = apiKey, region = region, withLanguage = language,
                                airDateGte = tvSince, airDateLte = daysAgo(0), withWatchProviders = providerId.toString(),
                                withMonetizationTypes = "flatrate", page = page
                            ).results.rankedByQuality().map { TmdbMapping.toMediaEntity(it.copy(mediaType = "tv")) }
                        }.getOrDefault(emptyList())
                    }
                }.flatMap { it.await() }
            }
            val m = movies.await(); val t = tv.await()
            // Interleave so a row is not all movies or all series
            buildList { for (i in 0 until maxOf(m.size, t.size)) { m.getOrNull(i)?.let(::add); t.getOrNull(i)?.let(::add) } }
        }
        // A language filter can leave an app nearly empty: keep its titles first, then add other
        // languages and say so (see LanguageFallbackRules), rather than hide the row.
        if (originalLanguage == null) {
            val all = load(null)
            LanguageFallbackRules.mix(null) { all }
        } else {
            val inLanguage = load(originalLanguage)
            val others = if (inLanguage.size < LanguageFallbackRules.MIN_IN_LANGUAGE) load(null) else emptyList()
            LanguageFallbackRules.mix(inLanguage) { others }
        }
    }

    private val tonightCache = sharedMapOf<String, Pair<Long, MediaEntity?>>()

    /** Votes and age rating of the titles checked by [verifyForTonight], by id. */
    val tonightFacts: MutableMap<String, TonightFacts> = sharedMapOf()

    private fun tonightFactsOf(votes: Int?, certificates: List<Pair<String, String?>>, region: String) =
        TonightFacts(
            votes = votes ?: 0,
            minAge = AgeRating.forRegion(certificates, region),
            forSmallChildren = AgeRating.isForSmallChildren(certificates)
        )

    private fun castNames(credits: TmdbCreditsDto?): String? =
        credits?.cast?.take(12)?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() }

    /**
     * Titles for Tonight straight from TMDB's catalog, of any year, so picks don't depend on the library
     * or on what Home has loaded: rated well by enough people and streaming in the region, on
     * [providerIds] when the user chose apps. [languages] is the stored selection ("hi|en"), null for all.
     */
    suspend fun fetchTonightCatalog(
        regionCode: String,
        apiKey: String,
        languages: String?,
        genres: String?,
        movies: Boolean,
        providerIds: List<Int>,
        page: Int,
        runtimeLte: Int? = null,
        miniseries: Boolean = false,
        /** Series only: TMDB keyword id for a mood that has no TV genre. */
        keywords: String? = null
    ): List<MediaEntity> = withContext(ioDispatcher) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
        val region = regionCode.uppercase()
        val providers = providerIds.takeIf { it.isNotEmpty() }?.joinToString("|")
        val picker = TonightPicker
        runCatching {
            if (movies) waitingApi.discoverMovies(
                apiKey = apiKey, watchRegion = region, withLanguage = languages, withGenres = genres, page = page,
                withWatchProviders = providers, withMonetizationTypes = "flatrate|free|ads", runtimeLte = runtimeLte,
                voteCountGte = picker.MIN_VOTES, voteAverageGte = picker.MIN_RATING.toDouble()
            ).results.map { TmdbMapping.toMediaEntity(it.copy(mediaType = "movie")) }
            else waitingApi.discoverTv(
                apiKey = apiKey, region = region, withLanguage = languages, withGenres = genres, page = page,
                withWatchProviders = providers, withMonetizationTypes = "flatrate|free|ads", runtimeLte = runtimeLte,
                voteCountGte = picker.MIN_VOTES, voteAverageGte = picker.MIN_RATING.toDouble(),
                withoutGenres = "10763,10766,10767", withKeywords = keywords, withType = if (miniseries) "2" else null
            ).results.map { TmdbMapping.toMediaEntity(it.copy(mediaType = "tv")) }
        }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())
    }

    /** What TMDB recommends to people who liked [seed]; same kind (film or series) as the seed. */
    suspend fun fetchTonightSimilar(seed: MediaEntity, apiKey: String): List<MediaEntity> = withContext(ioDispatcher) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
        runCatching {
            val movieId = seed.id.removePrefix("tmdb_m_").toLongOrNull()
            val tvId = seed.id.removePrefix("tmdb_tv_").toLongOrNull()
            when {
                movieId != null -> waitingApi.getMovieRecommendations(movieId, apiKey).results
                    .map { TmdbMapping.toMediaEntity(it.copy(mediaType = "movie")) }
                tvId != null -> waitingApi.getTvRecommendations(tvId, apiKey).results
                    .map { TmdbMapping.toMediaEntity(it.copy(mediaType = "tv")) }
                else -> emptyList()
            }
        }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())
    }

    /**
     * Checks candidates against TMDB before the Tonight picker may show them. A title survives only if
     * its real runtime is known and it streams (subscription or free) in [region]. The returned copy
     * carries the verified runtime, episode count and providers; anything that cannot be confirmed
     * is dropped rather than guessed.
     */
    suspend fun verifyForTonight(
        candidates: List<MediaEntity>,
        region: String,
        apiKey: String,
        limit: Int = 20,
        /** Each confirmed title as soon as its own answer is in; called from several threads. */
        onVerified: (MediaEntity) -> Unit = {}
    ): List<MediaEntity> = withContext(ioDispatcher) {
        if (apiKey.isBlank() || apiKey == "YOUR_TMDB_API_KEY") return@withContext emptyList()
        val now = nowMs()
        coroutineScope {
            candidates.take(limit).map { item ->
                async {
                    val key = item.id + "|" + region
                    val cached = tonightCache[key]
                    if (cached != null && now - cached.first < 12L * 60 * 60 * 1000) return@async cached.second?.also(onVerified)
                    val attempt = runCatching<MediaEntity?> {
                        if (item.id.startsWith("tmdb_m_")) {
                            val id = item.id.removePrefix("tmdb_m_").toLongOrNull() ?: return@runCatching null
                            val d = waitingApi.getMovieDetails(id, apiKey, appendToResponse = "credits,release_dates,watch/providers")
                            val runtime = d.runtime?.takeIf { it > 0 } ?: return@runCatching null
                            if (!TonightPicker.hasEnoughVotes(d.voteCount)) return@runCatching null
                            tonightFacts[item.id] = tonightFactsOf(d.voteCount, d.releaseDates?.certificates().orEmpty(), region)
                            val names = streamingNames(d.watchProviders?.results?.get(region.uppercase()))
                            if (names.isEmpty()) null
                            else item.copy(
                                cast = castNames(d.credits) ?: item.cast,
                                directorOrCreator = d.credits?.crew?.filter { it.job == "Director" }?.joinToString(", ") { it.name }
                                    ?.takeIf { it.isNotBlank() } ?: item.directorOrCreator,
                                runtimeMinutes = runtime,
                                communityRating = (d.voteAverage ?: 0.0).toFloat(),
                                genres = d.genres?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() } ?: item.genres,
                                streamingProviders = "${region.uppercase()}:${names.joinToString(",")}"
                            )
                        } else if (item.id.startsWith("tmdb_tv_")) {
                            val id = item.id.removePrefix("tmdb_tv_").toLongOrNull() ?: return@runCatching null
                            val d = waitingApi.getTvDetails(id, apiKey, appendToResponse = "credits,content_ratings,watch/providers")
                            if (!TonightPicker.hasEnoughVotes(d.voteCount)) return@runCatching null
                            tonightFacts[item.id] = tonightFactsOf(d.voteCount, d.contentRatings?.certificates().orEmpty(), region)
                            val names = streamingNames(d.watchProviders?.results?.get(region.uppercase()))
                            if (names.isEmpty()) null
                            else item.copy(
                                cast = castNames(d.credits) ?: item.cast,
                                communityRating = (d.voteAverage ?: 0.0).toFloat(),
                                genres = d.genres?.joinToString(", ") { it.name }?.takeIf { it.isNotBlank() } ?: item.genres,
                                runtimeMinutes = d.episodeRunTime?.firstOrNull { it > 0 }
                                    ?: d.lastEpisodeToAir?.runtime?.takeIf { it > 0 } ?: 0,
                                totalEpisodes = d.numberOfEpisodes ?: 0,
                                totalSeasons = d.numberOfSeasons ?: 0,
                                streamingProviders = "${region.uppercase()}:${names.joinToString(",")}"
                            )
                        } else null
                    }
                    val verified = attempt.getOrNull()
                    // A network failure says nothing about the title, so it is not remembered.
                    if (attempt.isSuccess) tonightCache[key] = now to verified
                    verified?.also(onVerified)
                }
            }.awaitAll().filterNotNull()
        }
    }

    /** Logo URL per provider name, kept from live provider lookups (e.g. for Tonight's "Watch on" line). */
    private val providerLogoByName = sharedMapOf<String, String>()

    fun logoForProvider(name: String): String? = providerLogoByName[name]

    private fun streamingNames(c: TmdbCountryProvidersDto?): List<String> {
        val all = c?.flatrate.orEmpty() + c?.free.orEmpty() + c?.ads.orEmpty()
        all.forEach { p -> p.logoPath?.let { providerLogoByName[p.providerName] = "https://image.tmdb.org/t/p/w154$it" } }
        return all.map { it.providerName }.distinct()
    }
}
