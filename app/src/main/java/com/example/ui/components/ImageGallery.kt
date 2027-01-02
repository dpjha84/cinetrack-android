package com.example.ui.components

import kotlinx.coroutines.launch
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.Key
import androidx.compose.runtime.rememberCoroutineScope
import com.example.ui.util.focusRing
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage

/** One tab of a gallery, e.g. "Backdrops" with its image URLs. */
data class GalleryTab(val label: String, val urls: List<String>, val landscape: Boolean)

/**
 * A strip of thumbnails (with optional tabs such as Posters / Backdrops) that opens a full-screen,
 * swipeable viewer. Draws nothing when no tab has images.
 */
@Composable
fun ImageGallerySection(
    title: String,
    tabs: List<GalleryTab>,
    modifier: Modifier = Modifier
) {
    val available = tabs.filter { it.urls.isNotEmpty() }
    if (available.isEmpty()) return
    var selected by remember(available.map { it.label }) { mutableStateOf(0) }
    var viewerStart by remember { mutableStateOf<Int?>(null) }
    val tab = available[selected.coerceIn(0, available.lastIndex)]

    Column(modifier = modifier.fillMaxWidth().testTag("image_gallery")) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (available.size > 1) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                available.forEachIndexed { i, t ->
                    WpFilterChip(
                        selected = i == selected,
                        onClick = { selected = i },
                        label = "${t.label} (${t.urls.size})"
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(tab.urls, key = { _, url -> url }) { index, url ->
                AsyncImage(
                    model = url.replace("/original/", if (tab.landscape) "/w500/" else "/w342/"),
                    contentDescription = "${tab.label} ${index + 1}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .then(if (tab.landscape) Modifier.width(220.dp).height(124.dp) else Modifier.width(110.dp).height(165.dp))
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { viewerStart = index }
                )
            }
        }
    }

    viewerStart?.let { start ->
        FullScreenImageViewer(urls = tab.urls, startIndex = start, onDismiss = { viewerStart = null })
    }
}

/** Full-screen viewer: swipe between images, double-tap or pinch to zoom, back/close to leave. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FullScreenImageViewer(urls: List<String>, startIndex: Int, onDismiss: () -> Unit) {
    if (urls.isEmpty()) return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        BackHandler { onDismiss() }
        val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, urls.lastIndex)) { urls.size }
        var zoomed by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        // The arrow keys of a remote or keyboard turn the pages. Close is the only button, so nothing else needs them.
        val arrows = Modifier.onPreviewKeyEvent { event ->
            val step = when (event.key) {
                Key.DirectionLeft -> -1
                Key.DirectionRight -> 1
                else -> return@onPreviewKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) scope.launch {
                pagerState.animateScrollToPage((pagerState.targetPage + step).coerceIn(0, urls.lastIndex))
            }
            true
        }
        Box(Modifier.fillMaxSize().focusRing().then(arrows).background(Color.Black).testTag("image_viewer")) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !zoomed,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                ZoomableImage(url = urls[page], onZoomChanged = { zoomed = it })
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${urls.size}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 8.dp)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp).testTag("image_viewer_close")) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ZoomableImage(url: String, onZoomChanged: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    fun reset() { scale = 1f; offset = Offset.Zero; onZoomChanged(false) }
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1f) reset() else { scale = 2.5f; onZoomChanged(true) }
                })
            }
            .pointerInput(Unit) {
                // One finger at normal size is left alone so the pager can swipe to the next image.
                // Pinch, or a drag while zoomed in, is handled here.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.size > 1 || scale > 1f) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = newScale
                            offset = if (newScale > 1f) offset + pan else Offset.Zero
                            onZoomChanged(newScale > 1f)
                            if (zoom != 1f || pan != Offset.Zero) event.changes.forEach { it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
            .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)
    )
}
