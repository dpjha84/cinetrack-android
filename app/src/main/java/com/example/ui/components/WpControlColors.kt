package com.example.ui.components

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import com.example.ui.theme.WatchPilotColors

/** Gold with dark text, for every main button. Without it a button is brown in light mode. */
@Composable
fun wpButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = WatchPilotColors.current.goldSolidBg,
    contentColor = WatchPilotColors.current.onGoldSolid
)

/** Gold when on, for every switch. */
@Composable
fun wpSwitchColors(): SwitchColors = SwitchDefaults.colors(
    checkedThumbColor = WatchPilotColors.current.onGoldSolid,
    checkedTrackColor = WatchPilotColors.current.goldSolidBg
)

/**
 * The app's grey card with normal text. Without a text colour Android picks one by matching the
 * background, which made titles blue in dark mode and grey in light.
 */
@Composable
fun wpCardColors(alpha: Float = 1f): CardColors = CardDefaults.cardColors(
    containerColor = MaterialTheme.colorScheme.surfaceVariant.let { if (alpha < 1f) it.copy(alpha = alpha) else it },
    contentColor = MaterialTheme.colorScheme.onSurface
)
