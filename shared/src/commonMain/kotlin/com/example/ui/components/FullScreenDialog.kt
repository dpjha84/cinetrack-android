package com.example.ui.components

import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxHeight
import com.example.platform.FullScreenWindow
import com.example.ui.util.contentWidth
import com.example.ui.util.AdaptiveMediumMax
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.util.focusRing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

/**
 * A dialog that covers the whole screen. The window is edge-to-edge, so the content is padded for the
 * status bar, navigation bar, display cutout and keyboard; otherwise buttons at the bottom can end up
 * under the navigation bar on some devices.
 */
@Composable
fun FullScreenDialog(
    onDismissRequest: () -> Unit,
    testTag: String? = null,
    content: @Composable () -> Unit
) {
    FullScreenWindow(onDismissRequest) {
        val background = MaterialTheme.colorScheme.background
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
