package com.example.ui.components

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.WatchAlertEvent
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes
import com.example.util.SetupChecklist

/**
 * The action center behind the bell on Home: what is left to set up, and updates about titles the
 * person saved. Reuses the setup card and the alert rows from Profile, so it looks the same.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionCenterSheet(
    setupProgress: SetupChecklist.Progress,
    titlesAdded: Int,
    updates: List<WatchAlertEvent>,
    alertsOn: Boolean,
    onStep: (SetupChecklist.Step) -> Unit,
    onOpenUpdate: (WatchAlertEvent) -> Unit,
    onTurnOnAlerts: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
                .testTag("action_center_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                stringResource(R.string.action_center_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            if (setupProgress.missing.isNotEmpty()) {
                FinishSetupCard(
                    progress = setupProgress,
                    titlesAdded = titlesAdded,
                    onStep = onStep
                )
            }

            Text(
                stringResource(R.string.action_center_updates),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            if (updates.isEmpty()) {
                Text(
                    stringResource(if (alertsOn) R.string.action_center_no_updates else R.string.action_center_alerts_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                if (!alertsOn) {
                    TextButton(
                        onClick = onTurnOnAlerts,
                        modifier = Modifier.padding(horizontal = 4.dp).testTag("action_center_turn_on_alerts")
                    ) { Text(stringResource(R.string.action_center_turn_on_alerts)) }
                }
            } else {
                updates.forEach { alert -> UpdateRow(alert) { onOpenUpdate(alert) } }
            }
        }
    }
}

@Composable
private fun UpdateRow(alert: WatchAlertEvent, onClick: () -> Unit) {
    Surface(
        shape = WpShapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(WpShapes.medium)
            .clickable(onClick = onClick)
            .testTag("action_center_update_${alert.id}")
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(alert.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${alert.alertType.badgeLabel} • ${alert.detailMessage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WatchPilotColors.current.greenAccent,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
