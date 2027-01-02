package com.example.platform

import android.content.res.Configuration
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.util.findActivity

@Composable
actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) =
    androidx.activity.compose.BackHandler(enabled, onBack)

@Composable
actual fun isTelevision(): Boolean =
    LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION

// Same scrims androidx.activity uses for 3-button navigation on Android 9 and earlier
private val LightNavScrim = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkNavScrim = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)

@Composable
actual fun FollowThemeOutsidePage(darkTheme: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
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

@Composable
actual fun PictureWindow(onDismissRequest: () -> Unit, content: @Composable () -> Unit) = Dialog(
    onDismissRequest = onDismissRequest,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    content = content
)

internal actual fun <T> T.watchDraws(beforeDraw: () -> Unit): () -> Unit
    where T : Modifier.Node, T : CompositionLocalConsumerModifierNode {
    val view = currentValueOf(LocalView)
    val listener = ViewTreeObserver.OnPreDrawListener {
        beforeDraw()
        true
    }
    view.viewTreeObserver.addOnPreDrawListener(listener)
    return { view.viewTreeObserver.takeIf { it.isAlive }?.removeOnPreDrawListener(listener) }
}
