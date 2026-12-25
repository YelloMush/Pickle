# Changelog

All notable changes to Pickle. Dates are when a version was finished.

## Unreleased (v0.7)

Nothing yet beyond v0.6.1.

## v0.6.1 · Pickle

- **New name: Pickle.** The app, the package id (`io.github.yellomush.pickle`) and the website all use it. Android sees it as a new app: **uninstall the old "Tuner" or v0.6.0 build first.** Progress from those builds doesn't carry over.
- **A proper release build:** signed with the project's own release key, shrunk from 16 MB to about 2.3 MB, and no longer debuggable. Future updates install over it.
- **Privacy:** leaving the app in the middle of a listening exercise now releases the microphone at once (the unfinished run is discarded), so Android's "mic in use" indicator turns off.
- **Content as data.** Every song, lesson, exercise and tuning lives in [`content/`](content/) as JSON, so you can change them without Kotlin. A test checks every change.
- **Built in the open.** Contributor guide, code of conduct, security policy, issue forms, pull request template, CI on every pull request, Dependabot.

## v0.6.0 · 2026-12-24 · Today's session

The first public release.

- Today's session: a short checklist sized to your time, with points, a daily goal and a streak (plus a weekly streak freeze)
- "Keep going": bonus exercises that help most right now, and a nudge to stop once you've done enough
- An optional daily "guitar moment" reminder, at a different time each day inside the window you pick

## Before the first release

- **v0.5**: pastel redesign, settings on every tab, a neutral dark mode and the floating glass tab bar
- **v0.4**: the beginner path (6 stages, 37 lessons), the level check and a daily routine
- **v0.3**: plain language throughout; the tuner says "tighten a little ↑" instead of showing cents
- **v0.2**: the practice coach (exercises that listen, mastery, tempo, spaced repetition), Explore and a new look
- **v0.1**: the tuner: YIN pitch detection, preset and custom tunings, adjustable A4
