package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes

/**
 * A poster with nothing on it: one tap ticks it, another clears it. Used by "Tap a few you've
 * enjoyed" and by "Seen any of these?" in Tonight.
 */
@Composable
fun SeenPosterTile(
    media: MediaEntity,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    TickTile(media.title, media.posterUrl.ifBlank { media.backdropUrl }, selected, onToggle, modifier)
}

/** The same tile for a person: their photo with the name on it. Used by "Tap a few stars you love". */
@Composable
fun StarPosterTile(
    name: String,
    photoUrl: String?,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    TickTile(name, photoUrl.orEmpty(), selected, onToggle, modifier, nameOnPicture = true)
}

@Composable
private fun TickTile(
    title: String,
    imageUrl: String,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier,
    nameOnPicture: Boolean = false
) {
    val colors = WatchPilotColors.current
    val border = if (selected) BorderStroke(2.5.dp, colors.goldAccent)
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(WpShapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = title }
    ) {
        // Under the poster, so it is readable while the picture loads or when it can't.
        if (!nameOnPicture || imageUrl.isBlank()) Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(8.dp)
        )
        AsyncImage(
            model = imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (nameOnPicture && imageUrl.isNotBlank()) {
            // White on a dark fade in light mode too: it sits on a photo, not on the page.
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                    .padding(start = 6.dp, end = 6.dp, top = 24.dp, bottom = 8.dp)
            )
        }
        Box(Modifier.fillMaxSize().border(border, WpShapes.medium))
        if (selected) SelectedTickBadge(Modifier.align(Alignment.TopEnd).padding(6.dp), size = 26.dp)
    }
}
