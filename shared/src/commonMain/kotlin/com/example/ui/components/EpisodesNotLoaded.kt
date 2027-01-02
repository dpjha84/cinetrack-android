package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.res.*
import org.jetbrains.compose.resources.stringResource

/** Shown in place of seasons or episodes that couldn't be loaded. [onRetry] is null when asking again can't help. */
@Composable
fun EpisodesNotLoaded(onRetry: (() -> Unit)?, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(Res.string.ui_episodes_not_available),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (onRetry != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Button(colors = wpButtonColors(), onClick = onRetry, modifier = Modifier.testTag("button_retry_episodes")) {
                Text(stringResource(Res.string.ui_try_again))
            }
        }
    }
}
