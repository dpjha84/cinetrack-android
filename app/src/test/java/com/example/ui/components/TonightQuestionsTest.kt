package com.example.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.data.local.MediaEntity
import com.example.data.local.SampleMediaData
import com.example.ui.theme.WatchPilotTheme
import com.example.ui.viewmodel.MediaViewModel
import com.example.util.TonightOptions
import com.example.util.TonightPick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The language line and "Seen any of these?" on Tonight. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h840dp-xhdpi")
class TonightQuestionsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val catalog = SampleMediaData.getInitialCatalog()
    private val picks = catalog.take(3).map { TonightPick(it, 5f, "A good fit for tonight", listOf("Netflix"), emptySet()) }
    private val seen = mutableStateOf(emptyList<MediaEntity>())
    private val saved = mutableStateOf(0)
    private val tapped = mutableListOf<String>()

    private var wentHome = 0
    private val options = mutableListOf<Triple<String, String, String>>()

    private fun show(
        languages: String?, watchlistOnly: Boolean = false, picks: List<TonightPick>? = this.picks, firstSetup: Boolean = false,
        stillLooking: Boolean = false
    ) = composeTestRule.setContent {
        WatchPilotTheme {
            TonightPickerScreen(
                ui = MediaViewModel.TonightUiState(picks = picks, stillLooking = stillLooking),
                watchlistOnly = watchlistOnly,
                hasMyApps = true,
                scrollState = ScrollState(0),
                onOptions = { m, t, a -> options += Triple(m, t, a) },
                onPage = {},
                onAddApps = {},
                onBack = {},
                onOpen = {},
                onAddToWatchlist = {},
                languageCodes = languages,
                regionCode = "IN",
                seenTitles = seen.value,
                seenSaved = saved.value,
                onSeen = { tapped += it.id },
                onSeenDismiss = { seen.value = emptyList() },
                onSwipeTogether = { options += Triple("swipe", "", "") },
                onGoHome = if (watchlistOnly) null else { { wentHome++ } },
                onMoneySaver = if (firstSetup) { { options += Triple("saver", "", "") } } else null
            )
        }
    }

    @Test
    fun aConfirmedPickIsShownWhileOthersAreStillChecked() {
        show("hi|en", picks = picks.take(1), firstSetup = true, stillLooking = true)
        composeTestRule.onNodeWithText(picks[0].media.title).assertIsDisplayed()
        composeTestRule.onNodeWithTag("tonight_still_looking").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Explore").assertDoesNotExist()
        composeTestRule.onNodeWithText("Show me others").assertDoesNotExist()
    }

    @Test
    fun chosenLanguagesAreShownAboveThePicks() {
        show("hi|en")
        composeTestRule.onNodeWithTag("tonight_languages").assertIsDisplayed()
        composeTestRule.onNodeWithText("Change", substring = true).assertIsDisplayed()
    }

    @Test
    fun pickingFromTheWatchlistHasNoLanguageLine() {
        show(null, watchlistOnly = true)
        composeTestRule.onNodeWithTag("tonight_languages").assertDoesNotExist()
    }

    @Test
    fun everyMoodIsInViewAfterOneTapAndChoosingClosesTheList() {
        show("hi|en")
        composeTestRule.onNodeWithText("Scary").assertDoesNotExist()
        composeTestRule.onNodeWithTag("tonight_choice_Mood").performClick()
        TonightOptions.moods.drop(1).forEach { composeTestRule.onNodeWithText(it).assertIsDisplayed() }
        composeTestRule.onNodeWithText("Scary").performClick()
        assertEquals(listOf(Triple("Scary", TonightOptions.ANY_LENGTH_MOVIE, "Solo")), options)
        composeTestRule.onNodeWithTag("tonight_options").assertDoesNotExist()
    }

    @Test
    fun thePicksEndWithAWayToHome() {
        show("hi|en")
        composeTestRule.onNodeWithTag("tonight_go_home").performScrollTo().performClick()
        assertEquals(1, wentHome)
    }

    @Test
    fun firstSetupAlsoShowsWhatElseTheAppDoes() {
        show("hi|en", firstSetup = true)
        composeTestRule.onNodeWithTag("tonight_more_match").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("tonight_more_saver").performScrollTo().performClick()
        assertEquals(listOf("swipe", "saver"), options.map { it.first })
    }

    @Test
    fun laterOpeningsOnlyOfferHome() {
        show("hi|en")
        composeTestRule.onNodeWithTag("tonight_more_match").assertDoesNotExist()
        composeTestRule.onNodeWithTag("tonight_more_saver").assertDoesNotExist()
    }

    @Test
    fun homeIsOfferedWhenNothingFits() {
        show("hi|en", picks = emptyList())
        composeTestRule.onNodeWithTag("tonight_go_home").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun homeIsNotOfferedWhileLoading() {
        show("hi|en", picks = null)
        composeTestRule.onNodeWithTag("tonight_go_home").assertDoesNotExist()
    }

    @Test
    fun pickingFromTheWatchlistGoesBackToLibraryInstead() {
        show(null, watchlistOnly = true)
        composeTestRule.onNodeWithTag("tonight_go_home").assertDoesNotExist()
    }

    @Test
    fun theSeenQuestionSavesWithOneTapAndCanBeTurnedDown() {
        seen.value = catalog.drop(3).take(3)
        show("hi|en")
        composeTestRule.onNodeWithText("Seen any of these?").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("tonight_seen_${seen.value[1].id}").performScrollTo().performClick()
        assertEquals(listOf(seen.value[1].id), tapped)
        saved.value = 1
        composeTestRule.onNodeWithText("1 saved to your favorites. Your next picks will use it.").assertExists()
        composeTestRule.onNodeWithText("Done").assertExists()
        saved.value = 0
        composeTestRule.onNodeWithText("Not now").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("tonight_seen_question").assertDoesNotExist()
    }
}
