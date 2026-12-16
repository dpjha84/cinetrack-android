package com.example.util

/**
 * How Home rows and onboarding order titles (unit tested). Popularity alone put daily soaps rated
 * 2–5 and unrated films (0.0) at the top of "Popular" and onboarding. Titles that clear
 * [worthShowing] (a rating of at least [MIN_RATING] from at least [MIN_VOTES] votes, the same bar as
 * Tonight) keep the list's popularity order; the rest stay in the list after them, ordered by
 * [score], which weighs the rating by its votes, so a 9.0 from 5 votes doesn't beat a 7.1 from thousands.
 * Titles not released yet have no rating to judge, so they pass and score as an average title.
 */
object CatalogQuality {
    const val MIN_RATING = 6.0
    const val MIN_VOTES = 20

    /** [releaseDate] and [today] are "yyyy-MM-dd"; a blank release date counts as released. */
    fun worthShowing(voteAverage: Double?, voteCount: Int?, releaseDate: String?, today: String): Boolean {
        if (!releaseDate.isNullOrBlank() && releaseDate > today) return true
        return (voteAverage ?: 0.0) >= MIN_RATING && (voteCount ?: 0) >= MIN_VOTES
    }

    /**
     * Rating weighted by votes (a Bayesian average): with few votes it stays near [MIN_RATING], with
     * many it is the title's own rating. A title not out yet scores [MIN_RATING].
     */
    fun score(voteAverage: Double?, voteCount: Int?, releaseDate: String?, today: String): Double {
        if (!releaseDate.isNullOrBlank() && releaseDate > today) return MIN_RATING
        val v = (voteCount ?: 0).coerceAtLeast(0).toDouble()
        val r = voteAverage ?: 0.0
        return (v / (v + MIN_VOTES)) * r + (MIN_VOTES / (v + MIN_VOTES)) * MIN_RATING
    }
}
