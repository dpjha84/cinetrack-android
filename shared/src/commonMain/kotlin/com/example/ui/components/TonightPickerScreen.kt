package com.example.ui.components

import com.example.ui.util.LocalHasLibrary
import com.example.platform.formatDecimals
import com.example.ui.util.contentWidth
import com.example.ui.util.LocalPageFocus
import com.example.ui.util.returnFocus
import com.example.platform.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import com.example.ui.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import com.example.ui.icons.filled.Savings
import com.example.ui.icons.mirrored.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.model.WatchStatus
import com.example.ui.theme.WatchPilotColors
import com.example.util.TonightUiState
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.util.TonightOptions
import com.example.res.*
import com.example.data.model.RegionalDefaults
import com.example.util.LanguageSelection
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.example.util.TonightPick

/**
 * "What should we watch tonight?" Three chips (mood, time, who is watching) give three picks,
 * with a plain reason for each. Free, and needs no AI call.
 *
 * A screen, not a sheet: titles open on top of it, so Back returns to the same picks.
 */
@Composable
fun TonightPickerScreen(
    ui: TonightUiState,
    watchlistOnly: Boolean,
    hasMyApps: Boolean,
    scrollState: ScrollState,
    onOptions: (mood: String, time: String, audience: String) -> Unit,
    onPage: (Int) -> Unit,
    onAddApps: () -> Unit,
    /** Null where Tonight is the first page. */
    onBack: (() -> Unit)?,
    onOpen: (MediaEntity) -> Unit,
    onAddToWatchlist: (MediaEntity) -> Unit,
    /** Logo URL for a provider name, or null when TMDB has none. */
    logoFor: (String) -> String? = { null },
    /** Opens [MediaEntity] in the named streaming app. */
    onWatch: (MediaEntity, String) -> Unit = { _, _ -> },
    /** The languages picks come from, as stored ("hi|en"); null hides the line (picking from the watchlist). */
    languageCodes: String? = null,
    regionCode: String = "",
    onLanguagesChange: (List<String>) -> Unit = {},
    /** "Seen any of these?" under the picks; empty hides it. */
    seenTitles: List<MediaEntity> = emptyList(),
    seenSaved: Int = 0,
    onSeen: (MediaEntity) -> Unit = {},
    onSeenDismiss: () -> Unit = {},
    /** For guests: how many free picks are left (see GuestTonightTrial); null for signed-in people. */
    trialNote: String? = null,
    /** Watching with others: start a Swipe Match room instead. Null hides the link. */
    onSwipeTogether: (() -> Unit)? = null,
    /** "There's more to explore" at the end: people sent here by first setup haven't seen Home yet. Null hides it. */
    onGoHome: (() -> Unit)? = null,
    /** First setup ends here: also show what else WatchPilot does. Null on later openings, when Home has shown it. */
    onMoneySaver: (() -> Unit)? = null
) {
    if (onBack != null) BackHandler(onBack = onBack)
    val adaptive = LocalAdaptiveLayoutInfo.current
    // The three picks are one answer: on a wide screen they stand side by side, all in view at once.
    val sideBySide = adaptive.isTabletOrWide
    val (mood, time, audience) = Triple(ui.mood, ui.time, ui.audience)
    val ranked = ui.picks
    // Three picks per page, each title on one page only: a short last page shows just what is left.
    val pageCount = ((ranked?.size ?: 0) + 2) / 3
    // Finishing a title removes it, which can empty the last page.
    val page = ui.page.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val shown = remember(ranked, page) { ranked.orEmpty().drop(page * 3).take(3) }

    val canSwipe = onSwipeTogether != null && audience != TonightOptions.audiences[0]
    val firstPick = remember { FocusRequester() }
    if (adaptive.isTelevision && shown.isNotEmpty()) {
        // With a remote, start on the first answer rather than on Back. Not again when more picks arrive.
        // Nor on the way back from a title, when the pick it was opened from gets focus.
        val returning = LocalPageFocus.current
        LaunchedEffect(page, mood, time, audience) { if (returning?.wanted == null) runCatching { firstPick.requestFocus() } }
    }

    Column(Modifier.fillMaxSize().testTag("screen_tonight"), horizontalAlignment = Alignment.CenterHorizontally) {
        SubScreenHeader(
            modifier = Modifier.contentWidth(1136.dp),
            title = if (watchlistOnly) "Pick from my watchlist" else "What to watch tonight",
            subtitle = when {
                watchlistOnly -> "Tell us the mood and we'll choose from what you already saved."
                LocalHasLibrary.current -> "Pick a mood and time. Based on your taste and your apps."
                else -> "Pick a mood and time, and get three picks that stream near you."
            },
            onBack = onBack
        )
        Column(
            Modifier.contentWidth(1120.dp).weight(1f).verticalScroll(scrollState)
                .padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (trialNote != null) {
                Text(
                    trialNote,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("tonight_trial_note")
                )
            }
            if (sideBySide) {
                // One line for every choice, which leaves the height to the picks.
                TonightChoices(mood, time, audience, onOptions) {
                    if (languageCodes != null) LanguageLine(languageCodes, regionCode, onLanguagesChange)
                    if (canSwipe) SwipeTogetherLink(onSwipeTogether!!)
                }
            } else TonightChoices(mood, time, audience, onOptions)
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

            if (!sideBySide && canSwipe) SwipeTogetherLink(onSwipeTogether!!)
            if (!sideBySide && languageCodes != null) LanguageLine(languageCodes, regionCode, onLanguagesChange)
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
                if (sideBySide) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.height(IntrinsicSize.Max).testTag("tonight_side_by_side")
                    ) {
                        shown.forEachIndexed { i, pick ->
                            TallPickCard(
                                pick, logoFor,
                                onWatch = { provider -> onWatch(pick.media, provider) },
                                onOpen = { onOpen(pick.media) }, onAdd = { onAddToWatchlist(pick.media) },
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                openModifier = if (i == 0) Modifier.focusRequester(firstPick) else Modifier
                            )
                        }
                        repeat(3 - shown.size) { Spacer(Modifier.weight(1f)) }
                    }
                } else shown.forEach { pick ->
                    PickCard(
                        pick, logoFor,
                        onWatch = { provider -> onWatch(pick.media, provider) },
                        onOpen = { onOpen(pick.media) }, onAdd = { onAddToWatchlist(pick.media) }
                    )
                }
                if (ui.stillLooking && shown.size < 3) Row(
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.testTag("tonight_still_looking")
                ) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Checking more titles…", style = MaterialTheme.typography.bodyMedium)
                }
                if (pageCount > 1) {
                    val lastPage = page >= pageCount - 1
                    // After the last page, offer going back to the best picks rather than looping silently.
                    TextButton(onClick = { onPage(if (lastPage) 0 else page + 1) }) {
                        Text(if (lastPage) "Back to top picks" else "Show me others")
                    }
                }
                if (seenTitles.isNotEmpty()) SeenQuestion(seenTitles, seenSaved, onSeen, onSeenDismiss)
            }
            // Not while the picks are still loading: it would jump down the page when they arrive.
            if (ranked != null && !(ui.stillLooking && shown.size < 3) && onGoHome != null) {
                val colors = WatchPilotColors.current
                HomeEntryCard(
                    icon = Icons.Filled.Home,
                    accent = colors.cyanAccent,
                    container = colors.cyanChipContainer,
                    border = colors.cyanChipBorder,
                    title = stringResource(Res.string.tonight_home_title),
                    subtitle = stringResource(Res.string.tonight_home_hint),
                    action = stringResource(Res.string.tonight_home_open),
                    onClick = onGoHome,
                    modifier = Modifier.testTag("tonight_go_home"),
                    margins = PaddingValues(0.dp)
                )
                if (onMoneySaver != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (onSwipeTogether != null) HomeQuickFeatureChip(
                            icon = Icons.Filled.Favorite,
                            title = stringResource(Res.string.ui_swipe_match),
                            subtitle = stringResource(Res.string.tonight_more_match),
                            accent = colors.greenAccent,
                            borderColor = colors.greenChipBorder,
                            onClick = onSwipeTogether,
                            modifier = Modifier.weight(1f),
                            testTag = "tonight_more_match"
                        )
                        HomeQuickFeatureChip(
                            icon = Icons.Filled.Savings,
                            title = stringResource(Res.string.ui_money_saver),
                            subtitle = stringResource(Res.string.tonight_more_saver),
                            accent = colors.goldAccent,
                            borderColor = colors.goldChipBorder,
                            onClick = onMoneySaver,
                            modifier = Modifier.weight(1f),
                            testTag = "tonight_more_saver"
                        )
                    }
                }
            }
        }
    }
}

/** "Hindi, English · Change": the same setting as on Home. New picks come once the picker closes. */
@Composable
private fun LanguageLine(codes: String, regionCode: String, onChange: (List<String>) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val chosen = LanguageSelection.parse(codes)
    TextButton(
        onClick = { picking = true },
        contentPadding = PaddingValues(horizontal = 0.dp),
        modifier = Modifier.testTag("tonight_languages")
    ) {
        Text(
            if (chosen.isEmpty()) stringResource(Res.string.home_languages_all)
            else stringResource(Res.string.home_languages_showing, RegionalDefaults.getShortLanguageLabel(codes)),
            style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
    }
    if (picking) {
        var selected by remember { mutableStateOf(chosen) }
        LanguagePickerDialog(
            selected = chosen,
            regionCode = regionCode,
            onSelectionChange = { selected = it },
            onDismiss = {
                picking = false
                if (selected != chosen) onChange(selected)
            }
        )
    }
}

/** Three posters under the picks. A tap saves one and another takes its place. */
@Composable
private fun SeenQuestion(titles: List<MediaEntity>, saved: Int, onSeen: (MediaEntity) -> Unit, onDismiss: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("tonight_seen_question")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.tonight_seen_title), fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismiss, modifier = Modifier.testTag("tonight_seen_dismiss")) {
                    Text(stringResource(if (saved == 0) Res.string.question_not_now else Res.string.tonight_seen_done))
                }
            }
            Text(
                if (saved == 0) stringResource(Res.string.tonight_seen_hint)
                else pluralStringResource(Res.plurals.tonight_seen_saved, saved, saved),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                titles.forEach { m ->
                    key(m.id) {
                        SeenPosterTile(m, selected = false, onToggle = { onSeen(m) }, modifier = Modifier.weight(1f).testTag("tonight_seen_${m.id}"))
                    }
                }
                repeat(com.example.util.SeenTitles.SLOTS - titles.size) { Spacer(Modifier.weight(1f)) }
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
                PickFacts(m)
                if (pick.providers.isNotEmpty()) {
                    // One tap opens the title in that app (same chip and launcher as the details page).
                    // The user's own apps come first, as ordered in providers.
                    WatchChips(pick, logoFor, onWatch)
                }
                Text(pick.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 2)
                if (!tracked && LocalHasLibrary.current) {
                    OutlinedButton(onClick = onAdd, modifier = Modifier.heightIn(min = 32.dp)) {
                        Text("Add to watchlist", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

/** "Movie · 2018 · 117m · ★ 8.4", leaving out what isn't known. */
@Composable
private fun PickFacts(m: MediaEntity) {
    Text(
        listOfNotNull(
            m.getMediaTypeEnum().label,
            m.releaseYear.takeIf { it > 0 }?.toString(),
            m.runtimeMinutes.takeIf { it > 0 }?.let { "${it}m" },
            m.communityRating.takeIf { it > 0f }?.let { "★ " + formatDecimals(it, 1, deviceStyle = true) }
        ).joinToString(" · "),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1, overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun SwipeTogetherLink(onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.testTag("tonight_swipe_together")) {
        Text("Can't agree? Swipe together and match on a pick")
    }
}

/** One tap opens the title in that app. */
@Composable
private fun WatchChips(pick: TonightPick, logoFor: (String) -> String?, onWatch: (providerName: String) -> Unit) {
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

/**
 * A pick on a wide screen: picture on top, then the same facts and buttons as [PickCard]. The picture and
 * title open the page; the buttons are beside them, not inside, so a remote moves through them in order.
 */
@Composable
private fun TallPickCard(
    pick: TonightPick,
    logoFor: (String) -> String?,
    onWatch: (providerName: String) -> Unit,
    onOpen: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
    openModifier: Modifier = Modifier
) {
    val m = pick.media
    val card = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column {
            Column(openModifier.focusRequester(card).returnFocus().fillMaxWidth().clickable(onClick = onOpen)) {
                AsyncImage(
                    model = m.backdropUrl.ifBlank { m.posterUrl }, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
                Column(Modifier.padding(horizontal = 12.dp).padding(top = 10.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(m.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    PickFacts(m)
                    Text(pick.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.weight(1f))
            Column(Modifier.padding(horizontal = 12.dp).padding(top = 4.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (pick.providers.isNotEmpty()) WatchChips(pick, logoFor, onWatch)
                if (m.getWatchStatusEnum() == WatchStatus.NONE && LocalHasLibrary.current) {
                    OutlinedButton(onClick = {
                        // The button goes once the title is saved; with a remote, stay on this pick.
                        if (inputMode.inputMode == InputMode.Keyboard) runCatching { card.requestFocus() }
                        onAdd()
                    }, modifier = Modifier.heightIn(min = 32.dp)) {
                        Text("Add to watchlist", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

/**
 * Mood, time and company as three chips in one line, so the picks start near the top. A tap shows all the
 * options of that one, wrapped, with nothing hidden off the side; choosing closes it again.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TonightChoices(
    mood: String,
    time: String,
    audience: String,
    onOptions: (String, String, String) -> Unit,
    /** Further choices on the same line, when there is room. */
    more: @Composable () -> Unit = {}
) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val choices = listOf(
        Triple("Mood", mood, TonightOptions.moods),
        Triple("Time", time, TonightOptions.budgets),
        Triple("Watching with", audience, TonightOptions.audiences)
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { (title, chosen, _) ->
            val expanded = open == title
            val state = stringResource(if (expanded) Res.string.tonight_choice_open else Res.string.tonight_choice_closed, title)
            WpFilterChip(
                selected = false,
                onClick = { open = if (expanded) null else title },
                label = chosen,
                trailingIcon = {
                    Icon(
                        if (expanded) Icons.Filled.ArrowDropUp else Icons.Filled.ArrowDropDown,
                        contentDescription = null, modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier.testTag("tonight_choice_$title").semantics { stateDescription = state }
            )
        }
        more()
    }
    choices.firstOrNull { it.first == open }?.let { (title, chosen, options) ->
        Text(title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("tonight_options")) {
            options.forEach { o ->
                WpFilterChip(
                    selected = o == chosen,
                    onClick = {
                        open = null
                        if (o != chosen) when (title) {
                            "Mood" -> onOptions(o, time, audience)
                            "Time" -> onOptions(mood, o, audience)
                            else -> onOptions(mood, time, o)
                        }
                    },
                    label = o
                )
            }
        }
    }
}
