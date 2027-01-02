package com.example.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** What the browser's Back button and the Escape key do, last one first. */
object PageBack {
    private val handlers = mutableListOf<() -> Unit>()

    internal fun add(handler: () -> Unit): () -> Unit {
        handlers += handler
        return { handlers -= handler }
    }

    /** False when nothing on the page wants it. */
    fun goBack(): Boolean {
        val handler = handlers.lastOrNull() ?: return false
        handler()
        return true
    }
}

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val latest by rememberUpdatedState(onBack)
    DisposableEffect(enabled) {
        val remove = if (enabled) PageBack.add { latest() } else null
        onDispose { remove?.invoke() }
    }
}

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
