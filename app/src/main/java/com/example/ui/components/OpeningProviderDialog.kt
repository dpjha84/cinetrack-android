package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.theme.WpShapes
import com.example.util.WatchProviderLauncher

/** Spinner shown while a watch provider is being opened. Back or an outside tap cancels. */
@Composable
fun OpeningProviderDialog() {
    val provider by WatchProviderLauncher.opening.collectAsStateWithLifecycle()
    val name = provider ?: return
    Dialog(onDismissRequest = { WatchProviderLauncher.cancel() }) {
        Surface(
            shape = WpShapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.testTag("dialog_opening_provider")
        ) {
            Row(
                modifier = Modifier.padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                Text(
                    text = if (name.isBlank()) {
                        stringResource(R.string.opening_provider_generic)
                    } else {
                        stringResource(R.string.opening_provider, name)
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}
