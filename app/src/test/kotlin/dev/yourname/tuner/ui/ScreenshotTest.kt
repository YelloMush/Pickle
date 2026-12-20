package dev.yourname.tuner.ui

import android.Manifest
import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.Modifier
import dev.yourname.tuner.coach.Song
import dev.yourname.tuner.coach.SongCatalog
import dev.yourname.tuner.dsp.NoteMath
import dev.yourname.tuner.dsp.NoteReading
import dev.yourname.tuner.dsp.TargetMode
import dev.yourname.tuner.dsp.TunerSnapshot
import dev.yourname.tuner.dsp.Tunings
import dev.yourname.tuner.ui.theme.GradientBackground
import dev.yourname.tuner.ui.theme.TunerTheme
import dev.yourname.tuner.ui.tuner.AudioState
import dev.yourname.tuner.ui.tuner.TunerConfig
import dev.yourname.tuner.ui.tuner.TunerContent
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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.yourname.tuner.MainActivity
import dev.yourname.tuner.TunerApp
import dev.yourname.tuner.coach.ExerciseCatalog
import dev.yourname.tuner.coach.PracticeResult
import dev.yourname.tuner.coach.Rating
import dev.yourname.tuner.coach.SessionOutcome
import dev.yourname.tuner.data.ThemeMode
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
@Config(sdk = [36], qualifiers = "w393dp-h851dp-xhdpi")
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
            c.settingsRepository.setThemeMode(ThemeMode.Dark)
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

    @Test
    fun screens() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitForIdle()
        compose.onNodeWithText("Coach").performClick()
        compose.waitUntil(5_000) { compose.exists("Today's plan") }
        shoot("2-coach")
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Song to learn"))
        shoot("3-coach-plan")

        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Start"))
        compose.onAllNodes(hasText("Start")).onFirst().performClick()
        compose.waitUntil(5_000) {
            listOf("Start listening", "Start 60-second timer", "Start play-along").any { compose.exists(it) }
        }
        shoot("4-practice")
        scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }

        compose.waitUntil(5_000) { compose.exists("Explore") }
        compose.onNodeWithText("Explore").performClick()
        compose.waitUntil(5_000) { compose.exists("A Minor pentatonic") }
        shoot("5-explore-scales")
        compose.onNode(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .performScrollToNode(hasText("Practise this position"))
        compose.onNodeWithText("Practise this position").performClick()
        compose.waitUntil(5_000) { compose.exists("Start listening") }
        shoot("7-practice-scale")
        scenario?.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitUntil(5_000) { compose.exists("Chords") }
        compose.onNodeWithText("Chords").performClick()
        compose.waitUntil(5_000) { compose.exists("I – IV – V – I") }
        shoot("6-explore-chords")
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

    private fun ComposeTestRule.exists(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun shoot(name: String) {
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(dir).mkdirs()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
