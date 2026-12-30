package dev.namsyntax.twomornings

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.namsyntax.twomornings.booking.Entry
import dev.namsyntax.twomornings.booking.Mode
import dev.namsyntax.twomornings.booking.TripCache
import dev.namsyntax.twomornings.booking.today
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** Install a clean practice ledger before MainActivity starts and restore it after the activity closes. */
internal class PracticeSessionRule : ExternalResource() {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val session get() = context.getSharedPreferences("session", Context.MODE_PRIVATE)
    private val cache get() = TripCache.get(context)
    private lateinit var previousEntries: Map<String, String?>
    private var previousMode: String? = null
    private var previousProfile: String? = null

    override fun before() {
        previousMode = session.getString("mode", null)
        previousProfile = session.getString("profile", null)
        previousEntries = cache.atomic {
            listOf("practice", "favorites").associateWith { key -> read(key).also { remove(key) } }
        }
        session.edit().putString("mode", Mode.PRACTICE.name).remove("profile").apply()
    }

    override fun after() {
        cache.atomic {
            previousEntries.forEach { (key, data) ->
                if (data == null) remove(key) else write(Entry(key, data))
            }
        }
        session.edit().putString("mode", previousMode).putString("profile", previousProfile).apply()
    }
}

@RunWith(AndroidJUnit4::class)
class PracticeJourneyTest {
    private val compose = createAndroidComposeRule<MainActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(PracticeSessionRule()).around(compose)

    private fun await(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        compose.waitUntil(matcher.description, timeoutMillis = 10_000) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().size == 1
        }
        return compose.onNode(matcher)
    }

    private fun tap(label: String) {
        await(hasText(label) and hasClickAction() and isEnabled()).performClick()
    }

    private fun show(matcher: SemanticsMatcher): SemanticsNodeInteraction {
        await(hasTestTag("journey-list")).performScrollToNode(matcher)
        return compose.onNode(matcher).performScrollTo()
    }

    private fun back() {
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun chooseProfile(profile: String) {
        tap("Account")
        show(hasText(profile) and hasClickAction()).assertIsEnabled().performClick()
        await(hasText("Sign out") and hasClickAction() and isEnabled())
    }

    private fun decide(label: String, expected: String) {
        show(hasText(label) and hasClickAction()).performClick()
        await(hasTestTag("confirm-decision")).assertTextEquals(label).performClick()
        compose.onNodeWithTag("journey-list").performScrollToIndex(0)
        await(hasTestTag("trip-status") and hasText(expected)).assertIsDisplayed()
    }

    private fun signOut() {
        tap("Account")
        show(hasText("Sign out") and hasClickAction()).performClick()
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(hasText("Sign out") and hasClickAction()).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun guestAndHostSeeTheSameRequestFromApprovalThroughCancellation() {
        chooseProfile("Traveler")
        tap("Explore")
        await(hasText("Pine Veranda") and hasClickAction()).performScrollTo().performClick()
        await(hasTestTag("request-stay") and isEnabled()).performClick()
        await(hasText("Review request"))
        await(hasText("1,680,000 ₫"))
        show(hasTestTag("request-consent")).assertIsOff()
        compose.onNodeWithText("Send request").assertIsNotEnabled()
        compose.onNodeWithTag("request-consent").performClick()
        show(hasText("Send request")).assertIsEnabled().performClick()
        await(hasTestTag("trip-status") and hasText("Pending approval. No room held yet."))
        val reference = compose.onNodeWithText("Request ID · ", substring = true)
            .fetchSemanticsNode().config[SemanticsProperties.Text].single().text
        val trip = hasTestTag("trip-" + reference.substringAfter("Request ID · "))
        back()

        chooseProfile("Pine & Market host")
        tap("Host")
        await(trip).assertTextContains("PENDING APPROVAL").performClick()
        decide("Approve", "Confirmed")
        back()

        chooseProfile("Traveler")
        tap("Trips")
        await(trip).assertTextContains("CONFIRMED").performClick()
        decide("Cancel booking", "Cancelled")
        back()
        await(trip).assertTextContains("CANCELLED")
        signOut()
    }

    @Test
    fun signedOutGuestKeepsTheStayAndConsentAcrossRecreationAndCanWithdraw() {
        await(hasText("Pine Veranda") and hasClickAction()).performScrollTo().performClick()
        await(hasTestTag("request-stay") and isEnabled()).performClick()
        show(hasText("Traveler") and hasClickAction()).performClick()
        await(hasText("Review request"))
        await(hasText("1,680,000 ₫"))
        show(hasTestTag("request-consent")).assertIsOff().performClick()
        compose.activityRule.scenario.recreate()
        show(hasText("Review request")).assertIsDisplayed()
        show(hasTestTag("request-consent")).assertIsOn()
        show(hasText("Send request")).assertIsEnabled().performClick()
        await(hasTestTag("trip-status") and hasText("Pending approval. No room held yet."))
        decide("Withdraw request", "Withdrawn")
        back()
        signOut()
    }

    @Test
    fun completedStayAcceptsOneBagDropReview() {
        chooseProfile("Traveler")
        tap("Trips")
        await(hasTestTag("trip-example-stay")).performClick()
        await(hasTestTag("trip-status") and hasText("Completed"))
        show(hasContentDescription("5 stars")).performClick()
        show(hasText("Yes") and hasClickAction()).performClick()
        show(hasText("Submit review")).assertIsEnabled().performClick()
        await(hasText("Bag drop matched the listing."))
        back()

        await(hasTestTag("trip-example-stay")).performClick()
        show(hasText("5 stars")).assertIsDisplayed()
        compose.onNodeWithText("Submit review").assertDoesNotExist()
        back()
        signOut()
    }

    @Test
    fun hostChangesTheRateAndBlocksOneNight() {
        chooseProfile("Pine & Market host")
        tap("Host")
        tap("Calendar")
        val night = hasTestTag("calendar-day-" + today())
        show(night).performClick()
        await(hasTestTag("night-rate")).performTextReplacement("999")
        compose.onNodeWithText("Save changes").assertIsNotEnabled()
        compose.onNodeWithTag("night-rate").performTextReplacement("850000")
        compose.onNodeWithText("Block this night").assertIsOff().performClick()
        compose.onNodeWithText("Save changes").performScrollTo().assertIsEnabled().performClick()
        await(night and hasText("Blocked") and hasText("850,000 ₫"))
        tap("Trips")
        tap("Host")
        tap("Calendar")
        show(night).assertTextContains("Blocked").assertTextContains("850,000 ₫").performClick()
        await(hasText("Block this night")).assertIsOn().performClick()
        compose.onNodeWithText("Save changes").performScrollTo().performClick()
        await(night and hasText("Available", substring = true))
        signOut()
    }
}
