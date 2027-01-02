package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** The only three corner sizes: small (chips, thumbnails), medium (cards, buttons), large (sheets, pills). */
object WpShapes {
    val small = RoundedCornerShape(8.dp)
    val medium = RoundedCornerShape(12.dp)
    val large = RoundedCornerShape(20.dp)
}

val MaterialShapes = Shapes(
    extraSmall = WpShapes.small,
    small = WpShapes.small,
    medium = WpShapes.medium,
    large = WpShapes.medium,
    extraLarge = WpShapes.large
)
