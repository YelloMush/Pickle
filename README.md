# Guitar Tuner

Ad-free, offline guitar tuner for Android. Kotlin + Jetpack Compose (from Step 3).

## Modules

| Module | Type | Contents |
|---|---|---|
| `:core:dsp` | Pure Kotlin/JVM | YIN pitch detector, noise gate, smoother, note math, tunings |
| `:app` | Android (Step 3) | AudioRecord capture, ViewModels, Compose UI |

## Signal chain (`:core:dsp`)

```
PCM16 chunks ─► toFloatSamples ─► SlidingWindow(2784, hop 1024) ─► PitchPipeline
                                                                    ├─ NoiseGate     (−45 / −50 dBFS hysteresis)
                                                                    ├─ YinPitchDetector (W = 2048, 60–1200 Hz, θ = 0.10)
                                                                    └─ PitchSmoother (median-5 → EMA α = 0.35, in cents)
```

## Running the tests

```bash
./gradlew :core:dsp:test
```

The HTML report is written to `core/dsp/build/reports/tests/test/index.html`.
