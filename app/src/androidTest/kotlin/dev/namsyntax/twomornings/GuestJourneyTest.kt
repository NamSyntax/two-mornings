package dev.namsyntax.twomornings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuestJourneyTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(PracticeSessionRule()).around(compose)

    @Test
    fun searchAndCategoryNarrowTheSameList() {
        val search = compose.onNodeWithTag("stay-search")
        search.performTextReplacement("pine")
        compose.onNodeWithText("Pine Veranda").assertExists()

        compose.onNodeWithText("Hotel").performClick()
        compose.onNodeWithText("Pine Veranda").assertDoesNotExist()
        compose.onNodeWithText("Market House").assertDoesNotExist()

        search.performTextReplacement("da lat")
        compose.onNodeWithText("Market House").assertExists()
        compose.onNodeWithText("Pine Veranda").assertDoesNotExist()
        compose.onNodeWithText("All").performClick()
        compose.onNodeWithText("Pine Veranda").assertExists()
    }

    @Test
    fun compareBagDropTimesAndCheckTheCleaningFee() {
        compose.onNodeWithText("Pine Veranda").performClick()
        compose.onNodeWithText("Your first morning").performScrollTo().assertIsDisplayed()

        compose.onNode(hasText("5 AM") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Wait 1 hour", substring = true).assertExists()
        compose.onNode(hasText("6 AM") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Free bag drop on arrival", substring = true).assertExists()

        compose.onNodeWithText("Price details").performClick()
        compose.onNodeWithText("Cleaning fee").assertIsDisplayed()
        compose.onNodeWithText("80,000 ₫").assertIsDisplayed()
    }

    @Test
    fun arrivalTimeSurvivesSwitchingStaysAndRecreatingTheActivity() {
        compose.onNodeWithText("Pine Veranda").performClick()
        compose.onNode(hasText("5 AM") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Wait 1 hour for bag drop").performScrollTo().assertIsDisplayed()

        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("Hotel").performClick()
        compose.onNodeWithText("Market House").performClick()
        compose.onNodeWithText("Your first morning").assertExists()

        compose.activityRule.scenario.recreate()
        compose.onNodeWithText("Market House").assertExists()
        compose.onNode(hasText("5 AM") and hasClickAction()).assertIsSelected()
        compose.onNodeWithText("Wait 3 hours for bag drop").performScrollTo().assertIsDisplayed()

        compose.onNode(hasText("6 AM") and hasClickAction()).performScrollTo().performClick()
        compose.onNodeWithText("Wait 2 hours for bag drop").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun backFromASavedStayReturnsToTheSavedList() {
        compose.onNodeWithContentDescription("Save Pine Veranda").performClick()
        compose.onNodeWithContentDescription("Saved stays").performClick()
        compose.onNodeWithText("Pine Veranda").performClick()
        compose.onNodeWithText("Your first morning").assertExists()

        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithContentDescription("Remove Pine Veranda from saved").performClick()
        compose.onNodeWithText("No saved stays yet").assertIsDisplayed()
    }
}
