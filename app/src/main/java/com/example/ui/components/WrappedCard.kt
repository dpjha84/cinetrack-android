package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes

/** The year-in-review card. [onDismiss] adds a close button. */
@Composable
fun WrappedCard(
    year: Int,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    val colors = WatchPilotColors.current
    Card(
        shape = WpShapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.goldChipContainer),
        border = BorderStroke(1.dp, colors.goldChipBorder),
        modifier = modifier.fillMaxWidth().testTag("card_wrapped")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CardGiftcard,
                    contentDescription = null,
                    tint = colors.goldAccent,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(R.string.wrapped_card_title, year.toString()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (onDismiss != null) {
                    IconButton(onClick = onDismiss, modifier = Modifier.testTag("btn_dismiss_wrapped")) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.wrapped_card_dismiss),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.wrapped_card_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onShare,
                shape = WpShapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.goldSolidBg,
                    contentColor = colors.onGoldSolid
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_share_wrapped")
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Text(
                    text = stringResource(R.string.wrapped_card_share),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }
    }
}
