package com.example.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** The browser's own Back button moves between pages, by their addresses. */
@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) = Unit

@Composable
actual fun isTelevision(): Boolean = false

@Composable
actual fun FollowThemeOutsidePage(darkTheme: Boolean) = Unit

@Composable
actual fun StatusBarIconsOverImage(overImage: Boolean) = Unit

@Composable
actual fun FullScreenWindow(onDismissRequest: () -> Unit, content: @Composable () -> Unit) =
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false), content)

@Composable
actual fun PictureWindow(onDismissRequest: () -> Unit, content: @Composable () -> Unit) =
    Dialog(onDismissRequest, DialogProperties(usePlatformDefaultWidth = false), content)

internal actual fun <T> T.watchDraws(beforeDraw: () -> Unit): () -> Unit
    where T : Modifier.Node, T : CompositionLocalConsumerModifierNode {
    // A browser doesn't say when the page is about to be drawn, so look often enough to seem immediate.
    val job = coroutineScope.launch {
        while (isActive) {
            beforeDraw()
            delay(40)
        }
    }
    return { job.cancel() }
}
