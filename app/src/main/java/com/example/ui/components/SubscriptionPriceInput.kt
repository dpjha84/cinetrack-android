package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.util.OttMoneySaverCalculator

/**
 * What the person pays for one streaming app: an amount plus Monthly or Annual.
 * [onValueChange] gets the amount as typed (null while empty or invalid) and whether it is yearly.
 */
@Composable
fun SubscriptionPriceInput(
    key: String,
    currencySymbol: String,
    savedMonthly: Float?,
    savedAnnual: Boolean,
    onValueChange: (amount: Float?, annual: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var annual by remember(key) { mutableStateOf(savedAnnual) }
    var text by remember(key) {
        mutableStateOf(
            savedMonthly?.let { m ->
                val shown = if (savedAnnual) m * 12f else m
                (if (shown % 1f == 0f) shown.toInt().toString() else String.format("%.2f", shown))
            }.orEmpty()
        )
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                onValueChange(OttMoneySaverCalculator.parsePriceInput(it), annual)
            },
            label = { Text(if (annual) "Yearly price ($currencySymbol)" else "Monthly price ($currencySymbol)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = !annual,
                onClick = { annual = false; onValueChange(OttMoneySaverCalculator.parsePriceInput(text), false) },
                label = { Text("Monthly", style = MaterialTheme.typography.bodySmall) }
            )
            FilterChip(
                selected = annual,
                onClick = { annual = true; onValueChange(OttMoneySaverCalculator.parsePriceInput(text), true) },
                label = { Text("Annual", style = MaterialTheme.typography.bodySmall) }
            )
        }
    }
}
