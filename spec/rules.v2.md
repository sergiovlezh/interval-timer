# Interval Timer — Shared Domain Specification (`v2.0`)

This document defines the unified `v2.0` domain model for **Interval Timer** across `web/` and `android/` (and future `ios/` parity).

> **Backward compatibility:** The `v1.0` files (`spec/rules.md`, `spec/routine.schema.json`, `spec/test-vectors.json`) remain untouched for historical reference and `v1 → v2` migration tests.

---

## 1. Visual Color Tokens & Block Semantics

### 1.1 `SemanticColorKey`
All block types and group types select from a closed palette of 8 Material 3 adaptive color keys harmonized for both Dark (`OLED Black #000000`) and Light (`#F9F9FC`) themes:

| `SemanticColorKey` | CSS token base | Dark (`accent` / `container` / `onContainer`) | Light (`accent` / `container` / `onContainer`) |
| --- | --- | --- | --- |
| `MINT_TEAL` | `--color-phase-work*` | `#00E5C3` / `#005143` / `#42FDDA` | `#006B5A` / `#42FDDA` / `#00201A` |
| `SKY_BLUE` | `--color-phase-rest*` | `#7CC8FF` / `#004B6F` / `#CAE6FF` | `#006492` / `#CAE6FF` / `#001E2F` |
| `AMBER` | `--color-phase-prep*` | `#FFB951` / `#633F00` / `#FFDDB3` | `#825500` / `#FFDDB3` / `#291800` |
| `LAVENDER` | `--color-phase-cooldown*` | `#D0BCFF` / `#4D3D76` / `#E9DDFF` | `#684FA4` / `#E9DDFF` / `#23005C` |
| `SLATE` | `--color-phase-block*` | `#B8C8D0` / `#243339` / `#D5E5ED` | `#4A626D` / `#D5E5ED` / `#0F1E23` |
| `CORAL` | `--color-phase-coral*` | `#FF8A80` / `#69000A` / `#FFDAD6` | `#B3261E` / `#FFDAD6` / `#410002` |
| `CYAN` | `--color-phase-cyan*` | `#4FD8EB` / `#004F57` / `#96F0FF` | `#006874` / `#96F0FF` / `#001F24` |
| `MONO` | `--color-phase-mono*` | `#E2E2E5` / `#3B4046` / `#F3F3F6` | `#1A1C1E` / `#D4D6DC` / `#121416` |

### 1.2 `BlockRole` & `SoundCueProfile`
- `BlockRole`: `"WORK" | "REST" | "TRANSITION"`
- `SoundCueProfile`: `"WORK" | "REST" | "NEUTRAL"`
  - `"WORK"` → ascending cue.
  - `"REST"` → soft descending cue (shared by `REST` and `COOL_DOWN`).
  - `"NEUTRAL"` → neutral double-tone cue (used by `PREP` and `TRANSITION`).

---

## 2. Entities

### 2.1 `BlockTypeDefinition`
Defines the semantic badge, audio cue, skip rule, and color of a `TimeBlock`.

**5 immutable built-in types (`isBuiltIn: true`):**

| `id` | Default i18n key | `role` | `soundProfile` | `colorKey` |
| --- | --- | --- | --- | --- |
| `builtin:work` | `phase_work` | `WORK` | `WORK` | `MINT_TEAL` |
| `builtin:rest` | `phase_rest` | `REST` | `REST` | `SKY_BLUE` |
| `builtin:prep` | `phase_preparation` | `TRANSITION` | `NEUTRAL` | `AMBER` |
| `builtin:cooldown` | `phase_cool_down` | `TRANSITION` | `REST` | `LAVENDER` |
| `builtin:transition` | `phase_transition` (displayed as **General**) | `TRANSITION` | `NEUTRAL` | `SLATE` |

**Custom block types (legacy, no longer creatable):** The app exposes only the 5 fixed built-ins above. Previously stored `bt:*` IDs remain valid and resolve as described below. Historical definition:
- `id`: self-describing role-prefixed ID: `bt:work:<uuid>`, `bt:rest:<uuid>`, or `bt:transition:<uuid>`.
- `name`: string (`1..32` chars trimmed).
- `role`: `"WORK" | "REST" | "TRANSITION"`.
- `soundProfile`: derived from `role` (`WORK → WORK`, `REST → REST`, `TRANSITION → NEUTRAL`).
- `colorKey`: `SemanticColorKey`.
- **Deletion cascade:** Deleting a custom block type counts every reference across `library` and `routines` (including `startBlock`, `endBlock`, and Level-2 subgroups) and reassigns them to the built-in matching its `role` (`WORK → builtin:work`, `REST → builtin:rest`, `TRANSITION → builtin:transition`).
- **Orphan fallback:** If `resolveBlockType(typeId)` encounters an unknown `typeId`, it inspects the `bt:<role>:` prefix (`bt:work: → builtin:work`, `bt:rest: → builtin:rest`, `bt:transition: → builtin:transition`), defaulting to `builtin:transition`.

### 2.2 `GroupTypeDefinition` (user-facing name: **Tag**)
Editable, deletable organizational label (managed in Menu → Tags, or created inline inside the compact tag selector) that can be attached, many per entity, to standalone `TimeBlock` items (in Saved), Level-1 `WorkoutGroup` items, and `Routine` items. Tags are hidden on Level-2 subgroups and internal child blocks.
- `id`: string (`gt-exercise`, `gt-warmup`, `gt-stretch`, `gt-superset`, or UUID).
- `name`: string (`1..32` chars trimmed).
- `defaultNameKey` (optional): dynamic localization key for unmodified seeded types; cleared when the user renames the type.
- `colorKey`: `SemanticColorKey`.
- **Seeded types:**
  - `gt-exercise`: Exercise (`MINT_TEAL`)
  - `gt-warmup`: Warm-up (`AMBER`)
  - `gt-stretch`: Stretch (`LAVENDER`)
  - `gt-superset`: Superset (`CORAL`)
- **Deletion cascade:** All references across `library` (standalone blocks and groups) and `routines` (Level 1 and Level 2) have that tag ID removed from `tagIds` (other tags on the same entity are preserved).

### 2.3 `TimeBlock` (`kind: "block"`)
Atomic single-duration interval unit:
- `id`: unique non-empty string.
- `name`: string (optional `""` inside a `WorkoutGroup`; required `>= 1` char when placed directly at `Routine` root or as a standalone `LibraryItem`).
- `defaultNameKey` (optional): dynamic localization key for unmodified seeded Library blocks (`preset_hydration_name`, `preset_transition_name`).
- `typeId`: `BlockTypeDefinition.id`.
- `durationSeconds`: integer `1..3599`.
- `tagIds` (optional, standalone `LibraryItem` blocks in Saved only): `GroupTypeDefinition.id[]` (unique; defaults to `[]`). Child blocks inside groups, subgroups, or routines never expose tags.
- `iconName`: `"timer" | "water_drop" | "self_improvement" | "fitness_center" | "bolt" | "pause_circle" | "layers" | "none"` (default `"timer"` for standalone blocks and `"none"` for newly added child blocks inside groups; `"none"` shows no icon).
- `iconEmoji` (optional): non-empty string up to 8 code units. When present it takes precedence over `iconName` for display.
- `targetReps` (optional, Work and General blocks only): integer `1..999`. Shown prominently as a visual reference during playback (`12 reps`).
- `manualAdvance` (optional, Work and General blocks with `targetReps` only): when `true`, duration is disabled and the block counts **up** from `00:00` until the user manually advances (never auto-advances and emits no 3-2-1 countdown beeps). Totals estimate manual blocks at `6 seconds/rep` and display the `~` prefix.

### 2.4 `WorkoutGroup` (`kind: "group"`)
Repeatable container with optional one-shot `startBlock` / `endBlock` and up to **2 nesting levels** under a `Routine`:
- `id`: unique non-empty string.
- `name`: string (required `>= 1` char in `Routine` and `Library`; may be `""` only for an unsaved Quick Timer launch).
- `tagIds`: `GroupTypeDefinition.id[]` (unique; may be empty). Legacy documents with a single `groupTypeId` migrate to `tagIds: [groupTypeId]` (or `[]` if null).
- `isCompound` (optional, Level 1 only): `true` for a Compound Group. A Level-1 group is compound when `isCompound === true` **or** it already contains subgroups. Only compound groups offer "Add subgroup"; a compound group is never Quick Builder compatible.
- `sets`: integer `1..99`.
- `startBlock`: `TimeBlock | null` (runs once before Set 1).
- `items`: non-empty ordered array:
  - At Level 1: `Array<TimeBlock | WorkoutGroup(Level 2)>`.
  - At Level 2: `Array<TimeBlock>` only (no Level-3 groups permitted).
- `endBlock`: `TimeBlock | null` (runs once after the final set).
- `iconName` (optional): same icon set as `TimeBlock` (defaults to `"fitness_center"` for Group/Subgroup and `"layers"` for Compound Group; `"none"` hides the icon).
- `iconEmoji` (optional): non-empty string up to 8 code units; takes precedence over `iconName`.
- `pinnedToQuickAccess`: boolean (meaningful only for root `LibraryItem` groups; always `false` inside `Routine` and Level-2 subgroups).

### 2.5 `Routine`
Three-zone workout sequence:
- `id`: unique non-empty string.
- `name`: string (`>= 1` char).
- `rounds`: integer `1..99` (repeats **only** `mainItems`).
- `tagIds` (optional): `GroupTypeDefinition.id[]` (unique; may be empty). Deleting a tag removes its ID from `routine.tagIds` as well as from nested groups.
- `startItems`: `Array<TimeBlock | WorkoutGroup(Level 1)>` (runs **once** before Round 1).
- `mainItems`: `Array<TimeBlock | WorkoutGroup(Level 1)>` (runs `rounds` times).
- `endItems`: `Array<TimeBlock | WorkoutGroup(Level 1)>` (runs **once** after the final round).
- `iconName` (optional): same icon set as `TimeBlock` (default `"layers"`; `"none"` hides the icon).
- `iconEmoji` (optional): non-empty string up to 8 code units; takes precedence over `iconName`.

**Invariants:**
1. `startItems.length + mainItems.length + endItems.length >= 1`.
2. If `mainItems.length === 0`, then `rounds` must equal `1`.
3. Maximum group nesting depth under a `Routine` is `2`.
4. Total expanded steps must be `<= MAX_EXPANDED_STEPS` (`5000`).

### 2.6 `LibraryItem` & Export Bundle (`schemaVersion: 2`)
- `LibraryItem`: `TimeBlock | WorkoutGroup(Level 1)`.
- `IntervalTimerExportBundle` (`schemaVersion: 2`):
  - `schemaVersion`: `2`
  - `blockTypes` (optional): `BlockTypeDefinition[]`
  - `groupTypes` (optional): `GroupTypeDefinition[]`
  - `library` (optional): `LibraryItem[]`
  - `routines` (optional): `Routine[]`

---

## 3. Quick Builder Compatibility & Actions

1. **`isQuickBuilderCompatible(group: WorkoutGroup): boolean`** is `true` iff:
   - `group.isCompound !== true`.
   - `group.items.length` is `1` or `2`, and every child is a `TimeBlock` with `name.trim() === ""` and no `defaultNameKey`.
   - `group.items[0].typeId === "builtin:work"` (may include optional `targetReps` / `manualAdvance`) and, if present, `group.items[1].typeId === "builtin:rest"`.
   - `startBlock` is `null`, or (`typeId === "builtin:prep"` and `name.trim() === ""`).
   - `endBlock` is `null`, or (`typeId === "builtin:cooldown"` and `name.trim() === ""`).
2. **`isQuickAccessCompatible(item: LibraryItem): item is WorkoutGroup`** is `true` iff `item.kind === "group" && item.pinnedToQuickAccess && isQuickBuilderCompatible(item)`.
3. **Quick Access Selection & Limits (`MAX_QUICK_ACCESS_TIMERS = 10`):**
   - Root `LibraryItem` entries (`TimeBlock` and `WorkoutGroup`) may store an optional `lastUsedAt` epoch millisecond timestamp updated on create, edit, and start.
   - The `Timer` tab Quick Access bar displays at most **10** compatible 5-part exercises: pinned items first (sorted by `lastUsedAt` desc), followed by the most-recent unpinned compatible items (sorted by `lastUsedAt` desc) to fill up to 10.
   - At most **10** items may be pinned (`pinnedToQuickAccess: true`) across the entire app (enforced in both `Timer` and `Saved`).
   - New timers saved from the `Timer` tab default to `pinnedToQuickAccess: false` (they appear immediately as recent items via `lastUsedAt`).
4. **Actions on a selected Quick Access chip (`Timer` tab) & Saved/Routines:**
   - **Clear (`Timer` tab):** resets the Quick Builder to default values and deselects the active Quick Access chip.
   - **Save (new):** creates a `WorkoutGroup` with `pinnedToQuickAccess: false` and `lastUsedAt: Date.now()`, immediately preselects its chip in Quick Access, and shows an Undo notification.
   - **Save (existing):** patches the `WorkoutGroup` in place, preserving `id`, `tagIds`, `pinnedToQuickAccess`, and existing child block IDs, updates `lastUsedAt`, and shows an Undo notification.
   - **Pin / Unpin:** toggles `pinnedToQuickAccess` (subject to the 10-pin cap) with Undo support; distinct pin/unpin icons and active border indicate pinned state.
   - **Duplicate (`Saved` & `Routines`):** creates an independent copy using the unified localized suffix `"(copy)"` / `"(copia)"` and shows an Undo notification that deletes the newly created copy.
   - **Delete:** removes the item immediately with an Undo notification (no blocking confirmation modal).
   - **Compatibility loss on edit in Saved:** if saving edits makes a previously pinned group fail `isQuickBuilderCompatible`, `pinnedToQuickAccess` is automatically cleared to `false`.

---

## 4. Interval Expansion Rules

### 4.1 Relevant `TimerSettings`
- `skipFinalRestOnLastSet`: boolean (default `true`).
- `skipNestedPrepAndCooldown`: boolean (default `true`). Applies **only** to Level-2 subgroups (`depth === 2`): hides `startBlock` and `endBlock` in the editor and omits them from both duration math and expansion without deleting stored data.
- `compactTimerBuilder`: boolean (default `false`). When `true`, renders tighter vertical spacing in the `Timer` Quick Builder rows; default uses larger tap targets.

### 4.2 `shouldSkipFinalTrailingRest`
Shared identically by analytical `computeTotalDurationSeconds()` and `expandRoutine` / `expandLibraryItem`. On the final set (`setIndex === group.sets`), the last child `lastChild = group.items[group.items.length - 1]` is omitted iff **all** hold:
1. `skipFinalRestOnLastSet === true`
2. `lastChild.kind === "block"`
3. `resolveBlockType(lastChild.typeId).role === "REST"`
4. `lastChild.name.trim() === "" && !lastChild.defaultNameKey` (explicitly named steps such as `"Tomar agua"` are **never** silently skipped)
5. `group.items.length > 1` (a 1-block group never collapses to 0 steps)

### 4.3 Step Unit Counting & `activityItemId`
- Inside a `WorkoutGroup`, each child that is a `WorkoutGroup`, **or** a `TimeBlock` with `role !== "REST"`, **or** a `TimeBlock` with explicit name (`name.trim().length > 0 || Boolean(defaultNameKey)`) counts as 1 activity step unit (`1..totalStepUnits`).
- An unnamed `REST` block inherits the immediately preceding `stepUnitIndex` (or `null` if no activity unit preceded it).
- `activityItemId` (used for the Completion Summary `Elements` counter):
  - Root `TimeBlock`: `block.id`
  - Group `startBlock`, `endBlock`, or unnamed child `TimeBlock`: immediate `group.id`
  - Explicitly named child `TimeBlock` inside a `WorkoutGroup`: `block.id`

### 4.4 `IntervalStep` & `ExpandedWorkout`
Each emitted `IntervalStep` includes:
- `index`, `durationSeconds`, `durationMs`
- `origin`: `"STANDALONE_BLOCK" | "GROUP_START" | "GROUP_STEP" | "GROUP_END"`
- `blockTypeId`, `customBadgeLabel` (`null` for the 5 built-ins so labels localize live), `role`, `soundProfile`, `colorKey`
- Structural names: `groupName`, `subGroupName`, `blockName`
- Progress counters: `setIndex`, `totalSets`, `outerSetIndex`, `outerTotalSets`, `stepUnitIndex`, `totalStepUnits`, `outerStepUnitIndex`, `outerTotalStepUnits`
- Queue context: `zone` (`"START" | "MAIN" | "END" | null`), `roundIndex`, `totalRounds`, `activityItemId`, `queueSectionIndex`, `queueSubItemIndex`
- Repetitions (optional): `targetReps`, `manualAdvance`

`ExpandedWorkout` carries `queue: QueueZoneSection[]` built during the single expansion pass, `hasQueue: boolean` (`true` for every `Routine` and for every standalone `LibraryItem` whose queue has more than 1 navigable step), and `hasEstimatedDuration: boolean` (`true` when any step has `manualAdvance === true`).

### 4.5 Presentation Formulas
- **`formatStepTitle(step, fallbackTitle)`:**
  - `parts = [step.groupName, step.subGroupName].filter(Boolean)`
  - 0 parts → `step.blockName || fallbackTitle`
  - 1 part → `step.blockName ? "${parts[0]} - ${step.blockName}" : parts[0]`
  - 2 parts → `step.blockName ? "${parts[0]} - ${parts[1]} (${step.blockName})" : "${parts[0]} - ${parts[1]}"`
- **`formatStepSubtitle(step, badgeLabel, formatters)`:**
  - `origin === "STANDALONE_BLOCK"` → `standaloneBlock`
  - `origin === "GROUP_START" || origin === "GROUP_END"` → `badgeLabel`
  - `origin === "GROUP_STEP"` → join non-empty segments with `" • "`:
    1. If `outerTotalSets > 1`: `Set outerSetIndex of outerTotalSets`
    2. If `outerTotalStepUnits > 1`: `Step outerStepUnitIndex of outerTotalStepUnits`
    3. If `totalSets !== null && (totalSets > 1 || (totalStepUnits ?? 0) <= 1) && !(outerTotalSets > 1 && totalSets === 1)`: `Set setIndex of totalSets`
    4. If `totalStepUnits > 1`: `Step stepUnitIndex of totalStepUnits`
- **`resolveUpNextTitle(nextStep, nextBadgeLabel, prepNamedFormatter)`:**
  - If `nextStep.origin === "GROUP_START" && nextStep.blockTypeId === "builtin:prep"`:
    - `target = formatStepTitle(nextStep, "")` → non-empty returns `prepNamedFormatter(target)`, else `nextBadgeLabel`.
  - If `nextStep.role === "REST" && nextStep.blockName === ""` → `nextBadgeLabel`.
  - Else → `formatStepTitle(nextStep, nextBadgeLabel)`.
- **Workout Complete Counters & Times:**
  - `distinctElements`: count of unique `activityItemId` values across all steps.
  - `workSets`: count of steps where `role === "WORK" && origin === "GROUP_STEP"`.
  - Total time and per-step breakdown display **actual elapsed durations** recorded during the session (no `~` estimate prefix once finished).

---

## 5. `v1 → v2` Migration Rules

1. **Web (`localStorage`):**
   - Keeps `interval-timer:settings:v1` and `interval-timer:lang:v1` (with `skipNestedPrepAndCooldown` defaulting to `true`).
   - Writes `interval-timer:group-types:v2`, `interval-timer:library:v2`, and `interval-timer:routines:v2` and read-verifies them **before** committing `interval-timer:meta:v2`. On write failure (e.g., `QuotaExceededError`), partial `:v2` keys are rolled back, `:v1` remains untouched, and the app runs with the migrated in-memory snapshot plus a non-blocking warning.
   - `timers:v1` (`ExerciseTimer[]`) → `WorkoutGroup[]` in `library` with `tagIds: ["gt-exercise"]` and `pinnedToQuickAccess: true` for the first `MAX_QUICK_ACCESS_TIMERS` (10) items.
   - `groups:v1` (`RoutineGroup[]`) → `Routine[]` with `startItems: []`, `endItems: []`, and `mainItems` converting `TimeBlock v1 → TimeBlock v2` with `typeId: "builtin:transition"`.
   - Clean install (no `:v1` timers/groups): seeds 2 `TimeBlock` items with `typeId: "builtin:transition"` and `defaultNameKey` (`preset_hydration_name` `90s` `water_drop`, `preset_transition_name` `60s` `fitness_center`).
2. **Android (`Room` v3 + `DataStore`):**
   - Stores bounded 2-level `v2` tree payloads as JSON columns using `kotlinx.serialization.json` (matching `spec/routine.v2.schema.json` 1:1) rather than a polymorphic recursive adjacency table.
   - Runs an atomic, idempotent `v1 → v2` migration (or clean-install seeding of the 2 default blocks and 4 default tags) with dynamic runtime localization via Compose `LocalResources`.
