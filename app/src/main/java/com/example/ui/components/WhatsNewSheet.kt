package com.example.ui.components

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.util.NextEpisodeWidget
import com.example.util.TonightNudgeWorker

/** Shown once after an update: what is new and a button to try each part. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(
    onDismiss: () -> Unit,
    onTryTonight: () -> Unit,
    onChooseLanguages: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var reminderOn by remember { mutableStateOf(TonightNudgeWorker.isEnabled(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            TonightNudgeWorker.setEnabled(context, true)
            reminderOn = true
        } else {
            Toast.makeText(context, R.string.alert_permission_needed, Toast.LENGTH_LONG).show()
        }
    }

    @Composable
    fun item(title: String, body: String, button: String?, enabled: Boolean = true, onClick: () -> Unit = {}) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (button != null) {
                OutlinedButton(onClick = onClick, enabled = enabled) { Text(button) }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)
                .testTag("sheet_whats_new"),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.whats_new_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

            item(
                stringResource(R.string.whats_new_tonight_title),
                stringResource(R.string.whats_new_tonight_body),
                stringResource(R.string.whats_new_tonight_button)
            ) { onDismiss(); onTryTonight() }

            item(
                stringResource(R.string.whats_new_languages_title),
                stringResource(R.string.whats_new_languages_body),
                stringResource(R.string.whats_new_languages_button)
            ) { onDismiss(); onChooseLanguages() }

            item(
                stringResource(R.string.whats_new_reminder_title),
                stringResource(R.string.whats_new_reminder_body),
                if (reminderOn) stringResource(R.string.whats_new_reminder_on) else stringResource(R.string.whats_new_reminder_button),
                enabled = !reminderOn
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    TonightNudgeWorker.setEnabled(context, true)
                    reminderOn = true
                }
            }

            val manager = remember { AppWidgetManager.getInstance(context) }
            val canPin = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported
            item(
                stringResource(R.string.whats_new_widget_title),
                stringResource(if (canPin) R.string.whats_new_widget_body_pin else R.string.whats_new_widget_body_manual),
                if (canPin) stringResource(R.string.whats_new_widget_button) else null
            ) {
                manager.requestPinAppWidget(ComponentName(context, NextEpisodeWidget::class.java), null, null)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onDismiss, modifier = Modifier.testTag("button_whats_new_done")) {
                    Text(stringResource(R.string.whats_new_done))
                }
            }
        }
    }
}
