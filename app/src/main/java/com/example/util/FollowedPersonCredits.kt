package com.example.util

import com.example.data.local.MediaEntity
import com.example.data.remote.tmdb.TmdbKnownForDto

/**
 * Which titles count for a person someone follows (unit tested). Only the work they are known for
 * on TMDB: an actor's acting roles, a director's directing. A producer credit of an actor does not count.
 */
object FollowedPersonCredits {
    const val ACTING = "Acting"
    const val DIRECTING = "Directing"

    /** [knownFor] is TMDB's known_for_department; unknown is treated as acting. */
    fun creditsFor(knownFor: String?, cast: List<TmdbKnownForDto>, crew: List<TmdbKnownForDto>): List<TmdbKnownForDto> {
        val department = knownFor?.takeIf { it.isNotBlank() } ?: ACTING
        return if (department.equals(ACTING, ignoreCase = true)) cast
        else crew.filter { it.department.equals(department, ignoreCase = true) }
    }

    /**
     * Names the person on the candidate in the field that matches their work, so the picker's
     * reason line is true: cast for actors, director for directors. Other departments are not named.
     */
    fun tag(entity: MediaEntity, name: String, knownFor: String?): MediaEntity {
        val department = knownFor?.takeIf { it.isNotBlank() } ?: ACTING
        return when {
            department.equals(ACTING, ignoreCase = true) && entity.cast.isBlank() -> entity.copy(cast = name)
            department.equals(DIRECTING, ignoreCase = true) && entity.directorOrCreator.isBlank() -> entity.copy(directorOrCreator = name)
            else -> entity
        }
    }
}

/** A person's page lists their titles newest first (unit tested). */
object PersonCredits {
    /** Release date (films) or first air date (shows), newest first; titles with no date go last. */
    fun newestFirst(credits: List<TmdbKnownForDto>): List<TmdbKnownForDto> =
        credits.sortedWith(
            compareByDescending<TmdbKnownForDto> { date(it).isNotBlank() }
                .thenByDescending { date(it) }
                .thenBy { it.id }
        )

    private fun date(credit: TmdbKnownForDto): String =
        (credit.releaseDate?.takeIf { it.isNotBlank() } ?: credit.firstAirDate).orEmpty()
}
