package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.util.SetupChecklist
import com.example.util.SetupChecklist.Step

object FinishSetupCardPrefs {
    private const val PREFS = "watchpilot_finish_setup"
    private const val KEY = "dismissed_at"
    private const val KEY_COUNT = "dismiss_count"

    fun dismissedAt(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY, 0L)

    fun dismissCount(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_COUNT, 0)

    /** Records a "Not now" and returns the new count. */
    fun dismiss(context: Context, now: Long = System.currentTimeMillis()): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val legacy = if (prefs.getLong(KEY, 0L) > 0L) 1 else 0
        val count = maxOf(prefs.getInt(KEY_COUNT, 0), legacy) + 1
        prefs.edit().putLong(KEY, now).putInt(KEY_COUNT, count).apply()
        return count
    }
}

/**
 * One card for everything skipped in onboarding: lists only the missing steps, each opening the
 * place to fill it in. Hidden once all are done; "Not now" hides it for 2 days, then 7, then for good.
 */
@Composable
fun FinishSetupCard(
    progress: SetupChecklist.Progress,
    titlesAdded: Int,
    onStep: (Step) -> Unit,
    /** "Not now" on Home; null hides it (in the action center the card is not snoozed). */
    onDismiss: (() -> Unit)?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("card_finish_setup")
    ) {
        Column(
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.finish_setup_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            // Everyone sees the same steps and progress.
            if (progress.total > 1) {
                Text(stringResource(R.string.finish_setup_progress, progress.done, progress.total), style = MaterialTheme.typography.bodySmall)
                LinearProgressIndicator(progress = { progress.done / progress.total.toFloat() }, modifier = Modifier.fillMaxWidth())
            }
            progress.missing.forEach { step ->
                val (icon, label, why) = when (step) {
                    Step.APPS -> Triple(Icons.Filled.LiveTv, stringResource(R.string.finish_setup_apps), stringResource(R.string.finish_setup_apps_why))
                    Step.TASTE -> Triple(Icons.Filled.Favorite, stringResource(R.string.finish_setup_taste), stringResource(R.string.finish_setup_taste_why))
                    Step.TITLES -> Triple(Icons.Filled.PlaylistAdd, stringResource(R.string.finish_setup_titles), stringResource(R.string.finish_setup_titles_why, titlesAdded))
                    Step.SIGN_IN -> Triple(Icons.Filled.CloudUpload, stringResource(R.string.finish_setup_signin, titlesAdded), stringResource(R.string.finish_setup_signin_why))
                }
                SetupRow(icon, label, why, Modifier.testTag("finish_setup_${step.name.lowercase()}")) { onStep(step) }
            }
            if (onDismiss != null) TextButton(onClick = onDismiss) { Text(stringResource(R.string.finish_setup_dismiss)) }
            else Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SetupRow(icon: ImageVector, label: String, why: String, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
