package com.example.ui.components

import com.example.ui.util.arrowsLeaveField
import com.example.ui.util.focusRing
import com.example.res.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.heightIn
import com.example.ui.theme.WpShapes
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import com.example.ui.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.WatchPilotColors

@Composable
fun WatchlistSelectDialog(
    currentWatchlist: String?,
    availableCollections: List<String>,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit
) {
    val presets = listOf("Must Watch", "Weekend Binge", "Masterpieces", "Comfort Movies", "Oscar Winners")
    val allOptions = (presets + availableCollections).distinct()

    var selected by remember { mutableStateOf(currentWatchlist) }
    var newCollectionName by remember { mutableStateOf("") }
    var isAddingNew by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = WpShapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .focusRing()
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("watchlist_select_dialog")
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.ui_add_to_collection),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                val selectColors = WatchPilotColors.current

                // Option: None / Remove from collection
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selected = null }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = selected == null,
                        onClick = { selected = null },
                        colors = RadioButtonDefaults.colors(selectedColor = selectColors.goldAccent)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(Res.string.ui_none_default_watchlist))
                }

                allOptions.forEach { collection ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = collection }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected == collection,
                            onClick = { selected = collection },
                            colors = RadioButtonDefaults.colors(selectedColor = selectColors.goldAccent)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.Bookmark,
                            contentDescription = null,
                            tint = selectColors.goldAccent,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(collection, fontWeight = FontWeight.Medium)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (isAddingNew) {
                    OutlinedTextField(
                        value = newCollectionName,
                        onValueChange = { newCollectionName = it },
                        label = { Text(stringResource(Res.string.ui_new_collection_name)) },
                        singleLine = true,
                        modifier = Modifier.arrowsLeaveField().fillMaxWidth()
                    )
                } else {
                    TextButton(
                        onClick = { isAddingNew = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(Res.string.ui_create_new_collection), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(Res.string.ui_cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (isAddingNew && newCollectionName.isNotBlank()) {
                                onSelect(newCollectionName.trim())
                            } else {
                                onSelect(selected)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = WatchPilotColors.current.goldSolidBg,
                            contentColor = WatchPilotColors.current.onGoldSolid
                        ),
                        shape = WpShapes.medium,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(Res.string.ui_save), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
