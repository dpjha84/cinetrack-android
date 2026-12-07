package com.example.data.model

/** A public review of a title, taken from TMDB's community reviews. */
data class TitleReview(
    val author: String,
    /** Author's own score out of 10, when they gave one. */
    val rating: Float?,
    val text: String,
    val date: String
)
