<div align="center">

<p>
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/hero-dark.png">
  <source media="(prefers-color-scheme: light)" srcset="docs/readme/hero-light.png">
  <img src="docs/readme/hero-light.png" alt="Pickle: tune up in seconds, then learn guitar with a coach that listens" width="100%">
</picture>
</p>

<a href="https://github.com/YelloMush/Pickle/releases/latest"><img src="https://img.shields.io/github/v/release/YelloMush/Pickle?label=release&style=flat-square&labelColor=17151F&color=F7DD72" alt="Latest release"></a>
<img src="https://img.shields.io/badge/Android-8.0%2B-BFE6D6?style=flat-square&labelColor=17151F&logo=android&logoColor=white" alt="Android 8.0+">
<img src="https://img.shields.io/badge/ads-none-F5BCD9?style=flat-square&labelColor=17151F" alt="No ads">
<img src="https://img.shields.io/badge/internet-not%20needed-C9C2FA?style=flat-square&labelColor=17151F" alt="Works offline">
<a href="https://github.com/YelloMush/Pickle/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/YelloMush/Pickle/ci.yml?branch=main&label=tests&style=flat-square&labelColor=17151F&color=BFE6D6" alt="Tests"></a>
<a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-BCD2F5?style=flat-square&labelColor=17151F" alt="GPL-3.0"></a>
<img src="https://img.shields.io/badge/made%20with-Kotlin%20%2B%20Compose-FAD2B1?style=flat-square&labelColor=17151F&logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose">

<br><br>

<a href="https://github.com/YelloMush/Pickle/releases/latest"><img src="https://img.shields.io/badge/Download%20the%20APK-17151F?style=for-the-badge&logo=android&logoColor=white" alt="Download the Android APK" height="40"></a>

**[Website](https://yellomush.github.io/Pickle/)** · [See it in action](#see-it-in-action) · [Features](#features) · [Screenshots](#screenshots) · [Get the app](#get-the-app) · [Contribute](#contribute) · [Roadmap](#roadmap)

</div>

## Why this app

Most tuner apps are a needle buried under ads, and most "learn guitar" apps want a subscription
before you've played a single chord. This one is both, minus the annoying parts.

Open it, pluck a string, and the needle tells you in plain words which way to turn the peg. Once
you're in tune, it turns into a patient practice buddy: a short level check works out where you
are, then every day you get a small, doable plan. The app listens through the mic, so it knows
whether you actually nailed that chord change and adjusts tomorrow's plan to match.

No ads, no account, no sign-up, no tracking. It doesn't even have permission to use the internet.

## See it in action

<table>
<tr>
<td align="center" width="33%"><img src="docs/readme/demo-tuner.gif" alt="Tuning three strings: the needle settles and each string turns green" width="250"></td>
<td align="center" width="33%"><img src="docs/readme/demo-session.gif" alt="Opening today's session from the home screen and scrolling to the bonus practice" width="250"></td>
<td align="center" width="33%"><img src="docs/readme/demo-levelcheck.gif" alt="The seven-question level check placing a player at stage 1" width="250"></td>
</tr>
<tr>
<td align="center"><b>Tune up</b><br>Pluck a string, follow the needle until it goes green.</td>
<td align="center"><b>Today's session</b><br>A short checklist with points, a streak and a daily goal.</td>
<td align="center"><b>Level check</b><br>Seven quick questions, and you start at the right lesson.</td>
</tr>
</table>

## Features

**Tuning**

- Pluck any string and the app finds which one it is, or tap a string to tune just that one.
- A big needle plus plain words: "Tighten the string ↑", "Loosen a little ↓", "In tune ✓".
  Within 5 cents counts as in tune.
- Standard, Drop D, DADGAD, Open G and Half-step down, or make your own tuning.
- Fine-tune the reference pitch (A4 from 430 to 450 Hz) if you play along with a band or a record.
- Once all six strings are green, it suggests a song to play.

**Learning path**

- Six stages from "Before your first chord" to "Single notes and the blues", with 37 bite-sized
  lessons in between.
- Each lesson teaches one thing: where your fingers go, how to strum, how to switch chords.
  Finish it and the next one opens.
- Chord charts, finger numbers and tips that change depending on whether you play acoustic,
  electric or nylon strings.

**Daily practice**

- Tap **Today's practice** and you get a step-by-step session sized to the time you have
  (anywhere from 5 to 30 minutes).
- Every exercise earns points toward a daily goal. Reach it and your streak grows. Miss a day? A
  streak freeze, earned every 7 days, keeps the streak alive.
- When you're done, **Keep going** picks the exercises that will help you most right now: new
  stuff near your level, things you're about to forget, things you've almost got.
- It tells you when to stop. Bonus practice ends at twice your goal, because your fingers learn
  while you rest.
- An optional daily reminder at a different time each day inside a window you pick. Show up
  within 10 minutes for a bonus.

**Practice that listens**

- 47 exercises: finger warm-ups, scale runs, chord checks, chord switches against a timer,
  strumming in time and play-alongs.
- The mic checks your notes and timing, so the score is honest. The tempo goes up only when
  you're ready.
- Skills you haven't played in a while come back for a quick review before you forget them.

**Learn**

- A chord library with charts, plus 10 scales and 7 arpeggios drawn on the fretboard, in any key
  and any position.
- 8 common chord progressions you can practise in any key.
- 28 song suggestions picked for the chords you already know.

**Your phone, your data**

- Everything stays on your phone. There's no server, so there's nothing to sign in to.
- The microphone is only on while you're tuning or practising, and audio is never recorded or
  saved.
- Light and dark mode, and screen-reader labels on the controls.

## Screenshots

<table>
<tr>
<td><img src="docs/readme/screens/home.png" alt="Home: today's practice and the steps for the day" width="200"></td>
<td><img src="docs/readme/screens/session.png" alt="Today's session: daily goal ring, streak and the next step" width="200"></td>
<td><img src="docs/readme/screens/keep-going.png" alt="Keep going: bonus exercises picked for you" width="200"></td>
<td><img src="docs/readme/screens/tuner.png" alt="Tuner: the string is too low, tighten it" width="200"></td>
</tr>
<tr>
<td align="center">Home</td>
<td align="center">Today's session</td>
<td align="center">Keep going</td>
<td align="center">Tuner</td>
</tr>
<tr>
<td><img src="docs/readme/screens/path.png" alt="The whole learning path, six stages" width="200"></td>
<td><img src="docs/readme/screens/lesson.png" alt="A chord lesson with a chart and finger tips" width="200"></td>
<td><img src="docs/readme/screens/chord-check.png" alt="Chord check: the mic listens to your Em chord" width="200"></td>
<td><img src="docs/readme/screens/strum.png" alt="Strumming in time with a beat" width="200"></td>
</tr>
<tr>
<td align="center">Learning path</td>
<td align="center">Chord lesson</td>
<td align="center">Chord check</td>
<td align="center">Strumming</td>
</tr>
<tr>
<td><img src="docs/readme/screens/learn-chords.png" alt="Learn: chord library" width="200"></td>
<td><img src="docs/readme/screens/learn-scales.png" alt="Learn: scales on the fretboard" width="200"></td>
<td><img src="docs/readme/screens/tuner-dark.png" alt="Tuner in dark mode with a song suggestion" width="200"></td>
<td><img src="docs/readme/screens/session-dark.png" alt="Today's session in dark mode" width="200"></td>
</tr>
<tr>
<td align="center">Chords</td>
<td align="center">Scales</td>
<td align="center">Dark mode</td>
<td align="center">Dark mode</td>
</tr>
</table>

## Get the app

| | How |
|---|---|
| **Android 8.0 or newer** | Download the APK from the [latest release](https://github.com/YelloMush/Pickle/releases/latest), open it on your phone and allow "install unknown apps" when Android asks. |
| **Build it yourself** | Clone the repo, open it in Android Studio and press Run. Or `./gradlew :app:installDebug` with your phone plugged in. Details in [How it's built](docs/ARCHITECTURE.md#build-and-test). |
| **iPhone** | Not yet, sorry. |

### What it asks for

| Permission | Why |
|---|---|
| Microphone | To hear your guitar. Only while the tuner or an exercise is open; nothing is recorded. |
| Notifications | Only if you turn on the daily reminder. |
| Run at startup | So the daily reminder survives a phone restart. |

That's the whole list. No internet, no location, no contacts. The full
[privacy policy](https://yellomush.github.io/Pickle/privacy.html) is on the website.

## How it's built

Kotlin and Jetpack Compose, with the pitch detection, music theory and coaching logic kept in
plain Kotlin modules that are tested on their own. The tuner uses the YIN pitch detection
algorithm, and the coach tracks each skill with a simple mastery score and spaced repetition, so
reviews come back right before you'd forget.

Every song, lesson, exercise and tuning is a plain JSON file in [`content/`](content/), read by
the app at start-up and checked by a test on every change.

The long version, with diagrams and formulas, is in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Contribute

You don't need to code to make the app better. Everything it teaches lives in
[`content/`](content/) as plain JSON:

| Add or fix… | File |
|---|---|
| 🎵 Songs the tuner suggests | [`content/songs.json`](content/songs.json) |
| 🧭 Lessons on the beginner path | [`content/path.json`](content/path.json) |
| 🏋️ Finger drills, scales, chord switches, strums | [`content/exercises.json`](content/exercises.json) |
| 🎸 Preset tunings | [`content/tunings.json`](content/tunings.json) |

Open a file on GitHub, click ✏️, change it and propose the change. A test checks it within minutes
and points to the exact entry if something's off. The format is in [content/README.md](content/README.md),
and everything else (building the app, the ground rules) is in [CONTRIBUTING.md](CONTRIBUTING.md).

Not sure where to start? [Suggest a song](https://github.com/YelloMush/Pickle/issues/new?template=content.yml)
or [report a bug](https://github.com/YelloMush/Pickle/issues/new?template=bug_report.yml).
If you like the project, a ⭐ helps other guitarists find it.

Everyone taking part agrees to the [code of conduct](CODE_OF_CONDUCT.md). Found a security problem?
Please report it privately, as described in [SECURITY.md](SECURITY.md). What changed in each version is
in the [changelog](CHANGELOG.md).

## Roadmap

| Version | When | What's in it |
|---|---|---|
| v0.4 | Dec 2026 | The learning path, the level check and a daily routine |
| v0.5 | Dec 2026 | The pastel redesign, dark mode and the floating glass tab bar |
| v0.6 | Dec 2026 | Today's session with points, streaks, "Keep going" and the daily reminder |
| v0.6.1 | Dec 2026 | New name Pickle, songs and lessons as editable JSON, contributor guide and CI, a signed 2.5 MB release |
| next | soon | Smoother page transitions, more songs and lessons from contributors |

## Feedback

Found a bug, or have an idea? [Open an issue](https://github.com/YelloMush/Pickle/issues/new/choose);
the forms ask for what helps (your phone model, a screenshot).

## License

Pickle is free software, released under the [GNU GPL v3.0](LICENSE).
You can use it, study it, change it and share it. If you share a changed version, it has to stay
open source under the same license.

Copyright © 2026 Somraj Sarkar ([@YelloMush](https://github.com/YelloMush)). Made with Kotlin and a guitar.

The [Outfit](https://github.com/Outfitio/Outfit-Fonts) font is © The Outfit Project Authors,
under the [SIL Open Font License 1.1](app/src/main/assets/licenses/outfit-OFL.txt).

