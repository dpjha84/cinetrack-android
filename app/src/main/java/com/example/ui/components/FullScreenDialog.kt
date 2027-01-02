package com.example.ui.components

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxHeight
import com.example.ui.util.contentWidth
import com.example.ui.util.AdaptiveMediumMax
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.util.focusRing
import android.os.Build
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/**
 * A dialog that covers the whole screen. The window is edge-to-edge, so the content is padded for the
 * status bar, navigation bar, display cutout and keyboard; otherwise buttons at the bottom can end up
 * under the navigation bar on some devices.
 */
@Composable
internal fun FullScreenDialog(
    onDismissRequest: () -> Unit,
    testTag: String? = null,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val view = LocalView.current
        val background = MaterialTheme.colorScheme.background
        val lightTheme = background.luminance() > 0.5f
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            // A dialog window still fits itself below the status bar by default while keeping the full
            // screen height, which pushed the bottom buttons off screen. Cover the whole display instead
            // and let safeDrawingPadding keep the content clear of the bars.
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            // On phones with a camera cutout, a dialog is also kept out of the cutout band at the
            // top (as tall as the status bar), which left it full height but shifted down, with the
            // bottom buttons under the screen edge. Let it into the cutout like the activity.
            window.attributes = window.attributes.apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    fitInsetsTypes = 0
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.setDimAmount(0f)
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = lightTheme
                isAppearanceLightNavigationBars = lightTheme
            }
        }
        Surface(
            modifier = Modifier.fillMaxSize().let { if (testTag != null) it.testTag(testTag) else it },
            color = background
        ) {
            // The TV margins match the rest of the app; on any wide screen the content stays readable in the middle.
            val edges = if (LocalAdaptiveLayoutInfo.current.isTelevision) Modifier.padding(horizontal = 48.dp, vertical = 27.dp) else Modifier
            Box(modifier = Modifier.fillMaxSize().focusRing().then(edges).safeDrawingPadding()) {
                Box(Modifier.fillMaxHeight().contentWidth(AdaptiveMediumMax)) { content() }
            }
        }
    }
}
