package com.example.ui.theme

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import com.example.util.findActivity

@Immutable
data class WatchPilotAccentColors(
    val isDark: Boolean,
    val goldAccent: Color,
    val goldSolidBg: Color,
    val onGoldSolid: Color,
    val goldChipContainer: Color,
    val goldChipBorder: Color,
    val cyanAccent: Color,
    val cyanSolidBg: Color,
    val onCyanSolid: Color,
    val cyanChipContainer: Color,
    val cyanChipBorder: Color,
    val greenAccent: Color,
    val greenSolidBg: Color,
    val onGreenSolid: Color,
    val greenChipContainer: Color,
    val greenChipBorder: Color,
    val orangeAccent: Color,
    val orangeChipContainer: Color,
    val orangeChipBorder: Color,
    val redAccent: Color,
    val redChipContainer: Color,
    val redChipBorder: Color,
    val neutralChipContainer: Color,
    val neutralChipBorder: Color
)

private val DarkAccentColors = WatchPilotAccentColors(
    isDark = true,
    goldAccent = CinemaGold,
    goldSolidBg = CinemaGold,
    onGoldSolid = DarkBackground,
    goldChipContainer = CinemaGold.copy(alpha = 0.20f),
    goldChipBorder = CinemaGold.copy(alpha = 0.55f),
    cyanAccent = CinemaCyan,
    cyanSolidBg = CinemaCyan,
    onCyanSolid = DarkBackground,
    cyanChipContainer = CinemaCyan.copy(alpha = 0.20f),
    cyanChipBorder = CinemaCyan.copy(alpha = 0.55f),
    greenAccent = CinemaGreen,
    greenSolidBg = CinemaGreen,
    onGreenSolid = DarkBackground,
    greenChipContainer = CinemaGreen.copy(alpha = 0.22f),
    greenChipBorder = CinemaGreen.copy(alpha = 0.50f),
    orangeAccent = Color(0xFFF97316),
    orangeChipContainer = Color(0xFFF97316).copy(alpha = 0.22f),
    orangeChipBorder = Color(0xFFF97316).copy(alpha = 0.50f),
    redAccent = CinemaRed,
    redChipContainer = CinemaRed.copy(alpha = 0.22f),
    redChipBorder = CinemaRed.copy(alpha = 0.50f),
    neutralChipContainer = DarkSurfaceVariant,
    neutralChipBorder = Color.White.copy(alpha = 0.16f)
)

private val LightAccentColors = WatchPilotAccentColors(
    isDark = false,
    goldAccent = CinemaGoldOnLight,
    goldSolidBg = CinemaGoldSolidLight,
    onGoldSolid = CinemaGoldInkLight,
    goldChipContainer = CinemaGoldTintLight,
    goldChipBorder = CinemaGoldBorderLight.copy(alpha = 0.75f),
    cyanAccent = CinemaCyanOnLight,
    cyanSolidBg = CinemaCyanSolidLight,
    onCyanSolid = LightSurface,
    cyanChipContainer = CinemaCyanTintLight,
    cyanChipBorder = CinemaCyanBorderLight.copy(alpha = 0.78f),
    greenAccent = CinemaGreenOnLight,
    greenSolidBg = CinemaGreenSolidLight,
    onGreenSolid = LightSurface,
    greenChipContainer = CinemaGreenTintLight,
    greenChipBorder = CinemaGreenBorderLight.copy(alpha = 0.65f),
    orangeAccent = CinemaAmberOnLight,
    orangeChipContainer = CinemaOrangeTintLight,
    orangeChipBorder = CinemaOrangeBorderLight.copy(alpha = 0.68f),
    redAccent = CinemaRedOnLight,
    redChipContainer = CinemaRedTintLight,
    redChipBorder = CinemaRedOnLight.copy(alpha = 0.55f),
    neutralChipContainer = LightSurface,
    neutralChipBorder = CinemaNeutralBorderLight
)

val LocalWatchPilotColors = staticCompositionLocalOf { DarkAccentColors }

object WatchPilotColors {
    val current: WatchPilotAccentColors
        @Composable get() = LocalWatchPilotColors.current
}

private val DarkColorScheme = darkColorScheme(
    primary = CinemaGold,
    onPrimary = DarkBackground,
    primaryContainer = CinemaGoldDark,
    onPrimaryContainer = CinemaGoldLight,
    secondary = CinemaCyan,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = CinemaCyan,
    tertiary = CinemaRed,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceHighlight,
    // Raised surfaces keep their own colour; the default tint is the gold primary, which turned headers beige.
    surfaceTint = DarkSurface,
    // Every surface level is set: the ones left out are Android's purple (sheets, switches that are off).
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainerHighest = DarkSurfaceHighlight,
    surfaceBright = DarkSurfaceHighlight,
    surfaceDim = DarkBackground,
    // The message bar ("Added to Watchlist · Undo · View")
    inverseSurface = DarkSurfaceHighlight,
    inverseOnSurface = DarkOnBackground,
    inversePrimary = CinemaGold
)

private val LightColorScheme = lightColorScheme(
    primary = CinemaGoldOnLight,
    onPrimary = LightSurface,
    primaryContainer = CinemaGoldTintLight,
    onPrimaryContainer = CinemaGoldOnLight,
    secondary = CinemaCyanSolidLight,
    onSecondary = LightSurface,
    secondaryContainer = CinemaCyanTintLight,
    onSecondaryContainer = CinemaCyanOnLight,
    tertiary = CinemaRedOnLight,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFCBD5E1),
    surfaceTint = LightSurface,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainerHighest = Color(0xFFE2E8F0),
    surfaceBright = LightSurface,
    surfaceDim = Color(0xFFE2E8F0),
    inverseSurface = LightOnSurface,
    inverseOnSurface = LightBackground,
    inversePrimary = CinemaGoldSolidLight
)

// Same scrims androidx.activity uses for 3-button navigation on Android 9 and earlier
private val LightNavScrim = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkNavScrim = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)

@Composable
fun MovieverseTheme(
    darkTheme: Boolean = true, // Default to sleek cinematic dark theme for immersion
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val accentColors = if (darkTheme) DarkAccentColors else LightAccentColors
    val view = LocalView.current
    if (!view.isInEditMode) {
        // Edge-to-edge on every Android version: transparent bars drawn over the app, with icon
        // colours that follow the app's own theme (which can differ from the system setting).
        // Never set window bar colours here; they are deprecated from Android 15 and switch
        // edge-to-edge off on older versions.
        DisposableEffect(darkTheme) {
            (view.context.findActivity() as? ComponentActivity)?.enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.auto(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT
                ) { darkTheme },
                navigationBarStyle = SystemBarStyle.auto(LightNavScrim, DarkNavScrim) { darkTheme }
            )
            onDispose { }
        }
    }

    CompositionLocalProvider(LocalWatchPilotColors provides accentColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = MaterialShapes,
            content = content
        )
    }
}

@Composable
fun CineTrackTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) = MovieverseTheme(darkTheme = darkTheme, content = content)

@Composable
fun WatchPilotTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) = MovieverseTheme(darkTheme = darkTheme, content = content)

