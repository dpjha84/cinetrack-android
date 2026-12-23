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
    WaitingDialog(
        text = if (name.isBlank()) {
            stringResource(R.string.opening_provider_generic)
        } else {
            stringResource(R.string.opening_provider, name)
        },
        testTag = "dialog_opening_provider",
        onDismissRequest = { WatchProviderLauncher.cancel() }
    )
}

/** Shown until the account is really gone; a large library takes a minute or two. Can't be dismissed. */
@Composable
fun DeletingAccountDialog(deleting: Boolean) {
    if (deleting) WaitingDialog(stringResource(R.string.deleting_account), "dialog_deleting_account", onDismissRequest = {})
}

@Composable
private fun WaitingDialog(text: String, testTag: String, onDismissRequest: () -> Unit) {
    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = WpShapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.testTag(testTag)
        ) {
            Row(
                modifier = Modifier.padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 3.dp)
                Text(text = text, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
