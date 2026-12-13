package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes
import com.example.util.EveningPickRules
import com.example.util.RichNotifications
import com.example.util.TonightNudgeWorker
import com.example.util.WeeklySummaryWorker
import com.example.util.findActivity

/**
 * Every notification switch in one card, with one row layout: the evening pick (with its time),
 * the weekly summary, and [proAlerts] (the Pro "new seasons & arrivals" row) on top.
 */
@Composable
fun NotificationSettingsCard(proAlerts: @Composable ColumnScope.() -> Unit) {
    val context = LocalContext.current
    val colors = WatchPilotColors.current
    var eveningOn by remember { mutableStateOf(TonightNudgeWorker.isEnabled(context)) }
    var eveningHour by remember { mutableStateOf(TonightNudgeWorker.hour(context)) }
    var weeklyOn by remember { mutableStateOf(WeeklySummaryWorker.isEnabled(context)) }
    var pending by remember { mutableStateOf<String?>(null) }
    // A switch can be on while the system hides its notifications (permission denied, app or channel off).
    var eveningBlocked by remember { mutableStateOf(!TonightNudgeWorker.canDeliver(context)) }
    var weeklyBlocked by remember { mutableStateOf(!WeeklySummaryWorker.canDeliver(context)) }
    fun refreshBlocked() {
        eveningBlocked = !TonightNudgeWorker.canDeliver(context)
        weeklyBlocked = !WeeklySummaryWorker.canDeliver(context)
    }
    // Checked again on return from system settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refreshBlocked() }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    fun openSystemSettings() {
        runCatching { context.startActivity(RichNotifications.settingsIntent(context)) }
    }

    fun applyOn(which: String) {
        when (which) {
            "evening" -> { TonightNudgeWorker.setEnabled(context, true); eveningOn = true }
            "weekly" -> { WeeklySummaryWorker.setEnabled(context, true); weeklyOn = true }
        }
        refreshBlocked()
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val which = pending
        pending = null
        if (granted) {
            if (which != null && which != FIX) applyOn(which)
        } else {
            Toast.makeText(context, R.string.notif_blocked_toast, Toast.LENGTH_LONG).show()
            // After "Don't allow" twice Android stops showing the prompt; only system settings can help.
            val activity = context.findActivity()
            val askable = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)
            if (which == FIX || !askable) openSystemSettings()
        }
        refreshBlocked()
    }
    fun needsPermission() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    fun turnOn(which: String) {
        if (needsPermission()) {
            pending = which
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else applyOn(which)
    }
    fun fixBlocked() {
        if (needsPermission()) {
            pending = FIX
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else openSystemSettings()
    }

    Card(
        shape = WpShapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("card_notifications")
    ) {
        if ((eveningOn && eveningBlocked) || (weeklyOn && weeklyBlocked)) {
            BlockedBanner(onFix = { fixBlocked() })
        }
        Column(modifier = Modifier.padding(16.dp), content = proAlerts)
        Divider()
        NotificationRow(
            icon = Icons.Default.Movie,
            tint = colors.goldAccent,
            chip = colors.goldChipContainer,
            title = stringResource(R.string.tonight_nudge_title),
            description = stringResource(R.string.tonight_nudge_desc),
            checked = eveningOn,
            onChange = { if (it) turnOn("evening") else { TonightNudgeWorker.setEnabled(context, false); eveningOn = false } },
            switchTag = "switch_tonight_nudge"
        )
        if (eveningOn) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 68.dp, end = 16.dp, bottom = 12.dp)
            ) {
                EveningPickRules.HOURS.forEach { hour ->
                    FilterChip(
                        selected = hour == eveningHour,
                        onClick = { TonightNudgeWorker.setHour(context, hour); eveningHour = hour },
                        label = { Text(EveningPickRules.hourLabel(hour)) },
                        modifier = Modifier.testTag("chip_evening_hour_$hour")
                    )
                }
            }
        }
        Divider()
        NotificationRow(
            icon = Icons.Default.CalendarMonth,
            tint = colors.greenAccent,
            chip = colors.greenChipContainer,
            title = stringResource(R.string.weekly_summary_title),
            description = stringResource(R.string.weekly_summary_desc),
            checked = weeklyOn,
            onChange = { if (it) turnOn("weekly") else { WeeklySummaryWorker.setEnabled(context, false); weeklyOn = false } },
            switchTag = "switch_weekly_summary"
        )
    }
}

private const val FIX = "fix"

@Composable
private fun BlockedBanner(onFix: () -> Unit) {
    Surface(
        shape = WpShapes.medium,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 16.dp)
            .testTag("banner_notifications_blocked")
    ) {
        Row(modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.NotificationsOff, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                stringResource(R.string.notif_blocked_banner),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onFix, modifier = Modifier.testTag("btn_notifications_turn_on")) {
                Text(stringResource(R.string.notif_blocked_action), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun Divider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}

@Composable
private fun NotificationRow(
    icon: ImageVector,
    tint: Color,
    chip: Color,
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    switchTag: String
) {
    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = WpShapes.medium, color = chip, modifier = Modifier.size(40.dp)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.padding(8.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, modifier = Modifier.testTag(switchTag))
    }
}
