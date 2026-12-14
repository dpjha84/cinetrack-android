package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.OttMoneySaverCalculator
import com.example.util.StreamingPlanner

/**
 * Streaming Autopilot: a 3-month plan of which apps to keep, start and pause so the person's
 * Watching list and watchlist get watched for less. Free sees this month and the total; Pro sees
 * every month, sets the pace and gets renewal reminders.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StreamingAutopilotSection(
    state: MediaViewModel.AutopilotUiState,
    isPro: Boolean,
    annualPriceLabel: String,
    providerLogos: Map<String, String>,
    onSetPace: (Int) -> Unit,
    onShare: () -> Unit,
    onUpgradePro: () -> Unit
) {
    val colors = WatchPilotColors.current
    val context = LocalContext.current
    val region = state.regionCode
    fun money(v: Float) = OttMoneySaverCalculator.formatAmount(v, region, forceWholeUnits = true)
    val plan = state.plan

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        shape = WpShapes.large,
        modifier = Modifier.fillMaxWidth().testTag("autopilot_section")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoMode, contentDescription = null, tint = colors.goldAccent, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.autopilot_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (!isPro) ProBadge()
            }
            Text(
                text = stringResource(R.string.autopilot_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (plan == null || plan.isEmpty) {
                Text(
                    text = stringResource(
                        if (plan != null && plan.titlesNotStreaming > 0) R.string.autopilot_empty_no_apps else R.string.autopilot_empty
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("autopilot_empty")
                )
                return@Column
            }

            // Savings: shown to everyone, it is the reason to look.
            Text(
                text = if (plan.savings > 0.5f) {
                    stringResource(R.string.autopilot_savings, money(plan.savings), money(plan.yearlySavings))
                } else {
                    stringResource(R.string.autopilot_no_savings, money(plan.planCost))
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (plan.savings > 0.5f) colors.greenAccent else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(WpShapes.small)
                    .background(if (plan.savings > 0.5f) colors.greenChipContainer else colors.neutralChipContainer)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("autopilot_savings")
            )

            if (isPro) {
                PaceChips(state, onSetPace)
            }

            plan.months.forEachIndexed { index, month ->
                if (isPro || index == 0) {
                    MonthCard(month, region, providerLogos)
                }
            }

            if (!isPro) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(WpShapes.small)
                        .background(colors.neutralChipContainer)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.goldAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.autopilot_locked),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Button(
                    onClick = onUpgradePro,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.goldSolidBg, contentColor = colors.onGoldSolid),
                    shape = WpShapes.medium,
                    modifier = Modifier.heightIn(min = 48.dp).fillMaxWidth().testTag("autopilot_upgrade")
                ) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.autopilot_unlock, annualPriceLabel),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                val notes = buildList {
                    if (plan.titlesLeftOver > 0) add(stringResource(R.string.autopilot_leftover, plan.titlesLeftOver))
                    if (plan.titlesNotStreaming > 0) add(stringResource(R.string.autopilot_not_streaming, plan.titlesNotStreaming))
                    if (state.uncheckedTitles > 0) add(stringResource(R.string.autopilot_unchecked, state.uncheckedTitles))
                    add(stringResource(R.string.autopilot_renewal_hint))
                }
                notes.forEach { note ->
                    Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val shareTitle = stringResource(R.string.autopilot_share)
                val shareText = autopilotShareText(plan, region)
                OutlinedButton(
                    onClick = {
                        onShare()
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, shareTitle)) }
                    },
                    shape = WpShapes.medium,
                    modifier = Modifier.heightIn(min = 48.dp).fillMaxWidth().testTag("autopilot_share")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, tint = colors.goldAccent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(shareTitle, color = colors.goldAccent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ProBadge() {
    val colors = WatchPilotColors.current
    Text(
        text = "PRO",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = colors.goldAccent,
        modifier = Modifier
            .clip(WpShapes.small)
            .background(colors.goldChipContainer)
            .border(1.dp, colors.goldChipBorder, WpShapes.small)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaceChips(state: MediaViewModel.AutopilotUiState, onSetPace: (Int) -> Unit) {
    val colors = WatchPilotColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(R.string.autopilot_pace_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StreamingPlanner.PACE_PRESET_HOURS.forEach { hours ->
                FilterChip(
                    selected = state.paceHours == hours,
                    onClick = { onSetPace(hours) },
                    label = {
                        Text(
                            if (hours == 0) stringResource(R.string.autopilot_pace_auto)
                            else stringResource(R.string.autopilot_pace_hours, hours)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.goldChipContainer,
                        selectedLabelColor = colors.goldAccent
                    ),
                    modifier = Modifier.testTag("autopilot_pace_$hours")
                )
            }
        }
        if (state.paceHours == 0) {
            Text(
                text = state.historyWeeklyMinutes?.let {
                    stringResource(R.string.autopilot_pace_auto_history, autopilotHours(it))
                } ?: stringResource(R.string.autopilot_pace_auto_default, autopilotHours(StreamingPlanner.DEFAULT_WEEKLY_MINUTES)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MonthCard(month: StreamingPlanner.PlanMonth, region: String, logos: Map<String, String>) {
    val colors = WatchPilotColors.current
    val label = when (month.index) {
        0 -> stringResource(R.string.autopilot_month_0)
        1 -> stringResource(R.string.autopilot_month_1)
        else -> stringResource(R.string.autopilot_month_2)
    }
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(WpShapes.medium)
            .background(MaterialTheme.colorScheme.surface)
            .padding(12.dp)
            .testTag("autopilot_month_${month.index}")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                text = stringResource(
                    R.string.autopilot_month_cost,
                    OttMoneySaverCalculator.formatAmount(month.cost, region, forceWholeUnits = true),
                    autopilotHours(month.minutes)
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (month.picks.isEmpty()) {
            Text(
                text = stringResource(R.string.autopilot_month_nothing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        month.picks.forEach { pick ->
            Row(verticalAlignment = Alignment.Top) {
                ProviderLogo(name = pick.service.displayName, logoUrl = logos[pick.service.canonical], size = 32.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pick.service.displayName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ActionBadge(pick.action)
                    }
                    Text(
                        text = pick.slots.joinToString(", ") { slot ->
                            if (slot.kind == StreamingPlanner.Kind.NEW_EPISODES) "${slot.title} (new)" else slot.title
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        if (month.pause.isNotEmpty()) {
            Text(
                text = stringResource(R.string.autopilot_pause_line, month.pause.joinToString(", ") { it.displayName }),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = colors.redAccent
            )
        }
    }
}

@Composable
private fun ActionBadge(action: StreamingPlanner.Action) {
    val c = WatchPilotColors.current
    val (text, container, fg) = when (action) {
        StreamingPlanner.Action.KEEP -> Triple(stringResource(R.string.autopilot_keep), c.greenChipContainer, c.greenAccent)
        StreamingPlanner.Action.START -> Triple(stringResource(R.string.autopilot_start), c.goldChipContainer, c.goldAccent)
        StreamingPlanner.Action.INCLUDED -> Triple(stringResource(R.string.autopilot_included), c.neutralChipContainer, Color.Unspecified)
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (fg == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else fg,
        maxLines = 1,
        modifier = Modifier
            .clip(WpShapes.small)
            .background(container)
            .padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

internal fun autopilotHours(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return when {
        h == 0 -> "${m}m"
        m == 0 -> "${h}h"
        else -> "${h}h ${m}m"
    }
}

/** Plain-text plan for sharing: one line per month. */
internal fun autopilotShareText(plan: StreamingPlanner.StreamingPlan, region: String): String {
    val names = listOf("This month", "Next month", "Month after")
    val lines = plan.months.map { month ->
        val apps = month.picks.filter { it.action != StreamingPlanner.Action.INCLUDED }.joinToString(" + ") { it.service.displayName }
        val pause = month.pause.joinToString(", ") { it.displayName }
        buildString {
            append(names.getOrElse(month.index) { "Month ${month.index + 1}" })
            append(": ")
            append(apps.ifBlank { "nothing to pay for" })
            if (pause.isNotBlank()) append(" (pause $pause)")
        }
    }
    val saving = if (plan.savings > 0.5f) {
        "\nThat saves me about ${OttMoneySaverCalculator.formatAmount(plan.savings, region, forceWholeUnits = true)} over 3 months."
    } else ""
    return "My streaming plan from WatchPilot:\n" + lines.joinToString("\n") + saving +
        "\nhttps://play.google.com/store/apps/details?id=com.dpjha.moviebuddy"
}
