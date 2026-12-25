# How it's built

The technical side of [Pickle](../README.md): modules, the signal chain,
the coach's model, and how to build and test. Kotlin + Jetpack Compose, Material 3.
Only permission: microphone. No INTERNET permission (stripped in the manifest).

## Modules

| Module | Type | Contents |
|---|---|---|
| `:core:dsp` | Pure Kotlin/JVM | YIN pitch detector, noise gate, smoother, note math, tunings |
| `:core:theory` | Pure Kotlin/JVM | Note spelling, scales/modes/arpeggios, fretboard positions + fingerings, chord shapes, progressions |
| `:core:coach` | Pure Kotlin/JVM | Note-event detection, practice scoring, adaptive coach (mastery, tempo, spaced repetition, unlocks), songs |
| `content/` | JSON | Songs, path lessons, exercises, tunings ([format](../content/README.md)) |
| `:app` | Android | AudioRecord capture, TunerEngine, DataStore repositories, ViewModels, Compose UI |

## Signal chain (`:core:dsp`)

```
PCM16 chunks ─► toFloatSamples ─► SlidingWindow(2784, hop 1024) ─► PitchPipeline
                                                                    ├─ NoiseGate     (−45 / −50 dBFS hysteresis)
                                                                    ├─ YinPitchDetector (W = 2048, 60–1200 Hz, θ = 0.10)
                                                                    └─ PitchSmoother (median-5 → EMA α = 0.35, in cents)
```

## Content (`content/`, `Content.kt`)

```
content/tunings.json   ──Sync──▶ :core:dsp   classpath /content/   ──▶ Tunings.PRESETS
content/{songs,exercises,path}.json ──▶ :core:coach /content/ ──▶ SongCatalog · ExerciseCatalog · LearningPath
```

- **Packaging:** each module's `contentResources` Sync task copies only its own files into a generated resource dir, so the APK holds each file once (`/content/*.json`).
- **Format:** authoring types (`SongDef`, `ExerciseDef`, `LessonDef`) are kotlinx.serialization classes; polymorphic lists use `"type"` as discriminator; `ignoreUnknownKeys = false`, so a typo fails. `toX()` expands patterns: `changes{a,b}` → id `changes_a_b`, title `Chord switch: a ↔ b`; `chord{c}` → lesson `learn_c` + check `check_c`; stage number = index.
- **Load:** eager, in each catalog object's initializer (≈ 30 kB, once per process). A conversion error is rethrown as `content/<file>, <entry>: <reason>`.
- **Validation:** `ContentCheck.problems()` returns every issue at once: unique ids; `after` ⊆ ids and acyclic (DFS); chords parse and have a shape; scale/progression/tuning ids resolve; path lessons' exercises exist; ranges (difficulty 1–10, tempo 30–240, capo 0–12, pass 0.1–1). `ContentTest` asserts it's empty; CI runs it on every PR.
- **Ids are storage keys** (`CoachState.skills`, `lessonsDone`): renaming one orphans saved progress.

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

## Beginner path (`LearningPath`, `Placement`, `DailyRoutine`)

Structure follows the common order of beginner guitar courses: basics → two easy chords →
one-minute changes → strumming → more open chords → songs → single notes. Lesson text is original.

| Stage | Content |
|---|---|
| 0 | Guitar parts, posture, tuning, chord charts, first down strums |
| 1 | Em, Am · Em↔Am changes · play-along |
| 2 | D, A, E · changes · down-up strumming · A–D–E |
| 3 | G, C · changes · D-DU-UDU rhythm · G–C–D |
| 4 | Dm · changes · four-chord loops · first songs |
| 5 | Finger drill, minor pentatonic, E7/A7/D7, 12-bar blues → open-ended coach |

```
stage k open        ⇔ all lessons of stages < k done
Read/Tune done      ⇔ marked done
ChordLearn done     ⇔ marked done ∨ best(check_c) ≥ 0.7        (mic check, string by string)
Practice done       ⇔ best(exercise) ≥ pass                   (changes: pass ∈ {0.6, 0.67} of target)
placement           known c → m(check_c) = 0.8;  changes a↔b known: InTime → best 1, Slowly → best = pass
                    never lowers an existing record;  years ∧ 8 chords ∧ in time → path complete
routine             tune(1′) → new lesson → changes(2′) → strum(3′) → play-along(3′) → review(2′) → riffs(4′) → coach(4′)
                    first two always; rest added in order while Σ minutes ≤ daily budget
```

## Momentum: points, streak, feed (`Momentum`, `Feed`)

```
practice XP     xp = round(10 · min(e) · (0.5 + 0.5·q)) · 0.5ⁿ        n = repeats of e today
                q ∈ [0,1] session score;  self-rated ⇒ q ≤ 0.7 (mic-checked earns more)
bonuses         personal best +15, faster tempo +5 (mic-checked only), unlock +20,
                lesson +10, all strings tuned +10/day, on-time check-in +10/day
daily goal      G = 8 · minutesPerDay                    (15 min ⇒ 120 XP)
streak          consecutive days with XP ≥ G; frozen days count
freeze          +1 when streak ≡ 0 (mod 7) on reaching G, max 2;
                on open: missed days k ≤ freezes ⇒ spend k, streak survives (idempotent)
feed value      v(e) = base(e) · affinity · 0.7^skips · 1.25[behind goal] · 0.4^(times today)
                base: new 0.8·zpd(d) │ due 0.3 + 1.2(1 − R) │ m∈[0.3,0.8) 1 − |m − 0.6| │ else 0.1
                10 % of slots: a random eligible item (hash(day·31 + k)), tagged "Something different"
feed cap        empty once XP ≥ 2G: a stopping point, spaced practice beats one long session
```

Rewards only come from playing; there are no random loot drops, no countdown timers and no
infinite scroll. Today's new lesson stays in the routine once done (shown ✓) and the next one
is offered at the top of "Keep going".

## Daily guitar moment (`reminder/GuitarMoment.kt`)

```
window [s, e)   chosen in Settings (default 18:00–21:00, ≥ 30 min)
moment(day)     s + floorMod(SplitMix64(epochDay), e − s)        same on every device restart
alarm           AlarmManager.setAndAllowWhileIdle (inexact, no exact-alarm permission)
fires           notify iff XP_today < G, then book tomorrow; rebooked on boot / update / TZ change
on time         app opened in [moment, moment + 10 min) ⇒ +10 XP once
```

Needs POST_NOTIFICATIONS (asked when the toggle is switched on, Android 13+) and
RECEIVE_BOOT_COMPLETED. Still no INTERNET permission: everything is local.

## Design system (`ui/theme`, `ui/components/Pastel.kt`)

| Token | Light | Dark |
|---|---|---|
| background | cream `#FBF6EC` | `#0A0A0A` (neutral, no tint) |
| paper (`glass`) | `#FFFFFF` | `#1A1A1A` |
| ink (text on pastels, pills) | `#17151F` | `#17151F` |
| primary | ink | cream `#F6F0E3` |
| pastels | yellow `F7DD72` · pink `F5BCD9` · lilac `C9C2FA` · mint `BFE6D6` · peach `FAD2B1` · coral `F6A39A` · sage `C6D79A` · sky `BCD2F5` | same hues, ~8 % deeper |

- **Type:** Outfit (Light → ExtraBold), bundled as `res/font/outfit_*.ttf`; no downloadable fonts, so the app stays offline. Licence: SIL OFL 1.1, `assets/licenses/outfit-OFL.txt`.
- **Shapes:** 10 / 14 / 20 / 28 / 32 dp; pills and round buttons use `CircleShape`.
- **Components:** `PastelCard`, `RoundIconButton`, `BackButton`, `DisplayTitle` (bold line + light line), `FlowerBadge` on `ScallopShape` with r(θ) = R·(1 − d + d·cos nθ), `ProgressRing`, `InkButton`.
- **Colour roles:** each area keeps one pastel: stage k ↦ `pastel.cycle(k)`, routine tiles by step type, tab bar Practice = lilac, Tune = yellow, Learn = mint.
- **Meaning stays semantic:** the gauge, string chips and fretboard keep red → amber → green and the degree colours; pastels are decoration only.
- **Tab bar:** floating glass capsule (`GlassTabBar`, `ui/components/Glass.kt`). `glassSource` records the screen into a RenderNode; `glassBackdrop` redraws it behind the bar shifted by Δ = pos(bar) − pos(source) and blurred (`BlurEffect`, 28 dp, API 31+), then a tint (white 55 % / #1E1E1E 55 %) and a light rim. Android ≤ 11: tint at 90 %, no blur. A lens pill springs to the selected tab. Tab screens add `LocalBottomBarInset` to their bottom padding so content scrolls under the bar.
- **Chord charts** draw with `LocalContentColor`, so they read on cream, paper and pastels in both themes.

## Build and test

```bash
./gradlew test                      # every module: what CI runs
./gradlew :core:coach:test --tests '*Content*'   # content check only (seconds)
./gradlew :core:dsp:test            # DSP unit tests (plain JVM)
./gradlew :app:testDebugUnitTest    # engine tests + Robolectric launch smoke tests
./gradlew :app:assembleDebug        # → app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:installDebug         # install on a USB-connected phone
```

Requires JDK 17+ (CI uses 21) and Android SDK platform 37.2 (Android Studio installs it on sync).

CI (`.github/workflows/ci.yml`): content check → `./gradlew test` → `:app:assembleDebug`, on pushes to `main` and every PR; test reports are uploaded on failure.

Preview screenshots (Robolectric native graphics, no emulator):

```
./gradlew :app:testDebugUnitTest -PscreenshotDir=$PWD/shots --tests '*ScreenshotTest*'
```

README images (hero banners, demo GIFs, screenshot gallery) are built from those renders:

```
./gradlew :app:testDebugUnitTest -PscreenshotDir=$PWD/shots --tests '*ScreenshotTest*' --tests '*ReadmeMediaTest*'
python3 tools/readme_media.py $PWD/shots      # → docs/readme/ (needs Pillow)
```

## Releases (`.github/workflows/release.yml`)

Publishing a GitHub release with tag `vX.Y.Z` (or *Run workflow* with a tag) builds
`:app:assembleRelease` from that tag and attaches `Pickle-X.Y.Z.apk` + `.sha256`.

| Step | Guard |
|---|---|
| tag ↔ `versionName` | fails if they differ |
| keystore | `PICKLE_KEYSTORE_BASE64` secret → `$RUNNER_TEMP`, deleted afterwards |
| build | `./gradlew test :app:assembleRelease` (R8 minify + resource shrinking) |
| verify | fails if signed by `CN=Android Debug`, debuggable, or requesting `INTERNET` |

Signing reads `PICKLE_KEYSTORE`, `PICKLE_KEYSTORE_PASSWORD`, `PICKLE_KEY_ALIAS`, `PICKLE_KEY_PASSWORD`
from the environment (`app/build.gradle.kts`); without them a release build is unsigned. The keystore
is never committed. Losing it means no update can install over existing installs.

## Website (`site/`)

Static HTML/CSS (no framework, no third-party requests from visitors' browsers), published to GitHub
Pages by `.github/workflows/pages.yml`.

| Trigger | Why |
|---|---|
| push to `main` touching `site/`, `docs/readme/`, `tools/site_data.py` | content changed |
| `issues` opened/closed/labelled/edited | refresh "Good first tasks" |
| daily cron (05:23 UTC) | refresh contributors |

Build: `site/` → `_site/`, `docs/readme/` → `_site/media/`, then `tools/site_data.py` replaces the
`<!-- data:NAME -->…<!-- /data:NAME -->` blocks in `index.html`:

| Block | Source (GitHub REST, `GITHUB_TOKEN`) | Fallback |
|---|---|---|
| `issues` | open issues labelled `good first issue` ∪ `help wanted`, ≤ 6 | "No open starter tasks" + links |
| `contributors` | `/contributors` (users, no bots); avatars saved to `media/people/` | owner initial |
| `dev-avatar` | owner's avatar | initial "S" |

Avatars are downloaded at build time, so the page loads nothing from GitHub. Any API failure keeps the
fallback and the deploy still succeeds. `social-preview.png` (1280×640, from `tools/readme_media.py`)
is the `og:image` and the GitHub social preview. `404.html` uses absolute `/Pickle/` paths because Pages
serves it at any depth.

Preview locally (the data step is optional and needs network):

```
cp -r docs/readme site/media && python3 -m http.server -d site 8000   # site/media is git-ignored
```
