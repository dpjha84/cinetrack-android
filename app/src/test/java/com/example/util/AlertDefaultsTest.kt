package com.example.util

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.billing.MonetizationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every reminder is on by default since 5.9, except for someone who switched it off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class AlertDefaultsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    private val seasonAlertsOn get() = MonetizationManager.alertProviders(context) != null

    @Before
    fun clean() = listOf(MONEY, "watchpilot_alerts_prefs", "watchpilot_alert_sync", "watchpilot_weekly_summary", "watchpilot_tonight_nudge")
        .forEach { prefs(it).edit().clear().commit() }

    @Test
    fun aNewPhoneHasEveryReminderOn() {
        AlertChoices.turnOnByDefaultOnce(context)
        assertTrue(TonightNudgeWorker.isEnabled(context))
        assertTrue(WeeklySummaryWorker.isEnabled(context))
        assertNotNull(MonetizationManager.alertProviders(context))
        // An account's saved choice still counts on a new phone.
        assertFalse(AlertChoices.takeCloudOffIsOldDefault(context))
    }

    @Test
    fun anUpdateTurnsOnWhatWasOnlyOffByDefault() {
        prefs(MONEY).edit().putBoolean(ALERTS, false).commit()
        AlertChoices.turnOnByDefaultOnce(context)
        assertTrue(seasonAlertsOn)
        // The old "off" this phone had uploaded is passed over, once.
        assertEquals(listOf(true, false), List(2) { AlertChoices.takeCloudOffIsOldDefault(context) })
    }

    @Test
    fun whatSomeoneSwitchedOffStaysOff() {
        prefs(MONEY).edit().putBoolean(ALERTS, false).commit()
        prefs("watchpilot_alerts_prefs").edit().putString("tracked_snapshots_v2_json", "{}").commit() // used before
        WeeklySummaryWorker.setEnabled(context, false)
        AlertChoices.turnOnByDefaultOnce(context)
        assertNull(MonetizationManager.alertProviders(context))
        assertFalse(WeeklySummaryWorker.isEnabled(context))
    }

    @Test
    fun switchingOffAfterTheUpdateLasts() {
        prefs(MONEY).edit().putBoolean(ALERTS, false).commit()
        AlertChoices.turnOnByDefaultOnce(context)
        prefs(MONEY).edit().putBoolean(ALERTS, false).commit()
        AlertChoices.turnOnByDefaultOnce(context)
        assertFalse(seasonAlertsOn)
    }

    private companion object {
        const val MONEY = "watchpilot_monetization_prefs"
        const val ALERTS = "pro_alerts_enabled"
    }
}
