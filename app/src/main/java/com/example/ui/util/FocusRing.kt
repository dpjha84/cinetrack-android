package com.example.ui.util

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.onFocusedBoundsChanged
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WatchPilotColors

/**
 * Draws one gold ring around whatever has focus inside this element, for people using a remote or a
 * keyboard. Every button, card, chip and field gets it without doing anything itself. It never shows
 * while the screen is being touched.
 *
 * Dialogs, sheets and menus are separate windows, so each needs its own.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.focusRing(): Modifier {
    var host by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var focused by remember { mutableStateOf<Rect?>(null) }
    val byKeys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val color = WatchPilotColors.current.goldAccent
    return this
            .onGloballyPositioned { host = it }
            .onFocusedBoundsChanged { target ->
                val inside = host?.takeIf { it.isAttached }
                focused = if (target == null || inside == null || !target.isAttached) null
                // Clipped to what is visible, so the ring of a half-scrolled card stays on the card.
                else inside.localBoundingBoxOf(target, clipBounds = true).takeIf { it.width > 0f && it.height > 0f }
            }
            .drawWithContent {
                drawContent()
                val box = focused
                if (byKeys && box != null) {
                    val gap = 2.dp.toPx()
                    val line = 3.dp.toPx()
                    val left = (box.left - gap).coerceAtLeast(line / 2)
                    val top = (box.top - gap).coerceAtLeast(line / 2)
                    val right = (box.right + gap).coerceAtMost(size.width - line / 2)
                    val bottom = (box.bottom + gap).coerceAtMost(size.height - line / 2)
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
}
