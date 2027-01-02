package com.example.ui.util

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.example.platform.isTelevision
import androidx.compose.ui.unit.dp

enum class AdaptiveWidthClass {
    COMPACT,   // < 600.dp (Phones portrait)
    MEDIUM,    // 600.dp .. 839.dp (Foldables unfolded / 7-8" tablets / landscape phones)
    EXPANDED   // >= 840.dp (Tablets landscape & large tablets portrait)
}

@Immutable
data class AdaptiveLayoutInfo(
    val widthClass: AdaptiveWidthClass = AdaptiveWidthClass.COMPACT,
    val availableWidth: Dp = 360.dp,
    val availableHeight: Dp = 800.dp,
    /** Used from across the room with a remote: nothing may depend on touch, swiping or a web page. */
    val isTelevision: Boolean = false
) {
    val isTabletOrWide: Boolean get() = widthClass != AdaptiveWidthClass.COMPACT
    val isExpanded: Boolean get() = widthClass == AdaptiveWidthClass.EXPANDED

    /**
     * Number of poster columns for browse grids (HomeScreen catalog, etc.).
     * Keeps Compact phones strictly at 2 columns.
     */
    val posterGridColumns: Int
        get() = when {
            widthClass == AdaptiveWidthClass.COMPACT -> 2
            widthClass == AdaptiveWidthClass.MEDIUM -> 3
            else -> (availableWidth / 210.dp).toInt().coerceIn(4, 8)
        }

    /** Columns for plain poster walls ("See all" lists), where a poster has little text under it. */
    val posterWallColumns: Int
        get() = when (widthClass) {
            AdaptiveWidthClass.COMPACT -> 3
            AdaptiveWidthClass.MEDIUM -> 4
            AdaptiveWidthClass.EXPANDED -> (availableWidth / 190.dp).toInt().coerceIn(5, 9)
        }

    /**
     * Number of wide card columns (Trailers, Library, Search results, Filmography, Episodes).
     * Keeps Compact phones strictly at 1 column.
     */
    val cardGridColumns: Int
        get() = when {
            widthClass == AdaptiveWidthClass.COMPACT -> 1
            availableWidth >= 1600.dp -> 4
            availableWidth >= 1180.dp -> 3
            else -> 2
        }

    /**
     * Height of the picture at the top of a page: [wide] on tablets and up, [narrow] on phones. Less where the
     * screen is low (a TV, a phone on its side), so what the page is for still shows under it.
     */
    fun bannerHeight(wide: Dp, narrow: Dp): Dp =
        if (isTabletOrWide) (availableHeight * 0.45f).coerceIn(220.dp, wide) else narrow

    /** Side padding for a scrolling grid that should be no wider than [max]; at least [min]. */
    fun gridSidePadding(min: Dp, max: Dp = WideContentMax): Dp = ((availableWidth - max) / 2).coerceAtLeast(min)

    /** Whether two-pane detail/welcome splits should activate (>= 840dp). */
    val useTwoPaneLayout: Boolean
        get() = widthClass == AdaptiveWidthClass.EXPANDED && availableWidth >= 840.dp
}

/** The widest a page gets on a desktop screen; beyond it lines are too long to read and rows too far apart. */
val WideContentMax = 1280.dp

/** Below the two-column width every page uses all of it. */
val AdaptiveMediumMax = 840.dp

/**
 * Takes the full width up to [max] and sits in the middle beyond it. Use this rather than fillMaxWidth()
 * followed by widthIn(): there the first one fixes the width and the limit does nothing.
 */
fun Modifier.contentWidth(max: Dp): Modifier = fillMaxWidth().wrapContentWidth().widthIn(max = max).fillMaxWidth()

val LocalAdaptiveLayoutInfo = compositionLocalOf { AdaptiveLayoutInfo() }

/** A remote has its own Back button, so a TV shows no back arrows. */
val showsBackArrows: Boolean
    @Composable get() = !LocalAdaptiveLayoutInfo.current.isTelevision

/** Whether titles can be saved here. Without a library, nothing offers to save, rate or tick off. */
val LocalHasLibrary = staticCompositionLocalOf { true }

/**
 * On a TV pages fill the screen: pictures, the menu and lists run to its edges, while text and buttons keep
 * this much away from them, in case a TV trims the picture.
 */
val TelevisionEdge = 20.dp

/** Keeps what stands at the top of a page clear of the status bar, or of a TV's edge. */
@Composable
fun Modifier.topEdgePadding(): Modifier =
    if (LocalAdaptiveLayoutInfo.current.isTelevision) padding(top = TelevisionEdge) else statusBarsPadding()

/** Wide margins on a TV for a page with a few things in the middle, such as setup. None elsewhere. */
@Composable
fun Modifier.televisionMargins(): Modifier =
    if (LocalAdaptiveLayoutInfo.current.isTelevision) padding(horizontal = 48.dp, vertical = 27.dp) else this

@Composable
fun AdaptiveLayoutProvider(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val television = isTelevision()
    BoxWithConstraints(modifier = modifier.fillMaxSize().then(if (television) Modifier.background(MaterialTheme.colorScheme.background) else Modifier)) {
        val w = maxWidth
        val h = maxHeight
        val widthClass = when {
            w < 600.dp -> AdaptiveWidthClass.COMPACT
            w < 840.dp -> AdaptiveWidthClass.MEDIUM
            else -> AdaptiveWidthClass.EXPANDED
        }
        val info = remember(widthClass, w, h, television) {
            AdaptiveLayoutInfo(
                widthClass = widthClass,
                availableWidth = w,
                availableHeight = h,
                isTelevision = television
            )
        }
        CompositionLocalProvider(LocalAdaptiveLayoutInfo provides info) {
            Box(Modifier.fillMaxSize().focusRing()) { content() }
        }
    }
}
