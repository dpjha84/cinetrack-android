package com.example.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TelevisionTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val title = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.netflix.com/title/1")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun install(packageName: String, host: String?) {
        val activity = ComponentName(packageName, "$packageName.Main")
        shadowOf(context.packageManager).apply {
            addActivityIfNotPresent(activity)
            addIntentFilterForActivity(activity, IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addCategory(Intent.CATEGORY_BROWSABLE)
                addDataScheme("https")
                if (host != null) addDataAuthority(host, null)
            })
        }
    }

    private fun started(): Intent? = shadowOf(context as android.app.Application).nextStartedActivity

    @Test
    @Config(qualifiers = "television")
    fun `a TV never opens a browser`() {
        install("com.some.browser", host = null)
        assertFalse(Television.start(context, title))
        assertNull(started())
    }

    @Test
    @Config(qualifiers = "television")
    fun `a TV opens the app that handles the link, past the browser`() {
        install("com.some.browser", host = null)
        install("com.netflix.ninja", host = "www.netflix.com")
        assertTrue(Television.start(context, title))
        assertEquals("com.netflix.ninja", started()?.`package`)
    }

    @Test
    fun `a phone opens links as before`() {
        assertFalse(Television.isTelevision(context))
        assertTrue(Television.start(context, title))
        assertNull(started()?.`package`)
    }

    @Test
    @Config(qualifiers = "television")
    fun `a guest on a TV has no limit on picks`() {
        assertTrue(GuestTonightTrial.unlimited(context, signedIn = false))
    }

    @Test
    fun `a guest on a phone keeps the limit`() {
        assertFalse(GuestTonightTrial.unlimited(context, signedIn = false))
        assertTrue(GuestTonightTrial.unlimited(context, signedIn = true))
    }

    @Test
    fun `app names match the catalog's names`() {
        listOf(
            "Prime Video" to "Amazon Prime Video",
            "Netflix" to "Netflix Standard with Ads",
            "Paramount+" to "Paramount Plus Premium",
            "Disney+" to "Disney Plus",
            "Peacock TV" to "Peacock Premium",
            "Apple TV" to "Apple TV+",
            // Bought inside Prime Video, so it plays there.
            "Prime Video" to "Paramount+ Amazon Channel"
        ).forEach { (app, provider) -> assertTrue("$app / $provider", Television.isSameService(app, provider)) }
    }

    @Test
    fun `different services are not mixed up`() {
        listOf(
            "Max" to "Maxdome",
            "Paramount+" to "Paramount+ Amazon Channel",
            "Netflix" to "Disney Plus",
            "YouTube" to "Hulu",
            "" to "Netflix",
            "Netflix" to ""
        ).forEach { (app, provider) -> assertFalse("$app / $provider", Television.isSameService(app, provider)) }
    }
}
