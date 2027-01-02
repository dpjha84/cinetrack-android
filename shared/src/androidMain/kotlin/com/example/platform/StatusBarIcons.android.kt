package com.example.platform

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.util.findActivity

/**
 * Light status bar icons while [overImage] is true, for screens that draw a dark backdrop
 * under the (transparent, edge-to-edge) status bar. Otherwise the icons follow the app theme,
 * so in the light theme the clock and battery stay readable over the image.
 */
@Composable
actual fun StatusBarIconsOverImage(overImage: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val lightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    DisposableEffect(overImage, lightTheme) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = lightTheme && !overImage
        onDispose { controller?.isAppearanceLightStatusBars = lightTheme }
    }
}
