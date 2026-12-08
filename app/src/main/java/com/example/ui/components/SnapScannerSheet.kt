package com.example.ui.components

import com.example.R
import androidx.compose.ui.res.stringResource
import com.example.ui.theme.WpShapes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.model.MonetizationState
import com.example.data.model.ScannedMediaCandidate
import com.example.data.model.SnapScanUiState
import com.example.data.model.WatchStatus
import com.example.ui.theme.WatchPilotColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnapScannerSheet(
    scanState: SnapScanUiState,
    monetizationState: MonetizationState,
    trackedMedia: List<MediaEntity>,
    effectiveRegionCode: String,
    onDismiss: () -> Unit,
    onPickScreenshotUri: (android.net.Uri) -> Unit,
    onAddCandidate: (ScannedMediaCandidate) -> Unit,
    onAddAllToWatchlist: () -> Unit,
    onOpenMedia: (MediaEntity) -> Unit,
    onUpgradePro: () -> Unit,
    onWatchRewardedTrialAd: () -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var addedAllClicked by remember(scanState) { mutableStateOf(false) }
    val trackedIds = remember(trackedMedia) {
        trackedMedia.filter { it.getWatchStatusEnum() != WatchStatus.NONE }.map { it.id }.toSet()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPickScreenshotUri(uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("snap_scanner_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                        text = stringResource(R.string.ui_snap_to_watchlist_vision),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.ui_pick_any_reel_tiktok_streaming_row),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close Vision Scanner")
                }
            }

            // Quota Badge
            val snapColors = WatchPilotColors.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val badgeText = when {
                    monetizationState.isPro -> "PRO • UNLIMITED VISION SCANS"
                    monetizationState.rewardedTrialCredits > 0 ->
                        "${monetizationState.remainingFreeSnapScans}/${MonetizationState.FREE_SNAP_SCANS_LIMIT} FREE/MO • ${monetizationState.rewardedTrialCredits} AD PASS"
                    else ->
                        "${monetizationState.remainingFreeSnapScans} OF ${MonetizationState.FREE_SNAP_SCANS_LIMIT} FREE THIS MONTH"
                }
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(end = 8.dp)
                        .clip(WpShapes.small)
                        .background(if (monetizationState.isPro) snapColors.goldChipContainer else snapColors.cyanChipContainer)
                        .border(
                            width = 1.dp,
                            color = if (monetizationState.isPro) snapColors.goldChipBorder else snapColors.cyanChipBorder,
                            shape = WpShapes.small
                        )
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (monetizationState.isPro) snapColors.goldAccent else snapColors.cyanAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!monetizationState.isPro) {
                    Text(
                        text = stringResource(R.string.ui_go_unlimited),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = snapColors.goldAccent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(WpShapes.small)
                            .background(snapColors.goldChipContainer)
                            .border(1.dp, snapColors.goldChipBorder, WpShapes.small)
                            .clickable(onClick = onUpgradePro)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            if (!monetizationState.isPro && monetizationState.remainingFreeSnapScans == 0) {
                RewardedTrialPassBanner(
                    monetizationState = monetizationState,
                    sourceTag = "snap_scanner",
                    onRewardEarned = onWatchRewardedTrialAd
                )
            }

            Button(
                onClick = {
                    if (monetizationState.canUseSnapScan) {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    } else {
                        onUpgradePro()
                    }
                },
                enabled = scanState !is SnapScanUiState.Scanning,
                modifier = Modifier.heightIn(min = 48.dp)
                    .fillMaxWidth()
                    .testTag("pick_screenshot_button"),
                shape = WpShapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = snapColors.goldSolidBg,
                    contentColor = snapColors.onGoldSolid
                )
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        !monetizationState.canUseSnapScan -> "Get Pro"
                        scanState is SnapScanUiState.Idle -> "Choose Screenshot"
                        else -> "Scan Another Screenshot"
                    },
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            when (scanState) {
                is SnapScanUiState.Idle -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = WpShapes.medium
                    ) {
                        Text(
                            text = stringResource(R.string.ui_how_it_works_zero_storage_permissions),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is SnapScanUiState.Scanning -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = snapColors.goldAccent)
                        Text(
                            text = stringResource(R.string.ui_analyzing_screenshot_with_watchpilot_vision_ai),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is SnapScanUiState.Error -> {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = snapColors.redChipContainer),
                        border = BorderStroke(1.dp, snapColors.redChipBorder),
                        shape = WpShapes.medium
                    ) {
                        Text(
                            text = scanState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                is SnapScanUiState.Success -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.ui_detected_title_s, (scanState.items.size).toString()),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        OutlinedButton(
                            onClick = {
                                addedAllClicked = true
                                onAddAllToWatchlist()
                            },
                            shape = WpShapes.medium,
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = snapColors.greenChipContainer,
                                contentColor = snapColors.greenAccent
                            ),
                            border = BorderStroke(1.dp, snapColors.greenChipBorder),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("add_all_scanned_button")
                        ) {
                            Icon(
                                imageVector = if (addedAllClicked) Icons.Filled.Check else Icons.Filled.Add,
                                contentDescription = null,
                                tint = snapColors.greenAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (addedAllClicked) "Added All!" else "Add All to Watchlist",
                                color = snapColors.greenAccent,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(
                            items = scanState.items,
                            key = { idx, cand -> "${cand.matchedEntity?.id ?: cand.rawTitle}_$idx" }
                        ) { _, cand ->
                            val entity = cand.matchedEntity
                            val isAlreadyTracked = entity != null && entity.id in trackedIds
                            val providers = entity?.getProvidersForRegion(effectiveRegionCode).orEmpty().take(2)

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = entity != null) {
                                        if (entity != null) onOpenMedia(entity)
                                    },
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = WpShapes.medium
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = entity?.posterUrl?.ifBlank { null },
                                        contentDescription = cand.rawTitle,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 52.dp, height = 76.dp)
                                            .clip(WpShapes.small)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entity?.title ?: cand.rawTitle,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildString {
                                                (cand.releaseYear ?: entity?.releaseYear)?.takeIf { it > 0 }?.let {
                                                    append(it)
                                                    append(" • ")
                                                }
                                                append(cand.mediaType.label)
                                                if (entity != null && entity.communityRating > 0f) {
                                                    append(" • ★ ${String.format(java.util.Locale.US, "%.1f", entity.communityRating)}")
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (providers.isNotEmpty()) {
                                            Text(
                                                text = "On: ${providers.joinToString(", ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = snapColors.cyanAccent,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        } else if (cand.note.isNotBlank()) {
                                            Text(
                                                text = cand.note,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onAddCandidate(cand) }
                                    ) {
                                        Icon(
                                            imageVector = if (isAlreadyTracked || addedAllClicked) Icons.Filled.Check else Icons.Filled.Add,
                                            contentDescription = "Add ${cand.rawTitle} to Watchlist",
                                            tint = if (isAlreadyTracked || addedAllClicked) snapColors.greenAccent else snapColors.goldAccent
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
