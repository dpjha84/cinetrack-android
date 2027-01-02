package com.example.ui.components

import com.example.ui.util.returnFocus
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.example.ui.theme.WpShapes
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.theme.WatchPilotColors
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.R
import com.example.data.local.MediaEntity

/**
 * Shared header for every Home row: leading icon/logo, title, optional count badge and a
 * "see all" arrow on the right. The whole header is tappable, and its spacing matches "Top picks for you".
 */
@Composable
fun HomeRowHeader(
    title: String,
    arrowDescription: String,
    arrowTag: String,
    arrowTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    leading: @Composable () -> Unit = {}
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .returnFocus()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            leading()
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = WpShapes.small,
                    color = arrowTint.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, arrowTint.copy(alpha = 0.45f)),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = badgeText,
                        color = arrowTint,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = arrowDescription,
                tint = arrowTint,
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(24.dp)
                    .testTag(arrowTag)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

/** A plain card the size of [CompactMediaPosterCard], while a Home row's titles are on their way. */
@Composable
fun PosterPlaceholder(modifier: Modifier = Modifier) {
    Surface(shape = WpShapes.small, color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), modifier = modifier) {
        Column {
            Spacer(modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f))
            // Empty lines in the card's own text styles, so the height follows the font size too.
            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                Text("", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                Spacer(modifier = Modifier.height(1.dp))
                Text("", style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
        }
    }
}

/** Placeholder cards in a row that can't be scrolled yet. */
@Composable
fun PosterPlaceholders(tag: String, modifier: Modifier = Modifier, cardWidth: androidx.compose.ui.unit.Dp = 108.dp) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        userScrollEnabled = false,
        modifier = modifier.fillMaxWidth().testTag(tag)
    ) {
        items(12) { PosterPlaceholder(Modifier.width(cardWidth)) }
    }
}

/** Keeps a [HomePosterRow]'s place, so nothing below moves when it arrives. [title] is null when not known yet. */
@Composable
fun HomePosterRowPlaceholder(tag: String, title: String? = null) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).height(24.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else {
                Surface(
                    shape = WpShapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.width(168.dp).height(18.dp)
                ) {}
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        PosterPlaceholders(tag)
    }
}

/** A Home row of posters with a tappable header (optional app logo(s)) and a "see all" arrow on the right. */
@Composable
fun HomePosterRow(
    title: String,
    items: List<MediaEntity>,
    onOpen: (MediaEntity) -> Unit,
    onSeeAll: () -> Unit,
    rowTag: String,
    modifier: Modifier = Modifier,
    headerLogoUrl: String? = null,
    headerLogoStack: List<String>? = null,
    badgeLogoFor: (MediaEntity) -> String? = { null },
    /** Shown under the title when titles in other languages were added after the user's own. */
    otherLanguagesNote: String? = null,
    onToggleWatchlist: ((MediaEntity) -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)) {
        HomeRowHeader(
            title = title,
            arrowDescription = stringResource(R.string.home_view_all, title),
            arrowTag = "${rowTag}_see_all",
            arrowTint = WatchPilotColors.current.goldAccent,
            onClick = onSeeAll,
            leading = {
                if (headerLogoStack != null) {
                    // Overlapping mini logos of the user's own apps (max 3); generic icon if none have a logo
                    val stack = headerLogoStack.take(3)
                    if (stack.isEmpty()) {
                        Icon(
                            Icons.Filled.Apps,
                            contentDescription = null,
                            tint = WatchPilotColors.current.goldAccent,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Box(modifier = Modifier.width((24 + 14 * (stack.size - 1)).dp).height(24.dp)) {
                            stack.forEachIndexed { i, url ->
                                AsyncImage(
                                    model = url,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(start = (14 * i).dp)
                                        .size(24.dp)
                                        .border(1.5.dp, MaterialTheme.colorScheme.background, RoundedCornerShape(6.dp))
                                        .clip(RoundedCornerShape(6.dp))
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                } else if (!headerLogoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = headerLogoUrl,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp).clip(RoundedCornerShape(6.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
            }
        )
        if (otherLanguagesNote != null) {
            Text(
                text = otherLanguagesNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp).testTag("${rowTag}_other_languages_note")
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth().testTag(rowTag)
        ) {
            items(items = items.take(20), key = { "${rowTag}_${it.id}" }) { media ->
                CompactMediaPosterCard(
                    media = media,
                    onClick = { onOpen(media) },
                    modifier = Modifier.width(108.dp),
                    testTagPrefix = "${rowTag}_card",
                    appLogoUrl = badgeLogoFor(media),
                    onToggleWatchlist = onToggleWatchlist?.let { { it(media) } }
                )
            }
        }
    }
}
