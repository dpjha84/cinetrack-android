package com.example.ui.components

import com.example.ui.util.arrowsLeaveField
import com.example.ui.util.focusRing
import com.example.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.SortOption

/** Library filter and sort, one button each, plus collection management. */
@Composable
fun LibraryToolbar(
    onMyAppsOnly: Boolean,
    onToggleMyApps: () -> Unit,
    sortOption: SortOption,
    onSelectSort: (SortOption) -> Unit,
    collections: List<String>,
    selectedCollection: String?,
    onSelectCollection: (String?) -> Unit,
    onRenameCollection: (String, String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var filterOpen by remember { mutableStateOf(false) }
    var sortOpen by remember { mutableStateOf(false) }
    var managing by remember { mutableStateOf(false) }

    val filterLabel = listOfNotNull(selectedCollection, "My apps".takeIf { onMyAppsOnly })
        .joinToString(" • ")
        .ifBlank { "Filter" }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f, fill = false)) {
            AssistChip(
                onClick = { filterOpen = true },
                label = { Text(filterLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("library_filter_button")
            )
            DropdownMenu(expanded = filterOpen, onDismissRequest = { filterOpen = false }, modifier = Modifier.focusRing()) {
                DropdownMenuItem(
                    text = { Text("My apps") },
                    trailingIcon = { if (onMyAppsOnly) Icon(Icons.Filled.Check, contentDescription = "Selected") },
                    onClick = {
                        filterOpen = false
                        onToggleMyApps()
                    },
                    modifier = Modifier.testTag("chip_on_my_apps")
                )
                if (collections.isNotEmpty()) {
                    HorizontalDivider()
                    (listOf<String?>(null) + collections).forEach { name ->
                        DropdownMenuItem(
                            text = { Text(name ?: "All lists") },
                            trailingIcon = {
                                if (name == selectedCollection) Icon(Icons.Filled.Check, contentDescription = "Selected")
                            },
                            onClick = {
                                filterOpen = false
                                onSelectCollection(name)
                            }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.ui_rename_or_delete_lists)) },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = {
                            filterOpen = false
                            managing = true
                        }
                    )
                }
            }
        }
        Box {
            AssistChip(
                onClick = { sortOpen = true },
                label = { Text(sortOption.label, maxLines = 1) },
                leadingIcon = {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort", modifier = Modifier.size(16.dp))
                },
                modifier = Modifier.testTag("library_sort_button")
            )
            DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }, modifier = Modifier.focusRing()) {
                SortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        trailingIcon = { if (option == sortOption) Icon(Icons.Filled.Check, contentDescription = "Selected") },
                        onClick = {
                            sortOpen = false
                            onSelectSort(option)
                        }
                    )
                }
            }
        }
    }

    if (managing) {
        ManageListsDialog(
            collections = collections,
            onRename = onRenameCollection,
            onDelete = onDeleteCollection,
            onDismiss = { managing = false }
        )
    }
}

@Composable
private fun ManageListsDialog(
    collections: List<String>,
    onRename: (String, String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var renaming by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }
    var newName by remember { mutableStateOf("") }
    val target = renaming
    val doomed = deleting

    when {
        target != null -> {
            val clean = newName.trim()
            val taken = collections.any { it != target && it.equals(clean, ignoreCase = true) }
            AlertDialog(
                onDismissRequest = { renaming = null },
                modifier = Modifier.focusRing(),
                title = { Text(stringResource(R.string.ui_rename_list)) },
                text = {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it.replace("/", "").take(60) },
                        singleLine = true,
                        modifier = Modifier.arrowsLeaveField(),
                        isError = taken,
                        supportingText = { if (taken) Text(stringResource(R.string.ui_a_list_with_this_name_already)) }
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = clean.isNotBlank() && clean != target && !taken,
                        onClick = {
                            onRename(target, clean)
                            renaming = null
                        }
                    ) { Text(stringResource(R.string.ui_rename), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                },
                dismissButton = { TextButton(onClick = { renaming = null }) { Text(stringResource(R.string.ui_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis) } }
            )
        }
        doomed != null -> AlertDialog(
            onDismissRequest = { deleting = null },
            modifier = Modifier.focusRing(),
            title = { Text(stringResource(R.string.ui_delete_2, doomed.toString())) },
            text = { Text(stringResource(R.string.ui_titles_in_this_list_stay_in)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(doomed)
                    deleting = null
                }) { Text(stringResource(R.string.ui_delete), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.ui_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis) } }
        )
        else -> AlertDialog(
            onDismissRequest = onDismiss,
            modifier = Modifier.focusRing(),
            title = { Text(stringResource(R.string.ui_your_lists)) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    collections.forEach { name ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(name, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            IconButton(onClick = {
                                newName = name
                                renaming = name
                            }) { Icon(Icons.Filled.Edit, contentDescription = "Rename $name") }
                            IconButton(onClick = { deleting = name }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete $name")
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ui_done), maxLines = 1, overflow = TextOverflow.Ellipsis) } }
        )
    }
}
