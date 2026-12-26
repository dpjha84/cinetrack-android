package com.example.ui

import android.app.Application
import android.os.Looper
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.OnboardingPreferences
import com.example.data.local.UserPreferencesEntity
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.LanguageSelection
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The languages picked on the apps page are saved when it is left, before Tonight opens. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnboardingLanguagesTest {
    private val app: Application = ApplicationProvider.getApplicationContext()
    private val opened = ViewModelStore()

    @Before @After fun freshStart() {
        opened.clear()
        AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }.set(null, null)
    }

    private fun open(): MediaViewModel {
        runBlocking {
            AppDatabase.getDatabase(app).preferencesDao().savePreferences(
                UserPreferencesEntity(id = 1, regionCode = "IN", languageCode = "hi|en", autoDetect = false, customTmdbApiKey = "YOUR_TMDB_API_KEY")
            )
        }
        OnboardingPreferences.setCompletedOnboarding(app, false)
        return MediaViewModel(app).also { opened.put("vm", it) }.also { vm -> settle { vm.userPreferences.value.languageCode == "hi|en" } }
    }

    private fun settle(until: () -> Boolean) {
        repeat(200) {
            if (until()) return
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
            Thread.sleep(10)
        }
        assertTrue("didn't happen in time", until())
    }

    private fun saved() = runBlocking { AppDatabase.getDatabase(app).preferencesDao().getPreferencesDirect()!! }

    @Test fun hindiOnlyIsSavedBeforeTonightOpens() {
        val vm = open()
        vm.onboardingLanguages.value = listOf("hi")
        assertEquals("nothing saved while choosing", "hi|en", saved().languageCode)
        vm.finishAppsQuestion()
        settle { vm.hasCompletedOnboarding.value }
        assertEquals("hi", vm.userPreferences.value.languageCode)
        assertEquals("hi", saved().languageCode)
        assertNull(vm.onboardingLanguages.value)
    }

    @Test fun untouchedLanguagesStay() {
        val vm = open()
        vm.finishAppsQuestion()
        settle { vm.hasCompletedOnboarding.value }
        assertEquals("hi|en", saved().languageCode)
    }

    @Test fun noneChosenMeansEveryLanguage() {
        val vm = open()
        vm.onboardingLanguages.value = emptyList()
        vm.finishAppsQuestion()
        settle { vm.hasCompletedOnboarding.value }
        assertEquals(LanguageSelection.ALL, saved().languageCode)
        assertFalse(saved().filterCatalogByLanguage)
    }

    @Test @Config(qualifiers = "en-rIN") fun buttonsStartWithWhatIsChosen() {
        assertEquals(listOf("hi", "en", "ta", "te"), LanguageSelection.quickChoices(listOf("hi", "en"), "IN"))
        assertEquals(listOf("de", "en", "es", "hi"), LanguageSelection.quickChoices(listOf("de", "en"), "DE"))
        assertEquals(listOf("en", "es", "hi", "ja"), LanguageSelection.quickChoices(listOf("en"), "US"))
    }
}
