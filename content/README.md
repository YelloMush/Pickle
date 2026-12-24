# Content

Everything the app teaches lives in this folder as plain JSON. You can add a song, fix a lesson or write a new exercise **without touching any Kotlin.**

| File | What's in it |
|---|---|
| [`songs.json`](songs.json) | Songs the tuner suggests after you tune, matched to the chords you know |
| [`path.json`](path.json) | The beginner path: stages → lessons, in order |
| [`exercises.json`](exercises.json) | Practice exercises: finger drills, scales, chord switches, strumming |
| [`tunings.json`](tunings.json) | Preset tunings |

The app reads these files at start-up. A test (`ContentTest`) checks all of them on every pull request. If something's wrong, the test names the file and the entry, e.g.

```
Problems in content/ (1):
  • songs.json, "Wonderwall": tuning "standrad" is not in tunings.json
```

Check before you open a pull request:

```bash
./gradlew :core:coach:test :core:dsp:test
```

## Ground rules

- **No tabs, lyrics or sheet music.** Songs are information only: title, artist, tuning, chord names. That keeps the app free of copyrighted material.
- **Keep the voice.** Short sentences, plain words, one idea per step. Explain like a friend sitting next to you, not a textbook.
- **Field names are strict.** A misspelled field (`"capoo"`) is an error, not silently ignored.
- **Chord names** the app understands: a root `A`–`G`, an optional `#`/`♯`/`b`/`♭`, and one of `""` (major), `m`, `7`, `maj7`, `m7`, `m7b5`, `°`/`dim`. Examples: `C`, `F#m`, `Bb7`, `Fmaj7`, `Bm7b5`.

---

## `songs.json`

```json
{
  "title": "Wonderwall",
  "artist": "Oasis",
  "tuning": "standard",
  "difficulty": 2,
  "chords": "Em7 G Dsus4 A7sus4",
  "coreChords": ["Em7", "G"],
  "techniques": "Strumming with a capo",
  "capo": 2
}
```

| Field | Required | Meaning |
|---|---|---|
| `title`, `artist` | ✓ | As they're usually written |
| `tuning` | ✓ | An `id` from `tunings.json` |
| `difficulty` | ✓ | 1 (first weeks) … 10 (advanced) |
| `chords` | ✓ | Shown as-is. Anything goes: `"Riff in G minor"`, `"D-based arpeggios"` |
| `coreChords` | | The main chords, as chord names (rules above). Used to match songs to what you can play. Leave out chords the app can't name (sus, add9, slash chords) |
| `techniques` | ✓ | A few words: `"Fingerpicking"`, `"Barre chords, solo"` |
| `capo` | | Fret, 0–12. Default 0 |

The tuner picks from the 3 best matches for the tuning you just tuned to, so songs in rarer tunings (Drop D, Open G…) are especially welcome.

## `path.json`

```
stages[]          title, goal, lessons[]
  lessons[]       one of: read · tune · chord · practice   (set by "type")
```

A stage opens once every lesson before it is done. A stage's number is its position in the file.

| `type` | Fields | Done when | Id |
|---|---|---|---|
| `read` | `id`, `title`, `summary`, `minutes`, `steps[]`, `chord`? | Marked done | `id` |
| `tune` | `id`, `title`, `summary`, `minutes`, `steps[]` | Marked done | `id` |
| `chord` | `chord`, `summary`, `tips[]` | Marked done, or its mic check passes | `learn_<chord>` |
| `practice` | `exercise`, `summary`, `minutes`, `pass`? (0.7), `title`? | The exercise's best score ≥ `pass` | `do_<exercise>` |

- `steps` are the cards you swipe through, one sentence or two each. On a `read` lesson, `chord` shows an example chord chart.
- A `chord` lesson needs a `chordCheck` for the same chord in `exercises.json`; that's its microphone check.
- `practice.title` overrides the exercise's own title; leave it out to use the exercise's.
- **Don't rename an existing lesson's `id`**: people's progress is saved by id.

## `exercises.json`

Two lists: `catalog` (the open-ended plan after the path, which counts toward your level) and `path` (only used by path lessons).

`after` lists the exercises that must be practised well before this one unlocks. It must never loop back on itself.

| `type` | Fields | Title / id |
|---|---|---|
| `spider` | `id`, `fingers` (1-4 once each), `fret`, `difficulty`, `after`?, `tip`? | "Finger exercise 1-2-3-4 · fret 5" |
| `scale` | `id`, `scale`, `shape`, `key`, `difficulty`, `after`?, `tempo`? (60), `tip`? | "Blues scale · shape 1" |
| `changes` | `a`, `b`, `target` (per minute), `difficulty`, `after`? | id `changes_<a>_<b>` |
| `progression` | `progression`, `key`, `difficulty`, `tempo`, `after`? | id `prog_<progression>_<key>` |
| `chordCheck` | `chord` | id `check_<chord>` |
| `strum` | `id`, `title`, `pattern`, `chord`?, `tempo`, `tip` | |
| `loop` | `id`, `chords[]`, `tempo` | "Play along: G – C – D" |

- `scale`: `minor_pentatonic` `major_pentatonic` `blues` `major` `natural_minor` `dorian` `phrygian` `lydian` `mixolydian` `locrian`, arpeggios `arp_major` `arp_minor` `arp_dim` `arp_maj7` `arp_dom7` `arp_min7` `arp_m7b5`. Arpeggios count as Arpeggios, the rest as Scales.
- `progression`: `I-IV-V-I` `I-V-vi-IV` `vi-IV-I-V` `I-vi-IV-V` `ii7-V7-Imaj7` `12-bar-blues` `i-bVII-bVI-bVII` `i-iv-v-i`.
- `strum.pattern`: 8 eighth-note slots, `D` down, `U` up, `-` hand moves but misses. `"D-DU-UDU"` is the campfire rhythm. No `chord` means open strings.
- `difficulty` 1–10 and `tempo` 30–240 BPM.
- **Don't rename an existing exercise's `id`** (including generated ones): progress is saved by id.

New scale types and progressions need Kotlin (in `core/theory`); open an issue if you want one.

## `tunings.json`

```json
{ "id": "drop_d", "name": "Drop D", "notes": ["D2", "A2", "D3", "G3", "B3", "E4"] }
```

`notes` go from the thickest string to the thinnest, in scientific pitch notation (`E2` is a guitar's low E; `#` or `b` for sharps and flats). Frequencies follow the A4 setting.
