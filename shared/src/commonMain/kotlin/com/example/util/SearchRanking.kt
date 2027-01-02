package com.example.util

import com.example.data.model.MultiSearchCategory
import com.example.data.model.SearchCounts
import com.example.data.model.TmdbSearchResultItem
import com.example.platform.separateAccents

/** The order of search results and of the chips above them. TMDB's own order is kept apart from two rules. */
object SearchRanking {

    /** One result with what is needed to compare it; [votes] is 0 for people. */
    data class Hit<T>(
        val item: T,
        val name: String,
        val isPerson: Boolean,
        val popularity: Double,
        val votes: Int
    )

    /** Below this TMDB popularity a title is too little known to be moved up for a half-typed name. */
    private const val WELL_KNOWN = 5.0

    /** TMDB's results in the order they are shown. */
    fun <T> order(query: String, hits: List<Hit<T>>): List<T> = exactNameFirst(query, unfinishedWord(query, hits))

    /**
     * TMDB puts names holding the typed letters as a whole word first, however little known: "avenge" gave
     * nine unknown films before the Avengers. When such a name is less popular than the best one whose word
     * is only begun, the begun ones, most popular first, move up past every less popular result.
     */
    private fun <T> unfinishedWord(query: String, hits: List<Hit<T>>): List<Hit<T>> {
        val typed = normalize(query)
        if (typed.isEmpty()) return hits
        val (begun, others) = hits.partition {
            val name = " ${normalize(it.name)} "
            " $typed" in name && " $typed " !in name
        }
        val best = begun.maxOfOrNull { it.popularity } ?: return hits
        val firstBegun = hits.indexOf(begun.first())
        if (best < WELL_KNOWN || hits.take(firstBegun).none { it.popularity < best }) return hits

        val waiting = ArrayDeque(begun.sortedByDescending { it.popularity })
        return buildList {
            for (other in others) {
                while (waiting.isNotEmpty() && waiting.first().popularity > other.popularity) add(waiting.removeFirst())
                add(other)
            }
            addAll(waiting)
        }
    }

    /**
     * A title or person with exactly the searched name goes first ("dark": Dark before Dark Shadows), but
     * only when it is at least as well known as the result it passes: "alia" still starts with Alia Bhatt,
     * not with a little-known film called Alia.
     */
    fun <T> exactNameFirst(query: String, hits: List<Hit<T>>): List<T> {
        val first = hits.firstOrNull() ?: return emptyList()
        val closeness = hits.associateWith { closeness(query, it.name) }
        val exact = hits
            .filter { closeness.getValue(it) > closeness.getValue(first) && isAtLeastAsKnown(it, first) }
            .maxWithOrNull(compareBy({ closeness.getValue(it) }, { it.votes }, { it.popularity }))
            ?: return hits.map { it.item }
        return listOf(exact.item) + hits.filter { it !== exact }.map { it.item }
    }

    /** 2 for the name as typed, 1 when only "the" differs ("animal" means Animal before The Animal), else 0. */
    private fun closeness(query: String, name: String): Int {
        val typed = normalize(query)
        val found = normalize(name)
        return when {
            typed.isEmpty() -> 0
            found == typed -> 2
            found.removePrefix("the ") == typed.removePrefix("the ") -> 1
            else -> 0
        }
    }

    private fun isAtLeastAsKnown(hit: Hit<*>, other: Hit<*>): Boolean =
        // Votes change slowly, so they decide between titles; people have none.
        if (!hit.isPerson && !other.isPerson) hit.votes >= other.votes && hit.votes > 0
        else hit.popularity >= other.popularity

    /** Lower case, no punctuation or Latin accents. Indian vowel signs stay. */
    fun normalize(text: String): String =
        separateAccents(text)
            .replace(Regex("[\\u0300-\\u036f]"), "")
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), " ")
            .trim()

    fun inCategory(results: List<TmdbSearchResultItem>, category: MultiSearchCategory): List<TmdbSearchResultItem> = when (category) {
        MultiSearchCategory.ALL -> results
        MultiSearchCategory.MOVIES -> results.filter { it is TmdbSearchResultItem.Media && it.isMovie }
        MultiSearchCategory.TV_SHOWS -> results.filter { it is TmdbSearchResultItem.Media && !it.isMovie }
        MultiSearchCategory.PEOPLE -> results.filterIsInstance<TmdbSearchResultItem.Person>()
    }

    fun counts(results: List<TmdbSearchResultItem>) = SearchCounts(
        all = results.size,
        movies = inCategory(results, MultiSearchCategory.MOVIES).size,
        tvShows = inCategory(results, MultiSearchCategory.TV_SHOWS).size,
        people = inCategory(results, MultiSearchCategory.PEOPLE).size
    )

    /** All first, then the type of the best match, then the others in their usual order. */
    fun chipOrder(results: List<TmdbSearchResultItem>): List<MultiSearchCategory> {
        val best = when (val top = results.firstOrNull()) {
            null -> return MultiSearchCategory.entries
            is TmdbSearchResultItem.Person -> MultiSearchCategory.PEOPLE
            is TmdbSearchResultItem.Media ->
                if (top.isMovie) MultiSearchCategory.MOVIES else MultiSearchCategory.TV_SHOWS
        }
        return (listOf(MultiSearchCategory.ALL, best) + MultiSearchCategory.entries).distinct()
    }

    /**
     * True when [new] is a different search and not the same one being typed or corrected, so a chip chosen
     * for the last search can't hide the new results.
     */
    fun startsNewSearch(old: String, new: String): Boolean {
        val before = old.trim().lowercase()
        val after = new.trim().lowercase()
        if (before.isEmpty() || after.isEmpty()) return before != after
        return !after.startsWith(before) && !before.startsWith(after)
    }
}
