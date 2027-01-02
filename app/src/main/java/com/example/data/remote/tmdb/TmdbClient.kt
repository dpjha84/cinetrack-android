package com.example.data.remote.tmdb

import com.example.BuildConfig
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import okhttp3.MediaType.Companion.toMediaType
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object TmdbClient {
    private const val BASE_URL = "https://api.themoviedb.org/3/"

    private val logging = HttpLoggingInterceptor().apply {
        level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
    }

    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    /** Sends one language of a several-language request; shares its connections with [okHttpClient]. */
    private val perLanguageClient: OkHttpClient = baseClient.newBuilder().addInterceptor(logging).build()

    private val okHttpClient: OkHttpClient = baseClient.newBuilder()
        // Indian-language options filter by original language; text is requested in English.
        .addInterceptor(Interceptor { chain ->
            val request = chain.request()
            val requested = request.url.queryParameter("language")
            val mapped = TmdbTextLanguage.forRequest(requested)
            if (requested != null && mapped != null && mapped != requested) {
                chain.proceed(
                    request.newBuilder()
                        .url(request.url.newBuilder().setQueryParameter("language", mapped).build())
                        .build()
                )
            } else {
                chain.proceed(request)
            }
        })
        .addInterceptor(TmdbMultiLanguageInterceptor { perLanguageClient.newCall(it).execute() })
        .addInterceptor(logging)
        .build()

    private fun service(client: OkHttpClient): TmdbApiService = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(TmdbJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(TmdbApiService::class.java)

    val api: TmdbApiService = service(okHttpClient)

    /**
     * For what someone is waiting for on screen (the apps question, Tonight's picks). Same connections,
     * but its own queue: on a first start hundreds of Home requests wait in [api]'s, and the apps
     * question stood behind them for up to nine seconds.
     */
    val waitingApi: TmdbApiService = service(okHttpClient.newBuilder().dispatcher(okhttp3.Dispatcher()).build())

    /** The country's stars: their own queue too, or they gave up while still waiting behind Home's requests. */
    val starsApi: TmdbApiService = service(okHttpClient.newBuilder().dispatcher(okhttp3.Dispatcher()).build())

    private val videoCheckClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .build()

    private val videoPlayabilityCache = ConcurrentHashMap<String, Boolean>()

    fun isYouTubeVideoPlayable(videoKey: String): Boolean {
        val cleanKey = videoKey.trim()
        if (cleanKey.isBlank()) return false
        videoPlayabilityCache[cleanKey]?.let { return it }

        val playable = try {
            val oembedUrl = "https://www.youtube.com/oembed?url=https://www.youtube.com/watch?v=$cleanKey&format=json"
            val req = Request.Builder().url(oembedUrl).get().build()
            videoCheckClient.newCall(req).execute().use { resp ->
                when (resp.code) {
                    in 200..299 -> true
                    400, 404, 410 -> false
                    401, 403 -> {
                        // Embedding may be disabled by studio even though video plays in YouTube/Chrome.
                        // Verify public existence via YouTube thumbnail endpoint.
                        val thumbReq = Request.Builder()
                            .url("https://img.youtube.com/vi/$cleanKey/hqdefault.jpg")
                            .head()
                            .build()
                        videoCheckClient.newCall(thumbReq).execute().use { thumbResp ->
                            thumbResp.isSuccessful
                        }
                    }
                    else -> true
                }
            }
        } catch (_: Exception) {
            // Do not wipe live TMDB entries on transient network timeout
            true
        }

        videoPlayabilityCache[cleanKey] = playable
        return playable
    }
}
