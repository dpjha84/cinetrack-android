package com.example.ui.components

import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.heightIn
import com.example.ui.theme.WpShapes
import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.billing.MonetizationManager
import com.example.data.model.MonetizationState
import com.example.data.model.PlanType
import com.example.ui.theme.WatchPilotColors
import com.example.util.AppStoreActions
import com.example.util.EpisodeAlertRules
import com.example.util.PaywallPricing
import com.example.util.findActivity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchPilotProPaywallSheet(
    monetizationState: MonetizationState,
    triggerReason: String?,
    onDismiss: () -> Unit,
    onPurchaseSku: (Activity, String) -> Unit,
    onRestorePurchases: () -> Unit,
    onActivateSandboxPro: () -> Unit,
    onDeactivateSandboxPro: () -> Unit,
    onWatchRewardedTrialAd: () -> Unit = {},
    /** Shows the person is watching; above the free alert limit the sheet says what Pro adds for them. */
    trackedShows: Int = 0,
    /** Each plan tap, for paywall analytics. */
    onPlanSelected: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val paywallColors = WatchPilotColors.current
    var selectedSku by remember(monetizationState.planType) {
        mutableStateOf(
            when (monetizationState.planType) {
                PlanType.PRO_LIFETIME -> MonetizationManager.SKU_PRO_LIFETIME
                PlanType.PRO_MONTHLY -> MonetizationManager.SKU_PRO_MONTHLY
                else -> MonetizationManager.SKU_PRO_ANNUAL
            }
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("watchpilot_pro_paywall_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(paywallColors.goldSolidBg, paywallColors.cyanSolidBg)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WorkspacePremium,
                            contentDescription = "WatchPilot Pro",
                            tint = paywallColors.onGoldSolid
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.ui_watchpilot_pro),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(R.string.ui_track_smarter_decide_faster_save_on),
                            style = MaterialTheme.typography.bodySmall,
                            color = paywallColors.goldAccent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Paywall",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!triggerReason.isNullOrBlank()) {
                val reasonColors = WatchPilotColors.current
                Card(
                    colors = CardDefaults.cardColors(containerColor = reasonColors.goldChipContainer),
                    border = BorderStroke(1.dp, reasonColors.goldChipBorder),
                    shape = WpShapes.medium
                ) {
                    Text(
                        text = triggerReason,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (!monetizationState.isPro && trackedShows > EpisodeAlertRules.FREE_SHOW_LIMIT) {
                Text(
                    text = pluralStringResource(
                        R.plurals.paywall_tracked_shows,
                        trackedShows,
                        trackedShows,
                        EpisodeAlertRules.FREE_SHOW_LIMIT
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = paywallColors.goldAccent,
                    modifier = Modifier.testTag("paywall_tracked_shows")
                )
            }

            ProCompareTable()

            val annualSaving = PaywallPricing.annualSavingPercent(
                monthlyMicros = monetizationState.monthlyPriceMicros,
                monthlyCurrency = monetizationState.monthlyPriceCurrency,
                annualMicros = monetizationState.annualPriceMicros,
                annualCurrency = monetizationState.annualPriceCurrency
            )
            val annualMonths = if (annualSaving != null) {
                PaywallPricing.annualInMonths(monetizationState.monthlyPriceMicros, monetizationState.annualPriceMicros)
            } else {
                null
            }

            // Plan Selector
            Text(
                text = stringResource(R.string.ui_choose_your_plan),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlanOptionCard(
                    title = "Annual Pro",
                    price = monetizationState.annualPriceLabel,
                    badge = if (annualSaving != null) {
                        stringResource(R.string.paywall_badge_best_value_save, annualSaving)
                    } else {
                        stringResource(R.string.paywall_badge_best_value)
                    },
                    subtitle = if (annualMonths != null) {
                        stringResource(R.string.paywall_annual_subtitle_months, annualMonths)
                    } else {
                        stringResource(R.string.paywall_annual_subtitle)
                    },
                    selected = selectedSku == MonetizationManager.SKU_PRO_ANNUAL,
                    onClick = {
                        selectedSku = MonetizationManager.SKU_PRO_ANNUAL
                        onPlanSelected(MonetizationManager.SKU_PRO_ANNUAL)
                    },
                    testTag = "plan_annual_card"
                )
                PlanOptionCard(
                    title = "Monthly Pro",
                    price = monetizationState.monthlyPriceLabel,
                    badge = null,
                    subtitle = "Flexible month-to-month access, cancel anytime in Google Play.",
                    selected = selectedSku == MonetizationManager.SKU_PRO_MONTHLY,
                    onClick = {
                        selectedSku = MonetizationManager.SKU_PRO_MONTHLY
                        onPlanSelected(MonetizationManager.SKU_PRO_MONTHLY)
                    },
                    testTag = "plan_monthly_card"
                )
                PlanOptionCard(
                    title = "Lifetime Founders Unlock",
                    price = monetizationState.lifetimePriceLabel,
                    badge = "PAY ONCE • OWN FOREVER",
                    subtitle = "One-time purchase, zero recurring subscription fees.",
                    selected = selectedSku == MonetizationManager.SKU_PRO_LIFETIME,
                    onClick = {
                        selectedSku = MonetizationManager.SKU_PRO_LIFETIME
                        onPlanSelected(MonetizationManager.SKU_PRO_LIFETIME)
                    },
                    testTag = "plan_lifetime_card"
                )
            }

            if (!monetizationState.billingStatusMessage.isNullOrBlank()) {
                Text(
                    text = monetizationState.billingStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = paywallColors.cyanAccent,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            val selectedSkuMatchesCurrentPlan =
                (monetizationState.planType == PlanType.PRO_LIFETIME && selectedSku == MonetizationManager.SKU_PRO_LIFETIME) ||
                    (monetizationState.planType == PlanType.PRO_ANNUAL && selectedSku == MonetizationManager.SKU_PRO_ANNUAL) ||
                    (monetizationState.planType == PlanType.PRO_MONTHLY && selectedSku == MonetizationManager.SKU_PRO_MONTHLY)
            val isLifetimePro = monetizationState.planType == PlanType.PRO_LIFETIME
            val shouldDismissOnCta = monetizationState.isPro && (isLifetimePro || selectedSkuMatchesCurrentPlan)

            Button(
                onClick = {
                    if (shouldDismissOnCta) {
                        onDismiss()
                    } else {
                        context.findActivity()?.let { act ->
                            onPurchaseSku(act, selectedSku)
                        }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
                    .fillMaxWidth()
                    .testTag("continue_play_billing_button"),
                shape = WpShapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = paywallColors.goldSolidBg,
                    contentColor = paywallColors.onGoldSolid
                )
            ) {
                Text(
                    text = when {
                        isLifetimePro -> "Active: Lifetime Pro • Done"
                        monetizationState.isPro && selectedSkuMatchesCurrentPlan ->
                            "Active: ${monetizationState.planType.displayLabel} • Done"
                        monetizationState.isPro -> "Switch / Upgrade Plan"
                        else -> "Continue with Google Play"
                    },
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!monetizationState.isPro) {
                RewardedTrialPassBanner(
                    monetizationState = monetizationState,
                    sourceTag = "paywall",
                    onRewardEarned = {
                        onWatchRewardedTrialAd()
                    }
                )
            } else if (
                monetizationState.planType == PlanType.PRO_MONTHLY ||
                monetizationState.planType == PlanType.PRO_ANNUAL
            ) {
                val activeSku = if (monetizationState.planType == PlanType.PRO_ANNUAL) {
                    MonetizationManager.SKU_PRO_ANNUAL
                } else {
                    MonetizationManager.SKU_PRO_MONTHLY
                }
                OutlinedButton(
                    onClick = { AppStoreActions.openPlayStoreSubscriptions(context, activeSku) },
                    shape = WpShapes.medium,
                    border = BorderStroke(1.dp, paywallColors.goldChipBorder),
                    modifier = Modifier.heightIn(min = 48.dp)
                        .fillMaxWidth()
                        .testTag("manage_subscription_paywall_button")
                ) {
                    Text(
                        text = stringResource(R.string.ui_manage_subscription),
                        color = paywallColors.goldAccent,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (BuildConfig.DEBUG) Arrangement.spacedBy(8.dp) else Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onRestorePurchases,
                    modifier = Modifier
                        .then(if (BuildConfig.DEBUG) Modifier.weight(1f) else Modifier)
                        .testTag("restore_purchases_button")
                ) {
                    Text(
                        text = stringResource(R.string.ui_restore_purchases),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (BuildConfig.DEBUG) {
                    if (monetizationState.isPro) {
                        OutlinedButton(
                            onClick = onDeactivateSandboxPro,
                            shape = WpShapes.medium,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("switch_to_free_sandbox_button")
                        ) {
                            Text(
                                text = stringResource(R.string.ui_switch_to_free_sandbox),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                onActivateSandboxPro()
                                onDismiss()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = paywallColors.cyanChipContainer,
                                contentColor = paywallColors.cyanAccent
                            ),
                            border = BorderStroke(1.dp, paywallColors.cyanChipBorder),
                            shape = WpShapes.medium,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("try_pro_sandbox_button")
                        ) {
                            Text(
                                text = stringResource(R.string.ui_pro_preview_sandbox),
                                color = paywallColors.cyanAccent,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))
            Text(
                text = stringResource(R.string.ui_subscriptions_auto_renew_via_google_play),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Free vs Pro, one row per gate. Limits come from the same constants that enforce them. */
@Composable
private fun ProCompareTable() {
    val colors = WatchPilotColors.current
    val no = stringResource(R.string.paywall_compare_no)
    val yes = stringResource(R.string.paywall_compare_yes)
    val unlimited = stringResource(R.string.paywall_compare_unlimited)
    val rows = listOf(
        Triple(
            stringResource(R.string.paywall_row_episode_alerts),
            stringResource(R.string.paywall_row_episode_alerts_free, EpisodeAlertRules.FREE_SHOW_LIMIT),
            stringResource(R.string.paywall_row_episode_alerts_pro)
        ),
        Triple(stringResource(R.string.paywall_row_season_alerts), no, yes),
        Triple(
            stringResource(R.string.paywall_row_collections),
            MonetizationState.FREE_CUSTOM_COLLECTIONS_LIMIT.toString(),
            unlimited
        ),
        Triple(
            stringResource(R.string.paywall_row_match_rooms),
            stringResource(R.string.paywall_row_match_rooms_free, MonetizationState.FREE_MATCH_ROOMS_LIMIT),
            unlimited
        ),
        Triple(stringResource(R.string.paywall_row_my_apps), no, yes),
        Triple(
            stringResource(R.string.paywall_row_autopilot),
            stringResource(R.string.paywall_row_autopilot_free),
            stringResource(R.string.paywall_row_autopilot_pro)
        ),
        Triple(stringResource(R.string.paywall_row_cinema_dna), no, yes),
        Triple(stringResource(R.string.paywall_row_backup), no, yes),
        Triple(
            stringResource(R.string.paywall_row_ads),
            stringResource(R.string.paywall_row_ads_free),
            stringResource(R.string.paywall_row_ads_pro)
        )
    )
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = WpShapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("paywall_compare_table")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CompareRow(
                feature = stringResource(R.string.paywall_compare_title),
                free = stringResource(R.string.paywall_compare_free),
                pro = stringResource(R.string.paywall_compare_pro),
                header = true,
                proColor = colors.goldAccent
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))
            rows.forEach { (feature, free, pro) ->
                CompareRow(feature = feature, free = free, pro = pro, header = false, proColor = colors.goldAccent)
            }
        }
    }
}

@Composable
private fun CompareRow(feature: String, free: String, pro: String, header: Boolean, proColor: Color) {
    val weight = if (header) FontWeight.Bold else FontWeight.Normal
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = feature,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = weight,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = free,
            modifier = Modifier.width(72.dp),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = weight,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Text(
            text = pro,
            modifier = Modifier.width(80.dp),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = proColor,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun PlanOptionCard(
    title: String,
    price: String,
    badge: String?,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val planColors = WatchPilotColors.current
    val borderColor = if (selected) planColors.goldChipBorder else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
    val bgColor = if (selected) planColors.goldChipContainer else MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(WpShapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = WpShapes.medium,
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = if (selected) planColors.goldAccent else Color.Gray.copy(alpha = 0.45f),
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = price,
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selected) planColors.goldAccent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (badge != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(WpShapes.small)
                        .background(planColors.greenChipContainer)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = planColors.greenAccent
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
