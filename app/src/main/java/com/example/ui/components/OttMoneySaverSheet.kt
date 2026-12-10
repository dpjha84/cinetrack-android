package com.example.ui.components

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.layout.heightIn
import com.example.ui.theme.WpShapes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import coil.compose.AsyncImage
import com.example.data.model.OttAuditItem
import com.example.util.OttAdviceRules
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
import androidx.compose.foundation.layout.fillMaxSize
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
    onSetPrice: (String, Float?, Boolean) -> Unit,
    onToggleStreamOnMyAppsOnly: (Boolean) -> Unit,
    onUpgradePro: () -> Unit,
    providerLogos: Map<String, String> = emptyMap()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ottColors = WatchPilotColors.current
    var editingProvider by remember { mutableStateOf<String?>(null) }
    val services = OttMoneySaverCalculator.servicesForRegion(effectiveRegionCode)
    val isPro = monetizationState.isPro
    val headline = OttAdviceRules.headline(summary)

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
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Title
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ui_money_saver),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.money_saver_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close money saver")
                }
            }

            // 2. The suggestion, first, so the answer is the first thing seen
            if (summary.subscribedCount > 0) {
                val hasSavings = summary.potentialMonthlySavingsUsd > 0f
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasSavings) ottColors.greenChipContainer else MaterialTheme.colorScheme.surfaceVariant
                    ),
                    border = BorderStroke(1.dp, if (hasSavings) ottColors.greenChipBorder else ottColors.goldChipBorder),
                    shape = WpShapes.large,
                    modifier = Modifier.fillMaxWidth().testTag("money_saver_hero")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Savings,
                                contentDescription = null,
                                tint = if (hasSavings) ottColors.greenAccent else ottColors.goldAccent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.money_saver_our_advice),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = if (isPro) {
                                headline.orEmpty()
                            } else if (hasSavings) {
                                stringResource(R.string.money_saver_teaser, summary.potentialMonthlySavingsLabel)
                            } else {
                                stringResource(R.string.money_saver_teaser_none)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("money_saver_headline")
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StatBlock(
                                label = stringResource(R.string.ui_est_monthly_spend),
                                value = stringResource(R.string.ui_mo, summary.estimatedMonthlySpendLabel),
                                modifier = Modifier.weight(1f)
                            )
                            StatBlock(
                                label = stringResource(R.string.ui_potential_savings),
                                value = stringResource(R.string.ui_mo, summary.potentialMonthlySavingsLabel),
                                valueColor = if (hasSavings) ottColors.greenAccent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Text(
                            text = stringResource(
                                R.string.ui_watchlist_titles_covered,
                                summary.coveredWatchlistCount.toString(),
                                summary.totalAuditedWatchlistCount.toString()
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!isPro) {
                            Button(
                                onClick = onUpgradePro,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ottColors.goldSolidBg,
                                    contentColor = ottColors.onGoldSolid
                                ),
                                shape = WpShapes.medium,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .fillMaxWidth()
                                    .testTag("money_saver_upgrade")
                            ) {
                                Icon(Icons.Filled.WorkspacePremium, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    stringResource(R.string.money_saver_unlock, monetizationState.annualPriceLabel),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 3. Pick your apps
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.money_saver_your_apps),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.money_saver_pick_apps),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    services.forEach { svc ->
                        val selected = svc.canonicalName in monetizationState.subscribedProviders
                        val custom = monetizationState.customMonthlyPrices[
                            OttMoneySaverCalculator.priceKey(effectiveRegionCode, svc.canonicalName)
                        ]
                        val price = custom ?: OttMoneySaverCalculator.monthlyPriceForRegion(svc, effectiveRegionCode)
                        ProviderTile(
                            name = OttMoneySaverCalculator.displayLabelForRegion(svc, effectiveRegionCode),
                            logoUrl = providerLogos[svc.canonicalName],
                            caption = if (price > 0f) {
                                (if (custom == null) "~" else "") + OttMoneySaverCalculator.formatAmount(price, effectiveRegionCode, forceWholeUnits = true)
                            } else "",
                            selected = selected,
                            onClick = { onToggleProvider(svc.canonicalName) },
                            testTag = "tile_${svc.canonicalName}"
                        )
                    }
                }
            }

            if (summary.subscribedCount == 0) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = WpShapes.medium
                ) {
                    Text(
                        text = stringResource(R.string.money_saver_empty, summary.totalAuditedWatchlistCount.toString()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                // 4. One card per app
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.money_saver_app_by_app),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    summary.items.forEach { audit ->
                        AppAdviceCard(
                            audit = audit,
                            logoUrl = providerLogos[audit.providerName],
                            regionCode = effectiveRegionCode,
                            isPro = isPro,
                            onEditPrice = { editingProvider = audit.providerName },
                            onUpgrade = onUpgradePro
                        )
                    }
                }
            }

            // 5. Library filter
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = WpShapes.medium
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.ui_filter_library_to_my_apps),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = if (isPro) {
                                "Only show Watchlist & Library items included on your selected apps."
                            } else {
                                "WatchPilot Pro • Hide rentals & services you don't pay for in Library."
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

            // 6. Honest footnote
            Text(
                text = stringResource(R.string.money_saver_footnote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    editingProvider?.let { provider ->
        val key = OttMoneySaverCalculator.priceKey(effectiveRegionCode, provider)
        val saved = monetizationState.customMonthlyPrices[key]
        var amount by remember(provider) { mutableStateOf<Float?>(null) }
        var annual by remember(provider) { mutableStateOf(key in monetizationState.annualBillingKeys) }
        val name = OttMoneySaverCalculator.displayProviderNameForRegion(provider, effectiveRegionCode)
        val symbol = OttMoneySaverCalculator.currencySpecForRegion(effectiveRegionCode).symbol

        AlertDialog(
            onDismissRequest = { editingProvider = null },
            title = { Text(name) },
            text = {
                SubscriptionPriceInput(
                    key = provider,
                    currencySymbol = symbol.toString(),
                    savedMonthly = saved,
                    savedAnnual = key in monetizationState.annualBillingKeys,
                    onValueChange = { a, isAnnual -> amount = a; annual = isAnnual }
                )
            },
            confirmButton = {
                TextButton(
                    enabled = amount != null,
                    onClick = {
                        onSetPrice(provider, amount, annual)
                        editingProvider = null
                    }
                ) { Text(stringResource(R.string.ui_save), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onSetPrice(provider, null, false)
                        editingProvider = null
                    }
                ) { Text(stringResource(R.string.ui_use_estimate), maxLines = 1, overflow = TextOverflow.Ellipsis) }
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
            Text(stringResource(R.string.ui_privacy_terms_data_attribution), fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.ui_tmdb_justwatch_attribution),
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
                    text = stringResource(R.string.ui_privacy_data_ownership),
                    fontWeight = FontWeight.SemiBold,
                    color = legalColors.goldAccent,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(R.string.ui_your_watchlist_episode_progress_ratings_and),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.ui_subscriptions_advertising),
                    fontWeight = FontWeight.SemiBold,
                    color = legalColors.goldAccent,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    text = stringResource(R.string.ui_watchpilot_free_displays_clearly_labeled_inline),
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
                Text(stringResource(R.string.ui_close), color = legalColors.goldAccent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    )
}


@Composable
private fun StatBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** The app's logo, or its initials when no logo is available. */
@Composable
private fun ProviderLogo(name: String, logoUrl: String?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size / 4)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.trim().take(2).uppercase(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
internal fun ProviderTile(
    name: String,
    logoUrl: String?,
    caption: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier.width(72.dp),
    logoSize: androidx.compose.ui.unit.Dp = 56.dp
) {
    val ottColors = WatchPilotColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(WpShapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .semantics { this.selected = selected }
    ) {
        // Selected: a gold ring with a small gap around the logo, so the ring never blends into
        // the logo's own artwork, and a green tick ("I pay for this") cut out of the corner with
        // the sheet colour. Gold ring and green tick stay distinct in light and dark themes.
        val logoShape = RoundedCornerShape(logoSize / 4 + 4.dp)
        Box {
            Box(
                modifier = Modifier
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) ottColors.goldSolidBg else ottColors.neutralChipBorder,
                        shape = logoShape
                    )
                    .padding(if (selected) 4.dp else 0.dp)
            ) {
                ProviderLogo(
                    name = name,
                    logoUrl = logoUrl,
                    size = if (selected) logoSize - 8.dp else logoSize
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 5.dp, y = (-5).dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(ottColors.greenSolidBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = ottColors.onGreenSolid, modifier = Modifier.size(13.dp))
                }
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (caption.isNotBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun AppAdviceCard(
    audit: OttAuditItem,
    logoUrl: String?,
    regionCode: String,
    isPro: Boolean,
    onEditPrice: () -> Unit,
    onUpgrade: () -> Unit
) {
    val ottColors = WatchPilotColors.current
    val (badgeContainer, badgeBorder, badgeText) = when (audit.recommendation) {
        OttRecommendation.PAUSE_AND_SAVE -> Triple(ottColors.redChipContainer, ottColors.redChipBorder, ottColors.redAccent)
        OttRecommendation.CONSIDER_ROTATING -> Triple(ottColors.goldChipContainer, ottColors.goldChipBorder, ottColors.goldAccent)
        OttRecommendation.KEEP_ACTIVE -> Triple(ottColors.greenChipContainer, ottColors.greenChipBorder, ottColors.greenAccent)
        OttRecommendation.NOT_CHECKED -> Triple(ottColors.neutralChipContainer, ottColors.neutralChipBorder, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val priceLabel = audit.monthlyCostLabel.ifBlank {
        OttMoneySaverCalculator.formatAmount(audit.monthlyCostEstimateUsd, regionCode)
    }
    Card(
        // Explicit content colour: in the dark theme surfaceVariant equals secondaryContainer, so
        // the default would turn every title and icon on this card cyan.
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        shape = WpShapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("advice_${audit.providerName}")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProviderLogo(name = audit.displayName, logoUrl = logoUrl, size = 44.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = audit.displayName,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (audit.monthlyCostEstimateUsd > 0f) {
                        Text(
                            text = stringResource(R.string.ui_mo, priceLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onEditPrice, modifier = Modifier.testTag("btn_edit_price_${audit.providerName}")) {
                    Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.money_saver_edit_price, audit.displayName))
                }
                if (isPro) {
                    Box(
                        modifier = Modifier
                            .clip(WpShapes.small)
                            .background(badgeContainer)
                            .border(1.dp, badgeBorder, WpShapes.small)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = OttAdviceRules.action(audit.recommendation),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = badgeText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            if (isPro) {
                Text(
                    text = OttAdviceRules.reason(audit, priceLabel, regionCode),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            } else {
                // Locked advice: one tappable row. Light theme keeps the soft gold tint; in the dark
                // theme a gold tint over slate turns muddy brown, so it uses a raised slate panel
                // with a thin gold outline instead. The PRO pill carries the gold accent.
                val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(WpShapes.small)
                        .background(if (dark) MaterialTheme.colorScheme.surfaceContainerHigh else ottColors.goldChipContainer)
                        .border(1.dp, ottColors.goldChipBorder.copy(alpha = if (dark) 0.45f else 0.6f), WpShapes.small)
                        .clickable(onClick = onUpgrade)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("locked_advice_${audit.providerName}")
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = ottColors.goldAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.money_saver_locked),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.ui_pro),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ottColors.onGoldSolid,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ottColors.goldSolidBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
