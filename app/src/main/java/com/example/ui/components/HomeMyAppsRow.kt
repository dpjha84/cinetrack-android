package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.theme.WatchPilotColors
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.MediaEntity

/** A Home row of posters with a title, optional app logo, and a "See all" arrow. */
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
    badgeLogoFor: (MediaEntity) -> String? = { null }
) {
    Column(modifier = modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (headerLogoStack != null) {
                // Overlapping mini logos of the user's own apps (max 3); generic icon if none have a logo
                val stack = headerLogoStack.take(3)
                if (stack.isEmpty()) {
                    Icon(
                        Icons.Filled.Apps,
                        contentDescription = null,
                        tint = WatchPilotColors.current.goldAccent,
                        modifier = Modifier.size(28.dp)
                    )
                } else {
                    Box(modifier = Modifier.width((28 + 16 * (stack.size - 1)).dp).height(28.dp)) {
                        stack.forEachIndexed { i, url ->
                            AsyncImage(
                                model = url,
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(start = (16 * i).dp)
                                    .size(28.dp)
                                    .border(1.5.dp, MaterialTheme.colorScheme.background, RoundedCornerShape(7.dp))
                                    .clip(RoundedCornerShape(7.dp))
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
            } else if (!headerLogoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = headerLogoUrl,
                    contentDescription = null,
                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(7.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            IconButton(onClick = onSeeAll, modifier = Modifier.size(48.dp).testTag("${rowTag}_see_all")) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = stringResource(R.string.home_view_all, title),
                    tint = WatchPilotColors.current.goldAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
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
                    appLogoUrl = badgeLogoFor(media)
                )
            }
        }
    }
}
