package com.example.ui.components

import androidx.compose.foundation.layout.heightIn
import com.example.ui.theme.WpShapes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.MonetizationState
import com.example.data.model.OttMoneySaverSummary
import com.example.data.model.OttRecommendation
import com.example.ui.theme.WatchPilotColors
import com.example.util.OttMoneySaverCalculator

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OttMoneySaverSheet(
    monetizationState: MonetizationState,
    summary: OttMoneySaverSummary,
    effectiveRegionCode: String,
    onDismiss: () -> Unit,
    onToggleProvider: (String) -> Unit,
    onSetPrice: (String, Float?) -> Unit,
    onToggleStreamOnMyAppsOnly: (Boolean) -> Unit,
    onUpgradePro: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ottColors = WatchPilotColors.current
    var editingProvider by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("ott_money_saver_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OTT Money-Saver Radar",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Audit your streaming subscriptions against your $effectiveRegionCode Watchlist",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close OTT Money-Saver")
                }
            }

            Text(
                text = "Select the OTT apps you currently pay for:",
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OttMoneySaverCalculator.servicesForRegion(effectiveRegionCode).forEach { svc ->
                    val selected = svc.canonicalName in monetizationState.subscribedProviders
                    val chipLabel = OttMoneySaverCalculator.chipLabel(
                        svc,
                        effectiveRegionCode,
                        monetizationState.customMonthlyPrices
                    )
                    FilterChip(
                        selected = selected,
                        onClick = { onToggleProvider(svc.canonicalName) },
                        label = {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ottColors.neutralChipContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = ottColors.goldSolidBg,
                            selectedLabelColor = ottColors.onGoldSolid
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = ottColors.neutralChipBorder,
                            selectedBorderColor = ottColors.goldChipBorder
                        )
                    )
                }
            }

            val selectedServices = OttMoneySaverCalculator.servicesForRegion(effectiveRegionCode)
                .filter { it.canonicalName in monetizationState.subscribedProviders }
            if (selectedServices.isNotEmpty()) {
                Column {
                    Text(text = "What you pay per month", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "~ is an estimate. Edit it to match your plan (for yearly plans, divide by 12).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    selectedServices.forEach { svc ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = OttMoneySaverCalculator.chipLabel(
                                    svc,
                                    effectiveRegionCode,
                                    monetizationState.customMonthlyPrices
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { editingProvider = svc.canonicalName },
                                modifier = Modifier.testTag("btn_edit_price_${svc.canonicalName}")
                            ) {
                                Text("Edit", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // "On My Apps" Filter Toggle
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = WpShapes.medium
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Filter Library to 'On My Apps'",
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (monetizationState.isPro) {
                                "Only show Watchlist & Library items included on your selected apps."
                            } else {
                                "WatchPilot Pro • Hide rentals & unowned OTT services in Library."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = monetizationState.streamOnMyAppsOnly,
                        onCheckedChange = onToggleStreamOnMyAppsOnly,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ottColors.onGoldSolid,
                            checkedTrackColor = ottColors.goldSolidBg
                        )
                    )
                }
            }

            if (summary.subscribedCount == 0) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = WpShapes.medium
                ) {
                    Text(
                        text = "Tap the streaming apps you subscribe to above — WatchPilot calculates how many of your ${summary.totalAuditedWatchlistCount} active Watchlist/Watching titles stream on each service and highlights unused subscriptions you can pause!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                // Spend & Savings Hero Banner
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, ottColors.goldChipBorder),
                    shape = WpShapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            Text("Est. Monthly Spend", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${summary.estimatedMonthlySpendLabel}/mo",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "${summary.coveredWatchlistCount}/${summary.totalAuditedWatchlistCount} watchlist titles covered",
                                style = MaterialTheme.typography.bodySmall,
                                color = ottColors.cyanAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Potential Savings", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "${summary.potentialMonthlySavingsLabel}/mo",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge,
                                color = if (summary.potentialMonthlySavingsUsd > 0f) ottColors.greenAccent else ottColors.goldAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = "Pause 0-match apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = ottColors.greenAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (!monetizationState.isPro) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ottColors.goldChipContainer),
                        border = BorderStroke(1.dp, ottColors.goldChipBorder),
                        shape = WpShapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Savings, contentDescription = null, tint = ottColors.goldAccent)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Unlock Full Per-Service Breakdown",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Text(
                                text = "We detected ${summary.potentialMonthlySavingsLabel}/mo in potential savings across your ${summary.subscribedCount} apps. Upgrade to WatchPilot Pro (${monetizationState.annualPriceLabel}) to see exact 'Pause & Save' recommendations!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = onUpgradePro,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ottColors.goldSolidBg,
                                    contentColor = ottColors.onGoldSolid
                                ),
                                shape = WpShapes.medium,
                                modifier = Modifier.heightIn(min = 48.dp).fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.WorkspacePremium, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Unlock with Pro", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        summary.items.forEach { audit ->
                            val (badgeContainer, badgeBorder, badgeText) = when (audit.recommendation) {
                                OttRecommendation.PAUSE_AND_SAVE -> Triple(ottColors.redChipContainer, ottColors.redChipBorder, ottColors.redAccent)
                                OttRecommendation.CONSIDER_ROTATING -> Triple(ottColors.goldChipContainer, ottColors.goldChipBorder, ottColors.goldAccent)
                                OttRecommendation.KEEP_ACTIVE -> Triple(ottColors.greenChipContainer, ottColors.greenChipBorder, ottColors.greenAccent)
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = WpShapes.medium
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val costLabel = audit.monthlyCostLabel.ifBlank {
                                            OttMoneySaverCalculator.formatAmount(audit.monthlyCostEstimateUsd, effectiveRegionCode)
                                        }
                                        Text(
                                            text = if (audit.monthlyCostEstimateUsd > 0f) {
                                                "${audit.displayName} (~$costLabel/mo)"
                                            } else {
                                                audit.displayName
                                            },
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 8.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(WpShapes.small)
                                                .background(badgeContainer)
                                                .border(1.dp, badgeBorder, WpShapes.small)
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = audit.recommendation.badgeText,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = badgeText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (audit.matchingTitlesCount == 0) {
                                            "0 titles from your active Watchlist/Watching list stream here in $effectiveRegionCode."
                                        } else {
                                            "${audit.matchingTitlesCount} match(es): ${audit.matchingTitlesPreview.joinToString(", ")}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingProvider?.let { provider ->
        val key = OttMoneySaverCalculator.priceKey(effectiveRegionCode, provider)
        val saved = monetizationState.customMonthlyPrices[key]
        var input by remember(provider) {
            mutableStateOf(saved?.toString()?.removeSuffix(".0").orEmpty())
        }
        val parsed = OttMoneySaverCalculator.parsePriceInput(input)
        val name = OttMoneySaverCalculator.displayProviderNameForRegion(provider, effectiveRegionCode)
        val symbol = OttMoneySaverCalculator.currencySpecForRegion(effectiveRegionCode).symbol

        AlertDialog(
            onDismissRequest = { editingProvider = null },
            title = { Text(name) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Monthly price ($symbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = parsed != null,
                    onClick = {
                        onSetPrice(provider, parsed)
                        editingProvider = null
                    }
                ) { Text("Save", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onSetPrice(provider, null)
                        editingProvider = null
                    }
                ) { Text("Use estimate", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        )
    }
}

private const val PRIVACY_POLICY_URL = "https://dpjha84.github.io/pixelpocket/watchpilot/privacy.html"
private const val ACCOUNT_DELETION_URL = "https://dpjha84.github.io/pixelpocket/watchpilot/account-deletion.html"

@Composable
fun LegalComplianceDialog(
    onDismiss: () -> Unit
) {
    val legalColors = WatchPilotColors.current
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text("Privacy, Terms & Data Attribution", fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "TMDB & JustWatch Attribution",
                    fontWeight = FontWeight.SemiBold,
                    color = legalColors.goldAccent,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(R.string.tmdb_attribution),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Privacy & Data Ownership",
                    fontWeight = FontWeight.SemiBold,
                    color = legalColors.goldAccent,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "Your watchlist, episode progress, ratings, and custom collections are stored locally on your device and optionally synced to your private Google Cloud account when signed in with Google. You can export your data or permanently delete your account and cloud data anytime from Profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Subscriptions & Advertising",
                    fontWeight = FontWeight.SemiBold,
                    color = legalColors.goldAccent,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = "WatchPilot Free displays clearly labeled inline sponsored banners, periodic time-capped trailer interstitials, and optional rewarded video passes via Google AdMob so core tracking remains free. WatchPilot Pro removes all ads and is billed through Google Play.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(
                    Triple("Full privacy policy", PRIVACY_POLICY_URL, "link_privacy_policy"),
                    Triple("Account & data deletion", ACCOUNT_DELETION_URL, "link_account_deletion")
                ).forEach { (label, url, tag) ->
                    TextButton(
                        // runCatching: a device without a browser must not crash the app
                        onClick = { runCatching { uriHandler.openUri(url) } },
                        modifier = Modifier.testTag(tag)
                    ) {
                        Text(label, color = legalColors.goldAccent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = legalColors.goldAccent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    )
}
