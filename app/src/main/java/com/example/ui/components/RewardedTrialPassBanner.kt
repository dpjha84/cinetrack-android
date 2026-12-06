package com.example.ui.components

import com.example.ui.theme.WpShapes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MonetizationState
import com.example.ui.theme.WatchPilotColors
import com.example.util.RewardedTrialAdManager
import com.example.util.findActivity

/**
 * Hybrid "Watch an Ad to Try Pro Once" banner with transparent anti-abuse cap status
 * (max 1 ad/day, 3 ads/month, max 2 banked credits).
 */
@Composable
fun RewardedTrialPassBanner(
    monetizationState: MonetizationState,
    sourceTag: String,
    onRewardEarned: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (monetizationState.isPro) return
    val context = LocalContext.current
    val configured = remember(context) { RewardedTrialAdManager.isRewardedAdConfigured(context) }
    if (!configured) return

    val isAdReady by RewardedTrialAdManager.isAdReady.collectAsStateWithLifecycle()
    val isLoading by RewardedTrialAdManager.isLoading.collectAsStateWithLifecycle()
    var feedbackMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(monetizationState.isPro) {
        RewardedTrialAdManager.preload(context, monetizationState.isPro)
    }

    // No ad can be served (e.g. AdMob account suspended): hide the offer instead of showing a
    // button that never works. It reappears by itself once a load succeeds again.
    val adsUnavailable by RewardedTrialAdManager.adsUnavailable.collectAsStateWithLifecycle()
    if (adsUnavailable && !isAdReady) return

    val colors = WatchPilotColors.current

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("rewarded_trial_banner_$sourceTag"),
        shape = WpShapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = colors.cyanChipContainer
        ),
        border = BorderStroke(1.dp, colors.cyanChipBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = if (monetizationState.rewardedTrialCredits > 0) {
                            "${monetizationState.rewardedTrialCredits} Ad Trial Pass Active"
                        } else {
                            "Watch 1 Short Ad • Try Pro Once"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (monetizationState.rewardedTrialCredits > 0) colors.greenAccent else colors.cyanAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = monetizationState.rewardedCapStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (monetizationState.canWatchRewardedTrialAd) {
                    FilledTonalButton(
                        onClick = {
                            feedbackMessage = null
                            RewardedTrialAdManager.showRewardedTrialAd(
                                activity = context.findActivity(),
                                canWatchNow = monetizationState.canWatchRewardedTrialAd,
                                onRewardEarned = {
                                    onRewardEarned()
                                    feedbackMessage = "Pro Trial Pass unlocked!"
                                },
                                onUnavailable = { msg ->
                                    feedbackMessage = msg
                                },
                                onDismissedWithoutReward = {
                                    feedbackMessage = "Watch the full short video ad to unlock 1 Pro Trial Pass."
                                }
                            )
                        },
                        enabled = !isLoading,
                        shape = WpShapes.medium,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.cyanSolidBg,
                            contentColor = colors.onCyanSolid
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                            .testTag("btn_watch_ad_trial_$sourceTag")
                    ) {
                        Icon(
                            imageVector = if (isAdReady) Icons.Filled.PlayCircleOutline else Icons.Filled.Verified,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                isLoading -> "Loading..."
                                isAdReady -> "Watch Ad"
                                else -> "Load Ad"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                Text(
                    text = feedbackMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.cyanAccent
                )
            }
        }
    }
}
