package com.example.ui.util

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * With a remote something must always have focus: a page that opens starts on its main choice, and Back
 * returns to the card the page was opened from. Used on TV only; touch screens have no such place to keep.
 */
internal class PageFocus {
    /** The card with focus, among those marked with [returnFocus]. */
    var last: Int? = null
    /** The card to go back to, until it is on screen again. */
    var wanted by mutableStateOf<Int?>(null)
    var current = true
    /** The person has pressed a key here, or came back to a card: from now on focus is theirs. */
    var settled = false
    val start = FocusRequester()
}

internal val LocalPageFocus = staticCompositionLocalOf<PageFocus?> { null }

/** What each open page remembers, for as long as it stays open underneath. */
class PageFocusMemory internal constructor(internal val states: SaveableStateHolder) {
    private val open = mutableMapOf<String, Pair<Int, PageFocus>>()

    /** [depth]: 0 for the tabs, more for what opens on top. Showing a page forgets the ones above it. */
    internal fun enter(key: String, depth: Int): PageFocus {
        open.filter { (other, page) -> other != key && page.first > depth }.keys.forEach {
            open.remove(it)
            states.removeState(it)
        }
        return open.getOrPut(key) { depth to PageFocus() }.second
    }
}

@Composable
fun rememberPageFocusMemory(): PageFocusMemory {
    val states = rememberSaveableStateHolder()
    return remember(states) { PageFocusMemory(states) }
}

/**
 * [current]: whether this is the page being shown, rather than one fading out.
 * [part]: changes when the page swaps its whole content in place, such as the next step of setup or another tab.
 */
@Composable
fun FocusedPage(
    memory: PageFocusMemory,
    key: String,
    depth: Int,
    current: Boolean,
    part: Any? = null,
    content: @Composable () -> Unit
) {
    if (!LocalAdaptiveLayoutInfo.current.isTelevision) {
        content()
        return
    }
    val page = remember(key) { memory.enter(key, depth).also {
        it.wanted = it.last
        it.settled = false
    } }
    page.current = current
    val group = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    val showing by rememberUpdatedState(current)
    LaunchedEffect(key, part) {
        page.settled = false
        if (page.wanted != null) {
            val found = withTimeoutOrNull(RETURN_WAIT_MS) { snapshotFlow { page.wanted }.first { it == null } } != null
            page.wanted = null
            if (found) {
                page.settled = true
                return@LaunchedEffect
            }
        }
        // The main choice takes focus by itself when it appears (startFocus). Until then, after a moment,
        // anything on the page will do, so the remote always has a place to move from.
        for (attempt in 0 until START_ATTEMPTS) {
            if (attempt > 0) delay(START_RETRY_MS)
            // Asked after the wait: by then the person may have moved, and focus must not be pulled back.
            if (hasFocus || !showing) break
            runCatching { page.start.requestFocus() }
            if (!hasFocus && attempt >= FALLBACK_AFTER) runCatching { group.requestFocus() }
        }
    }
    memory.states.SaveableStateProvider(key) {
        CompositionLocalProvider(LocalPageFocus provides page) {
            Box(
                Modifier.fillMaxSize()
                    .onPreviewKeyEvent {
                        if (it.type == KeyEventType.KeyDown) page.settled = true
                        false
                    }
                    .focusRequester(group)
                    .onFocusChanged { hasFocus = it.hasFocus }
                    .focusGroup()
            ) { content() }
        }
    }
}

/** Marks a card that opens another page: Back from there gives it focus again. Put it before clickable(). */
@Composable
fun Modifier.returnFocus(): Modifier {
    val page = LocalPageFocus.current ?: return this
    // Tells this card from every other on the page, also within rows, and is the same when the page comes back.
    val card = currentCompositeKeyHash
    val requester = remember { FocusRequester() }
    if (page.wanted == card) {
        LaunchedEffect(page, card) {
            // Settled first: otherwise the page's starting point would take focus straight back.
            page.settled = true
            runCatching { requester.requestFocus() }
            page.wanted = null
        }
    }
    return focusRequester(requester).onFocusChanged {
        if (it.hasFocus) page.last = card else if (page.current && page.last == card) page.last = null
    }
}

/** Marks where a page starts with a remote. One per page. */
@Composable
fun Modifier.startFocus(): Modifier {
    val page = LocalPageFocus.current ?: return this
    LaunchedEffect(page) {
        if (!page.settled && page.wanted == null) runCatching { page.start.requestFocus() }
    }
    return focusRequester(page.start)
}

/** For what replaces part of a page in place, such as Settings within Profile: with a remote, go there. */
@Composable
fun Modifier.takeFocusOnOpen(enabled: Boolean = true): Modifier {
    if (!enabled || !LocalAdaptiveLayoutInfo.current.isTelevision) return this
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
    return focusRequester(requester)
}

private const val RETURN_WAIT_MS = 1_500L
private const val START_RETRY_MS = 100L
private const val START_ATTEMPTS = 24
private const val FALLBACK_AFTER = 6
