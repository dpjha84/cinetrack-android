package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.WatchPilotColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** How far, as a share of the card width, a drag must go to count as a decision. */
internal const val SWIPE_DECISION_FRACTION = 0.3f

/** True when a drag of [offsetPx] on a card [widthPx] wide decides: right = watch tonight, left = pass. */
internal fun swipeDecision(offsetPx: Float, widthPx: Float): Boolean? = when {
    widthPx <= 0f -> null
    offsetPx >= widthPx * SWIPE_DECISION_FRACTION -> true
    offsetPx <= -widthPx * SWIPE_DECISION_FRACTION -> false
    else -> null
}

/**
 * A deck card that follows the finger: drag right for Watch tonight, left to Pass. It tilts as it
 * moves and shows a stamp for the choice. [content] gets `decide(liked)` so the buttons fly the card
 * out the same way. [nudge] gives a short right-left wiggle once, to show the card can be swiped.
 */
@Composable
internal fun SwipeDeckCard(
    cardKey: String,
    nudge: Boolean,
    onDecision: (liked: Boolean) -> Unit,
    content: @Composable BoxScope.(decide: (Boolean) -> Unit) -> Unit
) {
    val colors = WatchPilotColors.current
    val scope = rememberCoroutineScope()
    val offset = remember(cardKey) { Animatable(0f) }
    var widthPx by remember { mutableIntStateOf(0) }
    val decidedState = remember(cardKey) { mutableStateOf(false) }
    var decided by decidedState

    // One lasting decide() that always acts on the current card. Compose can reuse the buttons'
    // click handlers from an earlier card, so a decide() made per card would leave them stuck
    // on a card that was already decided (taps then did nothing).
    val latestOffset by rememberUpdatedState(offset)
    val latestDecided by rememberUpdatedState(decidedState)
    val latestOnDecision by rememberUpdatedState(onDecision)
    val decide: (Boolean) -> Unit = remember {
        { liked ->
            val cardDecided = latestDecided
            if (!cardDecided.value) {
                cardDecided.value = true
                val cardOffset = latestOffset
                val onCardDecision = latestOnDecision
                scope.launch {
                    val out = (if (widthPx > 0) widthPx else 1000) * 1.4f
                    cardOffset.animateTo(if (liked) out else -out, tween(220))
                    onCardDecision(liked)
                }
            }
        }
    }

    if (nudge) {
        LaunchedEffect(cardKey) {
            delay(600)
            if (widthPx == 0 || decided) return@LaunchedEffect
            offset.animateTo(widthPx * 0.12f, tween(260))
            offset.animateTo(-widthPx * 0.12f, tween(360))
            offset.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    val progress = if (widthPx > 0) (offset.value / (widthPx * SWIPE_DECISION_FRACTION)).coerceIn(-1f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .onSizeChanged { widthPx = it.width }
            .graphicsLayer {
                translationX = offset.value
                rotationZ = if (widthPx > 0) offset.value / widthPx * 14f else 0f
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1.2f)
            }
            .pointerInput(cardKey) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, dx ->
                        if (decided) return@detectHorizontalDragGestures
                        change.consume()
                        scope.launch { offset.snapTo(offset.value + dx) }
                    },
                    onDragEnd = {
                        when (val choice = swipeDecision(offset.value, widthPx.toFloat())) {
                            null -> scope.launch { offset.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
                            else -> decide(choice)
                        }
                    },
                    onDragCancel = {
                        if (!decided) scope.launch { offset.animateTo(0f, spring()) }
                    }
                )
            }
            .testTag("swipe_deck_card")
    ) {
        content(decide)
        // Stamps fade in as the card moves: green on the left edge for a like, red on the right for a pass.
        if (progress > 0.05f) {
            SwipeStamp(
                text = stringResource(R.string.ui_watch_tonight).uppercase(),
                color = colors.greenAccent,
                alpha = progress,
                modifier = Modifier.align(Alignment.TopStart).padding(20.dp).graphicsLayer { rotationZ = -12f }
            )
        } else if (progress < -0.05f) {
            SwipeStamp(
                text = stringResource(R.string.ui_pass).uppercase(),
                color = colors.redAccent,
                alpha = -progress,
                modifier = Modifier.align(Alignment.TopEnd).padding(20.dp).graphicsLayer { rotationZ = 12f }
            )
        }
    }
}

@Composable
private fun SwipeStamp(text: String, color: Color, alpha: Float, modifier: Modifier) {
    Text(
        text = text,
        color = color,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 20.sp,
        letterSpacing = 1.5.sp,
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), MaterialTheme.shapes.small)
            .border(BorderStroke(3.dp, color), MaterialTheme.shapes.small)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** "← Pass · Swipe · Watch tonight →" line shown above the deck. */
@Composable
internal fun SwipeHint(modifier: Modifier = Modifier) {
    val colors = WatchPilotColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = colors.redAccent, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(stringResource(R.string.ui_pass), color = colors.redAccent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Text(
            text = stringResource(R.string.swipe_hint_middle),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 10.dp)
        )
        Text(stringResource(R.string.ui_watch_tonight), color = colors.greenAccent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(4.dp))
        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = colors.greenAccent, modifier = Modifier.size(16.dp))
    }
}
