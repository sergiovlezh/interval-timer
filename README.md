# Interval Timer

Minimalist interval timer and workout routine builder designed around a shared cross-platform specification — zero backend, 100% local-first.

## Repository Structure

```text
interval-timer/
├── spec/                     # Single source of truth across platforms
│   ├── rules.md              # Interval expansion, state machine & clock rules
│   ├── routine.schema.json   # Shared JSON Schema for timers & groups
│   └── test-vectors.json     # Cross-platform test cases
├── docs/
│   └── google-stitch-prompts.md  # Material Design 3 / OLED UI prompts
├── android/                  # Native Android app (Kotlin + Jetpack Compose M3)
├── web/                      # Static frontend PWA (planned: React + TypeScript)
└── ios/                      # Native iOS app (planned: Swift + SwiftUI)
```

## Versioning Convention

- **`MAJOR.MINOR.x`** tracks shared product capabilities defined in `spec/` (kept aligned across platforms on feature releases).
- **`x.x.PATCH`** tracks platform-specific fixes independently (`android-v1.0.1`, `web-v1.0.0`, `ios-v1.0.0`).

## Getting Started (Android)

Open the `android/` folder directly in **Android Studio** (local or via Remote Development / SSH into WSL2).
