package io.github.yellomush.pickle.ui.practice

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import io.github.yellomush.pickle.audio.AudioCapture
import io.github.yellomush.pickle.coach.CoachState
import io.github.yellomush.pickle.data.CoachRepository
import io.github.yellomush.pickle.data.SettingsRepository
import io.github.yellomush.pickle.data.TuningRepository
import io.github.yellomush.pickle.domain.TunerEngine
import io.github.yellomush.pickle.ui.navigation.PracticeDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Leaving the app mid-exercise must release the microphone and discard the unfinished run. */
@OptIn(ExperimentalCoroutinesApi::class)
class PracticePauseTest {

    private val dispatcher = StandardTestDispatcher()

    /**
     * A microphone that plays about 10 s of silence and reports whether it is open. Finite on
     * purpose: if pause() ever stops releasing the mic, the test fails instead of hanging.
     */
    private class SilentMic : AudioCapture {
        override val sampleRate = 44_100
        var open = false

        override fun chunks(): Flow<ShortArray> = flow {
            open = true
            try {
                repeat(460) {
                    emit(ShortArray(960))
                    delay(20)
                }
            } finally {
                open = false
            }
        }
    }

    private class MemoryStore<T>(initial: T) : DataStore<T> {
        private val state = MutableStateFlow(initial)
        override val data: Flow<T> = state
        override suspend fun updateData(transform: suspend (t: T) -> T): T = transform(state.value).also { state.value = it }
    }

    @BeforeEach fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterEach fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.viewModel(mic: SilentMic): PracticeViewModel {
        val prefs = MemoryStore<Preferences>(emptyPreferences())
        val vm = PracticeViewModel(
            PracticeDestination(exerciseId = "spider_1234_f5"),
            TunerEngine(mic, dispatcher),
            SettingsRepository(prefs),
            TuningRepository(prefs),
            CoachRepository(MemoryStore(CoachState())),
        )
        runCurrent()
        return vm
    }

    @Test
    fun `pause releases the microphone and returns to ready without scoring`() = runTest(dispatcher) {
        val mic = SilentMic()
        val vm = viewModel(mic)
        assertEquals(Phase.Ready, vm.ui.value.phase)

        vm.start()
        advanceTimeBy(200)
        assertTrue(mic.open, "mic should be listening during the exercise")
        assertEquals(Phase.Listening, vm.ui.value.phase)

        vm.pause()
        runCurrent()
        assertFalse(mic.open, "mic must be released when the app goes to the background")
        assertEquals(Phase.Ready, vm.ui.value.phase)
        assertNull(vm.ui.value.result, "an unfinished run is discarded, not scored")
    }

    @Test
    fun `pause outside an exercise does nothing`() = runTest(dispatcher) {
        val mic = SilentMic()
        val vm = viewModel(mic)
        vm.pause()
        runCurrent()
        assertEquals(Phase.Ready, vm.ui.value.phase)
        assertFalse(mic.open)
    }
}
