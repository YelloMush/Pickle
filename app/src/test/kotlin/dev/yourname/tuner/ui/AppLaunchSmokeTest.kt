package dev.yourname.tuner.ui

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
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.yourname.tuner.MainActivity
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

    @Test
    fun firstLaunch_withoutPermission_explainsWhyTheMicIsNeeded() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.onNodeWithText("Let the tuner hear your guitar").assertIsDisplayed()
        compose.onNodeWithText("Allow microphone").assertIsDisplayed()
        compose.onNodeWithText("Standard").assertIsDisplayed() // top bar works without permission
    }

    @Test
    fun withPermission_showsTuner_andSettingsOpen() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.RECORD_AUDIO)
        scenario = ActivityScenario.launch(MainActivity::class.java)

        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithTextExists("Auto")
        }
        compose.onNodeWithText("Auto").assertIsDisplayed()

        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("A4 = 440 Hz").assertIsDisplayed()
        compose.onNodeWithText("Dark").performClick()

        // Pick a tuning in Settings → persisted in DataStore → tuner top bar reflects it.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Drop D"))
        compose.onNodeWithText("Drop D").performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Drop D") }
        compose.onNodeWithText("Drop D").assertIsDisplayed()
    }

    @Test
    fun tabs_coachPlan_startsListeningPractice_andExploreShowsScales() {
        shadowOf(ApplicationProvider.getApplicationContext<Application>())
            .grantPermissions(Manifest.permission.RECORD_AUDIO)
        scenario = ActivityScenario.launch(MainActivity::class.java)

        // Coach: a fresh learner is level 1 and gets a plan.
        compose.onNodeWithText("Coach").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Level 1") }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Warm-up"))
        compose.onNodeWithText("Warm-up").assertIsDisplayed()

        // Start the first plan item (the warm-up drill) → listened practice with fretboard.
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Start"))
        compose.onAllNodes(hasText("Start")).onFirst().performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("120 BPM") || compose.onAllNodesWithTextExists("60 BPM") }
        compose.onNodeWithContentDescription("Pattern on the fretboard").assertExists()
        compose.onNodeWithText("Start listening").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").performClick()

        // Explore: scales tab with the default A minor pentatonic.
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("Explore") }
        compose.onNodeWithText("Explore").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("A Minor pentatonic") }
        compose.onNodeWithText("1 ♭3 4 5 ♭7").assertIsDisplayed()
        compose.onNodeWithText("Chords").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { compose.onAllNodesWithTextExists("I – IV – V – I") }
    }

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTextExists(text: String) =
        onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
}
