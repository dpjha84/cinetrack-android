package com.example.data.billing

import android.app.Activity
import android.content.Context
import com.example.data.model.PlanType
import kotlinx.coroutines.CoroutineScope

data class PlayBillingCatalogPrices(
    val monthlyLabel: String? = null,
    val annualLabel: String? = null,
    val lifetimeLabel: String? = null,
    /** Play's amounts in micros (1,000,000 = 1 unit) and ISO currency, for the annual saving; 0/blank when unknown. */
    val monthlyMicros: Long = 0L,
    val annualMicros: Long = 0L,
    val monthlyCurrency: String = "",
    val annualCurrency: String = ""
)

interface PlayBillingCallbacks {
    fun onConnectionChanged(connected: Boolean)
    fun onPricesUpdated(prices: PlayBillingCatalogPrices)
    fun onPlansUnlocked(planType: PlanType, statusMessage: String)
    /**
     * A purchase Play reported for the first time and that is now acknowledged (not a restore or a
     * renewal). [priceMicros] is what was charged at purchase time (0 for a free trial), -1 if unknown.
     */
    fun onNewPurchase(productId: String, orderId: String?, priceMicros: Long, currency: String, isFreeTrial: Boolean) {}
    fun onNoActivePurchasesOnRestore(currentPlanType: PlanType)
    fun onPlayPurchasesVerifiedEmpty(currentPlanType: PlanType)
    fun onStatusMessage(message: String)
}

interface PlayBillingGateway {
    fun connect()
    fun launchPurchaseFlow(activity: Activity, productId: String)
    fun restorePurchases(silent: Boolean, currentPlanType: PlanType)
    fun destroy()
}
