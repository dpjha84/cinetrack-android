package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.util.showsBackArrows
import com.example.ui.util.startFocus
import coil3.compose.AsyncImage
import com.example.R
import com.example.data.local.MediaEntity
import com.example.data.model.MediaType
import com.example.data.model.RegionalDefaults
import com.example.ui.components.CatalogFilterButton
import com.example.ui.components.CatalogFilterSheet
import com.example.ui.components.CompactMediaPosterCard
import com.example.ui.components.FilterFacet
import com.example.ui.components.FilterOption
import com.example.ui.util.LocalAdaptiveLayoutInfo
import com.example.ui.viewmodel.MediaViewModel.HomeCollection
import com.example.util.CatalogFilterRules

/** "See all" page for a Home row whose titles are already loaded (your apps, or one app). */
@Composable
fun HomeCollectionGridScreen(
    collection: HomeCollection,
    trackedMediaById: Map<String, MediaEntity>,
    onMediaClick: (MediaEntity) -> Unit,
    onBack: () -> Unit,
    onToggleWatchlist: (MediaEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val adaptive = LocalAdaptiveLayoutInfo.current
    val columns = adaptive.posterWallColumns
    var type by remember(collection.id) { mutableStateOf<MediaType?>(null) }
    var genre by remember(collection.id) { mutableStateOf<String?>(null) }
    var language by remember(collection.id) { mutableStateOf<String?>(null) }
    var appId by remember(collection.id) { mutableStateOf<String?>(null) }
    var minRating by remember(collection.id) { mutableStateOf<Int?>(null) }
    var showFilters by remember(collection.id) { mutableStateOf(false) }

    val shown = remember(collection, type, genre, language, appId, minRating) {
        CatalogFilterRules.apply(collection.items, type, genre, language, appId, collection.appsByItem, minRating?.toFloat())
    }
    val activeCount = listOfNotNull(type, genre, language, appId, minRating).size

    Column(modifier = modifier.fillMaxSize().testTag("home_collection_grid_${collection.id}")) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showsBackArrows) IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("collection_grid_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Home")
                }
                Spacer(modifier = Modifier.width(if (showsBackArrows) 4.dp else 8.dp))
                if (!collection.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = collection.logoUrl,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp).clip(RoundedCornerShape(7.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = collection.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${shown.size} titles",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CatalogFilterButton(activeCount = activeCount, onClick = { showFilters = true })
            }
        }

        if (showFilters) {
            val typeLabel = stringResource(R.string.filters_type)
            val genreLabel = stringResource(R.string.filters_genre)
            val languageLabel = stringResource(R.string.filters_language)
            val appLabel = stringResource(R.string.filters_app)
            val moviesLabel = stringResource(R.string.ui_movies)
            val showsLabel = stringResource(R.string.ui_tv_shows)
            val facets = buildList {
                if (collection.appOptions.size > 1) add(
                    FilterFacet(
                        "app", appLabel, collection.appOptions.map { FilterOption(it.id, it.label, it.iconUrl) }, appId,
                        onSelect = { appId = it },
                        hint = if (collection.hiddenAppCount > 0) stringResource(R.string.filters_apps_capped, collection.appOptions.size) else null
                    )
                )
                add(
                    FilterFacet(
                        "type", typeLabel,
                        listOf(FilterOption("MOVIE", moviesLabel), FilterOption("TV_SHOW", showsLabel)),
                        type?.name
                    ) { id -> type = id?.let { MediaType.valueOf(it) } }
                )
                add(
                    FilterFacet(
                        "genre", genreLabel,
                        CatalogFilterRules.genresIn(collection.items).take(20).map { FilterOption(it, it) },
                        genre
                    ) { genre = it }
                )
                add(
                    FilterFacet(
                        "rating", stringResource(R.string.filters_rating),
                        CatalogFilterRules.RATING_STEPS.map { FilterOption(it.toString(), stringResource(R.string.filters_rating_option, it.toString())) },
                        minRating?.toString()
                    ) { minRating = it?.toIntOrNull() }
                )
                add(
                    FilterFacet(
                        "language", languageLabel,
                        CatalogFilterRules.languagesIn(collection.items).map { FilterOption(it, RegionalDefaults.getLanguageLabel(it)) },
                        language
                    ) { language = it }
                )
            }
            CatalogFilterSheet(
                facets = facets,
                resultCount = shown.size,
                onReset = { type = null; genre = null; language = null; appId = null; minRating = null },
                onDismiss = { showFilters = false }
            )
        }

        if (shown.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.collection_no_match),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().testTag("home_collection_grid_list")
            ) {
                items(items = shown, key = { "coll_${collection.id}_${it.id}" }) { media ->
                    val resolved = trackedMediaById[media.id] ?: media
                    CompactMediaPosterCard(
                        media = resolved,
                        onClick = { onMediaClick(resolved) },
                        modifier = (if (media.id == shown.first().id) Modifier.startFocus() else Modifier).fillMaxWidth(),
                        testTagPrefix = "collection_card",
                        appLogoUrl = collection.badgeLogoById[media.id],
                        onToggleWatchlist = { onToggleWatchlist(resolved) }
                    )
                }
            }
        }
    }
}
