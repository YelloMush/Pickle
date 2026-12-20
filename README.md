# Guitar Tuner

Ad-free, offline guitar tuner for Android. Kotlin + Jetpack Compose, Material 3.
Only permission: microphone. No INTERNET permission (stripped in the manifest).

## Modules

| Module | Type | Contents |
|---|---|---|
| `:core:dsp` | Pure Kotlin/JVM | YIN pitch detector, noise gate, smoother, note math, tunings |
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

## Build and test

```bash
./gradlew :core:dsp:test            # DSP unit tests (plain JVM)
./gradlew :app:testDebugUnitTest    # engine tests + Robolectric launch smoke tests
./gradlew :app:assembleDebug        # → app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug         # install on a USB-connected phone
```

Requires JDK 17+ and Android SDK platform 37.2 (Android Studio installs it on sync).
