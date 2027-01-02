package com.example.data.remote.tmdb

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * TMDB finds titles in one original language at a time. For "hi|en|mr" this asks once per language, side
 * by side, and puts the answers together in the order asked for. A language that fails is left out; only
 * when all fail does the question fail. (The phone does the same in TmdbMultiLanguageInterceptor.)
 */
suspend fun askPerLanguage(
    languages: String?, sortBy: String, ask: suspend (language: String?) -> TmdbSearchResponse
): TmdbSearchResponse {
    val each = languages.orEmpty().split('|').map { it.trim() }.filter { it.isNotBlank() }.distinct().take(4)
    if (each.size < 2) return ask(each.firstOrNull())
    val answers = coroutineScope {
        each.map { language ->
            async {
                try {
                    Result.success(ask(language))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }.awaitAll()
    }
    val pages = answers.mapNotNull { it.getOrNull() }
    if (pages.isEmpty()) throw answers.first().exceptionOrNull()!!
    return mergePages(pages, sortBy)
}

internal fun mergePages(pages: List<TmdbSearchResponse>, sortBy: String): TmdbSearchResponse {
    val all = pages.flatMap { it.results }.distinctBy { it.id }
    val order: Comparator<TmdbMediaDto> = when (sortBy.substringBefore('.')) {
        "vote_average" -> compareBy { it.voteAverage ?: 0.0 }
        "vote_count" -> compareBy { it.voteCount ?: 0 }
        "primary_release_date", "release_date" -> compareBy { it.releaseDate.orEmpty() }
        "first_air_date" -> compareBy { it.firstAirDate.orEmpty() }
        else -> compareBy { it.popularity ?: 0.0 }
    }
    return pages.first().copy(
        results = all.sortedWith(if (sortBy.endsWith(".asc")) order else order.reversed()),
        totalPages = pages.maxOf { it.totalPages },
        totalResults = pages.sumOf { it.totalResults }
    )
}
