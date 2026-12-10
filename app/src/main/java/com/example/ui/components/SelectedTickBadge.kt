package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.WatchPilotColors

/**
 * The one "selected" mark for picture pickers (streaming apps, people): a green tick on a ring of
 * the surface colour, placed on the corner of a gold-ringed picture. Gold ring = selected item,
 * green tick = chosen. Use this everywhere a picture tile can be selected so the app stays consistent.
 */
@Composable
fun SelectedTickBadge(modifier: Modifier = Modifier, size: Dp = 22.dp) {
    val colors = WatchPilotColors.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(2.dp)
            .clip(CircleShape)
            .background(colors.greenSolidBg)
    ) {
        Icon(
            Icons.Filled.Check,
            contentDescription = "Selected",
            tint = colors.onGreenSolid,
            modifier = Modifier.size(size * 0.6f)
        )
    }
}
