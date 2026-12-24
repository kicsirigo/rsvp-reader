<div align="center">

# RSVP Read

**Native Android Rapid Serial Visual Presentation (RSVP) Speed Reader**  
*Zero Tracking • ORP Focal Alignment • Focus Mode • AMOLED Optimized*

[![Version](https://img.shields.io/badge/Version-v1.4.0-7AA2F7?style=for-the-badge&logo=github&logoColor=white)](https://github.com/kicsirigo/rsvp-reader/releases/latest)
[![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%E2%80%9336)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![Tests](https://img.shields.io/badge/Tests-41%20Passing-2EA043?style=for-the-badge&logo=checkmarx&logoColor=white)](#build--test)
[![Privacy](https://img.shields.io/badge/Privacy-Zero%20Permissions-0F172A?style=for-the-badge&logo=shield&logoColor=white)](#privacy)

</div>

---

## Overview

**RSVP Read** is a minimalist, zero-distraction speed reader built natively for Android with **Kotlin**, **Jetpack Compose**, and **Material 3**. Instead of scanning left to right across lines of text, RSVP Read anchors every word on its **Optimal Recognition Point (ORP)** along a rock-steady center reticle — letting your eyes stay completely still while reading at **100–800 WPM**.

With **zero permissions, zero network calls, zero ads, and zero telemetry**, RSVP Read accepts pasted text or direct Android **Share** intents (`ACTION_SEND`) from any browser, article, or notes app.

---

## Screenshots

<div align="center">

| Dark Theme *(Paused · ORP Reticle & Context Strip)* | Focus Mode *(Playing · Dimmed Chrome, Warm-up & Speed Training)* |
| :---: | :---: |
| <img src="docs/screenshots/01_reader_dark.png" alt="RSVP Read - Dark Theme Paused" width="240" /> | <img src="docs/screenshots/02_reader_focus_playing.png" alt="RSVP Read - Focus Mode Playing with Speed Training" width="240" /> |

| Light Theme *(Warm Paper `#FAF4ED` & Berry ORP `#B43E5C`)* | Reading Settings *(Dark / Light, AMOLED, Warm-up, Speed Training, Size)* |
| :---: | :---: |
| <img src="docs/screenshots/03_reader_light.png" alt="RSVP Read - Light Theme" width="240" /> | <img src="docs/screenshots/04_settings_sheet.png" alt="RSVP Read - Reading Settings Sheet with Speed Training" width="240" /> |

</div>

---

## Key Features

- **EPUB, PDF, PRC & TXT Import** — Open DRM-free `.epub` books (native ZIP/OPF spine parser with chapter extraction), `.prc` / `.mobi` e-books (native PalmDB / PalmDOC LZ77 parser with chapter & HTML entity decoding), `.pdf` documents (offline `pdfbox-android` page-by-page extraction), and `.txt` files via Android's document picker or `ACTION_VIEW` / `ACTION_SEND` intents.
- **Resume Reading & Recent Documents** — Automatically persists your reading position locally and keeps your last **5 documents** with progress percentages for 1-tap resume across app restarts.
- **Scrubbable Progress Bar & Chapters / Pages Jump** — Tap or drag the progress bar to seek anywhere instantly, or open the **Chapters & Pages** sheet to jump directly between EPUB chapters or PDF pages.
- **Optimal Recognition Point (ORP) Alignment & Auto-Fit Scaling** — Punctuation-aware ORP calculation highlights the focal letter in coral (`#F7768E` / `#EB6F92`) locked on a Spritz-standard 36% horizontal reticle axis with automatic per-word font scaling so even long compound words never clip.
- **Natural Cadence & Punctuation Pauses** — Automatic timing multipliers pause naturally at sentence endings (`2.0×` for `. ! ?`), clauses (`1.4×` for `, ; :`), and long words (`1.25×` for 10+ characters).
- **15-Word Gentle Warm-Up Ramp** — Starts playback at `60%` of your target WPM and smoothly ramps up to `100%` over the first 15 words (with a live *Warm-up* badge, toggleable in Settings).
- **Speed Training Mode** — Automatically increases reading speed toward a **200–800 WPM** target using three presets: **Gentle** (`+10 / 500` words), **Steady** (`+15 / 350` words), and **Intense** (`+25 / 250` words). Speed step-ups wait for the next sentence boundary (with a 30-word safety cap for unpunctuated prose), begin right after the 15-word warm-up ramp, support `-10` word smart backoff (`1` step back, clamped to baseline WPM), update live via a compact top-bar progress badge (`current → target WPM`, switching to `target WPM` + checkmark when reached), and preserve your DataStore baseline WPM across manual overrides and restarts.
- **Focus Mode & Paused Context Strip** — Top and bottom chrome smoothly dim to `22%` opacity during playback so only the ORP stage commands attention; pausing reveals a fading 5–7 word context strip around your current word without shifting the reticle.
- **Live Speed Control & Effortless Navigation** — Adjust reading speed live from **100 to 800 WPM** in 25 WPM increments, tap anywhere on the word to play/pause, jump `±10` words, or restart instantly.
- **Share-to-Read & Clipboard Paste** — Send text directly via Android's system Share sheet (`ACTION_SEND` `text/plain`) or open the bottom sheet to paste from clipboard with a live word counter.
- **Dark & Light Themes + Pure AMOLED Black** — Switch smoothly between **Dark** (deep Rosé Pine night palette) and **Light** (eye-friendly warm paper `#FAF4ED` palette) with 600ms color transitions, adaptive system bar icons, an optional **Pure AMOLED `#000000`** toggle for Dark mode, and **Small / Medium / Large** word sizing.
- **Ergonomic Details** — Tabular numerals (`tnum`) prevent layout jitter on word/time/WPM counters, `FLAG_KEEP_SCREEN_ON` activates only during playback, playback auto-pauses when leaving the app, and unified monochrome vector icons keep the UI crisp with zero emojis.
- **Localization** — Full English (`en`) and Hungarian (`hu`) localization with strict Android Lint translation parity checks.

---

## Architecture

- **Language:** Kotlin 2.2 (JVM 21 toolchain)
- **UI:** Jetpack Compose + Material 3 (Edge-to-Edge, `ModalBottomSheet`, `CompositionLocal` theme provider)
- **State & Persistence:** `ViewModel`, `StateFlow`, `androidx.datastore:datastore-preferences`
- **Min / Target SDK:** API 26 (Android 8.0) / API 36 (Android 16)
- **Testing:** JUnit 4, Kotlin Coroutines Test, Robolectric (`GraphicsMode.NATIVE`), Compose UI Test

```text
app/src/main/java/com/rsvpread/app/
├── MainActivity.kt                    # Edge-to-edge host, ACTION_SEND share handler, wake-screen & ON_STOP auto-pause
├── data/
│   └── ReaderPreferences.kt           # DataStore persistence (WPM, warm-up, Speed Training, theme, Pure AMOLED, word size)
├── domain/
│   ├── RsvpToken.kt                   # Token model (text, delayMultiplier, orpIndex)
│   └── RsvpTokenizer.kt               # ORP calculation, sentence-end detection, timing, warm-up ramp & ETA estimator
└── ui/
    ├── ReaderScreen.kt                # Full-screen vertical gradient stage, Focus Mode dimming & wrapping top-bar badges
    ├── ReaderUiState.kt               # Immutable UI state, effectiveWpm, target-reached state & ETA
    ├── ReaderViewModel.kt             # Coroutine playback loop, Speed Training engine, backoff & DataStore hydration
    ├── components/
    │   ├── ControlsBar.kt             # Progress bar, Restart / ±10 / Play-Pause transport & 100–800 WPM slider
    │   ├── OrpWordDisplay.kt          # Center-locked ORP reticle, tap-to-toggle & paused 5–7 word context strip
    │   ├── ReaderIcons.kt             # Custom 24dp monochrome ImageVector icon set (including Training)
    │   ├── SettingsSheet.kt           # Theme swatches, Pure AMOLED, Warm-up, Speed Training controls & word size
    │   └── TextInputSheet.kt          # Multiline input sheet with live word count, clipboard paste & clear
    └── theme/
        ├── ReaderTheme.kt             # Dark & Light palettes, Pure AMOLED, adaptive system bars & 600ms animations
        └── Type.kt                    # Typography & tabular numeral (tnum) text styles
```

---

## Build & Test

### Prerequisites
- **JDK 21**
- **Android SDK** with Platform API 36

### Commands
```bash
# Run all 41 unit, Compose UI & Robolectric screenshot tests
./gradlew testDebugUnitTest

# Run Android Lint checks (including translation parity)
./gradlew lintDebug

# Build Debug APK
./gradlew assembleDebug

# Build R8-minified Release APK
./gradlew assembleRelease
```

### Automated Test Coverage
The test suite includes **41 automated tests** across 4 suites:
- **`RsvpTokenizerTest`** — Punctuation-aware ORP alignment, timing multipliers (`.!?`, `,;:`, long words), 15-word warm-up ramp math, and remaining time estimation.
- **`ReaderViewModelTest`** — DataStore hydration & real DataStore Speed Training persistence, warm-up + training sequencing, sentence-boundary step-ups, 30-word unpunctuated safety cap, `-10` smart backoff, manual WPM override, restart/document-load resets, `±10` navigation, and preference persistence.
- **`DocumentImportAndLibraryTest`** — Native EPUB ZIP/OPF parsing & chapter indexing, native PRC/Mobipocket LZ77 decompression & DRM detection, TXT parsing, max-5 recent document persistence & eviction, progress seeking, chapter jumping, and resume-on-restart.
- **`ReaderUiAndScreenshotTest`** — Robolectric Compose UI flows (initial render, play/pause + Focus Mode warm-up & training badges, `±10` stepping & restart, Chapters sheet jump, Settings theme/AMOLED/Speed Training toggle & Hungarian pace layout verification, Text Input custom text loading) plus full-window visual screenshot verification.

---

## Privacy

**RSVP Read requires zero Android permissions.**
- No internet access, no analytics, no crash reporters, and no ads.
- Recent documents (up to 5) and reading progress are stored strictly on-device in app-private storage, never uploaded anywhere.
- Reading preferences (WPM, theme, Pure AMOLED, warm-up toggle, Speed Training settings, word size) are stored locally on-device using **Jetpack DataStore**.
