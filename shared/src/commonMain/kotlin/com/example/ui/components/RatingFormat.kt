package com.example.ui.components

import com.example.platform.formatDecimals

/** TMDB reports 0 for titles nobody has voted on yet, so show "NR" instead of a zero score. */
fun formatRating(rating: Float): String =
    if (rating > 0f) formatDecimals(rating, 1, deviceStyle = true) else "NR"
