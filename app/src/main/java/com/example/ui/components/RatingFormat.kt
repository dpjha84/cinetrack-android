package com.example.ui.components

/** TMDB reports 0 for titles nobody has voted on yet, so show "NR" instead of a zero score. */
fun formatRating(rating: Float): String =
    if (rating > 0f) String.format("%.1f", rating) else "NR"
