package io.github.yellomush.pickle.ui

import androidx.compose.ui.test.performScrollToIndex
import android.Manifest
import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.Modifier
import io.github.yellomush.pickle.coach.Song
import io.github.yellomush.pickle.coach.SongCatalog
import io.github.yellomush.pickle.dsp.NoteMath
import io.github.yellomush.pickle.dsp.NoteReading
import io.github.yellomush.pickle.dsp.TargetMode
import io.github.yellomush.pickle.dsp.TunerSnapshot
import io.github.yellomush.pickle.dsp.Tunings
import io.github.yellomush.pickle.ui.theme.GradientBackground
import io.github.yellomush.pickle.ui.theme.TunerTheme
import io.github.yellomush.pickle.ui.tuner.AudioState
import io.github.yellomush.pickle.ui.tuner.TunerConfig
import io.github.yellomush.pickle.ui.tuner.TunerContent
import kotlin.math.pow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.yellomush.pickle.MainActivity
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.coach.ExerciseCatalog
import io.github.yellomush.pickle.coach.PracticeResult
import io.github.yellomush.pickle.coach.Rating
import io.github.yellomush.pickle.coach.SessionOutcome
import io.github.yellomush.pickle.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders real screens to PNG for design review (no emulator needed). Skipped unless
 * -PscreenshotDir is given.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w393dp-h851dp-notnight-xhdpi")
class ScreenshotTest {
    @get:Rule
    val compose = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null
    private val dir = System.getProperty("screenshotDir").orEmpty()

    @Before
    fun setUp() {
        assumeTrue(dir.isNotEmpty())
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val c = (app as TunerApp).container
        runBlocking {
            c.settingsRepository.setThemeMode(ThemeMode.Light)
            // A learner a few sessions in, so the coach has something to show.
            fun listened(correct: Int, of: Int, bpm: Double) =
                SessionOutcome.Listened(PracticeResult(of, correct, of - correct, 0, true, bpm, 0.9, 8.0))
            val spider = ExerciseCatalog.byId("spider_1234_f5")!!
            val box1 = ExerciseCatalog.byId("minpent_1")!!
            repeat(4) { c.coachRepository.record(spider, listened(47, 47, 66.0)) }
            repeat(3) { c.coachRepository.record(box1, listened(22, 23, 62.0)) }
            c.coachRepository.record(ExerciseCatalog.byId("changes_Em_Am")!!, SessionOutcome.ChordChanges(21))
            c.coachRepository.record(ExerciseCatalog.byId("prog_I-IV-V-I_G")!!, SessionOutcome.SelfRated(Rating.SomeBuzz))
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun choose(text: String, next: Boolean = true) {
        compose.onNodeWithText(text).performScrollTo().performClick()
        if (next) compose.onNodeWithText("Next").performClick()
    }

    /** Taps a lesson row in the stage card (the routine above may show the same title). */
    private fun openFromPath(text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("See the whole path", substring = true))
        compose.onAllNodes(hasText(text)).onLast().performClick()
    }

    @Test
    fun screens() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(5_000) { compose.exists("Have you played guitar before?") }
        shoot("0a-levelcheck")
        choose("Some: 3 to 12 months")
        choose("Em", next = false)
        choose("Am", next = false)
        shoot("0b-levelcheck-chords")
        compose.onNodeWithText("Next").performClick()
        choose("Slowly, with pauses")
        choose("Yes, I know where my fingers go")
        choose("Acoustic (steel strings)")
        choose("Strum songs (maybe sing along)")
        choose("15 minutes")
        compose.waitUntil(5_000) { compose.exists("You'll start at stage 1") }
        shoot("0c-levelcheck-result")
        compose.onNodeWithText("Let's go").performClick()

        compose.waitUntil(5_000) { compose.exists("Today's practice") }
        shoot("2-practice-today")

        compose.onNodeWithText("Today's practice").performClick()
        compose.waitUntil(5_000) { compose.exists("Today's session") }
        shoot("12-session")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Keep going"))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Picked for", substring = true))
        shoot("12b-session-feed")
        compose.onNode(hasScrollToNodeAction()).performScrollToIndex(0)
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntil(5_000) { compose.exists("Today's practice") }
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Your path"))
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("See the whole path", substring = true))
        shoot("3-practice-path")

        openFromPath("Learn the Em chord")
        compose.waitUntil(5_000) { compose.exists("Where your fingers go") }
        shoot("8-lesson-chord")
        compose.onNodeWithText("Check it with the mic again").performScrollTo().performClick()
        compose.waitUntil(5_000) { compose.exists("Start listening") }
        shoot("9-chord-check")
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntil(5_000) { compose.exists("Where your fingers go") }
        compose.onNodeWithContentDescription("Back").performClick()

        compose.waitUntil(5_000) { compose.exists("Your path") }
        openFromPath("Down strums on Em")
        compose.waitUntil(5_000) { compose.exists("Start strumming") }
        shoot("10-strum")
        compose.onNodeWithContentDescription("Back").performClick()

        compose.waitUntil(5_000) { compose.exists("See the whole path", substring = true) }
        compose.onNodeWithText("See the whole path", substring = true).performClick()
        compose.waitUntil(5_000) { compose.exists("Six stages", substring = true) }
        shoot("11-whole-path")
        compose.onNodeWithContentDescription("Back").performClick()

        compose.waitUntil(5_000) { compose.exists("Learn") }
        compose.onNodeWithText("Learn").performClick()
        compose.waitUntil(5_000) { compose.exists("Start with these") }
        shoot("6-learn-chords")
        compose.onNodeWithText("Scales").performClick()
        compose.waitUntil(5_000) { compose.exists("A Minor pentatonic") }
        shoot("5-learn-scales")

        // Dark mode: switch the setting live and look at Practice and Learn again.
        val app = ApplicationProvider.getApplicationContext<Application>() as TunerApp
        runBlocking { app.container.settingsRepository.setThemeMode(ThemeMode.Dark) }
        compose.waitForIdle()
        shoot("5b-learn-scales-dark")
        compose.onNodeWithText("Practice").performClick()
        compose.waitUntil(5_000) { compose.exists("Your path") } // the tab keeps its scroll position
        compose.onNode(hasScrollToNodeAction()).performScrollToIndex(0)
        compose.waitUntil(5_000) { compose.exists("Today's practice") }
        shoot("2b-practice-dark")
        compose.onNodeWithText("Today's practice").performClick()
        compose.waitUntil(5_000) { compose.exists("Today's session") }
        shoot("12c-session-dark")
    }

    /** The tuner needs live audio, so render its content with a fixed reading. */
    @Test
    fun tuner() {
        val tuning = Tunings.STANDARD
        fun snapshot(string: Int, cents: Double, inTune: Boolean): AudioState {
            val target = NoteMath.frequencyOf(tuning.strings[string])
            val f = target * 2.0.pow(cents / 1200)
            val reading = NoteReading(f, string, tuning.strings[string], target, cents, tuning.strings[string])
            return AudioState.Running(TunerSnapshot(reading, isLive = true, inTune = inTune, lockCount = 0, levelDb = -28.0))
        }
        val config = TunerConfig(tuning, TargetMode.Auto, NoteMath.DEFAULT_A4, Tunings.PRESETS)
        val activity = ActivityScenario.launch(ComponentActivity::class.java)
        fun render(name: String, mode: ThemeMode, audio: AudioState, tuned: Set<Int>, song: Song?) {
            activity.onActivity {
                it.setContent {
                    TunerTheme(mode) {
                        GradientBackground {
                            TunerContent(config, audio, tuned, song, {}, {}, {}, {}, Modifier.systemBarsPadding())
                        }
                    }
                }
            }
            shoot(name)
        }
        render("1-tuner-in-tune", ThemeMode.Dark, snapshot(1, 1.4, true), (0..5).toSet(), SongCatalog.ALL.first())
        render("1b-tuner-flat-light", ThemeMode.Light, snapshot(0, -18.0, false), setOf(1, 2), null)
        activity.close()
    }

    private fun ComposeTestRule.exists(text: String, substring: Boolean = false) =
        onAllNodes(hasText(text, substring = substring)).fetchSemanticsNodes().isNotEmpty()

    private fun shoot(name: String) {
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(dir).mkdirs()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
