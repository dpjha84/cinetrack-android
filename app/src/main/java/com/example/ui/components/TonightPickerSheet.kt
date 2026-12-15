package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import com.example.util.TonightOptions
import com.example.util.TonightPick

/**
 * "What should we watch tonight?" Three chips (mood, time, who is watching) give three picks,
 * with a plain reason for each. Free, works offline, and needs no AI call.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TonightPickerSheet(
    watchlistOnly: Boolean,
    hasMyApps: Boolean,
    compute: suspend (mood: String, time: String, audience: String) -> List<TonightPick>,
    onAddApps: () -> Unit,
    onDismiss: () -> Unit,
    onOpen: (MediaEntity) -> Unit,
    onAddToWatchlist: (MediaEntity) -> Unit,
    /** Logo URL for a provider name, or null when TMDB has none. */
    logoFor: (String) -> String? = { null },
    /** Opens [MediaEntity] in the named streaming app. */
    onWatch: (MediaEntity, String) -> Unit = { _, _ -> },
    /** For guests: how many free picks are left (see GuestTonightTrial); null for signed-in people. */
    trialNote: String? = null,
    /** Watching with others: start a Swipe Match room instead. Null hides the link. */
    onSwipeTogether: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mood by rememberSaveable { mutableStateOf(TonightOptions.moods[0]) }
    var time by rememberSaveable { mutableStateOf(TonightOptions.ANY_LENGTH_MOVIE) }
    var audience by rememberSaveable { mutableStateOf(TonightOptions.audiences[0]) }
    var page by remember { mutableIntStateOf(0) }

    // null while the picks are being checked against live data. Picks are always limited to the
    // user's apps once they have chosen any.
    val ranked by produceState<List<TonightPick>?>(null, mood, time, audience, hasMyApps) {
        value = null
        value = compute(mood, time, audience)
    }
    // Three picks per page, each title on one page only: a short last page shows just what is left.
    val pageCount = ((ranked?.size ?: 0) + 2) / 3
    val shown = remember(ranked, page) { ranked.orEmpty().drop(page * 3).take(3) }

    @Composable
    fun chips(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
        Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { o ->
                FilterChip(
                    selected = o == selected,
                    onClick = { onSelect(o); page = 0 },
                    label = { Text(o, style = MaterialTheme.typography.bodySmall, maxLines = 1) }
                )
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (watchlistOnly) "Pick from my watchlist" else "What to watch tonight",
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
            )
            Text(
                if (watchlistOnly) "Tell us the mood and we'll choose from what you already saved."
                else "Answer three quick things. Free, instant, and based on your taste and your apps.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (trialNote != null) {
                Text(
                    trialNote,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("tonight_trial_note")
                )
            }
            chips("Mood", TonightOptions.moods, mood) { mood = it }
            chips("Time", TonightOptions.budgets, time) { time = it }
            chips("Watching with", TonightOptions.audiences, audience) { audience = it }
            if (!hasMyApps) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Add your streaming apps for picks you can play right away.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onAddApps) { Text("Add apps") }
                }
            }

            if (onSwipeTogether != null && audience != TonightOptions.audiences[0]) {
                TextButton(onClick = onSwipeTogether, modifier = Modifier.testTag("tonight_swipe_together")) {
                    Text("Can't agree? Swipe together and match on a pick")
                }
            }
            Spacer(Modifier.height(4.dp))
            if (ranked == null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Checking what's streaming for you…", style = MaterialTheme.typography.bodyMedium)
                }
            } else if (shown.isEmpty()) {
                Text(
                    when {
                        watchlistOnly && hasMyApps -> "Nothing in your watchlist on your apps fits this. Try another mood or time."
                        watchlistOnly -> "Nothing in your watchlist is confirmed to stream here for this mood and time. Try another combination."
                        hasMyApps -> "Nothing on your apps fits this. Try another mood or time."
                        else -> "Nothing confirmed to stream for you matches this. Try another mood or time, or check your connection."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                shown.forEach { pick ->
                    PickCard(
                        pick, logoFor,
                        onWatch = { provider -> onWatch(pick.media, provider) },
                        onOpen = { onOpen(pick.media) }, onAdd = { onAddToWatchlist(pick.media) }
                    )
                }
                if (pageCount > 1) {
                    val lastPage = page >= pageCount - 1
                    // After the last page, offer going back to the best picks rather than looping silently.
                    TextButton(onClick = { page = if (lastPage) 0 else page + 1 }) {
                        Text(if (lastPage) "Back to top picks" else "Show me others")
                    }
                }
            }
        }
    }
}

@Composable
private fun PickCard(
    pick: TonightPick,
    logoFor: (String) -> String?,
    onWatch: (providerName: String) -> Unit,
    onOpen: () -> Unit,
    onAdd: () -> Unit
) {
    val m = pick.media
    val tracked = m.getWatchStatusEnum() != WatchStatus.NONE
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)
    ) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AsyncImage(
                model = m.posterUrl, contentDescription = m.title, contentScale = ContentScale.Crop,
                modifier = Modifier.width(72.dp).height(108.dp).clip(RoundedCornerShape(8.dp))
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(m.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(
                        m.getMediaTypeEnum().label,
                        m.releaseYear.takeIf { it > 0 }?.toString(),
                        m.runtimeMinutes.takeIf { it > 0 }?.let { "${it}m" },
                        m.communityRating.takeIf { it > 0f }?.let { "★ %.1f".format(it) }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (pick.providers.isNotEmpty()) {
                    // One tap opens the title in that app (same chip and launcher as the details page).
                    // The user's own apps come first, as ordered in providers.
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pick.providers.take(3).forEach { name ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.clickable { onWatch(name) }
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    logoFor(name)?.let { logo ->
                                        AsyncImage(
                                            model = logo, contentDescription = null,
                                            modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp))
                                        )
                                    }
                                    Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Icon(
                                        Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in $name",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Text(pick.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 2)
                if (!tracked) {
                    OutlinedButton(onClick = onAdd, modifier = Modifier.height(32.dp)) {
                        Text("Add to watchlist", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
