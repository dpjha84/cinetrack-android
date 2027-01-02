package com.example.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode

// What the screens need from the device or browser they are on.

/** Runs [onBack] instead of leaving the page when someone goes back. The one added last goes first. */
@Composable
expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

@Composable
expect fun isTelevision(): Boolean

/** Colours what surrounds the app, such as the clock and the system's bars, to suit its theme. */
@Composable
expect fun FollowThemeOutsidePage(darkTheme: Boolean)

/** Light clock and battery icons while [overImage] is true, for a dark picture that reaches up behind them. */
@Composable
expect fun StatusBarIconsOverImage(overImage: Boolean)

/** A window over the whole screen, on the page's background. */
@Composable
expect fun FullScreenWindow(onDismissRequest: () -> Unit, content: @Composable () -> Unit)

/** A window over the whole screen for looking at pictures. */
@Composable
expect fun PictureWindow(onDismissRequest: () -> Unit, content: @Composable () -> Unit)

/** Calls [beforeDraw] whenever the page is about to be redrawn; what it returns stops that. */
internal expect fun <T> T.watchDraws(beforeDraw: () -> Unit): () -> Unit
    where T : Modifier.Node, T : CompositionLocalConsumerModifierNode
