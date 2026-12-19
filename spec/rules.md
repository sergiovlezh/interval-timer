# Interval Timer — Shared Domain Specification (`v1.0`)

This document is the single source of truth for business logic across `android/` (Kotlin), `web/` (React), and `ios/` (Swift).

## 1. Entities

### 1.1 Exercise Timer (`kind: "exercise"`)
Fixed 5-part interval structure representing one exercise or single timer:
- `id`: UUID / unique string identifier.
- `name`: String (optional for ad-hoc quick timers; required when saved or inside a Group).
- `sets`: Integer `>= 1` (required). Number of repetitions of the `work` + `rest` cycle.
- `workSeconds`: Integer `>= 1` (required). Duration of activity per set.
- `restSeconds`: Integer `>= 0` (required). Duration of rest per set.
- `prepSeconds`: Integer `>= 0` (optional, default `0`). Runs **once** before Set 1. Omitted when `0`.
- `coolDownSeconds`: Integer `>= 0` (optional, default `0`). Runs **once** after the final set. Omitted when `0`.

### 1.2 Standalone Time Block (`kind: "block"`)
Single-duration block used inside a Group (e.g., general warm-up, hydration, equipment setup, final stretch) that can be placed before, between, or after exercises:
- `id`: UUID / unique string identifier.
- `name`: String (required, e.g., `"Hydration & Setup"`).
- `durationSeconds`: Integer `>= 1` (required).

### 1.3 Group / Routine
Named, ordered sequence combining Exercise Timers and Standalone Time Blocks:
- `id`: UUID / unique string identifier.
- `name`: String (required, e.g., `"Full Body A"`).
- `rounds`: Integer `>= 1` (default `1`). Number of times the entire `items` list repeats sequentially.
- `pinnedToQuickAccess`: Boolean (default `false`). Shows as a shortcut chip on the main `Timers` tab.
- `items`: Ordered array of `ExerciseTimer | TimeBlock` (`length >= 1`).

---

## 2. Interval Expansion & Total Duration Rules

Given an `ExerciseTimer` and setting `skipFinalRestOnLastSet` (boolean, default `true`):

1. If `prepSeconds > 0`, emit `{ phase: "PREP", durationSeconds: prepSeconds }`.
2. For `setIndex` from `1` to `sets`:
   - Emit `{ phase: "WORK", setIndex, totalSets: sets, durationSeconds: workSeconds }`.
   - Determine whether to emit `REST`:
     - Emit `REST` if `restSeconds > 0` AND (`setIndex < sets` OR `skipFinalRestOnLastSet == false`).
3. If `coolDownSeconds > 0`, emit `{ phase: "COOL_DOWN", durationSeconds: coolDownSeconds }`.

Given a `Group`:
- For `roundIndex` from `1` to `rounds`:
  - Iterate `items` in order:
    - If `item.kind == "block"`, emit `{ phase: "BLOCK", roundIndex, totalRounds: rounds, label: item.name, durationSeconds: item.durationSeconds }`.
    - If `item.kind == "exercise"`, expand the `ExerciseTimer` rules above, tagging each emitted step with `roundIndex`, `totalRounds: rounds`, and `exerciseName: item.name`.

`totalDurationSeconds` is always the exact sum of `durationSeconds` across all emitted steps.

---

## 3. Runtime & Concurrency Rules

1. **Single Active Timer**: At most **one** timer or group may be in `RUNNING` or `PAUSED` state across the app. Starting a new timer while one is active prompts confirmation (or replaces the active session explicitly).
2. **Timestamp-Driven Clock (No Drift)**: Never decrement remaining seconds via periodic `sleep(1000)` / `setInterval(1000)` counters alone. Store `phaseEndRealtimeMs` using a monotonic clock (`SystemClock.elapsedRealtime()` on Android, `performance.now()` + Worker on Web, `ContinuousClock` / `ProcessInfo.systemUptime` on iOS) and compute `remainingMs = max(0, phaseEndRealtimeMs - nowMs)`.
3. **Configurable Player Controls**:
   - `centerTapAction`: `"PAUSE_RESUME" | "NEXT_INTERVAL" | "RESTART_INTERVAL" | "NONE"` (default `"PAUSE_RESUME"`).
   - `showPrevNextButtons`: Boolean (default `true`).
   - `showStopButton`: Boolean (default `true`).
   - `showRestartButton`: Boolean (default `true`).
   - Routine Queue drawer toggle is visible **only** when executing a `Group`.
   - In multi-round routines (`rounds > 1`), the Routine Queue lists all rounds grouped by round header and auto-scrolls to the active item.
   - Tapping a non-active section in the Routine Queue jumps directly to the first emitted step of that `(roundIndex, itemIndex)` (`PREP` if present, otherwise Set 1 `WORK` or `BLOCK`), preserves the current `RUNNING` / `PAUSED` status, emits a phase-change cue identical to `Next Interval`, and closes the drawer.
   - Tapping the already active section closes the drawer without restarting or losing progress.
