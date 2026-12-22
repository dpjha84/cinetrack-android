package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.draw.scale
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
    onSetPrice: (String, Float?, Int) -> Unit,
    onToggleStreamOnMyAppsOnly: (Boolean) -> Unit,
    onUpgradePro: () -> Unit,
    providerLogos: Map<String, String> = emptyMap(),
    autopilot: com.example.ui.viewmodel.MediaViewModel.AutopilotUiState? = null,
    onSetAutopilotPace: (Int) -> Unit = {},
    onAutopilotShare: () -> Unit = {},
    onAutopilotUpgrade: () -> Unit = onUpgradePro,
    onSetRenewalDay: ((String, Int?) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ottColors = WatchPilotColors.current
    var editingProvider by remember { mutableStateOf<String?>(null) }
    val services = OttMoneySaverCalculator.servicesForRegion(effectiveRegionCode)
    val isPro = monetizationState.isPro
    val headline = OttAdviceRules.headline(summary)
    val canAdvise = OttAdviceRules.hasEnoughTitles(summary)

    var editingApps by remember { mutableStateOf(monetizationState.subscribedProviders.isEmpty()) }
    val myApps = services.filter { it.canonicalName in monetizationState.subscribedProviders }
        .map { appPrice(monetizationState, effectiveRegionCode, it.canonicalName) }
    val auditByApp = summary.items.associateBy { it.providerName }
    fun money(v: Float) = OttMoneySaverCalculator.formatAmount(v, effectiveRegionCode, forceWholeUnits = true)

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
            verticalArrangement = Arrangement.spacedBy(20.dp)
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

            // 2. The answer first: what you spend and what you could save. One unlock for Free.
            if (summary.subscribedCount > 0) {
                val hasSavings = canAdvise && summary.potentialMonthlySavingsUsd > 0f
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = WpShapes.large,
                    modifier = Modifier.fillMaxWidth().testTag("money_saver_hero")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.money_saver_you_spend),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // No prices known yet (countries without a price list): ask, rather than show 0.
                        if (summary.estimatedMonthlySpendUsd <= 0f) Text(
                            text = stringResource(R.string.money_saver_add_prices),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.testTag("money_saver_add_prices")
                        ) else Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = summary.estimatedMonthlySpendLabel,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = " /mo",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = stringResource(R.string.money_saver_spend_year, money(summary.estimatedMonthlySpendUsd * 12f)),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        // Savings line: green when there is something to save.
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(WpShapes.small)
                                .background(if (hasSavings) ottColors.greenChipContainer else ottColors.neutralChipContainer)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                Icons.Filled.Savings,
                                contentDescription = null,
                                tint = if (hasSavings) ottColors.greenAccent else ottColors.goldAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isPro || !canAdvise) {
                                    headline.orEmpty()
                                } else if (hasSavings) {
                                    stringResource(R.string.money_saver_teaser, summary.potentialMonthlySavingsLabel)
                                } else {
                                    stringResource(R.string.money_saver_teaser_none)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.testTag("money_saver_headline")
                            )
                        }
                        if (canAdvise) Text(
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

            // 2b. Streaming Autopilot: the month-by-month plan built from the apps below.
            if (autopilot != null && summary.subscribedCount > 0) {
                StreamingAutopilotSection(
                    state = autopilot,
                    isPro = isPro,
                    annualPriceLabel = monetizationState.annualPriceLabel,
                    providerLogos = providerLogos,
                    onSetPace = onSetAutopilotPace,
                    onShare = onAutopilotShare,
                    onUpgradePro = onAutopilotUpgrade
                )
            }

            // 3. Your apps: one row each (tap to set the price). Pro sees the advice on each row.
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.money_saver_your_apps),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (myApps.isNotEmpty()) {
                        TextButton(
                            onClick = { editingApps = !editingApps },
                            modifier = Modifier.testTag("money_saver_edit_apps")
                        ) {
                            Text(
                                stringResource(if (editingApps) R.string.money_saver_done else R.string.money_saver_edit_apps),
                                color = ottColors.goldAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                if (myApps.isEmpty()) {
                    Text(
                        text = stringResource(R.string.money_saver_empty, summary.totalAuditedWatchlistCount.toString()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    AppPriceList(
                        prices = myApps,
                        regionCode = effectiveRegionCode,
                        logos = providerLogos,
                        onEdit = { editingProvider = it },
                        trailing = { price ->
                            val audit = auditByApp[price.canonicalName]
                            if (isPro && canAdvise && audit != null) AdviceBadge(audit.recommendation)
                        },
                        below = { price ->
                            val audit = auditByApp[price.canonicalName]
                            if (isPro && canAdvise && audit != null && audit.recommendation != OttRecommendation.KEEP_ACTIVE) {
                                val label = OttMoneySaverCalculator.formatAmount(price.monthly, effectiveRegionCode)
                                Text(
                                    text = OttAdviceRules.reason(audit, label, effectiveRegionCode),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 64.dp, end = 16.dp, bottom = 12.dp)
                                )
                            }
                        }
                    )
                }
                // Picking apps: open when there are none yet, otherwise behind "Edit apps".
                AnimatedVisibility(visible = editingApps || myApps.isEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                        Text(
                            text = stringResource(R.string.money_saver_pick_apps),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        StreamingAppPicker(
                            regionCode = effectiveRegionCode,
                            selected = monetizationState.subscribedProviders,
                            logos = providerLogos,
                            onToggle = onToggleProvider,
                            tagPrefix = "tile_"
                        )
                    }
                }
            }

            // 4. Library filter
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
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
                            text = "Only show Watchlist & Library items included on your selected apps.",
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

            // 5. Honest footnote
            Text(
                text = stringResource(R.string.money_saver_footnote),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    editingProvider?.let { provider ->
        AppPriceEditorDialog(
            price = appPrice(monetizationState, effectiveRegionCode, provider),
            regionCode = effectiveRegionCode,
            onSave = { amount, months -> onSetPrice(provider, amount, months); editingProvider = null },
            onUseEstimate = { onSetPrice(provider, null, 1); editingProvider = null },
            onDismiss = { editingProvider = null },
            renewalDay = monetizationState.renewalDays[OttMoneySaverCalculator.priceKey(effectiveRegionCode, provider)],
            onSaveRenewalDay = onSetRenewalDay?.let { save -> { day: Int? -> save(provider, day) } }
        )
    }
}

/** Keep / Rotate / Pause, coloured by the advice. */
@Composable
private fun AdviceBadge(recommendation: OttRecommendation) {
    val c = WatchPilotColors.current
    val (container, border, text) = when (recommendation) {
        OttRecommendation.PAUSE_AND_SAVE -> Triple(c.redChipContainer, c.redChipBorder, c.redAccent)
        OttRecommendation.CONSIDER_ROTATING -> Triple(c.goldChipContainer, c.goldChipBorder, c.goldAccent)
        OttRecommendation.KEEP_ACTIVE -> Triple(c.greenChipContainer, c.greenChipBorder, c.greenAccent)
        OttRecommendation.NOT_CHECKED -> Triple(c.neutralChipContainer, c.neutralChipBorder, MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(
        text = OttAdviceRules.action(recommendation),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = text,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .clip(WpShapes.small)
            .background(container)
            .border(1.dp, border, WpShapes.small)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

/** The grid of apps to pick from, 4 per row. Shared by onboarding and Money saver. */
@Composable
internal fun StreamingAppPicker(
    regionCode: String,
    selected: Set<String>,
    logos: Map<String, String>,
    onToggle: (String) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
    /** Show only the first apps, the rest behind "More apps". Null shows all. */
    showFirst: Int? = null,
    services: List<com.example.data.model.OttServiceCatalogItem> = OttMoneySaverCalculator.servicesForRegion(regionCode)
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    // An app already chosen is never hidden.
    val short = showFirst != null && !expanded && services.size > showFirst && services.drop(showFirst).none { it.canonicalName in selected }
    val shown = if (short) services.take(showFirst ?: services.size) else services
    // Three at large text sizes, so names like "Crunchyroll" stay in one piece.
    val perRow = if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) 3 else 4
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.fillMaxWidth()) {
        shown.chunked(perRow).forEach { rowServices ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowServices.forEach { svc ->
                    ProviderTile(
                        name = OttMoneySaverCalculator.displayLabelForRegion(svc, regionCode),
                        logoUrl = logos[svc.canonicalName],
                        caption = "",
                        selected = svc.canonicalName in selected,
                        onClick = { onToggle(svc.canonicalName) },
                        testTag = "$tagPrefix${svc.canonicalName}",
                        modifier = Modifier.weight(1f),
                        logoSize = 56.dp
                    )
                }
                repeat(perRow - rowServices.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
        if (short) {
            TextButton(
                onClick = { expanded = true },
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("${tagPrefix}more")
            ) { Text(stringResource(R.string.apps_more)) }
        }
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
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(R.drawable.ic_tmdb_logo),
                    contentDescription = "TMDB",
                    modifier = Modifier.size(width = 108.dp, height = 14.dp)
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

/** Corner radius of an app logo of [size]; outlines around a logo use it too, so edges line up. */
internal fun providerLogoRadius(size: androidx.compose.ui.unit.Dp) = size / 4

/**
 * The app's logo, or its initials when no logo is available. TMDB's logos are app icons with their
 * own rounded corners and dark edge pixels; they are drawn slightly enlarged so our clip, not
 * theirs, makes the edge (no dark fringe or stepped corners). The grey tile is only behind initials,
 * so it can't bleed through at a logo's edge.
 */
@Composable
internal fun ProviderLogo(name: String, logoUrl: String?, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(providerLogoRadius(size))
    val hasLogo = !logoUrl.isNullOrBlank()
    var loaded by remember(logoUrl) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(if (hasLogo && loaded) Modifier else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)),
        contentAlignment = Alignment.Center
    ) {
        if (!loaded) {
            Text(
                text = name.trim().take(2).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (hasLogo) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                modifier = Modifier.fillMaxSize().scale(1.1f)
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
        // The outline follows the logo's own corners: same radius when it hugs the logo, radius plus
        // the gap when it is the selected ring, so the two curves stay parallel.
        val innerSize = if (selected) logoSize - 8.dp else logoSize
        val logoShape = RoundedCornerShape(providerLogoRadius(innerSize) + if (selected) 4.dp else 0.dp)
        // Room around the logo for the tick, which sits past its corner; the tile clips to its shape.
        Box(modifier = Modifier.padding(top = 6.dp, start = 6.dp, end = 6.dp)) {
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
                    size = innerSize
                )
            }
            if (selected) {
                SelectedTickBadge(modifier = Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp))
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
