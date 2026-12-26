---
name: "Interval Timer — OLED Material 3"
description: "True OLED dark Material Design 3 system for a high-contrast Android interval timer, pairing tabular monospace countdowns with vibrant mint-teal and semantic phase accents."
---

## Overview

**Interval Timer — OLED Material 3** is a native Android mobile design system built strictly on Material Design 3 (Material You / M3 Expressive) principles and inspired by the clean, high-contrast ergonomics of the modern Google Clock app. Designed for gym floors, outdoor sprints, and focused home workouts, it prioritizes instant legibility at arm's length, zero-jitter countdown numerals, and effortless one-handed thumb reachability.

The visual personality is **athletic, precise, and distraction-free**: a pure `#000000` OLED canvas maximizes battery efficiency and contrast, while flat tonal surface tiers and vibrant semantic phase accents guide the athlete through Preparation, Work, Rest, Cool Down, and Standalone Time Blocks without visual clutter.

## Colors

The color system defaults to a **True OLED Dark** theme on pure black (`#000000`), using flat Material 3 tonal surface layering (`#121416`, `#1A1C1E`, `#24282C`) instead of drop shadows. A vibrant **Mint Teal** (`#00D2B8`) primary accent and **Cyan** (`#4FD8EB`) secondary accent anchor interactive controls, while five high-contrast semantic phase tokens distinguish every interval state at a glance. A full **Light** mode palette is also defined for users who prefer daylight contrast or system-matched themes.

- **Primary (`#46EFD4` dark / `#006B5D` light) & Mint Teal (`#00D2B8`):** Drives primary actions, Extended FABs, active navigation indicators, and active timer progress rings.
- **Secondary (`#4FD8EB` dark / `#006874` light):** Supports secondary tonal actions and complementary highlights.
- **Semantic Interval Phase Accents (OLED-harmonized, plus `v2.0` extended type swatches):**
  - **Preparation (`#FFB951`):** Warm amber for pre-workout countdowns and optional warm-up indicators.
  - **Work (`#00E5C3`):** Energetic mint teal for active work intervals and set timers.
  - **Rest (`#7CC8FF`):** Calm sky blue for recovery intervals between sets.
  - **Cool Down (`#D0BCFF`):** Soft lavender for post-workout cool-down phases.
  - **Time Block / Transition (`#B8C8D0` dark / `#4A626D` light):** Neutral slate for standalone, non-set transition or mobility blocks inside routines.
  - **Coral (`#FF8A80` dark / `#B3261E` light):** Extended swatch for supersets and high-intensity group tags.
  - **Cyan (`#4FD8EB` dark / `#006874` light):** Extended swatch for mobility and custom block/group types.
  - **Mono (`#E2E2E5` dark / `#1A1C1E` light, container `#3B4046` dark / `#D4D6DC` light):** Neutral swatch separated from `surface-container-highest` (`PAUSED` badge).

```yaml
colors:
  mint-teal: "#00D2B8"
  cyan-accent: "#4FD8EB"
  phase-preparation: "#FFB951"
  phase-work: "#00E5C3"
  phase-rest: "#7CC8FF"
  phase-cool-down: "#D0BCFF"
  phase-time-block: "#B8C8D0"
  light:
    primary: "#006B5D"
    on-primary: "#FFFFFF"
    primary-container: "#00D2B8"
    on-primary-container: "#00382F"
    secondary: "#006874"
    on-secondary: "#FFFFFF"
    secondary-container: "#68ECFF"
    on-secondary-container: "#00363D"
    tertiary: "#665590"
    on-tertiary: "#FFFFFF"
    tertiary-container: "#E9DDFF"
    on-tertiary-container: "#210F48"
    error: "#BA1A1A"
    on-error: "#FFFFFF"
    error-container: "#FFDAD6"
    on-error-container: "#410002"
    background: "#F9F9FC"
    on-background: "#1A1C1E"
    surface: "#F9F9FC"
    surface-dim: "#DADADC"
    surface-bright: "#FFFFFF"
    surface-container-lowest: "#FFFFFF"
    surface-container-low: "#F3F3F6"
    surface-container: "#EEEEF0"
    surface-container-high: "#E8E8EA"
    surface-container-highest: "#E2E2E5"
    on-surface: "#1A1C1E"
    surface-variant: "#D6E6E1"
    on-surface-variant: "#3B4A46"
    outline: "#687673"
    outline-variant: "#BACAC5"
    inverse-surface: "#2F3133"
    inverse-on-surface: "#F0F0F3"
    inverse-primary: "#2ADEC3"
    preparation: "#825500"
    on-preparation: "#FFFFFF"
    preparation-container: "#FFDDB3"
    on-preparation-container: "#291800"
    work: "#006B5A"
    on-work: "#FFFFFF"
    work-container: "#42FDDA"
    on-work-container: "#00201A"
    rest: "#006492"
    on-rest: "#FFFFFF"
    rest-container: "#CAE6FF"
    on-rest-container: "#001E2F"
    cool-down: "#684FA4"
    on-cool-down: "#FFFFFF"
    cool-down-container: "#E9DDFF"
    on-cool-down-container: "#23005C"
    time-block: "#006781"
    on-time-block: "#FFFFFF"
    time-block-container: "#BAEAFF"
    on-time-block-container: "#001F29"
  dark:
    primary: "#46EFD4"
    on-primary: "#00382F"
    primary-container: "#00D2B8"
    on-primary-container: "#00382F"
    secondary: "#4FD8EB"
    on-secondary: "#00363D"
    secondary-container: "#004F57"
    on-secondary-container: "#96F0FF"
    tertiary: "#D0BCFF"
    on-tertiary: "#37265E"
    tertiary-container: "#4D3D76"
    on-tertiary-container: "#E9DDFF"
    error: "#FFB4AB"
    on-error: "#690005"
    error-container: "#93000A"
    on-error-container: "#FFDAD6"
    background: "#000000"
    on-background: "#E2E2E5"
    surface: "#000000"
    surface-dim: "#000000"
    surface-bright: "#2C3035"
    surface-container-lowest: "#000000"
    surface-container-low: "#121416"
    surface-container: "#1A1C1E"
    surface-container-high: "#24282C"
    surface-container-highest: "#2E3237"
    on-surface: "#E2E2E5"
    surface-variant: "#3B4A46"
    on-surface-variant: "#BACAC5"
    outline: "#85948F"
    outline-variant: "#3B4A46"
    inverse-surface: "#E2E2E5"
    inverse-on-surface: "#1A1C1E"
    inverse-primary: "#006B5D"
    preparation: "#FFB951"
    on-preparation: "#452B00"
    preparation-container: "#633F00"
    on-preparation-container: "#FFDDB3"
    work: "#00E5C3"
    on-work: "#00382E"
    work-container: "#005143"
    on-work-container: "#42FDDA"
    rest: "#7CC8FF"
    on-rest: "#00344E"
    rest-container: "#004B6F"
    on-rest-container: "#CAE6FF"
    cool-down: "#D0BCFF"
    on-cool-down: "#37265E"
    cool-down-container: "#4D3D76"
    on-cool-down-container: "#E9DDFF"
    time-block: "#B8C8D0"
    on-time-block: "#0F1E23"
    time-block-container: "#243339"
    on-time-block-container: "#D5E5ED"
```

## Typography

The type system pairs geometric clarity with zero-jitter numeric precision:

- **Headlines (`Alata`):** Clean geometric proportions for screen titles, active exercise names, and section headers.
- **Body & UI Labels (`Instrument Sans`):** Crisp neo-grotesque legibility for Material 3 labels, filter chips, settings rows, and subtitles.
- **Countdowns & Time Pills (`Red Hat Mono`):** Strict tabular monospace numerals (`fontFeature: "tnum"`) for all `MM:SS` inputs, duration badges, set counters, and the active circular countdown ring so digits never shift horizontally as seconds tick down.

```yaml
typography:
  display-lg:
    fontFamily: "Red Hat Mono"
    fontSize: 56px
    fontWeight: 700
    lineHeight: 64px
    letterSpacing: -1px
    fontFeature: "tnum"
  display-lg-mobile:
    fontFamily: "Red Hat Mono"
    fontSize: 32px
    fontWeight: 700
    lineHeight: 40px
    letterSpacing: -0.5px
    fontFeature: "tnum"
  headline-md:
    fontFamily: "Alata"
    fontSize: 28px
    fontWeight: 400
    lineHeight: 36px
    letterSpacing: 0px
  headline-sm:
    fontFamily: "Alata"
    fontSize: 24px
    fontWeight: 400
    lineHeight: 32px
    letterSpacing: 0px
  title-lg:
    fontFamily: "Instrument Sans"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 28px
    letterSpacing: 0px
  title-md:
    fontFamily: "Instrument Sans"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 24px
    letterSpacing: 0.1px
  body-lg:
    fontFamily: "Instrument Sans"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0.15px
  body-md:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0.25px
  label-lg:
    fontFamily: "Instrument Sans"
    fontSize: 14px
    fontWeight: 600
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.4px
  label-sm:
    fontFamily: "Instrument Sans"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.4px
  mono-lg:
    fontFamily: "Red Hat Mono"
    fontSize: 24px
    fontWeight: 700
    lineHeight: 32px
    letterSpacing: 0px
    fontFeature: "tnum"
  mono-md:
    fontFamily: "Red Hat Mono"
    fontSize: 16px
    fontWeight: 600
    lineHeight: 22px
    letterSpacing: 0px
    fontFeature: "tnum"
  mono-sm:
    fontFamily: "Red Hat Mono"
    fontSize: 13px
    fontWeight: 600
    lineHeight: 18px
    letterSpacing: 0px
    fontFeature: "tnum"
```

## Layout & Spacing

The mobile layout uses a **4-column fluid grid** with `16px` horizontal page margins and `12px`–`16px` vertical rhythm between cards. All spacing steps follow a strict **4px base unit** (`4px`, `8px`, `12px`, `16px`, `20px`, `24px`, `32px`).

- **Ergonomic Touch Targets:** Every interactive stepper (`-` / `+`), transport control, and icon button maintains a minimum `48px × 48px` hit area, with the central active Play/Pause button scaled to `72px × 72px`.
- **Docking & Safe Zones:** Bottom Navigation Bar sits at the bottom edge with 4 destinations (`Timer`, `Saved`, `Routines`, `Menu`). When a timer is running, the persistent Mini-Player docks cleanly `8px` above the Navigation Bar with `12px` horizontal margins, and Extended FABs float `16px` above the bottom bar or Mini-Player.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 24px
  section: 32px
  page-margin: 16px
  touch-target: 48px
```

## Elevation & Depth

On True OLED Dark (`#000000`), **drop shadows are omitted** in favor of **flat Material 3 tonal surface layering**:

- **Level 0 (`surface: #000000`):** Pure OLED black canvas for main screens and the active running timer.
- **Level 1 (`surface-container-low: #121416`):** Subtle recessed containers such as the "Up Next" pill and collapsed optional rows.
- **Level 2 (`surface-container: #1A1C1E`):** Primary filled cards (Quick Builder card, Group cards, Settings preference groups).
- **Level 3 (`surface-container-high: #24282C`):** Elevated interactive surfaces including the persistent Mini-Player, modal Side Sheet (Routine Queue), and active time-input pills.
- **Subtle Separation:** Where adjacent tonal layers need extra definition in light mode or high-glare environments, use a `1px` `outline-variant` stroke at low opacity rather than heavy shadows.

## Shapes

Material Design 3's generous rounded shape scale softens dense workout controls and makes touch zones immediately legible:

- **Cards & Sheets (`24px`–`28px`):** Primary builder cards, Group cards, and Settings sections use `24px` (`xl`) corners; modal side sheets and bottom sheets use `28px` (`2xl`) leading corners.
- **Mini-Player & Compact Rows (`16px`):** The docked Mini-Player and nested sequence items use `16px` (`lg`) corners.
- **Pills & Interactive Controls (`9999px`):** FilterChips, Extended FABs, primary/tonal buttons, phase badges, `MM:SS` time pills, and bottom navigation active indicators use full-pill (`9999px`) rounding.

```yaml
rounded:
  sm: 8px
  DEFAULT: 12px
  md: 12px
  lg: 16px
  xl: 24px
  2xl: 28px
  full: 9999px
```

## Motion & Micro-interaction

Motion is crisp, purposeful, and athletic—giving immediate tactile confirmation during high-intensity workouts while respecting `prefers-reduced-motion`:

- **State & Stepper Feedback (`100ms`):** Tapping `-`/`+` steppers, FilterChips, or transport controls responds within `100ms` using an `ease-out` curve.
- **Phase Transitions (`220ms`):** When an interval shifts from Preparation to Work, Rest, or Cool Down, the phase badge and progress ring accent crossfade smoothly over `220ms`.
- **Sheets & Drawers (`280ms` enter / `180ms` exit):** The Routine Queue Side Sheet and keypad modal decelerate into view (`cubic-bezier(0.2, 0, 0, 1)`) and accelerate out (`cubic-bezier(0.3, 0, 1, 1)`).
- **Restraint:** Only animate `transform`, `opacity`, and `stroke-dashoffset` (for the circular countdown ring). Never animate layout-triggering properties.

```yaml
motion:
  state-change:
    duration: 100ms
    delay: 0ms
    timingFunction: ease-out
  phase-transition:
    duration: 220ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-enter:
    duration: 280ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 180ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

Interface copy is **concise, action-oriented, and scannable** mid-workout:

- **Tone of voice:** Direct, encouraging, and utility-first—never chatty or cluttered.
- **Capitalisation:** Sentence case for helper subtitles and settings descriptions; Title Case for screen titles, tab labels, card headers, and button actions (`Edit Group`, `Add Exercise`, `Keep Screen On`). Phase badges use uppercase (`WORK`, `REST`, `PREPARATION`, `COOL DOWN`).
- **Terminology (`spec v2.0`):** Keep concepts consistent across every screen:
  - **Timer** (Quick Builder 5-field shortcut in the `Timer` tab for simple single-group intervals)
  - **Routine** (top-level workout with 3 zones: `Start` once, `Main` repeated × Rounds, `End` once)
  - **Group / WorkoutGroup** (repeatable container of Time Blocks and optional Level-2 subgroups, e.g., Exercise, Warm-up, Stretch, Superset)
  - **Time Block** (atomic single-duration block with a `BlockType` and optional name inside a Group)
  - **Saved / Library** (unified catalog in the `Saved` bottom tab holding reusable Blocks, Groups, Group Types, and Block Types for both execution and management)
  - **Sets** (repetitions of a Group's internal sequence) and **Rounds** (repetitions of a Routine's `Main` zone)
- **Numbers & Time:** Always format durations as zero-padded `MM:SS` (`01:00`, `00:42`, `28:15`).

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Chip** → `@components/chip.html` — `chip-action`, `chip-input`, `chip-with-icon`
- **Stepper** → `@components/stepper.html` — `stepper-standard`, `stepper-invalid`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`

## v2.0 Refinements: Saved, Tags & Editors

- **Navigation:** 4-tab bottom bar (Timer / Saved / Routines / Menu). Tags (`Etiquetas`) are managed from **Menu → Tags**; the Saved tab shows items only.
- **Saved filters:** a filter icon inline with search opens a right-side drawer with three chip groups: item type (Simple block / Group / Compound group), tags, and Quick Access (pinned). A count badge shows active filters.
- **Item kinds:** every Saved card carries a structural chip (Simple block, Group, Compound group) plus tag chips. On touch devices tapping a card opens its editor; with a fine pointer a pencil button is shown. Pin, duplicate and delete are always visible.
- **Editors:** Simple block, Group and Compound group all open as full pages (no breadcrumb; subgroups show the parent name as a subtitle). Groups support multiple tags, Preparation above Sets, and drag-and-drop reordering from the left handle (keyboard: Space to grab, arrows to move). Only compound groups offer "Add subgroup".
- **Simple block icon:** Icons / Emoji / None tabs. The Emoji tab includes a native text input (mobile emoji keyboard / `Win + .` / `Cmd + Ctrl + Space`) plus an expanded quick-pick grid. Duration is a centered card with a full-width `− time +` stepper.
- **Tags color picker:** circular swatches with a check ring (no text labels), matching Settings.
- **Routines:** always-visible search with tag filter drawer; cards carry tag chips, a Play button and a large chevron to expand/collapse a zone-by-zone accordion summary; bottom-right actions match Saved (tap-to-edit on touch, pencil on desktop, duplicate and delete). The FAB switches from "New routine" to "Start routine" while an accordion is expanded.
- **Routine editor:** supports multi-tag chips, an unlocked Rounds stepper (`Main sequence repetitions`), drag-and-drop zone reordering with duplicate/delete actions, and a simplified Add modal with a 4th "Add from Saved" option that opens a full-page 1-tap picker.
- **Target repetitions & manual advance:** Work and General blocks (plus the Timer Quick Builder) provide a collapsible **Repetition options** accordion (collapsed by default when unset) with optional `targetReps` (`1..999`) displayed prominently as a chip outside the ring during playback. Toggling "By repetitions (manual advance)" makes reps required, disables duration, counts **up** from `00:00` with a solid ring until the user advances (showing a conditional **Done** pill when both Prev/Next buttons and center-tap-next are off), and prefixes totals with `~` (copy states only that duration is an estimate and actual time may vary; internal estimate uses `6 s/rep`).
- **Block types:** fixed set of five: Work, Rest, Preparation, Cool Down, General.
- **Toasts:** dismiss with a swipe or the × button; auto-dismiss pauses while pressed or focused.
- **Scrollbars:** horizontal chip strips hide the scrollbar on touch and show a thin themed one with a fine pointer.
