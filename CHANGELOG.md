# Changelog

All notable changes to **Interval Timer** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project follows the monorepo versioning convention described in [README.md](README.md):
- **`MAJOR.MINOR.x`** tracks shared product capabilities defined in `spec/` (aligned across platforms on feature releases).
- **`x.x.PATCH`** tracks platform-specific fixes independently (e.g., `android-v1.0.1`, `web-v1.0.0`, `ios-v1.0.0`).

## [Unreleased]

## [web-v2.0.0] - 2026-12-27

### Added

#### Shared Specification (`spec/` v2.0) & Design System
- Added parallel **v2.0** specification files (`spec/rules.v2.md`, `spec/routine.v2.schema.json`, `spec/test-vectors.v2.json`) defining the unified 2-level blocks/groups model, 3-zone routines (`START` / `MAIN` / `END`), 5 fixed built-in block types (`Work`, `Rest`, `Preparation`, `Cool Down`, `General`, with deterministic legacy fallback for `bt:*`), multi-tag `tagIds[]` on standalone Simple Blocks, Groups, and Routines, `isCompound`, optional `iconName` (`layers` + `none`) and `iconEmoji` across blocks, groups, and routines, per-block `targetReps` + `manualAdvance` (`~` estimated duration), `MAX_EXPANDED_STEPS = 5000`, `skipNestedPrepAndCooldown`, `compactTimerBuilder`, and deterministic summary counters. (`v1` spec files remain unchanged for historical/migration compatibility.)
- Updated `design-docs/stitch/DESIGN.md` with v2 terminology, extended semantic color swatches (`coral`, `cyan`, `mono`), filter drawer, full-page editors, Routines accordion/FAB, and target repetitions UX.

#### Web PWA (`web/`, `v2.0.0`)
- Implemented the unified v2.0 domain model, analytical duration math, expander, `SoundCueProfile` audio cues, and atomic `:v1` → `:v2` `localStorage` migration with rollback safety (including legacy single `groupTypeId` → `tagIds[]` migration and capping migrated pinned Quick Access timers at 10).
- Updated navigation to a 4-tab bottom bar (**Timer** / **Saved** / **Routines** / **Menu**) using the Bookmarks ribbon icon for **Saved**, moved **Tags** (`Etiquetas`) to **Menu → Tags** with circular color-only swatches matching Settings, and capped Quick Access to 10 pinned/recent timers (`lastUsedAt`) with a clickable `…` chip and Undo toasts replacing delete confirmation modals.
- Rebuilt **Saved** with a responsive filter surface (Bottom Sheet on mobile `< 768px`, side drawer on desktop), Bottom Sheet `+ New` picker on mobile / Modal on desktop, structural chips (`Simple block` / `Group` / `Compound group`), tap-to-edit on touch / pencil on desktop, full-page `SimpleBlockEditor`, and full-page `GroupNodeEditor` (Preparation above Sets, no default tag preselection, pointer + keyboard drag-and-drop, subgroups only for compound groups).
- Upgraded **Routines** with always-visible search + tag filter sheet/drawer, tag chips, large-chevron accordion zone summary, dynamic FAB (**New routine** / **Start routine** when expanded), and the 3-zone Routine Editor (`Start` / `Main` / `End`) with compact tag selector, unlocked Rounds stepper, drag-and-drop zones with duplicate/delete, simplified Add modal, and full-page 1-tap **Add from Saved** picker.
- Added per-block **target repetitions** (`targetReps`) and **manual-advance count-up** mode (`manualAdvance`) inside a collapsible **Repetition options** accordion across **Work** and **General** blocks plus the **Timer** Quick Builder: timed blocks show a prominent `X reps` chip outside the ring; manual blocks count up from `00:00` with a solid ring, no auto-advance or 3-2-1 beeps, a conditional **Done** button when both Prev/Next and center-tap-next are off, and `~` estimated totals.
- Added compact tag selector (Bottom Sheet on mobile / anchored Popover on desktop with accent-insensitive live search and inline tag creation), standalone **Simple Block** tags, unified editor visual hierarchy (dynamic title, pill `Save` button, summary row with duration, collapsed-by-default Block Type & Icon accordions with `layers`, Capitalized block type labels), and optional icons/emojis across Groups and Routines.
- Added `skipNestedPrepAndCooldown` (defaults to `true`, applies to Level-2 subgroups) and **Compact timer layout** toggle in Appearance settings, separate **Unpin** vs **Delete** actions in Quick Builder, desktop-only styled thin scrollbars on horizontal chip strips, and updated bilingual (`en` / `es`) FAQ (`Q1`–`Q8`).

### Fixed
- Adapted accent palette swatches to light and dark themes consistently across Settings and switches.
- Displayed actual elapsed total and per-step breakdown durations on **Workout Complete** (removing the `~` estimate prefix once finished).
- Styled pin-limit and error toasts with error container colors, alert icon, and clearer copy.
- Added **Undo** toast on duplicate in **Saved** and **Routines** using the unified localized suffix `"(copy)"` / `"(copia)"`.
- Hid the toast close `×` button on mobile/narrow viewports (`< 768px` or touch pointers), keeping swipe-to-dismiss everywhere and `×` only on desktop with a fine pointer.

## [android-v2.0.0] - 2026-12-27

### Added

#### Android (`android/`, `v2.0.0`, `versionCode 2`)
- Implemented the unified **v2.0** domain model, analytical duration math, expander, `SoundCueProfile` audio cues, and cross-platform test vectors (`spec/test-vectors.v2.json`).
- Upgraded persistence to **Room v3** JSON columns (`kotlinx.serialization.json`) with atomic, idempotent `v1 → v2` migration (or clean-install seeding of the 2 default blocks and 4 default tags) and dynamic runtime localization of seed names and Compose strings via `LocalResources`.
- Updated the active player, Foreground Service, notification controls, 8-color adaptive Material 3 semantic theme (`coral`, `cyan`, `mono` alongside the 5 base keys), per-block **target repetitions** (`targetReps`) and **manual-advance count-up** mode (`manualAdvance` with `~` estimated totals), `skipNestedPrepAndCooldown` setting, and bilingual (`en` / `es`) strings & FAQ (`Q1`–`Q8`).
- Rebuilt navigation to a 4-tab bottom bar (**Timer** / **Saved** / **Routines** / **Menu**) with **Tags** moved to **Menu → Tags**, **Saved** search + Bottom Sheet filter and `+ New` picker, **Routines** search + tag filter sheet, zone-by-zone accordion summary, and dynamic FAB (**New routine** / **Start routine**).
- Added compact tag selector (Bottom Sheet with accent-insensitive live search and inline tag creation), standalone **Simple Block** tags, unified full-page editor hierarchy (dynamic title, pill `Save`, summary row with duration, collapsed-by-default Block Type & Icon accordions with `layers`, Capitalized block type labels), and optional icons/emojis across Groups and Routines.
- Added **Clear** button, newly saved chip preselection, distinct pin/unpin icons with active border, **Undo** on update, floating **Start** CTA, larger default rows, and **Compact mode** toggle in the **Timer** Quick Builder (with **Preparation** above **Sets**).

### Fixed
- Preserved drag gestures across reorder swaps in **Groups**, **Compound Groups**, and **Routines** using keyed `ReorderableColumn` items, neighbor-height + spacing math, list-bounds clamping, and double-swap prevention.
- Added **Undo** snackbar on duplicate in **Saved** and **Routines** using the unified localized suffix `"(copy)"` / `"(copia)"`, removed the close `×` button from swipe-dismissible snackbars, styled pin-limit errors with error container colors and clearer copy, and introduced `ReplacingSnackbarController` so rapid actions immediately replace active snackbars across all 4 tabs.
- Adapted accent palette swatches to light and dark themes and displayed actual elapsed total and per-step breakdown durations on **Workout Complete** (no `~` estimate prefix once finished).

## [web-v1.0.0] - 2026-12-20

### Added

#### Web PWA (`web/`, `v1.0.0`)
- Minimal-dependency **React 19 + TypeScript + Vite 6 + Tailwind CSS v4** app (`react` and `react-dom` as the only runtime dependencies) managed with `pnpm`.
- Zero-CDN system typography (`system-ui` + `ui-monospace` `tabular-nums`) and Material 3 OLED Black, Light, and System themes with 5 accent palettes and 5 semantic phase palettes matching Android `v1.0.0`.
- Build-time generated offline Service Worker (`dist/sw.js`) with content-hashed precaching and silent background updates that never interrupt an active workout.
- Installable PWA manifest, iOS meta tags, launcher icons derived from Android assets, and conditional **Install App** option in **Menu** (native `beforeinstallprompt` on Android/desktop, 2-step **Share → Add to Home Screen** guide on iOS Safari).
- Complete 1:1 feature parity with Android `v1.0.0`: Quick Builder + Saved Timers, Samsung Clock-style scroll-snap `MM:SS` wheel picker, Routines library & search, drag-to-reorder sequence editor with Quick Presets & Saved Timer import, drift-free Web Worker timer engine, 60fps SVG countdown ring, desktop keyboard shortcuts (`Space`, `←`/`→`, `R`, `Q`, `Esc`), Routine Queue drawer, Workout Complete breakdown, Menu, Settings (with feature-detected Vibration & Screen Wake Lock and live audio preview), FAQ, and About.
- Pure-math Web Audio PCM harmonic tone synthesizer ported 1:1 from `TimerToneSynthesizer.kt` with iOS audio unlock.
- Versioned local-first `localStorage` persistence with defensive sanitization and silent `navigator.storage.persist()` request.
- Full English and Spanish (`en` / `es`) localization with system detection and per-app language selector.
- Unit test suite (`vitest`) covering `spec/test-vectors.json`, `ActiveTimerEngine`, `toneSynthesizer`, formatters, duration picker logic, queue/Up Next helpers, and storage resilience.
- GitHub Actions CI (`.github/workflows/web-ci.yml`) and tag-driven release workflow (`.github/workflows/web-release.yml` for `web-v*.*.*`).

#### Documentation & Legal
- Updated `README.md`, `web/README.md`, `PRIVACY.md`, `TERMS.md`, and `docs/` (`index.html`, `privacy.html`, `terms.html`) to cover both Android and Web PWA platforms.

## [android-v1.0.0] - 2026-12-20

### Added

#### Shared Specification (`spec/`)
- Domain rules for interval expansion, timer state machine, and drift-free timing (`spec/rules.md`).
- Shared JSON Schema for timers and multi-exercise routines (`spec/routine.schema.json`).
- Cross-platform test vectors (`spec/test-vectors.json`).

#### Android App (`android/`, `v1.0.0`)
- Quick Builder for 5-part Exercise Timers (optional Preparation, Sets, Work, Rest, optional Cool Down) with saved timer presets and Samsung Clock-style wheel duration picker.
- Routines (Groups) combining multiple Exercises and Standalone Time Blocks across multiple rounds, drag-to-reorder sequence editor, clickable Routine Queue drawer for quick section jumping, and exercise names shown for Work and Preparation in the Up Next pill.
- Drift-free monotonic background timer engine with `specialUse` Foreground Service notification (`Pause`/`Resume` and `Stop` controls), synthesized harmonic PCM alert profiles (`Crisp Bell`, `Soft Chime`, `Digital Beep`), alert volume levels (`Muted`, `Low`, `Normal`, `Loud`, `Extra Loud`), continuous audio ducking during alerts, 3-2-1 countdown beeps, and stronger haptic feedback.
- OLED Material Design 3 UI (`OLED Black`, `Light`, `System`), 6 accent palettes (including Dynamic Color / Material You), customizable active player controls, and adaptive/monochrome launcher icon.
- 100% local-first offline persistence (`Room` + `DataStore`, zero accounts, zero `INTERNET` permission) with explicit Android Auto Backup and Device Transfer rules (`backup_rules.xml`, `data_extraction_rules.xml`).
- Full English and Spanish (`en` / `es`) localization with a scalable per-app language selector.
- Menu Hub, Settings, FAQ, and About screen with a concise Health & Safety disclaimer and links to the Privacy Policy, Terms of Use, and GitHub repository.

#### Legal, Documentation & CI
- Bilingual (`en` / `es`) `PRIVACY.md` and `TERMS.md`, plus a standalone, zero-CDN GitHub Pages site under `docs/` (`index.html`, `privacy.html`, `terms.html`, `.nojekyll`).
- Internal Google Stitch design system, components, prompts, and screen references organized under `design-docs/`.
- MIT License (`LICENSE`).
- GitHub Actions CI workflow for Android unit tests and debug APK builds, AGP 9.5.3 / Gradle 9.6.0 toolchain with API 37 support, and a repository Pull Request template.
- R8 minification & resource shrinking (`android/app/proguard-rules.pro`), optional env-driven release signing config, and automated signed Android release workflow (`.github/workflows/android-release.yml`).

[Unreleased]: https://github.com/sergiovlezh/interval-timer/compare/web-v1.0.0...HEAD
[web-v1.0.0]: https://github.com/sergiovlezh/interval-timer/releases/tag/web-v1.0.0
[android-v1.0.0]: https://github.com/sergiovlezh/interval-timer/releases/tag/android-v1.0.0
