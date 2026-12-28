<div align="center">
  <img src="android/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="Interval Timer app icon" width="96" height="96" />
  <h1>Interval Timer</h1>
  <p>Minimalist, high-contrast interval timer and workout routine builder powered by a single cross-platform specification — zero backend, zero accounts, 100% local-first.</p>
</div>

---

## Overview

**Interval Timer** is designed for gym floors, outdoor sprints, and focused home workouts where instant legibility and reliable timing matter most. Built around a shared domain specification ([`spec/rules.md`](spec/rules.md) for v1 and [`spec/rules.v2.md`](spec/rules.v2.md) for v2), JSON Schemas ([`spec/routine.schema.json`](spec/routine.schema.json), [`spec/routine.v2.schema.json`](spec/routine.v2.schema.json)), and cross-platform test vectors ([`spec/test-vectors.json`](spec/test-vectors.json), [`spec/test-vectors.v2.json`](spec/test-vectors.v2.json)), it delivers consistent interval expansion, monotonic drift-free timing, and offline-first persistence across platforms.

## Download & Install

### Android (APK)
1. Open the [**GitHub Releases**](https://github.com/sergiovlezh/interval-timer/releases/latest) page on your Android device (Android 8.0 / API 26 or newer).
2. Download the signed `interval-timer-android-v*.apk` asset (and optionally verify its checksum with `SHA256SUMS.txt`).
3. Tap the downloaded APK and allow installation from your browser or file manager if prompted.

### Web App / PWA (iOS, Android & Desktop)
- Open [**interval-timer.amplify.app**](https://interval-timer.amplify.app/) directly in your browser.
- Works offline after the first visit and can be installed to your home screen via **Menu → Install App** (or **Share → Add to Home Screen** on iOS Safari).

Legal & privacy documentation: [Privacy Policy](https://sergiovlezh.github.io/interval-timer/privacy.html) · [Terms of Use](https://sergiovlezh.github.io/interval-timer/terms.html).

## Features

- **Quick Builder & 5-Part Exercise Timers:** Configure optional Preparation, Sets, Work, Rest, and optional Cool Down durations via ergonomic `+/-` steppers or a Samsung Clock-style wheel duration picker, with optional skip-final-rest behavior on the last set.
- **Groups & Multi-Round Routines:** Build named sequences combining Exercise Timers and Standalone Time Blocks (e.g., warm-up, hydration, setup, or mobility), repeat them across multiple rounds, pin favorite timers to quick-access chips, and inspect or jump steps in the live **Routine Queue** drawer. Across **Web & Android (v2.0.0)**, routines also support dedicated `Start` / `Main` / `End` zones, 2-level nested compound groups (e.g., specific exercises inside Warm-up and Stretch blocks), a 4-tab bottom bar (**Timer** / **Saved** / **Routines** / **Menu**) with a filter sheet/drawer, **Menu → Tags** plus a compact tag selector with live search and inline creation (standalone Simple Blocks, Groups, and Routines), 5 fixed block types (`Work`, `Rest`, `Preparation`, `Cool down`, `General`), unified full-page editors with collapsible type & icon pickers (`Icons` / `Emoji` / `None` + `layers`), **Compact timer mode**, **Undo** notifications (including duplicate with unified `(copy)` / `(copia)` suffix), and per-block **target repetitions** (visual reference + optional manual count-up mode with `~` estimated duration and actual elapsed totals on completion).
- **Drift-Free Background Timing:** Uses timestamp-driven monotonic clocks (`SystemClock.elapsedRealtime()` on Android) paired with a Foreground Service notification (`Pause`/`Resume` and `Stop` actions) so active sessions stay accurate with the screen locked or in the background.
- **OLED Material Design 3 UI:**
  - **Base Themes:** OLED Black (`#000000`), Dark Gray, Light, and System-matched themes.
  - **Accent Palettes:** Mint Teal (`#00D2B8`), Dynamic Color (Material You), Electric Coral, Cobalt Blue, Amber Gold, and Monochrome White, paired with distinct semantic phase colors for Preparation, Work, Rest, Cool Down, and Time Blocks.
  - **Customizable Player & Feedback:** Configurable center-tap action (`Pause/Resume`, `Next Interval`, `Restart Interval`, or `None`), toggleable transport controls, keep-screen-on, countdown beeps, music ducking, strong haptic vibration (countdown, phase changes, and completion), alert volume levels (`Muted`, `Low`, `Normal`, `Loud`, `Extra Loud`), and alert sound profiles (`Crisp Bell`, `Soft Chime`, `Digital Beep`).
- **Local-First & Bilingual:** Offline Room + DataStore Preferences storage on Android with full **English** and **Spanish** (`en` / `es`) localization.

## Platforms

| Platform | Tech Stack | Status | Notes |
| --- | --- | --- | --- |
| **Android** (`android/`) | Kotlin, Jetpack Compose, Material 3, Room, DataStore | Active (`v2.0.0`) | `minSdk 26`, Room v3 JSON persistence, adaptive + monochrome launcher icons |
| **Web** (`web/`) | React 19, TypeScript, Vite 6, Tailwind CSS v4 (PWA) | Active (`v2.0.0`) | [interval-timer.amplify.app](https://interval-timer.amplify.app/) · offline-first PWA, `pnpm`, zero runtime bloat |
| **iOS** (`ios/`) | Native Swift + SwiftUI | Planned | Follows shared [`spec/`](spec/rules.md) |

## Repository Structure

```text
interval-timer/
├── spec/                          # Single source of truth across platforms
│   ├── rules.md                   # v1 rules (used by Android v1.0.0)
│   ├── routine.schema.json        # v1 JSON Schema
│   ├── test-vectors.json          # v1 cross-platform test cases
│   ├── rules.v2.md                # v2 unified blocks/groups rules (Web & Android v2.0)
│   ├── routine.v2.schema.json     # v2 JSON Schema
│   └── test-vectors.v2.json       # v2 cross-platform test cases
├── docs/                          # Public GitHub Pages site (Privacy Policy & Terms of Use)
├── design-docs/
│   ├── google-stitch-prompts.md   # Material Design 3 / OLED UI prompts
│   └── stitch/                    # Internal design system (DESIGN.md), components & screen references
├── android/                       # Native Android app (Kotlin + Jetpack Compose M3)
├── web/                           # Installable offline-first PWA (React + Vite + Tailwind v4)
└── ios/                           # Native iOS app (planned: Swift + SwiftUI)
```

## Getting Started (Android)

### Prerequisites
- **Android Studio** (or Android SDK with `compileSdk 37` / Build Tools + **JDK 17**)

### Build & Test
1. Open the `android/` folder directly in **Android Studio**, or build from the command line:
   ```bash
   cd android
   ./gradlew :app:assembleDebug
   ```
2. Run the unit tests:
   ```bash
   cd android
   ./gradlew :app:testDebugUnitTest
   ```

## Getting Started (Web PWA)

### Prerequisites
- **Node.js 22+** and **pnpm**

### Build & Test
```bash
cd web
pnpm install
pnpm typecheck
pnpm test
pnpm build
```

See [`web/README.md`](web/README.md) for deployment instructions (Vercel, Cloudflare Pages, AWS Amplify).

## Versioning Convention

- **`MAJOR.MINOR.x`** tracks shared product capabilities defined in `spec/` (kept aligned across platforms on feature releases).
- **`x.x.PATCH`** tracks platform-specific fixes independently (`android-v1.0.1`, `web-v1.0.0`, `ios-v1.0.0`).

## License

Licensed under the [MIT License](LICENSE).
