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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Savings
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.billing.MonetizationManager
import com.example.data.model.MonetizationState
import com.example.data.model.PlanType
import com.example.ui.theme.WatchPilotColors
import com.example.util.AppStoreActions
import com.example.util.FeatureFlags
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
    onWatchRewardedTrialAd: () -> Unit = {}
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

            // Value Pillars
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = WpShapes.medium
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProBenefitRow(
                        icon = Icons.Filled.Savings,
                        title = "Money saver & streaming alerts",
                        subtitle = "Spot idle paid apps with localized pricing, filter Library to 'My apps', and get new episode alerts for every show you watch, plus new season and streaming arrival alerts."
                    )
                    if (FeatureFlags.ENABLE_AI_FEATURES) {
                        ProBenefitRow(
                            icon = Icons.Filled.PhotoCamera,
                            title = "Unlimited AI Screenshot Vision Scanner",
                            subtitle = "Turn Reels, TikToks & Top-10 list screenshots into instant TMDB watchlist items."
                        )
                    }
                    ProBenefitRow(
                        icon = Icons.Filled.Favorite,
                        title = "Unlimited Live Couple & Group Swipe-to-Match",
                        subtitle = "Host unlimited 6-digit rooms to agree on tonight's movie in under 60 seconds."
                    )
                    if (FeatureFlags.ENABLE_AI_FEATURES) {
                        ProBenefitRow(
                            icon = Icons.Filled.AutoAwesome,
                            title = "Unlimited AI Concierge & Spoiler-Free Recaps",
                            subtitle = "Get Tonight's Pick plus personalized Watch-Fit & spoiler-free 'Previously On...' recaps."
                        )
                    }
                    ProBenefitRow(
                        icon = Icons.Filled.Insights,
                        title = "Cinema DNA Insights + CSV/JSON Backup",
                        subtitle = "Unlock Completion Rate, Era DNA breakdown, unlimited collections & portable backups."
                    )
                    ProBenefitRow(
                        icon = Icons.Filled.Block,
                        title = "100% Ad-Free Experience",
                        subtitle = "Zero sponsored banners or trailer interstitials across WatchPilot."
                    )
                }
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
                    badge = "BEST VALUE • SAVE 50%",
                    subtitle = "Save 50%+ vs monthly — pays for itself by pausing 1 unused streaming app.",
                    selected = selectedSku == MonetizationManager.SKU_PRO_ANNUAL,
                    onClick = { selectedSku = MonetizationManager.SKU_PRO_ANNUAL },
                    testTag = "plan_annual_card"
                )
                PlanOptionCard(
                    title = "Monthly Pro",
                    price = monetizationState.monthlyPriceLabel,
                    badge = null,
                    subtitle = "Flexible month-to-month access, cancel anytime in Google Play.",
                    selected = selectedSku == MonetizationManager.SKU_PRO_MONTHLY,
                    onClick = { selectedSku = MonetizationManager.SKU_PRO_MONTHLY },
                    testTag = "plan_monthly_card"
                )
                PlanOptionCard(
                    title = "Lifetime Founders Unlock",
                    price = monetizationState.lifetimePriceLabel,
                    badge = "PAY ONCE • OWN FOREVER",
                    subtitle = "One-time purchase, zero recurring subscription fees.",
                    selected = selectedSku == MonetizationManager.SKU_PRO_LIFETIME,
                    onClick = { selectedSku = MonetizationManager.SKU_PRO_LIFETIME },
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

@Composable
private fun ProBenefitRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = WatchPilotColors.current.goldAccent,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
