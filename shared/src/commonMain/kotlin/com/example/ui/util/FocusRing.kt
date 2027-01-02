package com.example.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusTargetModifierNode
import androidx.compose.ui.focus.Focusability
import androidx.compose.ui.focus.getFocusedRect
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.example.platform.watchDraws
import com.example.ui.theme.WatchPilotColors
import kotlinx.coroutines.launch

/**
 * Draws one gold ring around whatever has focus inside this element, for people using a remote or a
 * keyboard. Every button, card, chip and field gets it without doing anything itself. It never shows
 * while the screen is being touched.
 *
 * Dialogs, sheets and menus are separate windows, so each needs its own.
 */
@Composable
fun Modifier.focusRing(): Modifier = this then FocusRingElement(WatchPilotColors.current.goldAccent)

private data class FocusRingElement(val color: Color) : ModifierNodeElement<FocusRingNode>() {
    override fun create() = FocusRingNode(color)
    override fun update(node: FocusRingNode) {
        node.color = color
        node.invalidateDraw()
    }
}

private class FocusRingNode(var color: Color) : DelegatingNode(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    /** Never focused itself; it knows where focus is among everything inside. */
    private val inside = delegate(FocusTargetModifierNode(Focusability.Never))
    private var ring: Rect? = null
    private var stopWatching: (() -> Unit)? = null

    override fun onAttach() {
        watchWindow()
        // Moving focus and scrolling both redraw the page, so looking just before each draw never misses
        // a move, and costs nothing while the screen is still.
        stopWatching = watchDraws {
            val now = if (isAttached && currentValueOf(LocalWindowInfo).isWindowFocused && currentValueOf(LocalInputModeManager).inputMode == InputMode.Keyboard) inside.getFocusedRect() else null
            if (now != ring) {
                ring = now
                if (isAttached) invalidateDraw()
            }
        }
    }

    /** A dialog or message with a ring of its own takes this one away, and gives it back when it closes. */
    private fun watchWindow() {
        val window = currentValueOf(LocalWindowInfo)
        coroutineScope.launch { snapshotFlow { window.isWindowFocused }.collect { invalidateDraw() } }
    }

    override fun onDetach() {
        stopWatching?.invoke()
        stopWatching = null
        ring = null
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (ring == null) return
        // Asked again here: a page that is just opening may have been moved since.
        val box = inside.getFocusedRect() ?: return
        ring = box
        val gap = 2.dp.toPx()
        val line = 3.dp.toPx()
        val left = (box.left - gap).coerceAtLeast(line / 2)
        val top = (box.top - gap).coerceAtLeast(line / 2)
        val right = (box.right + gap).coerceAtMost(size.width - line / 2)
        val bottom = (box.bottom + gap).coerceAtMost(size.height - line / 2)
        if (right <= left || bottom <= top) return
        val corner = minOf(12.dp.toPx(), (bottom - top) / 2)
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(line)
        )
    }
}
