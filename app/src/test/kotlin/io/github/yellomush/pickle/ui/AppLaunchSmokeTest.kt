package io.github.yellomush.pickle.ui

import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import android.Manifest
import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.yellomush.pickle.MainActivity
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Launches the real MainActivity (theme, DI container, DataStore, navigation, ViewModels) on the
 * JVM via Robolectric. Catches startup crashes and broken wiring without a device.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class AppLaunchSmokeTest {

    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @After
    fun tearDown() {
        scenario?.close()
    }

    /** First launch opens the level check; skipping it lands on Practice. [toTuner] then opens the Tune tab. */
    private fun skipLevelCheck(toTuner: Boolean = true) {
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Have you played guitar before?") }
        compose.onNodeWithText("Skip for now").performClick()
        compose.waitUntil(timeoutMillis = 10_000) { compose.onAllNodesWithTextExists("Today's practice") }
        if (toTuner) {
            compose.onNodeWithText("Tune").performClick()
        }
    }

    private fun choose(text: String, next: Boolean = true) {
        compose.onNodeWithText(text).performScrollTo().performClick()
        if (next) compose.onNodeWithText("Next").performClick()
    }

    @Test
    fun firstLaunch_withoutPermission_explainsWhyTheMicIsNeeded() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        skipLevelCheck()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Let the tuner hear your guitar") }
        compose.onNodeWithText("Let the tuner hear your guitar").assertIsDisplayed()
        compose.onNodeWithText("Allow microphone").assertIsDisplayed()
        compose.onNodeWithText("Standard").assertIsDisplayed() // top bar works without permission
    }

    @Test
    fun withPermission_showsTuner_andSettingsOpen() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.RECORD_AUDIO)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        skipLevelCheck()

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithTextExists("Auto-detect string")
        }
        compose.onNodeWithText("Auto-detect string").performScrollTo().assertIsDisplayed()

        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("A4 = 440 Hz"))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Dark"))
        compose.onNodeWithText("Dark").performClick()

        // Pick a tuning in Settings → persisted in DataStore → tuner top bar reflects it.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Drop D"))
        compose.onNodeWithText("Drop D").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntil(timeoutMillis = 10_000) { compose.onAllNodesWithTextExists("Drop D") }
        compose.onNodeWithText("Drop D").assertIsDisplayed()
    }

    @Test
    fun levelCheck_placesLearner_andLessonsLeadToPractice() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.RECORD_AUDIO)
        scenario = ActivityScenario.launch(MainActivity::class.java)

        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Have you played guitar before?") }
        choose("A little: under 3 months")
        compose.onNodeWithText("Which chords can you already play cleanly?").assertIsDisplayed()
        compose.onNodeWithText("Next").performClick() // none yet
        choose("Not yet")
        choose("Yes, I know where my fingers go")
        choose("Electric")
        choose("A bit of everything")
        choose("10 minutes")

        // Basics + chart are known, tuning isn't: start at stage 0 with "Tune up".
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("You'll start at stage 0") }
        compose.onNodeWithText("Tune up").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Let's go").performClick()

        // Practice tab: the routine and the current stage, with a tip for electric players.
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodes(hasText("Today's practice")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("New today"))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Tips for you"))
        compose.onAllNodes(hasText("amp", substring = true)).onFirst().assertExists()

        // Open the lesson from the path, complete it, then go straight on to the next one (strumming).
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("See the whole path", substring = true))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Tune up")) // the row in the stage card
        compose.onAllNodes(hasText("Tune up")).onLast().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Open the tuner") }
        compose.onNodeWithText("Done: all six strings are green").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Lesson complete") }
        compose.onNodeWithText("Next lesson").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Start strumming") }
        compose.onNodeWithText("Open strings: no fingers needed").assertExists()
    }

    @Test
    fun tabs_exerciseStartsListening_andLearnShowsChordsAndScales() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.RECORD_AUDIO)
        scenario = ActivityScenario.launch(MainActivity::class.java)
        skipLevelCheck(toTuner = false)

        // Practice: a skipped level check starts at the beginning and offers the check again.
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Practice") }
        compose.onNodeWithText("Practice").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Today's practice") }
        compose.onNodeWithText("Take the level check").assertExists()
        compose.onNodeWithContentDescription("Settings").assertExists() // reachable from every tab, not only Tune

        // A listened exercise from the full list → practice with the fretboard.
        compose.onNodeWithContentDescription("All exercises").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Finger exercise 1-2-3-4 · fret 5") }
        compose.onNodeWithText("Finger exercise 1-2-3-4 · fret 5").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Start listening") }
        compose.onNodeWithContentDescription("Pattern on the fretboard").assertExists()
        compose.onNodeWithText("Start listening").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.onNodeWithContentDescription("Back").performClick()

        // Learn: opens on chords; the scales tab defaults to A minor pentatonic.
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Learn") }
        compose.onNodeWithText("Learn").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Start with these") }
        compose.onNodeWithContentDescription("Settings").assertExists()
        compose.onNodeWithText("Scales").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Key (the home note)") }
        compose.onAllNodes(hasScrollToNodeAction()).onFirst().performScrollToNode(hasText("A Minor pentatonic"))
        compose.onNodeWithText("Intervals from the root: 1 ♭3 4 5 ♭7").assertExists()
    }

    @Test
    fun todaysPractice_opensGuidedSession_andALessonEarnsPoints() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        skipLevelCheck(toTuner = false)

        // The hero card opens the guided session: goal ring, week, steps with the next one expanded.
        // Small test screen: the card's centre sits under the floating tab bar, so use its click action.
        compose.onNodeWithText("Today's practice").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Today's session") }
        compose.onNodeWithText("Daily goal").assertExists()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Up next", substring = true))
        compose.onNodeWithText("Tune up").assertExists() // step 1: tune, with its button

        // Step 2, the first lesson, done out of order: points show up when we come back.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("How learning works here"))
        compose.onNodeWithText("How learning works here").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Got it") }
        compose.onNodeWithText("Got it").performScrollTo().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Lesson complete") }
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodes(hasText("+10 XP")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Lesson done +10", substring = true))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Your steps · 1 of", substring = true)) // the lesson stays, now ✓
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTextExists(text: String) =
        onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
}
