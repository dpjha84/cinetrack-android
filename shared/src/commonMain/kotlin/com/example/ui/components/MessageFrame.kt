package com.example.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.util.TelevisionEdge
import com.example.ui.util.focusRing

/**
 * Around a message at the bottom of the screen. A finger can go straight to its buttons, a remote can't: on a
 * TV a message with buttons takes the remote while it shows. It starts on the last button, never on a
 * yes, so pressing OK once too often agrees to nothing. Up or Back leaves it, and the page
 * is then exactly where it was.
 */
@Composable
fun MessageFrame(hasButtons: Boolean, onLeave: () -> Unit, content: @Composable () -> Unit) {
    if (!LocalAdaptiveLayoutInfo.current.isTelevision || !hasButtons) {
        content()
        return
    }
    Box(Modifier.fillMaxWidth().height(1.dp)) {
        Popup(
            alignment = Alignment.BottomCenter,
            onDismissRequest = onLeave,
            properties = PopupProperties(focusable = true)
        ) {
            val focus = remember { FocusRequester() }
            val focusManager = LocalFocusManager.current
            LaunchedEffect(Unit) {
                runCatching { focus.requestFocus() }
                // From the first button to the last one.
                for (step in 1..20) if (!focusManager.moveFocus(FocusDirection.Down) && !focusManager.moveFocus(FocusDirection.Right)) break
            }
            Box(
                Modifier.padding(bottom = TelevisionEdge).widthIn(max = 640.dp).focusRing().focusRequester(focus)
                    .testTag("message_frame")
                    .onPreviewKeyEvent {
                        if (it.type != KeyEventType.KeyDown || it.key != Key.DirectionUp) return@onPreviewKeyEvent false
                        if (!focusManager.moveFocus(FocusDirection.Up)) onLeave()
                        true
                    }
            ) { content() }
        }
    }
}
