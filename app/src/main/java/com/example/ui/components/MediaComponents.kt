package com.example.ui.components

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.heightIn
import com.example.ui.theme.WpShapes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.request.ImageRequest
import com.example.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.TmdbSearchResultItem
import com.example.data.model.WatchStatus
import com.example.ui.theme.CinemaCyan
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaGreen
import com.example.ui.theme.CinemaRed
import com.example.ui.theme.WatchPilotColors

@Composable
fun MediaPosterCard(
    media: MediaEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(WpShapes.medium)
            .clickable(onClick = onClick)
            .testTag("media_card_${media.id}"),
        shape = WpShapes.medium,
        colors = wpCardColors(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (media.getMediaTypeEnum() == MediaType.MOVIE) Icons.Default.Movie else Icons.Default.Tv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                        modifier = Modifier.size(34.dp)
                    )
                }
                val posterSource = media.posterUrl.ifBlank { media.backdropUrl }
                if (posterSource.isNotBlank()) {
                    val context = LocalContext.current
                    val imageRequest = androidx.compose.runtime.remember(posterSource, context) {
                        ImageRequest.Builder(context)
                            .data(posterSource)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = media.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.banner_cinema),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                // Gradient scrim overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.85f)
                                )
                            )
                        )
                )

                // Media type badge top-left
                Surface(
                    shape = WpShapes.small,
                    color = Color.Black.copy(alpha = 0.65f),
                    modifier = Modifier
                        .padding(8.dp)
                        .align(Alignment.TopStart)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (media.getMediaTypeEnum() == MediaType.MOVIE) Icons.Default.Movie else Icons.Default.Tv,
                            contentDescription = null,
                            tint = if (media.getMediaTypeEnum() == MediaType.MOVIE) CinemaGold else CinemaCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (media.getMediaTypeEnum() == MediaType.MOVIE) "Movie" else "TV",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = media.getOriginFlag(),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Rating badge top-right
                val isUserRated = media.userRating > 0f
                if (isUserRated || media.communityRating > 0f) {
                    Surface(
                        shape = WpShapes.small,
                        color = if (isUserRated) CinemaGold else Color.Black.copy(alpha = 0.65f),
                        modifier = Modifier
                            .padding(8.dp)
                            .align(Alignment.TopEnd)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Rating",
                                tint = if (isUserRated) Color.Black else CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isUserRated) media.getUserRatingNumber() else formatRating(media.communityRating),
                                color = if (isUserRated) Color.Black else Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Bottom overlay info (Watched status / progress)
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    if (media.getWatchStatusEnum() != WatchStatus.NONE) {
                        WatchStatusPill(media)
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = media.releaseYear.takeIf { it > 0 }?.toString().orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )

                    val cardColors = WatchPilotColors.current
                    if (media.getMediaTypeEnum() == MediaType.TV_SHOW && media.totalEpisodes > 0) {
                        Text(
                            text = stringResource(R.string.ui_eps, (media.watchedEpisodes).toString(), (media.totalEpisodes).toString()),
                            style = MaterialTheme.typography.bodySmall,
                            color = cardColors.cyanAccent,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    } else if (media.runtimeMinutes > 0) {
                        Text(
                            text = "${media.runtimeMinutes}m",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                // Progress bar for TV shows in progress
                if (media.getMediaTypeEnum() == MediaType.TV_SHOW && media.totalEpisodes > 0 && media.watchedEpisodes > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { media.progressFraction },
                        drawStopIndicator = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape),
                        color = WatchPilotColors.current.goldSolidBg,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
            }
        }
    }
}

@Composable
fun CompactMediaPosterCard(
    media: MediaEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "compact_media_card",
    appLogoUrl: String? = null,
    /** Set to offer the bookmark, which then also stands for the "Watchlist" label. */
    onToggleWatchlist: (() -> Unit)? = null
) {
    val isMovie = media.getMediaTypeEnum() == MediaType.MOVIE
    val isUserRated = media.userRating > 0f

    Card(
        modifier = modifier
            .clip(WpShapes.small)
            .clickable(onClick = onClick)
            .testTag("${testTagPrefix}_${media.id}"),
        shape = WpShapes.small,
        colors = wpCardColors(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isMovie) Icons.Default.Movie else Icons.Default.Tv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                        modifier = Modifier.size(24.dp)
                    )
                }
                val posterSource = media.posterUrl.ifBlank { media.backdropUrl }
                if (posterSource.isNotBlank()) {
                    val context = LocalContext.current
                    val imageRequest = androidx.compose.runtime.remember(posterSource, context) {
                        ImageRequest.Builder(context)
                            .data(posterSource)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = media.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.banner_cinema),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.8f)
                                )
                            )
                        )
                )

                // Compact media type pill top-start
                Surface(
                    shape = WpShapes.small,
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .padding(4.dp)
                        .align(Alignment.TopStart)
                ) {
                    Text(
                        text = if (isMovie) "Movie" else "TV",
                        color = if (isMovie) CinemaGold else CinemaCyan,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }

                // Compact rating pill top-end
                if (isUserRated || media.communityRating > 0f) {
                    Surface(
                        shape = WpShapes.small,
                        color = if (isUserRated) CinemaGold else Color.Black.copy(alpha = 0.68f),
                        modifier = Modifier
                            .padding(4.dp)
                            .align(Alignment.TopEnd)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Rating",
                                tint = if (isUserRated) Color.Black else CinemaGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = if (isUserRated) media.getUserRatingNumber() else formatRating(media.communityRating),
                                color = if (isUserRated) Color.Black else Color.White,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Streaming app badge and watch status share the bottom-start corner,
                // side by side so the status pill never covers the app logo
                val watchStatus = media.getWatchStatusEnum()
                    .let { if (onToggleWatchlist != null && !it.isBeyondWatchlist) WatchStatus.NONE else it }
                if (!appLogoUrl.isNullOrBlank() || watchStatus != WatchStatus.NONE) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!appLogoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = appLogoUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(WpShapes.small)
                            )
                        }
                        if (watchStatus != WatchStatus.NONE) {
                            WatchStatusPill(
                                status = watchStatus,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }
                if (onToggleWatchlist != null) {
                    PosterWatchlistButton(media, onToggleWatchlist, Modifier.align(Alignment.BottomEnd))
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(1.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (media.releaseYear > 0) "${media.releaseYear}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = media.getOriginFlag(),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun CompactPersonCircleCard(
    person: TmdbSearchResultItem.Person,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "compact_person_card"
) {
    val context = LocalContext.current
    val deptLabel = person.department.ifBlank { "Acting" }
    val personColors = WatchPilotColors.current

    Card(
        modifier = modifier
            .clip(WpShapes.large)
            .clickable(onClick = onClick)
            .testTag("${testTagPrefix}_${person.id}"),
        shape = WpShapes.large,
        // Opaque: a see-through card lets its own shadow show as a lighter box in light mode.
        colors = wpCardColors(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.5.dp, personColors.goldChipBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .aspectRatio(1f)
            ) {
                if (!person.profileUrl.isNullOrBlank()) {
                    val imageRequest = androidx.compose.runtime.remember(person.profileUrl, context) {
                        ImageRequest.Builder(context)
                            .data(person.profileUrl)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = person.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = person.name,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = person.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = deptLabel,
                style = MaterialTheme.typography.bodySmall,
                color = personColors.goldAccent,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun ContinueWatchingCard(
    media: MediaEntity,
    onClick: () -> Unit,
    onIncrementEpisode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(WpShapes.medium)
            .clickable(onClick = onClick)
            .testTag("continue_card_${media.id}"),
        colors = wpCardColors(),
        shape = WpShapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Mini poster thumbnail
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .aspectRatio(2f / 3f)
                    .clip(WpShapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                        modifier = Modifier.size(24.dp)
                    )
                }
                val posterSource = media.posterUrl.ifBlank { media.backdropUrl }
                if (posterSource.isNotBlank()) {
                    val context = LocalContext.current
                    val imageRequest = androidx.compose.runtime.remember(posterSource, context) {
                        ImageRequest.Builder(context)
                            .data(posterSource)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = imageRequest,
                        contentDescription = media.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.banner_cinema),
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            val episodeBtnColors = WatchPilotColors.current
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = WpShapes.small,
                        color = episodeBtnColors.cyanChipContainer,
                        border = BorderStroke(1.dp, episodeBtnColors.cyanChipBorder),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.ui_tv_series),
                            color = episodeBtnColors.cyanAccent,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = media.releaseYear.takeIf { it > 0 }?.toString().orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = if (media.totalEpisodes <= 0) {
                        if (media.watchedEpisodes == 0) "Not started" else "Episode ${media.watchedEpisodes}"
                    } else if (media.watchedEpisodes == 0) "Not started • ${media.totalEpisodes} episodes"
                    else "Episode ${media.watchedEpisodes} of ${media.totalEpisodes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                val animatedProgress by animateFloatAsState(
                    targetValue = media.progressFraction,
                    label = "epProgress"
                )
                // The +1 chip sits beside the progress it moves, so the title keeps the full width.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        drawStopIndicator = {},
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .clip(CircleShape),
                        color = episodeBtnColors.goldSolidBg,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    // A clickable Surface keeps a 48dp touch target around the smaller chip.
                    Surface(
                        onClick = onIncrementEpisode,
                        modifier = Modifier.testTag("increment_ep_${media.id}"),
                        shape = WpShapes.small,
                        color = episodeBtnColors.goldChipContainer,
                        contentColor = episodeBtnColors.goldAccent,
                        border = BorderStroke(1.dp, episodeBtnColors.goldChipBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Add Episode",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = stringResource(R.string.ui_1_ep),
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodySmall,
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

/** For a title in the library: one without a status is there for its heart or rating, so it isn't "Not tracked". */
@Composable
fun WatchStatusPill(media: MediaEntity, modifier: Modifier = Modifier) {
    val status = media.getWatchStatusEnum()
    WatchStatusPill(
        status = status,
        modifier = modifier,
        label = when {
            status != WatchStatus.NONE -> status.label
            media.isFavorite -> stringResource(R.string.status_favorite)
            media.userRating > 0f -> stringResource(R.string.status_rated)
            else -> status.label
        }
    )
}

@Composable
fun WatchStatusPill(
    status: WatchStatus,
    modifier: Modifier = Modifier,
    label: String = status.label
) {
    val pillColors = WatchPilotColors.current
    val (bgColor, borderColor, textColor) = when (status) {
        WatchStatus.COMPLETED -> Triple(pillColors.greenChipContainer, pillColors.greenChipBorder, pillColors.greenAccent)
        WatchStatus.WATCHING -> Triple(pillColors.cyanChipContainer, pillColors.cyanChipBorder, pillColors.cyanAccent)
        WatchStatus.PLAN_TO_WATCH -> Triple(pillColors.goldChipContainer, pillColors.goldChipBorder, pillColors.goldAccent)
        WatchStatus.ON_HOLD -> Triple(pillColors.orangeChipContainer, pillColors.orangeChipBorder, pillColors.orangeAccent)
        WatchStatus.DROPPED -> Triple(pillColors.redChipContainer, pillColors.redChipBorder, pillColors.redAccent)
        WatchStatus.NONE -> Triple(
            pillColors.neutralChipContainer,
            pillColors.neutralChipBorder,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        shape = WpShapes.small,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Text(
            text = label,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun GoogleSignInIcon(
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        modifier = modifier.size(22.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_google_logo),
                contentDescription = null,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
