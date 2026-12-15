package com.example.ui.components

import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.heightIn
import com.example.ui.theme.WpShapes
import android.app.Activity
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.material3.TextButton
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.MatchCandidateCard
import com.example.data.model.MatchRoomState
import com.example.data.model.MatchRoomUiState
import com.example.data.model.MonetizationState
import com.example.ui.theme.WatchPilotColors
import com.example.util.MatchRoomRules
import com.example.util.OttMoneySaverCalculator
import com.example.util.findActivity
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SwipeToMatchSheet(
    currentUser: FirebaseUser?,
    matchRoomState: MatchRoomUiState,
    skippedIds: Set<String>,
    monetizationState: MonetizationState,
    onDismiss: () -> Unit,
    onSignInWithGoogle: (Activity) -> Unit,
    onCreateRoom: (List<String>) -> Unit,
    /** The code and how it got into the field: invite_install, pasted or typed. */
    onJoinRoom: (String, String) -> Unit,
    onSwipeCandidate: (MatchCandidateCard, Boolean) -> Unit,
    onLeaveOrCloseRoom: () -> Unit,
    onOpenMatchedMedia: (mediaId: String, title: String, year: Int, mediaType: String) -> Unit,
    onWatchRewardedTrialAd: () -> Unit = {},
    effectiveRegionCode: String = "US",
    prefillJoinCode: String? = null,
    onAddMatchedToWatchlist: suspend (mediaId: String, title: String, year: Int, mediaType: String) -> Boolean = { _, _, _, _ -> false },
    onPickResult: (candidateId: String) -> Unit = {},
    onGuestUpgrade: () -> Unit = {}
) {
    val context = LocalContext.current
    val matchColors = WatchPilotColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var joinCodeInput by remember(prefillJoinCode) { mutableStateOf(prefillJoinCode.orEmpty()) }
    var joinVia by remember(prefillJoinCode) { mutableStateOf(if (prefillJoinCode.isNullOrBlank()) "typed" else "invite_install") }
    val selectedProviders = remember {
        mutableStateListOf<String>().apply {
            addAll(monetizationState.subscribedProviders.take(4))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("swipe_to_match_sheet")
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
                        text = stringResource(R.string.ui_live_swipe_to_match),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.ui_swipe_together_with_your_partner_or),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close Swipe-to-Match")
                }
            }

            if (currentUser == null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    shape = WpShapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Group,
                            contentDescription = null,
                            tint = matchColors.goldAccent,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = stringResource(R.string.ui_sign_in_with_google_for_live),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.ui_live_6_digit_swipe_to_match),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                context.findActivity()?.let { onSignInWithGoogle(it) }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = matchColors.goldSolidBg,
                                contentColor = matchColors.onGoldSolid
                            ),
                            shape = WpShapes.medium,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("match_room_google_signin_button")
                        ) {
                            com.example.ui.components.GoogleSignInIcon(modifier = Modifier.testTag("icon_google_match_signin"))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.ui_sign_in_with_google), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (matchRoomState is MatchRoomUiState.Error) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = matchColors.redChipContainer),
                                border = BorderStroke(1.dp, matchColors.redChipBorder),
                                shape = WpShapes.medium
                            ) {
                                Text(
                                    text = matchRoomState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
                return@Column
            }

            when (matchRoomState) {
                is MatchRoomUiState.Idle, is MatchRoomUiState.Error -> {
                    if (matchRoomState is MatchRoomUiState.Error) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = matchColors.redChipContainer),
                            border = BorderStroke(1.dp, matchColors.redChipBorder),
                            shape = WpShapes.medium
                        ) {
                            Text(
                                text = matchRoomState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    // Host Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = WpShapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.ui_host_a_new_room),
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                Text(
                                    text = when {
                                        monetizationState.isPro -> "PRO UNLIMITED"
                                        monetizationState.rewardedTrialCredits > 0 ->
                                            "${monetizationState.remainingFreeHostedRooms}/mo Free • ${monetizationState.rewardedTrialCredits} Ad Pass"
                                        else -> "${monetizationState.remainingFreeHostedRooms} Free / mo"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = matchColors.goldAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Text(
                                text = stringResource(R.string.ui_optional_filter_deck_to_shared_streaming),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OttMoneySaverCalculator.servicesForRegion(effectiveRegionCode).take(8).forEach { svc ->
                                    val selected = svc.canonicalName in selectedProviders
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            if (selected) selectedProviders.remove(svc.canonicalName)
                                            else selectedProviders.add(svc.canonicalName)
                                        },
                                        label = {
                                            Text(
                                                text = OttMoneySaverCalculator.displayLabelForRegion(svc, effectiveRegionCode),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = matchColors.neutralChipContainer,
                                            labelColor = MaterialTheme.colorScheme.onSurface,
                                            selectedContainerColor = matchColors.goldSolidBg,
                                            selectedLabelColor = matchColors.onGoldSolid
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = matchColors.neutralChipBorder,
                                            selectedBorderColor = matchColors.goldChipBorder
                                        )
                                    )
                                }
                            }
                            if (!monetizationState.isPro && monetizationState.remainingFreeHostedRooms == 0) {
                                RewardedTrialPassBanner(
                                    monetizationState = monetizationState,
                                    sourceTag = "swipe_match",
                                    onRewardEarned = onWatchRewardedTrialAd
                                )
                            }
                            Button(
                                onClick = { onCreateRoom(selectedProviders.toList()) },
                                modifier = Modifier.heightIn(min = 48.dp)
                                    .fillMaxWidth()
                                    .testTag("create_match_room_button"),
                                shape = WpShapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = matchColors.goldSolidBg,
                                    contentColor = matchColors.onGoldSolid
                                )
                            ) {
                                Text(
                                    text = if (monetizationState.canHostMatchRoom) "Create Room" else "Get Pro",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Join Card (100% Free for Guests!)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = WpShapes.medium
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.ui_join_partner_or_friend_s_room),
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ui_always_free),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = matchColors.greenAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (!prefillJoinCode.isNullOrBlank()) {
                                Text(
                                    text = stringResource(R.string.match_invite_prefilled, prefillJoinCode),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = matchColors.cyanAccent
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = joinCodeInput,
                                    // Pasting a whole invite message still finds the code in it.
                                    onValueChange = {
                                        val found = MatchRoomRules.extractRoomCode(it)
                                        // A whole invite message arriving at once is a paste.
                                        joinVia = if (found != null && it.length > 6) "pasted" else "typed"
                                        joinCodeInput = found ?: it.uppercase().filter { c -> c.isLetterOrDigit() }.take(6)
                                    },
                                    placeholder = { Text(stringResource(R.string.ui_enter_6_digit_code)) },
                                    singleLine = true,
                                    trailingIcon = {
                                        IconButton(onClick = {
                                            val clip = runCatching {
                                                context.getSystemService(ClipboardManager::class.java)
                                                    ?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                            }.getOrNull()
                                            val code = clip?.let { MatchRoomRules.extractRoomCode(it) }
                                            if (code != null) {
                                                joinVia = "pasted"
                                                joinCodeInput = code
                                            } else {
                                                Toast.makeText(context, R.string.match_paste_none, Toast.LENGTH_SHORT).show()
                                            }
                                        }) {
                                            Icon(Icons.Filled.ContentPaste, contentDescription = stringResource(R.string.match_paste_code))
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("join_room_code_input")
                                )
                                Button(
                                    onClick = { onJoinRoom(joinCodeInput, joinVia) },
                                    enabled = joinCodeInput.length == 6,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                        .testTag("join_match_room_button"),
                                    shape = WpShapes.medium,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = matchColors.goldSolidBg,
                                        contentColor = matchColors.onGoldSolid
                                    )
                                ) {
                                    Text(stringResource(R.string.ui_join), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                is MatchRoomUiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = matchColors.goldAccent)
                    }
                }

                is MatchRoomUiState.Active -> {
                    val room = matchRoomState.room
                    val myUid = currentUser.uid
                    val myLikes = room.swipesByUid[myUid].orEmpty()

                    // Room Code Banner
                    val roomBannerColors = WatchPilotColors.current
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        shape = WpShapes.medium,
                        border = BorderStroke(1.dp, roomBannerColors.goldChipBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.ui_room_code, (room.roomCode).toString()),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    letterSpacing = 1.5.sp,
                                    color = roomBannerColors.goldAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = stringResource(R.string.ui_participant_s_connected_host, (room.participantUids.size).toString(), (room.hostName).toString()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = roomBannerColors.cyanAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        val link = com.example.util.AppStoreActions.shareLink(
                                            context.packageName, MatchRoomRules.INVITE_SOURCE, room.roomCode
                                        )
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, context.getString(R.string.match_share_text, room.roomCode, link))
                                        }
                                        com.example.util.AnalyticsTracker.logShare("match_room")
                                        com.example.util.AnalyticsTracker.logMatchInviteShared(surface = "room")
                                        runCatching {
                                            context.startActivity(Intent.createChooser(share, context.getString(R.string.match_share_chooser)))
                                        }
                                    }
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "Share Room Code", tint = roomBannerColors.goldAccent)
                                }
                            }
                        }
                    }

                    // Mutual Match Celebration!
                    if (room.status == "MATCHED" && !room.matchedMediaId.isNullOrBlank()) {
                        val matchedCandidate = room.candidates.find { it.id == room.matchedMediaId }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = matchColors.greenChipContainer),
                            border = BorderStroke(2.dp, matchColors.greenChipBorder),
                            shape = WpShapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Celebration,
                                    contentDescription = null,
                                    tint = matchColors.greenAccent,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ui_it_s_a_mutual_match),
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = matchColors.greenAccent
                                )
                                AsyncImage(
                                    model = room.matchedPosterUrl,
                                    contentDescription = room.matchedTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 130.dp, height = 195.dp)
                                        .clip(WpShapes.medium)
                                )
                                Text(
                                    text = room.matchedTitle ?: "Tonight's Winner",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = {
                                        onOpenMatchedMedia(
                                            room.matchedMediaId,
                                            room.matchedTitle ?: "",
                                            matchedCandidate?.releaseYear ?: 0,
                                            matchedCandidate?.mediaType ?: "MOVIE"
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = matchColors.goldSolidBg,
                                        contentColor = matchColors.onGoldSolid
                                    ),
                                    shape = WpShapes.medium,
                                    modifier = Modifier.heightIn(min = 48.dp).fillMaxWidth()
                                ) {
                                    Text(stringResource(R.string.match_where_to_watch), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                // Each match is a chance to bring someone new in: share it with a link to the app.
                                TextButton(
                                    onClick = {
                                        val link = com.example.util.AppStoreActions.shareLink(context.packageName, "match_result")
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, context.getString(R.string.match_result_share_text, room.matchedTitle ?: "", link))
                                        }
                                        com.example.util.AnalyticsTracker.logMatchInviteShared(surface = "match")
                                        runCatching { context.startActivity(Intent.createChooser(share, context.getString(R.string.match_share_chooser))) }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("match_share_result")
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.match_share_result), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                var adding by remember(room.matchedMediaId) { mutableStateOf(false) }
                                var added by remember(room.matchedMediaId) { mutableStateOf(false) }
                                OutlinedButton(
                                    onClick = {
                                        adding = true
                                        scope.launch {
                                            added = onAddMatchedToWatchlist(
                                                room.matchedMediaId,
                                                room.matchedTitle ?: "",
                                                matchedCandidate?.releaseYear ?: 0,
                                                matchedCandidate?.mediaType ?: "MOVIE"
                                            )
                                            adding = false
                                        }
                                    },
                                    enabled = !adding && !added,
                                    shape = WpShapes.medium,
                                    modifier = Modifier.heightIn(min = 48.dp).fillMaxWidth()
                                ) {
                                    Icon(
                                        if (added) Icons.Filled.Check else Icons.Filled.BookmarkAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        stringResource(if (added) R.string.match_added else R.string.match_add_to_watchlist),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (room.hostUid != myUid && !monetizationState.isPro) {
                            GuestHostUpsellCard(monetizationState.remainingFreeHostedRooms, onGuestUpgrade)
                        }
                    } else if (room.status == "OPEN" && MatchRoomRules.isExpired(room, System.currentTimeMillis())) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                            shape = WpShapes.medium
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    stringResource(R.string.match_expired_title),
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    stringResource(R.string.match_expired_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        val nextCandidate = room.candidates.firstOrNull { cand ->
                            cand.id !in myLikes && cand.id !in skippedIds
                        }

                        if (nextCandidate == null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = WpShapes.medium
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.ui_you_ve_swiped_through_all_titles, (room.candidates.size).toString()),
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = if (room.participantUids.size < 2) {
                                            "Share code ${room.roomCode} with your partner or friends — as soon as they swipe right on one of your ${myLikes.size} liked pick(s), WatchPilot triggers an instant match!"
                                        } else {
                                            "Waiting for everyone in room ${room.roomCode} to finish swiping..."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (room.participantUids.size >= 2) {
                                MostLikedCard(
                                    room = room,
                                    isHost = room.hostUid == myUid,
                                    onPick = onPickResult
                                )
                            }
                            if (room.hostUid != myUid && !monetizationState.isPro) {
                                GuestHostUpsellCard(monetizationState.remainingFreeHostedRooms, onGuestUpgrade)
                            }
                        } else {
                            // Interactive deck card: swipe right for Watch tonight, left to Pass, or use the buttons.
                            SwipeHint()
                            SwipeDeckCard(
                                cardKey = nextCandidate.id,
                                // Wiggle the very first card once so people see it can be swiped.
                                nudge = myLikes.isEmpty() && skippedIds.isEmpty(),
                                onDecision = { liked -> onSwipeCandidate(nextCandidate, liked) }
                            ) { decide ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                shape = WpShapes.large
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    AsyncImage(
                                        model = nextCandidate.posterUrl,
                                        contentDescription = nextCandidate.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(width = 165.dp, height = 245.dp)
                                            .clip(WpShapes.medium)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    )
                                    Text(
                                        text = nextCandidate.title,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.titleLarge,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            nextCandidate.releaseYear.takeIf { it > 0 }?.toString(),
                                            nextCandidate.genres.takeIf { it.isNotBlank() },
                                            nextCandidate.rating.takeIf { it > 0f }?.let { "★ " + String.format(java.util.Locale.US, "%.1f", it) }
                                        ).joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (nextCandidate.providersLabel.isNotBlank()) {
                                        Text(
                                            text = nextCandidate.providersLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = matchColors.cyanAccent
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { decide(false) },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = matchColors.redChipContainer,
                                                contentColor = matchColors.redAccent
                                            ),
                                            border = BorderStroke(1.5.dp, matchColors.redChipBorder),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                                .weight(1f)
                                                .testTag("swipe_pass_button")
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = null, tint = matchColors.redAccent)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.ui_pass),
                                                color = matchColors.redAccent,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }

                                        Button(
                                            onClick = { decide(true) },
                                            shape = CircleShape,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = matchColors.greenSolidBg,
                                                contentColor = matchColors.onGreenSolid
                                            ),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                                .weight(1.35f)
                                                .testTag("swipe_like_button")
                                        ) {
                                            Icon(Icons.Filled.Favorite, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.ui_watch_tonight),
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onLeaveOrCloseRoom,
                        modifier = Modifier.heightIn(min = 48.dp).fillMaxWidth(),
                        shape = WpShapes.medium
                    ) {
                        Text(stringResource(R.string.ui_leave_room, (room.roomCode).toString()), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Titles people liked when the deck ran out without a unanimous match; the host can settle on one. */
@Composable
private fun MostLikedCard(room: MatchRoomState, isHost: Boolean, onPick: (String) -> Unit) {
    val tallies = MatchRoomRules.mostLiked(room)
    val colors = WatchPilotColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = WpShapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("match_most_liked")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.match_most_liked_title),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleSmall
            )
            if (tallies.isEmpty()) {
                Text(
                    stringResource(R.string.match_no_likes_yet),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }
            Text(
                stringResource(if (isHost) R.string.match_host_pick_hint else R.string.match_guest_pick_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            tallies.forEach { tally ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = tally.card.posterUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 44.dp, height = 66.dp)
                            .clip(WpShapes.small)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            tally.card.title,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            stringResource(R.string.match_likes_count, tally.likes, room.participantUids.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.cyanAccent
                        )
                    }
                    if (isHost) {
                        Button(
                            onClick = { onPick(tally.card.id) },
                            shape = WpShapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.goldSolidBg,
                                contentColor = colors.onGoldSolid
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.match_pick_this), maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

/** Guests enjoy Swipe Match for free; this shows them what hosting their own rooms takes. */
@Composable
private fun GuestHostUpsellCard(remainingFreeRooms: Int, onUpgrade: () -> Unit) {
    val colors = WatchPilotColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = BorderStroke(1.dp, colors.goldChipBorder),
        shape = WpShapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("match_guest_pro_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(R.string.match_guest_pro_title),
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleSmall,
                color = colors.goldAccent
            )
            Text(
                if (remainingFreeRooms > 0) {
                    stringResource(R.string.match_guest_pro_free_left, remainingFreeRooms)
                } else {
                    stringResource(R.string.match_guest_pro_none_left)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onUpgrade,
                shape = WpShapes.medium,
                modifier = Modifier.heightIn(min = 48.dp).fillMaxWidth()
            ) {
                Text(stringResource(R.string.match_guest_pro_button), maxLines = 1, softWrap = false)
            }
        }
    }
}