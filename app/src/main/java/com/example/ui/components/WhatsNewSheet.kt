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

/** Shown once after an update: what is new in this version. [onTryTonight] and [onChooseLanguages] are kept for callers; 5.7 has no item for them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(
    onDismiss: () -> Unit,
    onTryTonight: () -> Unit,
    onChooseLanguages: () -> Unit,
    onOpenCalendar: () -> Unit = {},
    onOpenAutopilot: () -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var notificationsAllowed by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            if (!TonightNudgeWorker.isEnabled(context)) TonightNudgeWorker.setEnabled(context, true)
            notificationsAllowed = true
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
                stringResource(R.string.whats_new_calendar_title),
                stringResource(R.string.whats_new_calendar_body),
                stringResource(R.string.whats_new_calendar_button)
            ) {
                onOpenCalendar()
            }

            // On by default now; the button only appears while notifications are not allowed.
            item(
                stringResource(R.string.whats_new_reminder_title),
                stringResource(R.string.whats_new_reminder_body),
                if (notificationsAllowed) null else stringResource(R.string.whats_new_reminder_button)
            ) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }

            item(
                stringResource(R.string.whats_new_autopilot_title),
                stringResource(R.string.whats_new_autopilot_body),
                stringResource(R.string.whats_new_autopilot_button)
            ) {
                onOpenAutopilot()
            }

            item(stringResource(R.string.whats_new_library_title), stringResource(R.string.whats_new_library_body), null)

            item(stringResource(R.string.whats_new_pro_title), stringResource(R.string.whats_new_pro_body), null)

            val manager = remember { AppWidgetManager.getInstance(context) }
            val canPin = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported
            item(
                stringResource(R.string.whats_new_widget_title),
                stringResource(if (canPin) R.string.whats_new_widget_body_pin else R.string.whats_new_widget_body_manual),
                if (canPin) stringResource(R.string.whats_new_widget_button) else null
            ) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    manager.requestPinAppWidget(ComponentName(context, NextEpisodeWidget::class.java), null, null)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onDismiss, modifier = Modifier.testTag("button_whats_new_done")) {
                    Text(stringResource(R.string.whats_new_done))
                }
            }
        }
    }
}
