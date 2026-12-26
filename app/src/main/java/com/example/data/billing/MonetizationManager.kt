package com.example.data.billing

import android.app.Activity
import android.content.Context
import com.example.BuildConfig
import com.example.data.model.MonetizationState
import com.example.data.model.PlanType
import com.example.data.model.ProFeatureQuotaType
import com.example.util.AnalyticsTracker
import com.example.util.BillingPeriods
import com.example.util.OttMoneySaverCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MonetizationManager(
    context: Context,
    private val scope: CoroutineScope,
    private val onSyncEntitlementToCloud: (suspend (MonetizationState) -> Unit)? = null
) {

    companion object {
        private const val PREFS_NAME = "watchpilot_monetization_prefs"

        const val SKU_PRO_MONTHLY = "pro_monthly"
        const val SKU_PRO_ANNUAL = "pro_annual"
        const val SKU_PRO_LIFETIME = "pro_lifetime"

        private const val KEY_IS_PRO = "is_pro"
        private const val KEY_PLAN_TYPE = "plan_type"
        private const val KEY_MATCH_ROOMS_HOSTED = "match_rooms_hosted"
        private const val KEY_QUOTA_YEAR_MONTH = "quota_year_month"
        private const val KEY_REWARDED_CREDITS = "rewarded_trial_credits"
        private const val KEY_REWARDED_TODAY = "rewarded_ads_today"
        private const val KEY_REWARDED_DAY_KEY = "rewarded_last_day_key"
        private const val KEY_REWARDED_MONTH = "rewarded_ads_month"
        private const val KEY_REWARDED_MONTH_KEY = "rewarded_month_key"
        private const val KEY_SUBSCRIBED_PROVIDERS = "subscribed_providers"
        private const val KEY_CUSTOM_PRICES = "custom_monthly_prices"
        private const val KEY_ANNUAL_BILLING = "annual_billing_keys"
        private const val KEY_BILLING_MONTHS = "billing_months_by_key"
        private const val KEY_STREAM_ON_MY_APPS = "stream_on_my_apps_only"
        private const val KEY_PRO_ALERTS_ENABLED = "pro_alerts_enabled"
        private const val KEY_RENEWAL_DAYS = "renewal_days_by_key"
        private const val KEY_PLANNER_HOURS = "planner_weekly_hours"

        internal fun encodeRenewalDays(days: Map<String, Int>): String =
            days.filterValues { it in 1..31 }.entries.joinToString(";") { "${it.key}=${it.value}" }

        internal fun decodeRenewalDays(encoded: String): Map<String, Int> =
            encoded.split(";").mapNotNull { entry ->
                val day = entry.substringAfterLast('=', "").toIntOrNull()?.takeIf { it in 1..31 }
                day?.let { entry.substringBeforeLast('=') to it }
            }.toMap()

        /**
         * Until 5.9 these alerts were off by default, and that "off" was saved with every other change.
         * Turns it on, once, for someone who never used them. True when a choice was already saved here,
         * so this phone was updated rather than new.
         */
        fun turnOnAlertsByDefault(context: Context, everUsed: Boolean): Boolean {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (!prefs.contains(KEY_PRO_ALERTS_ENABLED)) return false
            if (!everUsed) prefs.edit().putBoolean(KEY_PRO_ALERTS_ENABLED, true).apply()
            return true
        }

        /** Cached entitlement, readable without a ViewModel. */
        fun isProCached(context: Context): Boolean = ProAccess.FREE_FOR_EVERYONE ||
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_IS_PRO, false)

        /** The streaming apps the person picked (canonical names), Pro or not. For background work. */
        fun subscribedProviders(context: Context): Set<String> =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SUBSCRIBED_PROVIDERS, "").orEmpty()
                .split(",")
                .map { OttMoneySaverCalculator.canonicalizeProvider(it) }
                .filter { it.isNotBlank() }
                .toSet()

        /**
         * The user's apps when streaming alerts are on, else null. Readable without a ViewModel.
         * Follows [ProAccess] like the app does: while Pro is free for everyone, the stored
         * entitlement (set only by a purchase) must not keep the daily check from running.
         */
        fun alertProviders(context: Context): Set<String>? {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val active = ProAccess.alertsActive(
                storedIsPro = prefs.getBoolean(KEY_IS_PRO, false),
                alertsEnabled = prefs.getBoolean(KEY_PRO_ALERTS_ENABLED, true)
            )
            if (!active) return null
            return prefs.getString(KEY_SUBSCRIBED_PROVIDERS, "").orEmpty()
                .split(",")
                .map { OttMoneySaverCalculator.canonicalizeProvider(it) }
                .filter { it.isNotBlank() }
                .toSet()
        }
    }

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(loadPersistedState())
    /** What the app shows. [_state] keeps the real entitlement, which is what gets saved; see [ProAccess]. */
    val state: StateFlow<MonetizationState> = _state
        .map { ProAccess.effective(it) }
        .stateIn(scope, SharingStarted.Eagerly, ProAccess.effective(_state.value))

    private val billingGateway: PlayBillingGateway = EditionBillingProvider.createGateway(
        context = appContext,
        scope = scope,
        callbacks = object : PlayBillingCallbacks {
            override fun onConnectionChanged(connected: Boolean) {
                _state.update { it.copy(isPlayBillingConnected = connected) }
            }

            override fun onPricesUpdated(prices: PlayBillingCatalogPrices) {
                _state.update { curr ->
                    curr.copy(
                        monthlyPriceLabel = prices.monthlyLabel ?: curr.monthlyPriceLabel,
                        annualPriceLabel = prices.annualLabel ?: curr.annualPriceLabel,
                        lifetimePriceLabel = prices.lifetimeLabel ?: curr.lifetimePriceLabel,
                        // Amounts move with their labels, so a label and its amount always match.
                        monthlyPriceMicros = if (prices.monthlyLabel != null) prices.monthlyMicros else curr.monthlyPriceMicros,
                        monthlyPriceCurrency = if (prices.monthlyLabel != null) prices.monthlyCurrency else curr.monthlyPriceCurrency,
                        annualPriceMicros = if (prices.annualLabel != null) prices.annualMicros else curr.annualPriceMicros,
                        annualPriceCurrency = if (prices.annualLabel != null) prices.annualCurrency else curr.annualPriceCurrency
                    )
                }
            }

            override fun onPlansUnlocked(planType: PlanType, statusMessage: String) {
                updateAndPersist { curr ->
                    curr.copy(
                        isPro = true,
                        planType = planType,
                        billingStatusMessage = statusMessage
                    )
                }
            }

            override fun onNewPurchase(
                productId: String,
                orderId: String?,
                priceMicros: Long,
                currency: String,
                isFreeTrial: Boolean
            ) {
                // Logged here rather than in onPlansUnlocked, which also runs on every restore at launch.
                AnalyticsTracker.logPurchase(productId, orderId, priceMicros, currency, isFreeTrial)
                resolveHighestTierPlan(listOf(listOf(productId)))?.let { AnalyticsTracker.logProUnlocked(it.name, isRealPlayBilling = true) }
            }

            override fun onNoActivePurchasesOnRestore(currentPlanType: PlanType) {
                _state.update { curr ->
                    if (curr.planType == PlanType.PRO_SANDBOX && BuildConfig.DEBUG) {
                        curr.copy(billingStatusMessage = "Sandbox Preview Pro is currently active.")
                    } else {
                        curr.copy(billingStatusMessage = "No active Google Play purchases found on this Google account.")
                    }
                }
            }

            override fun onPlayPurchasesVerifiedEmpty(currentPlanType: PlanType) {
                val curr = _state.value
                if (shouldRevokePlayEntitlementOnEmptyQuery(curr, BuildConfig.DEBUG)) {
                    updateAndPersist { state ->
                        state.copy(
                            isPro = false,
                            planType = PlanType.FREE,
                            proAlertsEnabled = state.proAlertsEnabled && ProAccess.FREE_FOR_EVERYONE
                        )
                    }
                }
            }

            override fun onStatusMessage(message: String) {
                _state.update { it.copy(billingStatusMessage = message) }
            }
        }
    )

    init {
        connectToGooglePlayBilling()
    }

    fun refreshQuotasIfRolledOver() {
        val current = _state.value
        val normalized = MonetizationQuotaPolicy.normalizeForDate(current)
        if (normalized != current) {
            updateAndPersist(syncCloud = false) { normalized }
        }
    }

    fun connectToGooglePlayBilling() {
        billingGateway.connect()
    }

    fun launchPurchaseFlow(activity: Activity, productId: String) {
        billingGateway.launchPurchaseFlow(activity, productId)
    }

    fun restorePurchases() {
        billingGateway.restorePurchases(
            silent = false,
            currentPlanType = _state.value.planType
        )
    }

    fun activateSandboxPro(plan: PlanType = PlanType.PRO_SANDBOX) {
        if (!BuildConfig.DEBUG) return
        updateAndPersist { curr ->
            curr.copy(
                isPro = true,
                planType = plan,
                billingStatusMessage = "WatchPilot Pro (Sandbox Preview) activated — Ads removed & all Pro features unlocked!"
            )
        }
    }

    fun destroy() {
        billingGateway.destroy()
    }

    fun deactivateSandboxPro() {
        updateAndPersist { curr ->
            curr.copy(
                isPro = false,
                planType = PlanType.FREE,
                proAlertsEnabled = false,
                billingStatusMessage = "Switched back to WatchPilot Free tier."
            )
        }
    }

    fun clearBillingMessage() {
        _state.update { it.copy(billingStatusMessage = null) }
    }

    fun grantRewardedTrialPass(): Boolean {
        val before = MonetizationQuotaPolicy.normalizeForDate(_state.value)
        if (!before.canWatchRewardedTrialAd) return false
        updateAndPersist(syncCloud = false) { curr ->
            MonetizationQuotaPolicy.recordRewardedAdEarned(curr).copy(
                billingStatusMessage = "1 Pro Trial Pass unlocked! Ready for your next AI session or Match Room."
            )
        }
        return true
    }

    /** Uses up one hosted room before the room is created; pass the result to [refundMatchRoomHost] on failure. */
    fun recordMatchRoomHosted(): MatchRoomHostCharge {
        val charge = MonetizationQuotaPolicy.matchRoomHostCharge(ProAccess.effective(_state.value))
        val monthKey = MonetizationQuotaPolicy.currentMonthKey()
        if (charge == QuotaCharge.NONE) return MatchRoomHostCharge(charge, monthKey)
        updateAndPersist(syncCloud = false) { curr ->
            MonetizationQuotaPolicy.consumeFeatureUse(curr, ProFeatureQuotaType.MATCH_ROOM_HOST)
        }
        return MatchRoomHostCharge(charge, monthKey)
    }

    fun refundMatchRoomHost(charge: MatchRoomHostCharge) {
        if (charge.charge == QuotaCharge.NONE) return
        updateAndPersist(syncCloud = false) { curr ->
            MonetizationQuotaPolicy.refundMatchRoomHost(curr, charge.charge, charge.monthKey)
        }
    }

    fun toggleSubscribedProvider(providerName: String) {
        val canonical = OttMoneySaverCalculator.canonicalizeProvider(providerName)
        if (canonical.isBlank()) return
        updateAndPersist { curr ->
            val updatedSet = curr.subscribedProviders.toMutableSet()
            if (canonical in updatedSet) updatedSet.remove(canonical) else updatedSet.add(canonical)
            curr.copy(
                subscribedProviders = updatedSet,
                streamOnMyAppsOnly = if (updatedSet.isEmpty()) false else curr.streamOnMyAppsOnly
            )
        }
    }

    /** Stored on this device only. A null price goes back to the built-in estimate. */
    fun setSubscriptionPrice(
        regionCode: String,
        providerName: String,
        price: Float?,
        billingMonths: Int = BillingPeriods.MONTHLY
    ) {
        val key = OttMoneySaverCalculator.priceKey(regionCode, providerName)
        val months = BillingPeriods.normalize(billingMonths)
        updateAndPersist(syncCloud = false) { curr ->
            // Everything downstream works in monthly amounts, so a 3, 6 or 12 month price is stored per month.
            val prices = if (price == null) curr.customMonthlyPrices - key
            else curr.customMonthlyPrices + (key to BillingPeriods.toMonthly(price, months))
            val periods = if (price != null && months != BillingPeriods.MONTHLY) curr.billingMonths + (key to months)
            else curr.billingMonths - key
            curr.copy(customMonthlyPrices = prices, billingMonths = periods)
        }
    }

    /** Renewal day of the month for a monthly app (1–31), or null to forget it. Stored on this device only. */
    fun setRenewalDay(regionCode: String, providerName: String, day: Int?) {
        val key = OttMoneySaverCalculator.priceKey(regionCode, providerName)
        updateAndPersist(syncCloud = false) { curr ->
            curr.copy(
                renewalDays = if (day == null || day !in 1..31) curr.renewalDays - key else curr.renewalDays + (key to day)
            )
        }
    }

    fun setPlannerWeeklyHours(hours: Int) {
        updateAndPersist(syncCloud = false) { curr -> curr.copy(plannerWeeklyHours = hours.coerceIn(0, 30)) }
    }

    fun setStreamOnMyAppsOnly(enabled: Boolean) {
        updateAndPersist { curr ->
            curr.copy(streamOnMyAppsOnly = enabled && curr.subscribedProviders.isNotEmpty())
        }
    }

    fun setProAlertsEnabled(enabled: Boolean) {
        updateAndPersist { curr ->
            curr.copy(proAlertsEnabled = ProAccess.effective(curr).isPro && enabled)
        }
    }

    /**
     * Cloud data is client-writable, so it only restores preferences. Pro comes from Google Play,
     * which returns this account's purchases on any device.
     */
    fun mergeCloudPreferences(cloudProvidersCsv: String, cloudStreamOnMyAppsOnly: Boolean) {
        val cloudProviders = cloudProvidersCsv.split(",")
            .map { OttMoneySaverCalculator.canonicalizeProvider(it) }
            .filter { it.isNotBlank() }
            .toSet()

        updateAndPersist(syncCloud = false) { curr ->
            val mergedProviders = curr.subscribedProviders + cloudProviders
            curr.copy(
                subscribedProviders = mergedProviders,
                streamOnMyAppsOnly = curr.streamOnMyAppsOnly || (cloudStreamOnMyAppsOnly && mergedProviders.isNotEmpty())
            )
        }
    }

    fun resetOnSignOut() {
        prefs.edit().clear().commit()
        com.example.util.RenewalReminderWorker.clear(appContext)
        _state.value = MonetizationQuotaPolicy.normalizeForDate(
            MonetizationState(proAlertsEnabled = ProAccess.FREE_FOR_EVERYONE)
        )
        // Purchases belong to the Google Play account, so read them (and store prices) again.
        connectToGooglePlayBilling()
    }

    private fun updateAndPersist(
        syncCloud: Boolean = true,
        transform: (MonetizationState) -> MonetizationState
    ) {
        val updated = transform(_state.value)
        _state.value = updated
        prefs.edit()
            .putBoolean(KEY_IS_PRO, updated.isPro)
            .putString(KEY_PLAN_TYPE, updated.planType.name)
            .putInt(KEY_MATCH_ROOMS_HOSTED, updated.matchRoomsHosted)
            .putString(KEY_QUOTA_YEAR_MONTH, updated.quotaYearMonth)
            .putInt(KEY_REWARDED_CREDITS, updated.rewardedTrialCredits)
            .putInt(KEY_REWARDED_TODAY, updated.rewardedAdsWatchedToday)
            .putString(KEY_REWARDED_DAY_KEY, updated.rewardedLastDayKey)
            .putInt(KEY_REWARDED_MONTH, updated.rewardedAdsWatchedThisMonth)
            .putString(KEY_REWARDED_MONTH_KEY, updated.rewardedMonthKey)
            .putString(KEY_SUBSCRIBED_PROVIDERS, updated.subscribedProviders.joinToString(","))
            .putString(KEY_CUSTOM_PRICES, OttMoneySaverCalculator.encodeCustomPrices(updated.customMonthlyPrices))
            .putString(KEY_BILLING_MONTHS, BillingPeriods.encode(updated.billingMonths))
            // Kept for an app downgraded to 5.5, which only knows yearly.
            .putString(KEY_ANNUAL_BILLING, updated.billingMonths.filterValues { it == 12 }.keys.joinToString(";"))
            .putBoolean(KEY_STREAM_ON_MY_APPS, updated.streamOnMyAppsOnly)
            .putBoolean(KEY_PRO_ALERTS_ENABLED, updated.proAlertsEnabled)
            .putString(KEY_RENEWAL_DAYS, encodeRenewalDays(updated.renewalDays))
            .putInt(KEY_PLANNER_HOURS, updated.plannerWeeklyHours)
            .apply()

        if (syncCloud && onSyncEntitlementToCloud != null) {
            scope.launch(Dispatchers.IO) {
                onSyncEntitlementToCloud.invoke(updated)
            }
        }
    }

    private fun loadPersistedState(): MonetizationState {
        val isPro = prefs.getBoolean(KEY_IS_PRO, false)
        val planStr = prefs.getString(KEY_PLAN_TYPE, PlanType.FREE.name) ?: PlanType.FREE.name
        val planType = runCatching { PlanType.valueOf(planStr) }.getOrDefault(PlanType.FREE)
        val providersCsv = prefs.getString(KEY_SUBSCRIBED_PROVIDERS, "").orEmpty()
        val providers = providersCsv.split(",")
            .map { OttMoneySaverCalculator.canonicalizeProvider(it) }
            .filter { it.isNotBlank() }
            .toSet()

        val effectivePlanType = when {
            !isPro -> PlanType.FREE
            planType == PlanType.PRO_SANDBOX && !BuildConfig.DEBUG -> PlanType.FREE
            planType == PlanType.FREE -> if (BuildConfig.DEBUG) PlanType.PRO_SANDBOX else PlanType.FREE
            else -> planType
        }
        val effectiveIsPro = isPro && effectivePlanType != PlanType.FREE

        val raw = MonetizationState(
            isPro = effectiveIsPro,
            planType = effectivePlanType,
            matchRoomsHosted = prefs.getInt(KEY_MATCH_ROOMS_HOSTED, 0),
            quotaYearMonth = prefs.getString(KEY_QUOTA_YEAR_MONTH, "").orEmpty(),
            rewardedTrialCredits = prefs.getInt(KEY_REWARDED_CREDITS, 0),
            rewardedAdsWatchedToday = prefs.getInt(KEY_REWARDED_TODAY, 0),
            rewardedLastDayKey = prefs.getString(KEY_REWARDED_DAY_KEY, "").orEmpty(),
            rewardedAdsWatchedThisMonth = prefs.getInt(KEY_REWARDED_MONTH, 0),
            rewardedMonthKey = prefs.getString(KEY_REWARDED_MONTH_KEY, "").orEmpty(),
            subscribedProviders = providers,
            customMonthlyPrices = OttMoneySaverCalculator.decodeCustomPrices(
                prefs.getString(KEY_CUSTOM_PRICES, "").orEmpty()
            ),
            billingMonths = if (prefs.contains(KEY_BILLING_MONTHS)) {
                BillingPeriods.decode(prefs.getString(KEY_BILLING_MONTHS, "").orEmpty())
            } else {
                // Before 5.6 only yearly existed.
                BillingPeriods.fromLegacyAnnualKeys(
                    prefs.getString(KEY_ANNUAL_BILLING, "").orEmpty().split(";").filter { it.isNotBlank() }.toSet()
                )
            },
            streamOnMyAppsOnly = prefs.getBoolean(KEY_STREAM_ON_MY_APPS, false) && providers.isNotEmpty(),
            proAlertsEnabled = (effectiveIsPro || ProAccess.FREE_FOR_EVERYONE) && prefs.getBoolean(KEY_PRO_ALERTS_ENABLED, true),
            renewalDays = decodeRenewalDays(prefs.getString(KEY_RENEWAL_DAYS, "").orEmpty()),
            plannerWeeklyHours = prefs.getInt(KEY_PLANNER_HOURS, 0).coerceIn(0, 30)
        )
        return MonetizationQuotaPolicy.normalizeForDate(raw)
    }
}

internal fun shouldRevokePlayEntitlementOnEmptyQuery(
    state: MonetizationState,
    isDebugBuild: Boolean
): Boolean {
    if (!state.isPro) return false
    if (isDebugBuild && state.planType == PlanType.PRO_SANDBOX) return false
    return true
}

data class MatchRoomHostCharge(val charge: QuotaCharge, val monthKey: String)
