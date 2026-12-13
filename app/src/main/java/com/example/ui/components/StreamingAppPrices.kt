package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.MonetizationState
import com.example.ui.theme.WatchPilotColors
import com.example.ui.theme.WpShapes
import com.example.util.BillingPeriods
import com.example.util.OttMoneySaverCalculator

/**
 * Shared by onboarding and Money saver so both show and edit what someone pays the same way:
 * one compact row per app, and one editor with Monthly / 3 months / 6 months / Yearly.
 */

/** What one app costs this person, ready to show. */
internal data class AppPrice(
    val canonicalName: String,
    val displayName: String,
    /** The monthly amount used for sums: the user's own, or the built-in estimate. */
    val monthly: Float,
    /** The user's own monthly amount, or null when only the estimate is known. */
    val customMonthly: Float?,
    val billingMonths: Int
)

internal fun appPrice(state: MonetizationState, regionCode: String, canonicalName: String): AppPrice {
    val key = OttMoneySaverCalculator.priceKey(regionCode, canonicalName)
    val custom = state.customMonthlyPrices[key]
    val service = OttMoneySaverCalculator.servicesForRegion(regionCode).firstOrNull { it.canonicalName == canonicalName }
    val estimate = service?.let { OttMoneySaverCalculator.monthlyPriceForRegion(it, regionCode) } ?: 0f
    return AppPrice(
        canonicalName = canonicalName,
        displayName = OttMoneySaverCalculator.displayProviderNameForRegion(canonicalName, regionCode),
        monthly = custom ?: estimate,
        customMonthly = custom,
        billingMonths = if (custom != null) BillingPeriods.normalize(state.billingMonths[key]) else BillingPeriods.MONTHLY
    )
}

/**
 * "₹1,499 every 3 months · ₹500/mo", "₹299/mo", or "About ₹299/mo · tap to set yours" for an
 * estimate. Empty when nothing is known.
 */
internal fun priceLine(price: AppPrice, regionCode: String): String {
    fun money(v: Float) = OttMoneySaverCalculator.formatAmount(v, regionCode, forceWholeUnits = true)
    val custom = price.customMonthly
    return when {
        custom != null && price.billingMonths != BillingPeriods.MONTHLY ->
            "${money(BillingPeriods.fromMonthly(custom, price.billingMonths))}${BillingPeriods.perSuffix(price.billingMonths)} · ${money(custom)}/mo"
        custom != null -> "${money(custom)}/mo"
        price.monthly > 0f -> "About ${money(price.monthly)}/mo · tap to set yours"
        else -> "Tap to add what you pay"
    }
}

/** One app: logo, name, what it costs, and an optional [trailing] slot (Money saver advice). */
@Composable
internal fun AppPriceRow(
    price: AppPrice,
    regionCode: String,
    logoUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("price_row_${price.canonicalName}")
    ) {
        ProviderLogo(name = price.displayName, logoUrl = logoUrl, size = 40.dp)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = price.displayName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = priceLine(price, regionCode),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(8.dp))
            trailing()
        }
        Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** The apps someone pays for, as one grouped card of [AppPriceRow]s. */
@Composable
internal fun AppPriceList(
    prices: List<AppPrice>,
    regionCode: String,
    logos: Map<String, String>,
    onEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    below: @Composable ((AppPrice) -> Unit)? = null,
    trailing: @Composable ((AppPrice) -> Unit)? = null
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        shape = WpShapes.medium,
        modifier = modifier.fillMaxWidth()
    ) {
        prices.forEachIndexed { index, price ->
            if (index > 0) {
                HorizontalDivider(
                    color = WatchPilotColors.current.neutralChipBorder.copy(alpha = 0.35f),
                    modifier = Modifier.padding(start = 64.dp)
                )
            }
            AppPriceRow(
                price = price,
                regionCode = regionCode,
                logoUrl = logos[price.canonicalName],
                onClick = { onEdit(price.canonicalName) },
                trailing = trailing?.let { t -> { t(price) } }
            )
            below?.invoke(price)
        }
    }
}

/**
 * Edit what one app costs. The amount is typed for the chosen period; [onSave] gets that amount
 * and the period in months. [onUseEstimate] is offered only when the user has their own price.
 * When [onSaveRenewalDay] is set, monthly plans also ask which day of the month they renew, which
 * Streaming Autopilot uses for its "cancel before it renews" reminder.
 */
@Composable
internal fun AppPriceEditorDialog(
    price: AppPrice,
    regionCode: String,
    onSave: (amount: Float, months: Int) -> Unit,
    onUseEstimate: () -> Unit,
    onDismiss: () -> Unit,
    renewalDay: Int? = null,
    onSaveRenewalDay: ((Int?) -> Unit)? = null
) {
    val colors = WatchPilotColors.current
    val symbol = OttMoneySaverCalculator.currencySpecForRegion(regionCode).symbol.toString()
    var months by remember(price.canonicalName) { mutableStateOf(price.billingMonths) }
    var text by remember(price.canonicalName) {
        mutableStateOf(
            price.customMonthly?.let { m ->
                val shown = BillingPeriods.fromMonthly(m, price.billingMonths)
                if (shown % 1f == 0f) shown.toInt().toString() else String.format(java.util.Locale.US, "%.2f", shown)
            }.orEmpty()
        )
    }
    val amount = OttMoneySaverCalculator.parsePriceInput(text)
    var dayText by remember(price.canonicalName) { mutableStateOf(renewalDay?.toString().orEmpty()) }
    val day = dayText.trim().toIntOrNull()?.takeIf { it in 1..31 }
    val dayValid = dayText.isBlank() || day != null
    val askDay = onSaveRenewalDay != null && months == BillingPeriods.MONTHLY

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text(price.displayName, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "How often do you pay?",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    BillingPeriods.OPTIONS.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = months == option,
                            onClick = { months = option },
                            shape = SegmentedButtonDefaults.itemShape(index, BillingPeriods.OPTIONS.size),
                            colors = SegmentedButtonDefaults.colors(
                                // Dark: slate with gold text (a gold tint turns brown on dark). Light: gold tint.
                                activeContainerColor = if (colors.isDark) MaterialTheme.colorScheme.surfaceContainerHigh else colors.goldChipContainer,
                                activeContentColor = if (colors.isDark) colors.goldAccent else MaterialTheme.colorScheme.onSurface,
                                activeBorderColor = colors.goldChipBorder,
                                inactiveContainerColor = MaterialTheme.colorScheme.surface,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                inactiveBorderColor = colors.neutralChipBorder
                            ),
                            icon = {},
                            label = {
                                Text(
                                    text = when (option) { 1 -> "1 mo"; 12 -> "1 yr"; else -> "$option mo" },
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("billing_${option}m")
                        )
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = {
                        Text(
                            when (months) {
                                1 -> "Price per month ($symbol)"
                                12 -> "Price per year ($symbol)"
                                else -> "Price for $months months ($symbol)"
                            }
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("price_amount")
                )
                val helper = when {
                    amount != null && amount > 0f && months != BillingPeriods.MONTHLY ->
                        "That's ${OttMoneySaverCalculator.formatAmount(BillingPeriods.toMonthly(amount, months), regionCode, forceWholeUnits = true)} a month."
                    price.customMonthly == null && price.monthly > 0f ->
                        "Our estimate is ${OttMoneySaverCalculator.formatAmount(price.monthly, regionCode, forceWholeUnits = true)} a month."
                    else -> "Stays on this phone."
                }
                Text(helper, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (askDay) {
                    OutlinedTextField(
                        value = dayText,
                        onValueChange = { v -> dayText = v.filter { it.isDigit() }.take(2) },
                        label = { Text("Renews on day (1-31, optional)") },
                        isError = !dayValid,
                        supportingText = {
                            Text(if (dayValid) "Autopilot reminds you before it renews if you don't need it." else "Enter a day from 1 to 31.")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("price_renewal_day")
                    )
                }
                // Kept in the body: a third dialog button does not fit beside Cancel and Save.
                if (price.customMonthly != null && price.monthly > 0f) {
                    TextButton(
                        onClick = onUseEstimate,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                        modifier = Modifier.testTag("price_use_estimate")
                    ) {
                        Text("Use our estimate instead", color = colors.goldAccent, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = amount != null && (!askDay || dayValid),
                onClick = {
                    amount?.let {
                        if (onSaveRenewalDay != null) onSaveRenewalDay(if (months == BillingPeriods.MONTHLY) day else null)
                        onSave(it, months)
                    }
                },
                modifier = Modifier.testTag("price_save")
            ) { Text("Save", fontWeight = FontWeight.SemiBold, color = colors.goldAccent) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    )
}
