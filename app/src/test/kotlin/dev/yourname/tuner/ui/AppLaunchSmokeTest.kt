package dev.yourname.tuner.ui

import android.Manifest
import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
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

    private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesWithTextExists(text: String) =
        onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
}
