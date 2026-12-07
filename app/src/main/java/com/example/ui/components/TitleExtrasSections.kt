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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
            Column(modifier = Modifier.testTag("title_reviews")) {
                Text(
                    text = "Reviews",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "From the TMDB community. May contain spoilers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    var showAll by remember(media.id) { mutableStateOf(false) }
                    (if (showAll) reviews else reviews.take(3)).forEach { review -> ReviewCard(review) }
                    if (reviews.size > 3) {
                        TextButton(onClick = { showAll = !showAll }) {
                            Text(if (showAll) "Show fewer reviews" else "Show all ${reviews.size} reviews")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewCard(review: TitleReview) {
    var expanded by remember(review.author, review.date) { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = review.author,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                review.rating?.let { score ->
                    Text(
                        text = "\u2605 ${if (score % 1f == 0f) score.toInt().toString() else score.toString()}/10",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = review.text,
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (expanded) Int.MAX_VALUE else 5,
                overflow = TextOverflow.Ellipsis
            )
            if (review.text.length > 280) {
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Show less" else "Read more")
                }
            }
        }
    }
}
