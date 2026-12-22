package com.example.data.remote.tmdb

import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** org.json needs Android classes, so this runs under Robolectric (CI: Java 21). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TmdbMultiLanguageInterceptorTest {
    private fun answer(request: Request, body: JSONObject) = Response.Builder()
        .request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toString().toResponseBody("application/json".toMediaTypeOrNull())).build()

    private val interceptor = TmdbMultiLanguageInterceptor { error("no request expected") }

    @Test fun everyChosenLanguageIsInTheResult() {
        val ids = mapOf("hi" to 1L, "en" to 2L, "ta" to 3L, "ml" to 4L)
        val client = OkHttpClient.Builder().addInterceptor(TmdbMultiLanguageInterceptor { request ->
            Thread.sleep(20) // the languages overlap, as on a real network
            answer(request, page(ids.getValue(request.url.queryParameter("with_original_language")!!) to 1.0))
        }).build()
        val request = Request.Builder().url("https://example.test/discover?with_original_language=hi%7Cen%7Cta%7Cml").build()
        val results = JSONObject(client.newCall(request).execute().body!!.string()).getJSONArray("results")
        assertEquals(setOf(1L, 2L, 3L, 4L), (0 until results.length()).map { results.getJSONObject(it).getLong("id") }.toSet())
    }

    private fun page(vararg items: Pair<Long, Double>) = JSONObject()
        .put("page", 1)
        .put("results", JSONArray(items.map { JSONObject().put("id", it.first).put("popularity", it.second) }))
        .put("total_pages", 1)
        .put("total_results", items.size)

    @Test fun noReadablePagesGiveAnEmptyResultInsteadOfCrashing() {
        val merged = interceptor.merge(emptyList(), "popularity.desc")
        assertEquals(0, merged.getJSONArray("results").length())
    }

    @Test fun pagesMergeWithoutDuplicatesInSortOrder() {
        val merged = interceptor.merge(listOf(page(1L to 5.0, 2L to 9.0), page(2L to 9.0, 3L to 7.0)), "popularity.desc")
        val ids = (0 until merged.getJSONArray("results").length()).map { merged.getJSONArray("results").getJSONObject(it).getLong("id") }
        assertEquals(listOf(2L, 3L, 1L), ids)
    }
}
