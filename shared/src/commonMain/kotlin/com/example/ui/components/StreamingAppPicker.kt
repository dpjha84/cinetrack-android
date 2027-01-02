package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.example.data.model.OttServiceCatalogItem
import com.example.res.*
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes
import com.example.ui.util.startFocus
import com.example.util.OttMoneySaverCalculator
import org.jetbrains.compose.resources.stringResource

/** The grid of apps to pick from, 4 per row. Shared by onboarding and Money saver. */
@Composable
fun StreamingAppPicker(
    regionCode: String,
    selected: Set<String>,
    logos: Map<String, String>,
    onToggle: (String) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
    /** Show only the first apps, the rest behind "More apps". Null shows all. */
    showFirst: Int? = null,
    /** With a remote, the page starts on the first app. */
    startsPage: Boolean = false,
    services: List<OttServiceCatalogItem> = OttMoneySaverCalculator.servicesForRegion(regionCode)
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    // An app already chosen is never hidden.
    val short = showFirst != null && !expanded && services.size > showFirst && services.drop(showFirst).none { it.canonicalName in selected }
    val shown = if (short) services.take(showFirst ?: services.size) else services
    // Three at large text sizes, so names like "Crunchyroll" stay in one piece.
    val perRow = if (LocalDensity.current.fontScale > 1.3f) 3 else 4
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.fillMaxWidth()) {
        shown.chunked(perRow).forEachIndexed { row, rowServices ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                rowServices.forEachIndexed { column, svc ->
                    ProviderTile(
                        name = OttMoneySaverCalculator.displayLabelForRegion(svc, regionCode),
                        logoUrl = logos[svc.canonicalName],
                        caption = "",
                        selected = svc.canonicalName in selected,
                        onClick = { onToggle(svc.canonicalName) },
                        testTag = "$tagPrefix${svc.canonicalName}",
                        modifier = (if (startsPage && row == 0 && column == 0) Modifier.startFocus() else Modifier).weight(1f),
                        logoSize = 56.dp
                    )
                }
                repeat(perRow - rowServices.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
        if (short) {
            TextButton(
                onClick = { expanded = true },
                modifier = Modifier.align(Alignment.CenterHorizontally).testTag("${tagPrefix}more")
            ) { Text(stringResource(Res.string.apps_more)) }
        }
    }
}

/** Corner radius of an app logo of [size]; outlines around a logo use it too, so edges line up. */
fun providerLogoRadius(size: Dp) = size / 4

/**
 * The app's logo, or its initials when no logo is available. TMDB's logos are app icons with their
 * own rounded corners and dark edge pixels; they are drawn slightly enlarged so our clip, not
 * theirs, makes the edge (no dark fringe or stepped corners). The grey tile is only behind initials,
 * so it can't bleed through at a logo's edge.
 */
@Composable
fun ProviderLogo(name: String, logoUrl: String?, size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(providerLogoRadius(size))
    val hasLogo = !logoUrl.isNullOrBlank()
    var loaded by remember(logoUrl) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .then(if (hasLogo && loaded) Modifier else Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)),
        contentAlignment = Alignment.Center
    ) {
        if (!loaded) {
            Text(
                text = name.trim().take(2).uppercase(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (hasLogo) {
            AsyncImage(
                model = logoUrl,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                onSuccess = { loaded = true },
                modifier = Modifier.fillMaxSize().scale(1.1f)
            )
        }
    }
}

@Composable
fun ProviderTile(
    name: String,
    logoUrl: String?,
    caption: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier.width(72.dp),
    logoSize: Dp = 56.dp
) {
    val ottColors = WatchPilotColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(WpShapes.medium)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .semantics { this.selected = selected }
    ) {
        // Selected: a gold ring with a small gap around the logo, so the ring never blends into
        // the logo's own artwork, and a green tick ("I pay for this") cut out of the corner with
        // the sheet colour. Gold ring and green tick stay distinct in light and dark themes.
        // The outline follows the logo's own corners: same radius when it hugs the logo, radius plus
        // the gap when it is the selected ring, so the two curves stay parallel.
        val innerSize = if (selected) logoSize - 8.dp else logoSize
        val logoShape = RoundedCornerShape(providerLogoRadius(innerSize) + if (selected) 4.dp else 0.dp)
        // Room around the logo for the tick, which sits past its corner; the tile clips to its shape.
        Box(modifier = Modifier.padding(top = 6.dp, start = 6.dp, end = 6.dp)) {
            Box(
                modifier = Modifier
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = if (selected) ottColors.goldSolidBg else ottColors.neutralChipBorder,
                        shape = logoShape
                    )
                    .padding(if (selected) 4.dp else 0.dp)
            ) {
                ProviderLogo(
                    name = name,
                    logoUrl = logoUrl,
                    size = innerSize
                )
            }
            if (selected) {
                SelectedTickBadge(modifier = Modifier.align(Alignment.TopEnd).offset(x = 5.dp, y = (-5).dp))
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp)
        )
        if (caption.isNotBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
