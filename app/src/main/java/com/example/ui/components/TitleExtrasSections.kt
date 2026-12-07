package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.Alignment
import com.example.util.ReviewText
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.model.TitleReview
import com.example.ui.viewmodel.MediaViewModel

/** "More like this" and public reviews at the bottom of a title page. Hidden when there is nothing to show. */
@Composable
fun TitleExtrasSections(
    media: MediaEntity,
    viewModel: MediaViewModel,
    modifier: Modifier = Modifier
) {
    val reviewsById by viewModel.titleReviews.collectAsStateWithLifecycle()
    val similarById by viewModel.similarTitles.collectAsStateWithLifecycle()
    val imagesById by viewModel.titleImages.collectAsStateWithLifecycle()
    LaunchedEffect(media.id) {
        viewModel.loadTitleExtras(media)
        viewModel.loadTitleImages(media)
    }
    val images = imagesById[media.id]

    val reviews = reviewsById[media.id].orEmpty()
    val similar = similarById[media.id].orEmpty()
    val hasImages = images != null && (images.posters.isNotEmpty() || images.backdrops.isNotEmpty())
    if (reviews.isEmpty() && similar.isEmpty() && !hasImages) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("title_extras"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (images != null && hasImages) {
            ImageGallerySection(
                title = "Photos",
                tabs = listOf(
                    GalleryTab("Backdrops", images.backdrops, landscape = true),
                    GalleryTab("Posters", images.posters, landscape = false)
                )
            )
        }

        if (similar.isNotEmpty()) {
            Column(modifier = Modifier.testTag("title_more_like_this")) {
                Text(
                    text = "More like this",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(similar, key = { it.id }) { item ->
                        Column(
                            modifier = Modifier
                                .width(104.dp)
                                .clickable { viewModel.openMediaFromSearch(item) }
                        ) {
                            AsyncImage(
                                model = item.posterUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (reviews.isNotEmpty()) {
            // A single row of fixed-size cards, like Photos and More like this; full text opens in a sheet,
            // so the page never grows when a review is read.
            var sheetStart by remember(media.id) { mutableStateOf<Int?>(null) }
            Column(modifier = Modifier.testTag("title_reviews")) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { sheetStart = 0 }
                        .testTag("title_reviews_header"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Reviews",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "  ${reviews.size} \u00b7 may contain spoilers",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "All reviews",
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    itemsIndexed(reviews, key = { i, r -> "$i|${r.author}|${r.date}" }) { index, review ->
                        ReviewPreviewCard(review) { sheetStart = index }
                    }
                }
            }
            sheetStart?.let { start ->
                AllReviewsSheet(reviews = reviews, startIndex = start, onDismiss = { sheetStart = null })
            }
        }
    }
}

private fun scoreLabel(score: Float): String =
    "\u2605 ${if (score % 1f == 0f) score.toInt().toString() else score.toString()}/10"

@Composable
private fun ReviewMeta(review: TitleReview) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = review.author,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val date = ReviewText.displayDate(review.date)
            if (date.isNotEmpty()) {
                Text(date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        review.rating?.let { Text(scoreLabel(it), style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun ReviewPreviewCard(review: TitleReview, onClick: () -> Unit) {
    // Same surface and shape as the Collection card on this page.
    Card(
        shape = com.example.ui.theme.WpShapes.medium,
        modifier = Modifier
            .width(264.dp)
            .height(132.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ReviewMeta(review)
            Text(
                text = ReviewText.snippet(review.text),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AllReviewsSheet(reviews: List<TitleReview>, startIndex: Int, onDismiss: () -> Unit) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIndex)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Text("Reviews", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "${reviews.size} from the TMDB community \u00b7 may contain spoilers",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            LazyColumn(state = listState, modifier = Modifier.testTag("all_reviews_list")) {
                itemsIndexed(reviews, key = { i, r -> "$i|${r.author}|${r.date}" }) { index, review ->
                    Column(modifier = Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReviewMeta(review)
                        ReviewText.paragraphs(review.text).forEach { p ->
                            Text(p, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (index < reviews.lastIndex) HorizontalDivider()
                }
                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}
