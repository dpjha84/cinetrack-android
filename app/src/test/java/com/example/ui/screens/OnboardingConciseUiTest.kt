package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.ui.theme.WatchPilotTheme
import com.example.ui.util.AdaptiveLayoutProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnboardingConciseUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun star(id: Long) = com.example.data.model.TmdbSearchResultItem.Person(
        id = id, name = "Star $id", profileUrl = null, department = "Acting", knownFor = emptyList(), popularity = 1.0
    )

    @Test
    fun starsPageLooksLikeTheTitlesPageAndHasNoGenres() {
        val loved = androidx.compose.runtime.mutableStateOf(emptyList<com.example.data.local.FavoritePersonEntity>())
        fun fav(id: Long) = com.example.data.local.FavoritePersonEntity(id = "tmdb_p_$id", personId = id, name = "Star $id")
        val toggled = mutableListOf<Long>()
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)) {
                WatchPilotTheme {
                    AdaptiveLayoutProvider {
                        Box(modifier = Modifier.width(340.dp)) {
                            OnboardingFavoritePeopleStep(
                                query = "",
                                onQueryChange = {},
                                people = listOf(1L, 2L, 3L, 4L).map(::star),
                                favoritePeople = loved.value,
                                isLoading = false,
                                onTogglePerson = { p ->
                                    toggled += p.id
                                    loved.value = if (loved.value.any { it.personId == p.id }) loved.value.filter { it.personId != p.id }
                                        else loved.value + fav(p.id)
                                },
                                onBack = {},
                                onNext = {}
                            )
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithText("Tap a few stars you love").assertIsDisplayed()
        composeTestRule.onNodeWithText("Thriller").assertDoesNotExist()
        composeTestRule.onNodeWithTag("onboarding_people_search").assertDoesNotExist()
        composeTestRule.onNodeWithText("Skip").assertIsDisplayed()
        val tops = (1..4).map { composeTestRule.onNodeWithTag("onboarding_person_$it").getUnclippedBoundsInRoot().top }
        assertTrue(tops[0] == tops[1] && tops[1] == tops[2] && tops[3] > tops[0])

        composeTestRule.onNodeWithTag("onboarding_person_1").assertIsOff().performClick().assertIsOn()
        composeTestRule.onNodeWithText("Next").assertIsDisplayed()

        // Someone found by search isn't in the popular list: shown first, and can be cleared again.
        loved.value = loved.value + fav(99L)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_person_99").assertIsOn().performClick().assertIsOff()
        assertEquals(listOf(1L, 99L), toggled)
        assertEquals(tops[0], composeTestRule.onNodeWithTag("onboarding_person_99").getUnclippedBoundsInRoot().top)

        composeTestRule.onNodeWithTag("onboarding_people_search_open").performClick()
        val search = composeTestRule.onNodeWithTag("onboarding_people_search").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Expected a single-line search field, was ${search.height}", search.height <= 80.dp)
    }

    private fun poster(id: String) = com.example.data.local.SampleMediaData.getInitialCatalog().first().copy(id = id, title = "Title $id")

    @Test
    fun titlesPageIsPostersOnlyAndSkipBecomesDoneAfterATap() {
        val enjoyed = androidx.compose.runtime.mutableStateOf(emptySet<String>())
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density = baseDensity.density, fontScale = 1.3f)) {
                WatchPilotTheme {
                    AdaptiveLayoutProvider {
                        Box(modifier = Modifier.width(340.dp)) {
                            OnboardingWatchedTitlesStep(
                                query = "",
                                onQueryChange = {},
                                titles = listOf("a", "b", "c", "d").map(::poster),
                                enjoyedIds = enjoyed.value,
                                isLoading = false,
                                onToggle = { m -> enjoyed.value = if (m.id in enjoyed.value) enjoyed.value - m.id else enjoyed.value + m.id },
                                onBack = {},
                                onFinish = {}
                            )
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithText("Tap a few you've enjoyed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_titles_search").assertDoesNotExist()
        composeTestRule.onNodeWithText("Skip").assertIsDisplayed()
        // Three side by side, the fourth below.
        val tops = listOf("a", "b", "c", "d").map { composeTestRule.onNodeWithTag("onboarding_title_$it").getUnclippedBoundsInRoot().top }
        assertTrue(tops[0] == tops[1] && tops[1] == tops[2] && tops[3] > tops[0])

        composeTestRule.onNodeWithTag("onboarding_title_a").assertIsOff().performClick().assertIsOn()
        composeTestRule.onNodeWithText("Done").assertIsDisplayed()
        composeTestRule.onNodeWithTag("onboarding_title_a").performClick().assertIsOff()
        composeTestRule.onNodeWithText("Skip").assertIsDisplayed()

        composeTestRule.onNodeWithTag("onboarding_titles_search_open").performClick()
        val search = composeTestRule.onNodeWithTag("onboarding_titles_search").assertIsDisplayed().getUnclippedBoundsInRoot()
        assertTrue("Expected a single-line search field, was ${search.height}", search.height <= 80.dp)
    }

    @Test
    @Config(qualifiers = "w412dp-h1200dp-xhdpi")
    fun appsPageIsOneQuestionWithTheMainAppsFirst() {
        val chosen = androidx.compose.runtime.mutableStateOf(emptySet<String>())
        var finished = 0
        val apps = com.example.util.OttMoneySaverCalculator.servicesForRegion("US").map { it.canonicalName }
        assertTrue(apps.size > com.example.util.OttMoneySaverCalculator.MAIN_APPS)
        composeTestRule.setContent {
            WatchPilotTheme {
                AdaptiveLayoutProvider {
                    OnboardingStreamingAppsStep(
                        regionCode = "US",
                        selected = chosen.value,
                        logos = emptyMap(),
                        onToggle = { chosen.value = chosen.value + it },
                        languages = listOf("en"),
                        onLanguagesChange = {},
                        onBack = {},
                        onNext = { finished++ }
                    )
                }
            }
        }
        composeTestRule.onNodeWithText("Which apps do you have?").assertIsDisplayed()
        // No skipping: pick an app, or say you have none of them.
        composeTestRule.onNodeWithText("Skip").assertDoesNotExist()
        composeTestRule.onNodeWithTag("onboarding_apps_next").assertIsNotEnabled().performClick()
        assertEquals(0, finished)
        composeTestRule.onNodeWithText("I don't have any of these").assertIsDisplayed().performClick()
        assertEquals(1, finished)
        composeTestRule.onNodeWithText("What do you pay? (optional)").assertDoesNotExist()
        composeTestRule.onNodeWithText("Languages you watch in").assertDoesNotExist()
        composeTestRule.onNodeWithTag("onboarding_app_${apps[7]}").assertExists()
        composeTestRule.onNodeWithTag("onboarding_app_${apps[8]}").assertDoesNotExist()

        composeTestRule.onNodeWithTag("onboarding_app_${apps[0]}").performClick()
        composeTestRule.onNodeWithTag("onboarding_apps_none").assertDoesNotExist()
        composeTestRule.onNodeWithText("See picks").assertIsDisplayed().performClick()
        assertEquals(2, finished)
        composeTestRule.onNodeWithTag("onboarding_app_more").performClick()
        composeTestRule.onNodeWithTag("onboarding_app_${apps[8]}").assertExists()
    }

    @Test
    @Config(qualifiers = "w412dp-h1200dp-xhdpi")
    fun appsPageHasTheLanguagesFilledInAndOneTapAway() {
        val languages = androidx.compose.runtime.mutableStateOf(listOf("hi", "en"))
        composeTestRule.setContent {
            WatchPilotTheme {
                AdaptiveLayoutProvider {
                    OnboardingStreamingAppsStep(
                        regionCode = "IN", selected = emptySet(), logos = emptyMap(), onToggle = {},
                        languages = languages.value, onLanguagesChange = { languages.value = it }, onBack = {}, onNext = {}
                    )
                }
            }
        }
        fun chip(code: String) = composeTestRule.onNodeWithTag("language_quick_$code")
        composeTestRule.onNodeWithText("I watch in").assertIsDisplayed()
        chip("hi").assertIsDisplayed().assertIsSelected()
        chip("en").assertIsSelected().performClick().assertIsNotSelected()
        assertEquals(listOf("hi"), languages.value)
        chip("ta").performClick().assertIsSelected()
        chip("te").performClick()
        chip("en").performClick()
        assertEquals(listOf("hi", "ta", "te", "en"), languages.value)
        composeTestRule.onNodeWithText("You can pick up to 4 languages. Remove one to add another.").assertIsDisplayed()
        listOf("hi", "ta", "te", "en").forEach { chip(it).performClick() }
        assertEquals(emptyList<String>(), languages.value)
        composeTestRule.onNodeWithText("I watch in any language").assertIsDisplayed()
        composeTestRule.onNodeWithTag("language_quick_more").performClick()
        composeTestRule.onNodeWithTag("language_picker").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w412dp-h840dp-xhdpi")
    fun welcomeAmbientShowcaseRendersMoviesAndSeriesAboveStart() {
        val showcase = com.example.data.local.SampleMediaData.getInitialCatalog().take(4)
        composeTestRule.setContent {
            WatchPilotTheme {
                AdaptiveLayoutProvider {
                    OnboardingWelcomeStep(
                        currentUser = null,
                        isLoading = false,
                        errorMessage = null,
                        onGoogleSignIn = {},
                        onContinueSignedIn = {},
                        onStart = {},
                        showcaseTitles = showcase
                    )
                }
            }
        }

        composeTestRule.waitForIdle()
        val welcomeNode = composeTestRule.onNodeWithText("Welcome to WatchPilot").assertIsDisplayed()
        val featuresNode = composeTestRule.onNodeWithTag("welcome_features_row").assertIsDisplayed()
        val showcaseNode = composeTestRule.onNodeWithTag("welcome_ambient_showcase").assertIsDisplayed()
        val centerPosterNode = composeTestRule.onNodeWithTag("welcome_center_poster").assertIsDisplayed()
        // Google first, then using the app without an account, then the note that belongs to it.
        val signInNode = composeTestRule.onNodeWithTag("onboarding_btn_google_signin").assertIsDisplayed()
        val startNode = composeTestRule.onNodeWithTag("onboarding_btn_start").assertIsDisplayed()

        composeTestRule.onNodeWithTag("welcome_showcase_title").assertDoesNotExist()
        composeTestRule.onNodeWithText(showcase[0].title).assertDoesNotExist()
        composeTestRule.onNode(
            hasTestTag("welcome_center_poster") and hasContentDescription(showcase[0].title)
        ).assertIsDisplayed()
        composeTestRule.onNodeWithText("Find something to watch").assertIsDisplayed()
        composeTestRule.onNodeWithText("Continue with Google").assertIsDisplayed()
        composeTestRule.onNodeWithTag("icon_google_onboarding_signin", useUnmergedTree = true).assertIsDisplayed()

        // Confirm low-level header and poster badges were removed for pure immersion
        composeTestRule.onNodeWithText("FILM").assertDoesNotExist()
        composeTestRule.onNodeWithText("SERIES").assertDoesNotExist()
        composeTestRule.onNodeWithText("WATCHPILOT").assertDoesNotExist()
        composeTestRule.onNodeWithText("TOP MOVIES").assertDoesNotExist()
        composeTestRule.onNodeWithText("TOP SERIES").assertDoesNotExist()

        // Assert strict visual hierarchy: Welcome -> Features -> Title Cards -> Sign-In
        val welcomeBounds = welcomeNode.getUnclippedBoundsInRoot()
        val featuresBounds = featuresNode.getUnclippedBoundsInRoot()
        val showcaseBounds = showcaseNode.getUnclippedBoundsInRoot()
        val posterBounds = centerPosterNode.getUnclippedBoundsInRoot()
        val signInBounds = signInNode.getUnclippedBoundsInRoot()
        val startBounds = startNode.getUnclippedBoundsInRoot()
        val noteBounds = composeTestRule.onNodeWithText("No account needed").getUnclippedBoundsInRoot()
        assertTrue("Expected Continue with Google above Find something to watch", signInBounds.bottom <= startBounds.top)
        assertTrue("Expected No account needed below Find something to watch", startBounds.bottom <= noteBounds.top)

        assertTrue(
            "Expected Welcome headline above feature pills",
            welcomeBounds.bottom <= featuresBounds.top + 4.dp
        )
        assertTrue(
            "Expected feature pills above title cards",
            featuresBounds.bottom <= showcaseBounds.top + 8.dp
        )
        assertTrue(
            "Expected title cards above Continue with Google button",
            showcaseBounds.bottom <= signInBounds.top + 4.dp
        )
        assertTrue(
            "Expected full-width showcase (>= 410.dp), was ${showcaseBounds.width}",
            showcaseBounds.width >= 410.dp
        )
        assertTrue(
            "Expected expanded center poster (width >= 200.dp), was ${posterBounds.width}",
            posterBounds.width >= 200.dp
        )
        val gapAboveButton = signInBounds.top - showcaseBounds.bottom
        assertTrue(
            "Expected no empty space above Continue with Google (<= 24.dp), was $gapAboveButton",
            gapAboveButton <= 24.dp
        )

        // Advance past 3.2s auto-rotation interval and confirm carousel keeps advancing continuously
        composeTestRule.mainClock.advanceTimeBy(3400L)
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            hasTestTag("welcome_center_poster") and hasContentDescription(showcase[1].title)
        ).assertIsDisplayed()
    }

    @Test
    fun ambientBackdropRemainsVisibleAcrossInteractiveOnboardingSteps() {
        val sampleMedia = com.example.data.local.SampleMediaData.getInitialCatalog().first()
        composeTestRule.setContent {
            WatchPilotTheme {
                AdaptiveLayoutProvider {
                    Box {
                        OnboardingAmbientBackdrop(
                            activeMedia = sampleMedia,
                            imageAlpha = 0.30f,
                            isInteractiveStep = true
                        )
                        OnboardingFavoritePeopleStep(
                            query = "",
                            onQueryChange = {},
                            people = emptyList(),
                            favoritePeople = emptyList(),
                            isLoading = false,
                            onTogglePerson = {},
                            onBack = {},
                            onNext = {}
                        )
                    }
                }
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("onboarding_ambient_backdrop").assertIsDisplayed()
        composeTestRule.onNodeWithText("Tap a few stars you love").assertIsDisplayed()
    }
}
