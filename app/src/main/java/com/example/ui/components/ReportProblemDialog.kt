package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.WpShapes
import com.example.util.ProblemReport
import kotlinx.coroutines.launch

/**
 * Collects a problem report inside the app. [send] returns whether it was saved;
 * [onEmail] is the fallback when it was not.
 */
@Composable
fun ReportProblemDialog(
    send: suspend (message: String, contact: String) -> Boolean,
    onSent: () -> Unit,
    onEmail: (message: String) -> Unit,
    onDismiss: () -> Unit
) {
    var message by rememberSaveable { mutableStateOf("") }
    var contact by rememberSaveable { mutableStateOf("") }
    var sending by rememberSaveable { mutableStateOf(false) }
    var failed by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!sending) onDismiss() },
        shape = WpShapes.large,
        title = { Text(stringResource(R.string.report_problem_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it.take(ProblemReport.MAX_MESSAGE) },
                    label = { Text(stringResource(R.string.report_problem_message_label)) },
                    minLines = 4,
                    maxLines = 8,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("input_report_message")
                )
                OutlinedTextField(
                    value = contact,
                    onValueChange = { contact = it.take(ProblemReport.MAX_CONTACT) },
                    label = { Text(stringResource(R.string.report_problem_contact_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth().testTag("input_report_contact")
                )
                Text(
                    text = stringResource(R.string.report_problem_included),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (failed) {
                    Text(
                        text = stringResource(R.string.report_problem_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    TextButton(onClick = { onEmail(message) }) {
                        Text(stringResource(R.string.report_problem_email_instead))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !sending && ProblemReport.canSend(message, contact),
                shape = WpShapes.medium,
                onClick = {
                    sending = true
                    failed = false
                    scope.launch {
                        val saved = send(message, contact)
                        sending = false
                        if (saved) onSent() else failed = true
                    }
                },
                modifier = Modifier.testTag("btn_send_report")
            ) {
                Text(
                    stringResource(
                        if (sending) R.string.report_problem_sending else R.string.report_problem_send
                    )
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !sending, onClick = onDismiss) {
                Text(stringResource(R.string.report_problem_cancel))
            }
        }
    )
}
