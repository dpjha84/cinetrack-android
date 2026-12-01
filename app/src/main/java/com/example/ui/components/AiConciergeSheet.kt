package com.example.ui.components

import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.heightIn
import com.example.ui.theme.WpShapes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.model.ConciergePick
import com.example.data.model.ConciergeUiState
import com.example.data.model.MonetizationState
import com.example.data.model.WatchStatus
import com.example.ui.theme.WatchPilotColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiConciergeSheet(
    conciergeState: ConciergeUiState,
    monetizationState: MonetizationState,
    trackedMedia: List<MediaEntity>,
    effectiveRegionCode: String,
    onDismiss: () -> Unit,
    onGeneratePicks: (mood: String, timeBudget: String, audience: String) -> Unit,
    onAddPickToWatchlist: (ConciergePick) -> Unit,
    onOpenMedia: (MediaEntity) -> Unit,
    onUpgradePro: () -> Unit,
    onWatchRewardedTrialAd: () -> Unit = {}
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val moods = listOf("Mind-Bending", "Feel-Good", "Edge-of-Seat Thriller", "Cozy Comedy", "Epic Sci-Fi", "True Crime / Doc")
    val budgets = listOf("Quick < 45m Ep", "Under 2h Movie", "Weekend Binge")
    val audiences = listOf("Solo", "Date Night", "Friends", "Family")

    var selectedMood by remember { mutableStateOf(moods.first()) }
    var selectedBudget by remember { mutableStateOf(budgets[1]) }
    var selectedAudience by remember { mutableStateOf(audiences.first()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("ai_concierge_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ui_tonight_s_ai_concierge),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.ui_3_tailored_picks_grounded_in_your),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close AI Concierge")
                }
            }

            // Remaining quota pill
            val quotaLabel = when {
                monetizationState.isPro -> "PRO • UNLIMITED TONIGHT'S PICKS"
                monetizationState.rewardedTrialCredits > 0 ->
                    "${monetizationState.remainingFreeConciergePicks}/${MonetizationState.FREE_CONCIERGE_LIMIT} FREE/MO • ${monetizationState.rewardedTrialCredits} AD PASS"
                else ->
                    "${monetizationState.remainingFreeConciergePicks} OF ${MonetizationState.FREE_CONCIERGE_LIMIT} FREE THIS MONTH"
            }
            val conciergeColors = WatchPilotColors.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 8.dp)
                        .clip(WpShapes.small)
                        .background(conciergeColors.goldChipContainer)
                        .border(1.dp, conciergeColors.goldChipBorder, WpShapes.small)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = quotaLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = conciergeColors.goldAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (monetizationState.subscribedProviders.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.ui_using_streaming_app_s, (monetizationState.subscribedProviders.size).toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = conciergeColors.cyanAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Text(stringResource(R.string.ui_1_tonight_s_mood), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                moods.forEach { mood ->
                    val isMoodSelected = selectedMood == mood
                    FilterChip(
                        selected = isMoodSelected,
                        onClick = { selectedMood = mood },
                        label = {
                            Text(
                                text = mood,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isMoodSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = conciergeColors.neutralChipContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = conciergeColors.goldSolidBg,
                            selectedLabelColor = conciergeColors.onGoldSolid
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isMoodSelected,
                            borderColor = conciergeColors.neutralChipBorder,
                            selectedBorderColor = conciergeColors.goldChipBorder
                        )
                    )
                }
            }

            Text(stringResource(R.string.ui_2_time_budget), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                budgets.forEach { budget ->
                    val isBudgetSelected = selectedBudget == budget
                    FilterChip(
                        selected = isBudgetSelected,
                        onClick = { selectedBudget = budget },
                        label = {
                            Text(
                                text = budget,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isBudgetSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = conciergeColors.neutralChipContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = conciergeColors.cyanSolidBg,
                            selectedLabelColor = conciergeColors.onCyanSolid
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isBudgetSelected,
                            borderColor = conciergeColors.neutralChipBorder,
                            selectedBorderColor = conciergeColors.cyanChipBorder
                        )
                    )
                }
            }

            Text(stringResource(R.string.ui_3_watching_with), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                audiences.forEach { aud ->
                    val isAudienceSelected = selectedAudience == aud
                    FilterChip(
                        selected = isAudienceSelected,
                        onClick = { selectedAudience = aud },
                        label = {
                            Text(
                                text = aud,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isAudienceSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = conciergeColors.neutralChipContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                            selectedContainerColor = conciergeColors.goldSolidBg,
                            selectedLabelColor = conciergeColors.onGoldSolid
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isAudienceSelected,
                            borderColor = conciergeColors.neutralChipBorder,
                            selectedBorderColor = conciergeColors.goldChipBorder
                        )
                    )
                }
            }

            if (!monetizationState.isPro && monetizationState.remainingFreeConciergePicks == 0) {
                RewardedTrialPassBanner(
                    monetizationState = monetizationState,
                    sourceTag = "ai_concierge",
                    onRewardEarned = onWatchRewardedTrialAd
                )
            }

            Button(
                onClick = {
                    if (monetizationState.canUseConcierge) {
                        onGeneratePicks(selectedMood, selectedBudget, selectedAudience)
                    } else {
                        onUpgradePro()
                    }
                },
                enabled = conciergeState !is ConciergeUiState.Loading,
                modifier = Modifier.heightIn(min = 48.dp)
                    .fillMaxWidth()
                    .testTag("generate_tonights_picks_button"),
                shape = WpShapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = conciergeColors.goldSolidBg,
                    contentColor = conciergeColors.onGoldSolid
                )
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (monetizationState.canUseConcierge) "Pick What We Watch Tonight" else "Get Pro",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            when (conciergeState) {
                is ConciergeUiState.Idle -> Unit
                is ConciergeUiState.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = conciergeColors.goldAccent)
                        Text(
                            text = stringResource(R.string.ui_curating_3_high_match_picks_for, selectedMood.toString()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is ConciergeUiState.Error -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = conciergeColors.redChipContainer),
                        border = BorderStroke(1.dp, conciergeColors.redChipBorder),
                        shape = WpShapes.medium
                    ) {
                        Text(
                            text = conciergeState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                is ConciergeUiState.Success -> {
                    val trackedIds = remember(trackedMedia) {
                        trackedMedia.filter { it.getWatchStatusEnum() != WatchStatus.NONE }.map { it.id }.toSet()
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        conciergeState.picks.forEach { pick ->
                            val entity = pick.matchedEntity
                            val isTracked = entity != null && entity.id in trackedIds
                            val regionalProviders = entity?.getProvidersForRegion(effectiveRegionCode).orEmpty().take(2)

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = entity != null) {
                                        if (entity != null) onOpenMedia(entity)
                                    },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = WpShapes.medium,
                                border = BorderStroke(1.dp, conciergeColors.goldChipBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    AsyncImage(
                                        model = entity?.posterUrl?.ifBlank { null },
                                        contentDescription = pick.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 64.dp, height = 96.dp)
                                            .clip(WpShapes.small)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(WpShapes.small)
                                                    .background(conciergeColors.greenChipContainer)
                                                    .border(1.dp, conciergeColors.greenChipBorder, WpShapes.small)
                                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.ui_match, (pick.matchScore).toString()),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = conciergeColors.greenAccent,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                            Text(
                                                text = "${pick.releaseYear} • ${pick.mediaType.label}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = pick.title,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = pick.whyItFits,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                        if (regionalProviders.isNotEmpty()) {
                                            Text(
                                                text = "Stream on: ${regionalProviders.joinToString(", ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = conciergeColors.cyanAccent,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onAddPickToWatchlist(pick) }) {
                                        Icon(
                                            imageVector = if (isTracked) Icons.Filled.Check else Icons.Filled.Add,
                                            contentDescription = "Save ${pick.title}",
                                            tint = if (isTracked) conciergeColors.greenAccent else conciergeColors.goldAccent
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
