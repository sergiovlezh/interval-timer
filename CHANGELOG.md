# Changelog

All notable changes to **Interval Timer** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project follows the monorepo versioning convention described in [README.md](README.md):
- **`MAJOR.MINOR.x`** tracks shared product capabilities defined in `spec/` (aligned across platforms on feature releases).
- **`x.x.PATCH`** tracks platform-specific fixes independently (e.g., `android-v1.0.1`, `web-v1.0.0`, `ios-v1.0.0`).

## [Unreleased]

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

[Unreleased]: https://github.com/sergiovlezh/interval-timer/compare/android-v1.0.0...HEAD
[android-v1.0.0]: https://github.com/sergiovlezh/interval-timer/releases/tag/android-v1.0.0
