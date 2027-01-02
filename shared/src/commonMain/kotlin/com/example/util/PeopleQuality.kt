package com.example.util

import com.example.data.remote.tmdb.TmdbKnownForDto

/**
 * Which people from TMDB's "popular people" are worth showing (unit tested). TMDB's list is ranked
 * by recent page views and is often led by actors known only for 1930s films, so Home and
 * onboarding keep people with at least one well-known title from the last [RECENT_YEARS] years.
 */
object PeopleQuality {
    const val RECENT_YEARS = 25
    const val MIN_VOTES = 100

    fun isCurrent(knownFor: List<TmdbKnownForDto>?, currentYear: Int): Boolean =
        knownFor.orEmpty().any { title ->
            val year = (title.releaseDate ?: title.firstAirDate)?.take(4)?.toIntOrNull() ?: return@any false
            year >= currentYear - RECENT_YEARS && (title.voteCount ?: 0) >= MIN_VOTES
        }

    /** The current people, or everyone when none are (so the row is never empty). */
    fun <T> keepCurrent(people: List<T>, knownFor: (T) -> List<TmdbKnownForDto>?, currentYear: Int): List<T> {
        val current = people.filter { isCurrent(knownFor(it), currentYear) }
        return current.ifEmpty { people }
    }
}
