package com.example.ui.components

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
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
