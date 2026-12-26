package com.example.data.remote.tmdb

import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * TMDB's with_original_language takes one language. When the user watches in several (the app sends
 * "hi|en|mr"), this runs one request per language side by side and merges the results into the single
 * response the rest of the app already expects, ordered by the request's own sort.
 *
 * [send] makes each language its own call. Running them all through one chain at the same time isn't
 * allowed by OkHttp: it failed some of them, and those languages were silently missing from the list.
 */
class TmdbMultiLanguageInterceptor(private val send: (Request) -> Response) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val raw = request.url.queryParameter(PARAM)
        val languages = raw?.split('|')?.map { it.trim() }?.filter { it.isNotBlank() }?.distinct()?.take(4).orEmpty()
        if (raw == null || '|' !in raw) return chain.proceed(request)
        if (languages.size < 2) {
            val single = languages.firstOrNull()
            val url = request.url.newBuilder().apply {
                if (single == null) removeAllQueryParameters(PARAM) else setQueryParameter(PARAM, single)
            }.build()
            return chain.proceed(request.newBuilder().url(url).build())
        }

        val futures = languages.map { lang ->
            POOL.submit(Callable {
                if (chain.call().isCanceled()) throw IOException("Canceled")
                val url = request.url.newBuilder().setQueryParameter(PARAM, lang).build()
                send(request.newBuilder().url(url).build())
            })
        }
        val responses = futures.map { runCatching { it.get() }.getOrNull() }
        val ok = responses.filter { it != null && it.isSuccessful }.filterNotNull()
        if (ok.isEmpty()) {
            val first = responses.filterNotNull().firstOrNull()
            responses.filterNotNull().drop(1).forEach { it.close() }
            return first ?: throw IOException("All language requests failed")
        }
        val bodies = ok.map { runCatching { JSONObject(it.body?.string().orEmpty()) }.getOrNull() }
        responses.filterNotNull().filter { it !in ok }.forEach { it.close() }
        ok.drop(1).forEach { it.close() }

        // Only IOException may leave an interceptor: anything else crashes the app on OkHttp's
        // thread. Unreadable bodies (a dropped connection, a throttled burst) fail the call instead.
        val pages = bodies.filterNotNull()
        if (pages.isEmpty()) {
            ok.first().close()
            throw IOException("No language response could be read")
        }
        val merged = try {
            merge(pages, request.url.queryParameter("sort_by"))
        } catch (e: Exception) {
            ok.first().close()
            throw IOException("Could not merge language responses", e)
        }
        return ok.first().newBuilder()
            .body(merged.toString().toResponseBody("application/json".toMediaTypeOrNull()))
            .build()
    }

    internal fun merge(pages: List<JSONObject>, sortBy: String?): JSONObject {
        if (pages.isEmpty()) {
            return JSONObject().put("page", 1).put("results", JSONArray()).put("total_pages", 0).put("total_results", 0)
        }
        val seen = HashSet<Long>()
        val items = ArrayList<JSONObject>()
        pages.forEach { page ->
            val results = page.optJSONArray("results") ?: JSONArray()
            for (i in 0 until results.length()) {
                val item = results.optJSONObject(i) ?: continue
                if (seen.add(item.optLong("id", -1L))) items.add(item)
            }
        }
        val field = sortBy?.substringBefore('.')?.takeIf { it.isNotBlank() } ?: "popularity"
        val ascending = sortBy?.endsWith(".asc") == true
        val sorted = items.sortedWith { a, b ->
            val x = a.opt(field)?.toString().orEmpty()
            val y = b.opt(field)?.toString().orEmpty()
            val dx = x.toDoubleOrNull()
            val dy = y.toDoubleOrNull()
            val cmp = if (dx != null && dy != null) dx.compareTo(dy) else x.compareTo(y)
            if (ascending) cmp else -cmp
        }
        return JSONObject().apply {
            put("page", pages.first().optInt("page", 1))
            put("results", JSONArray(sorted))
            put("total_pages", pages.maxOf { it.optInt("total_pages", 1) })
            put("total_results", pages.sumOf { it.optInt("total_results", 0) })
        }
    }

    private companion object {
        const val PARAM = "with_original_language"
        val POOL = Executors.newCachedThreadPool()
    }
}
