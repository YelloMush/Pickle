# Guitar Tuner

Ad-free, offline guitar tuner for Android. Kotlin + Jetpack Compose, Material 3.
Only permission: microphone. No INTERNET permission (stripped in the manifest).

## Modules

| Module | Type | Contents |
|---|---|---|
| `:core:dsp` | Pure Kotlin/JVM | YIN pitch detector, noise gate, smoother, note math, tunings |
| `:core:theory` | Pure Kotlin/JVM | Note spelling, scales/modes/arpeggios, fretboard positions + fingerings, chord shapes, progressions |
| `:core:coach` | Pure Kotlin/JVM | Note-event detection, practice scoring, adaptive coach (mastery, tempo, spaced repetition, unlocks), songs |
| `:app` | Android | AudioRecord capture, TunerEngine, DataStore repositories, ViewModels, Compose UI |

## Signal chain (`:core:dsp`)

```
PCM16 chunks ─► toFloatSamples ─► SlidingWindow(2784, hop 1024) ─► PitchPipeline
                                                                    ├─ NoiseGate     (−45 / −50 dBFS hysteresis)
                                                                    ├─ YinPitchDetector (W = 2048, 60–1200 Hz, θ = 0.10)
                                                                    └─ PitchSmoother (median-5 → EMA α = 0.35, in cents)
```

## App architecture

```
AudioRecordCapture (IO) ─► TunerEngine (Default) ─► TunerViewModel ─► Compose
   cold Flow<ShortArray>    Flow<PitchResult>        TunerSession → AudioState
SettingsRepository / TuningRepository (DataStore) ─► TunerConfig (tuning, mode, A4)
```

The mic is open only while the tuner screen collects `TunerViewModel.audio`
(`WhileSubscribed(1 s)`); backgrounding the app releases it.

## Coach model (`:core:coach`)

```
mastery     m ← m + 0.35 (s − m)                       s = session score ∈ [0, 1]
tempo       s ≥ 0.9 ∧ pace ≥ 0.9·target → +5 BPM;  s < 0.7 → −5 BPM
memory      R(Δt) = exp(−Δt / S);  s ≥ 0.8: S ← S(1.5 + 1.5s) (≤ 90 d), else S/2;  review when R < 0.85
unlock      all prerequisites m ≥ 0.7
new items   zpd(d) = exp(−(d − (L + 1))² / 2)
preference  affinity → 1.3 when practised (rate 0.1), → 0.7 when skipped (rate 0.2)
level       L = 1 + Σ m·difficulty / 6  (≤ 10)
```

Listened exercises: mic → `PitchResult` → `NoteEventDetector` → `PracticeTracker` → `PracticeResult`
→ `Coach.record`. State persists as JSON (`coach.json`, DataStore).

## Build and test

```bash
./gradlew :core:dsp:test            # DSP unit tests (plain JVM)
./gradlew :app:testDebugUnitTest    # engine tests + Robolectric launch smoke tests
./gradlew :app:assembleDebug        # → app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug         # install on a USB-connected phone
```

Requires JDK 17+ and Android SDK platform 37.2 (Android Studio installs it on sync).

Preview screenshots (Robolectric native graphics, no emulator):

```
./gradlew :app:testDebugUnitTest -PscreenshotDir=$PWD/shots --tests '*ScreenshotTest*'
```
