package com.example.data.remote.tmdb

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
    private val interceptor = TmdbMultiLanguageInterceptor()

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
