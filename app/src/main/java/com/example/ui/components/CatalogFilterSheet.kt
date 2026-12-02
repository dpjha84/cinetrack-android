package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R

data class FilterOption(val id: String, val label: String, val iconUrl: String? = null)

/** One filter criterion (type, genre, language, app, and later rating or year). */
data class FilterFacet(
    val id: String,
    val title: String,
    val options: List<FilterOption>,
    val selectedId: String?,
    val onSelect: (String?) -> Unit,
    val hint: String? = null
)

/** Filter button for a page header, with a count of active filters. */
@Composable
fun CatalogFilterButton(activeCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.testTag("catalog_filter_button")) {
        BadgedBox(badge = { if (activeCount > 0) Badge { Text(activeCount.toString()) } }) {
            Icon(Icons.Filled.Tune, contentDescription = stringResource(R.string.filters_title))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CatalogFilterSheet(
    facets: List<FilterFacet>,
    resultCount: Int,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag("catalog_filter_sheet")
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.filters_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (facets.any { it.selectedId != null }) {
                    TextButton(onClick = onReset, modifier = Modifier.testTag("catalog_filter_reset")) {
                        Text(stringResource(R.string.filters_reset), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                facets.filter { it.options.isNotEmpty() }.forEach { facet ->
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = facet.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!facet.hint.isNullOrBlank()) {
                            Text(
                                text = facet.hint,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = facet.selectedId == null,
                                onClick = { facet.onSelect(null) },
                                label = { Text(stringResource(R.string.filters_all)) },
                                modifier = Modifier.testTag("filter_${facet.id}_all")
                            )
                            facet.options.forEach { option ->
                                FilterChip(
                                    selected = facet.selectedId == option.id,
                                    onClick = { facet.onSelect(if (facet.selectedId == option.id) null else option.id) },
                                    label = { Text(option.label) },
                                    leadingIcon = option.iconUrl?.let { url ->
                                        {
                                            AsyncImage(
                                                model = url,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp).clip(RoundedCornerShape(5.dp))
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("filter_${facet.id}_${option.id}")
                                )
                            }
                        }
                    }
                }
            }
            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(top = 16.dp, bottom = 24.dp)
                    .testTag("catalog_filter_apply")
            ) {
                Text(stringResource(R.string.filters_show_titles, resultCount.toString()), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
