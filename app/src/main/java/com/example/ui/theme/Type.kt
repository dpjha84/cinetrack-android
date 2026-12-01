package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/*
 * Five text sizes for the whole app: heading 24, title 20, subtitle 16, body 14, caption 12.
 * Nothing is smaller than 12sp. Use these styles instead of setting fontSize on a Text.
 */
private fun style(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp
)

private val Heading = style(24, 32)

val Typography = Typography(
    displayLarge = Heading,
    displayMedium = Heading,
    displaySmall = Heading,
    headlineLarge = Heading,
    headlineMedium = Heading,
    headlineSmall = Heading,
    titleLarge = style(20, 28),
    titleMedium = style(16, 24, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24),
    bodyMedium = style(14, 20),
    bodySmall = style(12, 16),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.Medium),
    labelSmall = style(12, 16, FontWeight.Medium)
)
