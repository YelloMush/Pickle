package io.github.yellomush.pickle.ui

import android.Manifest
import android.app.Application
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.yellomush.pickle.MainActivity
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.coach.ExerciseCatalog
import io.github.yellomush.pickle.coach.PracticeResult
import io.github.yellomush.pickle.coach.Rating
import io.github.yellomush.pickle.coach.SessionOutcome
import io.github.yellomush.pickle.coach.SongCatalog
import io.github.yellomush.pickle.data.ThemeMode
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
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Frame sequences for the README's demo GIFs (tools/readme_media.py turns them into GIFs).
 * Skipped unless -PscreenshotDir is given; frames go to <dir>/frames/<sequence>/NNN.png.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w393dp-h851dp-notnight-xhdpi")
class ReadmeMediaTest {
    @get:Rule
    val compose = createEmptyComposeRule()
    private var scenario: ActivityScenario<MainActivity>? = null
    private val dir = System.getProperty("screenshotDir").orEmpty()
    private val counters = mutableMapOf<String, Int>()

    @Before
    fun setUp() {
        assumeTrue(dir.isNotEmpty())
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val c = (app as TunerApp).container
        runBlocking {
            c.settingsRepository.setThemeMode(ThemeMode.Light)
            fun listened(correct: Int, of: Int, bpm: Double) =
                SessionOutcome.Listened(PracticeResult(of, correct, of - correct, 0, true, bpm, 0.9, 8.0))
            repeat(3) { c.coachRepository.record(ExerciseCatalog.byId("spider_1234_f5")!!, listened(47, 47, 66.0)) }
            c.coachRepository.record(ExerciseCatalog.byId("changes_Em_Am")!!, SessionOutcome.ChordChanges(21))
            c.coachRepository.record(ExerciseCatalog.byId("prog_I-IV-V-I_G")!!, SessionOutcome.SelfRated(Rating.SomeBuzz))
        }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    /** The needle settling as two strings are tuned, then all six green with a song to play. */
    @Test
    fun tunerSequence() {
        val tuning = Tunings.STANDARD
        val config = TunerConfig(tuning, TargetMode.Auto, NoteMath.DEFAULT_A4, Tunings.PRESETS)
        val activity = ActivityScenario.launch(ComponentActivity::class.java)
        fun frame(string: Int, cents: Double, tuned: Set<Int>, withSong: Boolean = false) {
            val target = NoteMath.frequencyOf(tuning.strings[string])
            val reading = NoteReading(target * 2.0.pow(cents / 1200), string, tuning.strings[string], target, cents, tuning.strings[string])
            val inTune = kotlin.math.abs(cents) <= 5
            val audio = AudioState.Running(TunerSnapshot(reading, isLive = true, inTune = inTune, lockCount = 0, levelDb = -26.0))
            activity.onActivity {
                it.setContent {
                    TunerTheme(ThemeMode.Light) {
                        GradientBackground {
                            TunerContent(
                                config, audio, tuned, if (withSong) SongCatalog.ALL.first() else null,
                                {}, {}, {}, {}, Modifier.systemBarsPadding(),
                            )
                        }
                    }
                }
            }
            shoot("tuner")
        }
        /** A peg being turned: eases from [from] cents to ~0 with a small overshoot. */
        fun sweep(string: Int, from: Double, tunedBefore: Set<Int>) {
            val steps = 14
            for (i in 0..steps) {
                val t = i / steps.toDouble()
                val ease = 1 - (1 - t).pow(3)
                val overshoot = if (i == steps - 2) -0.12 * from else 0.0
                frame(string, (from * (1 - ease) + overshoot).let { (it * 10).roundToInt() / 10.0 }, tunedBefore)
            }
            repeat(4) { frame(string, 0.6, tunedBefore + string) }
        }
        sweep(0, -38.0, emptySet())
        sweep(1, 27.0, setOf(0))
        sweep(2, -19.0, setOf(0, 1))
        repeat(6) { frame(5, 0.3, (0..5).toSet(), withSong = true) }
        activity.close()
    }

    /** Level check, then home → tap "Today's practice" → scroll the session down to the feed. */
    @Test
    fun appSequence() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(5_000) { exists("Have you played guitar before?") }
        shoot("levelcheck")
        fun choose(text: String, next: Boolean = true) {
            compose.onNodeWithText(text).performScrollTo().performClick()
            shoot("levelcheck")
            if (next) compose.onNodeWithText("Next").performClick()
        }
        choose("Some: 3 to 12 months")
        shoot("levelcheck")
        choose("Em", next = false)
        choose("Am", next = false)
        compose.onNodeWithText("Next").performClick()
        shoot("levelcheck")
        choose("Slowly, with pauses")
        choose("Yes, I know where my fingers go")
        choose("Acoustic (steel strings)")
        choose("Strum songs (maybe sing along)")
        choose("15 minutes")
        compose.waitUntil(5_000) { exists("You'll start at stage 1") }
        repeat(3) { shoot("levelcheck") }
        compose.onNodeWithText("Let's go").performClick()

        compose.waitUntil(5_000) { exists("Today's practice") }
        repeat(3) { shoot("session") }
        scrollBy(16, 60f, "session")
        scrollBy(16, -60f, "session")
        compose.onNodeWithText("Today's practice").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(5_000) { exists("Today's session") }
        repeat(4) { shoot("session") }
        scrollBy(48, 70f, "session")
        repeat(4) { shoot("session") }
    }

    private fun scrollBy(steps: Int, dp: Float, sequence: String) {
        val px = dp * 2 // xhdpi
        repeat(steps) {
            compose.onNode(hasScrollToNodeAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, px) }
            shoot(sequence)
        }
    }

    private fun exists(text: String) = compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()

    private fun shoot(sequence: String) {
        compose.waitForIdle()
        val n = counters.getOrDefault(sequence, 0)
        counters[sequence] = n + 1
        val out = File(dir, "frames/$sequence").apply { mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(out, "%03d.png".format(n)).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
