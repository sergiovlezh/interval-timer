# Prompts para Google Stitch — Android Interval Timer (Material Design 3)

Esta guía está organizada siguiendo las mejores prácticas de **Google Stitch** (*Zoom-Out → Zoom-In* y vocabulario explícito de componentes **Material Design 3 / Material You**).

> [!TIP]
> **Flujo recomendado dentro de Google Stitch:**
> 1. Empieza pegando el **Prompt 1 (Pantalla Principal "Timers")**, que ya incluye el bloque base del sistema de diseño OLED Material 3.
> 2. Cuando te guste el resultado visual de esa primera pantalla, **bloquea/guarda el Design System** en el panel de Stitch para que las demás pantallas hereden exactamente la misma paleta, tipografía y radios de borde.
> 3. Luego genera los **Prompts 2 al 7** uno por uno como pantallas adicionales del mismo proyecto.

---

## Mapa de Arquitectura y Flujo de Pantallas

```mermaid
flowchart LR
    Nav["Bottom Navigation Bar (3 Tabs)"] --> T1["1. Timers Tab (Quick Builder + Chips)"]
    Nav --> T2["3. Groups Tab (Saved Routines)"]
    Nav --> T3["6. Menu Tab (Hub)"]

    T1 -->|"Tap Group Chip"| T1B["2. Timers Tab (Group Preview + Mini-Player)"]
    T1 -->|"Tap Extended FAB Start"| Run["5. Active Running Timer"]
    T1B -->|"Tap Start / Mini-Player"| Run
    T2 -->|"Tap Direct Play"| Run
    T2 -->|"Create / Edit"| EditG["4. Edit Group (Exercises + Time Blocks)"]
    Run -->|"Tap Queue Icon (Groups only)"| Queue["5B. Routine Exercise Queue Sheet"]
    T3 -->|"Tap Settings"| Set["7. Settings (Controls, OLED Themes, Audio)"]
```

---

## Bloque Maestro de Design System (Referencia Global)

Si Google Stitch te pide una descripción global del proyecto o del sistema de diseño antes de crear pantallas, pega este bloque:

```text
 Native Android Mobile Application built strictly on Material Design 3 (Material You / M3 Expressive) guidelines, inspired by the clean, high-contrast ergonomics of the modern Google Clock Android app.

Default Visual Theme & Color System:
- True OLED Dark Theme by default: Pure black background canvas (#000000) paired with flat tonal surface layering using Material 3 dark surface tokens (Surface Container Low #121416, Surface Container #1A1C1E, Surface Container High #24282C) — avoid heavy drop shadows.
- Primary Accent Palette: Vibrant Mint/Teal primary tone (#4FD8EB / #00D2B8) with harmonious On-Primary and Primary Container tokens.
- Semantic Interval Phase Accents (harmonized for OLED contrast):
  * Preparation: Warm Amber (#FFB951)
  * Work / Time per Set: Energetic Mint Teal (#00E5C3)
  * Rest: Calm Sky Blue (#7CC8FF)
  * Cool Down: Soft Lavender (#D0BCFF)
  * Standalone Time Block: Neutral Tonal Slate (#B8C8D0)

Typography, Shapes & Ergonomics:
- Crisp sans-serif UI labels (Google Sans / Roboto Flex style) paired with tabular monospace numerals (tnum) for all countdowns and MM:SS time inputs so digits never jitter.
- Material 3 rounded shape scale: Large / Extra-Large corner radii (24dp–28dp) for cards and sheets; Full-pill corner radii for FilterChips, Extended FABs, and active navigation indicators.
- Minimum 48x48dp accessible touch targets across all steppers and transport controls.
```

---

## Prompt 1 — Pantalla Principal `Timers` (Constructor Rápido + Chips Mixtos)

Pega este prompt primero para establecer el estilo base de toda la aplicación:

```text
Platform: Android Mobile App (Material Design 3 / Material You guidelines, inspired by the Google Clock app).
Theme: True OLED Dark Theme (#000000 pure black background) with Material 3 tonal surface cards (Surface Container #181B1E), vibrant Mint-Teal primary accents, and subtle semantic phase color indicators. No heavy drop shadows; use clean tonal elevation and 24dp rounded corners on cards.

Screen Goal: Main "Timers" destination (Tab 1) allowing the user to immediately configure and start a fixed-structure single-exercise interval timer from scratch, OR tap a user-saved shortcut chip at the top.

Layout & Component Hierarchy (Top to Bottom):

1. Top App Bar (Small M3 TopAppBar):
   - Left: App title "Interval Timer" in Headline Small typography.
   - Right: Two subtle text/icon actions: a "Clear" reset button (deselects any active preset and resets values to clean defaults) and a "Save" icon button (saves current configuration as a reusable timer preset).

2. Quick-Access Favorites & Presets Strip:
   - Section label "Quick Access" in Label Medium muted text.
   - Horizontally scrollable row of Material 3 FilterChips with full-pill corners showing 1 default starter preset ("Default 3x1:00") alongside user-created items (mixing single timers like "Plank Hold" and multi-exercise routines like "Full Body A", "Full Body B").
   - Currently NO chip is selected (clean from-scratch state).

3. Main Single-Timer Quick Builder Card (M3 Filled Card, 24dp radius):
   - Fixed 5-part interval structure (no dynamic adding of extra Work/Rest pairs inside a single exercise):
   - Top Optional Row — "Preparation" (runs once at start): Displayed in a compact collapsible/toggleable M3 row with an Amber accent dot, subtitle "Optional • Once at start", MM:SS pill "00:05", and a toggle switch or "×" button to disable/set to 00:00.
   - Required Row 1 — "Sets" (repetitions): Bold title "Sets", subtitle "Work + Rest cycles", with large accessible circular tonal "-" and "+" stepper buttons flanking a tappable bold monospace integer "3".
   - Required Row 2 — "Time per Set (Work)": Mint-Teal accent dot, bold label, "-" and "+" tonal steppers flanking a prominent tappable MM:SS pill container "01:00" (tapping opens fast keypad entry).
   - Required Row 3 — "Rest": Sky-Blue accent dot, bold label, "-" and "+" tonal steppers flanking a tappable MM:SS pill container "01:00".
   - Bottom Optional Row — "Cool Down" (runs once at end): Displayed in its disabled/collapsed state as a subtle dashed tonal action row "+ Add Cool Down (Optional • Once at end)" with a Lavender accent icon.

4. Floating Primary Action:
   - Anchored bottom-right above the navigation bar: A prominent Material 3 Extended Floating Action Button (ExtendedFAB) in Primary Container tone with full-pill corners, play icon, and live calculated total duration: "▶ Start • 05:05".

5. Bottom Navigation Bar (M3 NavigationBar):
   - Exactly 3 top-level destinations with pill-shaped active indicator on the first item:
     1) "Timers" (active, timer icon)
     2) "Groups" (inactive, stacked routine cards icon)
     3) "Menu" (inactive, menu/grid icon)
```

---

## Prompt 2 — Pantalla `Timers` (Con Rutina "Full Body A" Seleccionada + Mini-Player Activo)

Este prompt genera la variante clave de la primera pantalla: qué pasa cuando el usuario toca el chip de una rutina multi-ejercicio como **"Full Body A"** y además cómo luce la barra flotante cuando **ya hay 1 temporizador corriendo**:

```text
Platform: Android Mobile App (Material Design 3, True OLED Dark Theme matching the locked design system).

Screen Goal: Alternate state of the "Timers" tab showing two important UX behaviors: (1) what appears when a multi-exercise Group chip ("Full Body A") is selected in the Quick-Access strip, and (2) the persistent Mini-Player docked above the Bottom Navigation Bar because only ONE timer can run at a time.

Layout & Component Hierarchy (Top to Bottom):

1. Top App Bar:
   - Title "Interval Timer" on the left; trailing "Deselect / Clear" text button with "×" icon on the right to return to the blank single-timer builder.

2. Quick-Access Chips Strip:
   - Horizontal M3 FilterChips row where "Full Body A" is actively selected (filled Primary Container pill with leading checkmark and trailing "×" clear icon), alongside unselected chips "Full Body B", "Default 3x1:00", and "HIIT".

3. Selected Routine Summary Card (replaces the single-timer form while a Group chip is active):
   - Material 3 Filled Card (24dp corners) header displaying "Full Body A", an "Edit Group" tonal icon button, and 3 compact metadata chips: "1 Round", "5 Exercises + 1 Block", "Total: 28:15".
   - Clean vertical preview timeline inside the card listing the sequence:
     * "Warm-up Mobility" (Standalone Time Block • 03:00)
     * "1. Barbell Squat" (3 Sets • 01:00 Work / 01:00 Rest)
     * "2. Bench Press" (3 Sets • 01:00 Work / 01:00 Rest)
     * "3. Bent-over Row" (3 Sets • 01:00 Work / 01:00 Rest)
     * "+ 2 more items..."

4. Floating Start Action & Single-Active-Timer Mini-Player:
   - Above the mini-player (right-aligned): Extended FAB "▶ Start • 28:15".
   - Docked directly above the Bottom Navigation Bar (full width with 12dp horizontal margin, 16dp rounded corners, Surface Container High background with subtle Mint-Teal progress border at bottom):
     * Persistent Mini-Player bar showing: pulsing Mint-Teal dot, "WORK • Set 2/3 — Push-ups", bold monospace countdown "00:38", compact Pause icon button, and expand chevron "⌃" (tapping opens the full-screen running timer).

5. Bottom Navigation Bar:
   - 3 destinations: "Timers" (active), "Groups", "Menu".
```

---

## Prompt 3 — Pestaña `Groups` (Biblioteca de Rutinas del Usuario)

```text
Platform: Android Mobile App (Material Design 3, True OLED Dark Theme matching the locked design system).

Screen Goal: "Groups" destination (Tab 2) where the user manages and directly launches multi-exercise workout routines (such as "Full Body A" and "Full Body B") composed of multiple timers and standalone time blocks.

Layout & Component Hierarchy (Top to Bottom):

1. Top App Bar:
   - Large/Medium Material 3 TopAppBar with title "Groups" and a subtle search or sort icon on the right.

2. Group Cards List (Vertical scrollable list of M3 Filled Cards on OLED black canvas, 24dp rounded corners):
   - Card 1 — "Full Body A":
     * Left/Center content: Bold title "Full Body A" with a small pin icon (pinned to Quick Access), metadata row "Rounds: 1 • 5 Exercises • 1 Transition Block", and bold monospace total duration badge "28:15".
     * Subtle horizontal preview pills of first exercises: "Warm-up 3:00", "Squat", "Bench Press", "+3".
     * Right side: A prominent circular filled Primary IconButton (48x48dp) with a "▶" Play icon for instant 1-tap launch, plus a subtle 3-dot overflow menu (Edit, Duplicate, Pin to Timers, Delete).
   - Card 2 — "Full Body B":
     * Title "Full Body B", metadata "Rounds: 1 • 5 Exercises", total duration "25:00", direct circular "▶" Play button.
   - Card 3 — "Core & Mobility Circuit":
     * Title "Core & Mobility Circuit", metadata "Rounds: 3 • 4 Exercises • 2 Rest Blocks", total duration "18:45", direct circular "▶" Play button.

3. Floating Action Button:
   - Anchored bottom-right above the Bottom Navigation Bar: Material 3 Extended FAB "+ New Group".

4. Bottom Navigation Bar:
   - 3 destinations: "Timers", "Groups" (active pill indicator), "Menu".
```

---

## Prompt 4 — Pantalla `Create / Edit Group` (Ejercicios + Bloques de Tiempo Individuales Reordenables)

```text
Platform: Android Mobile App (Material Design 3, True OLED Dark Theme matching the locked design system).

Screen Goal: "Edit Group" screen where the user builds a multi-step workout routine by combining fixed-structure Exercise Timers AND flexible Standalone Time Blocks that can be dragged and placed anywhere (before, between, or after exercises).

Layout & Component Hierarchy (Top to Bottom):

1. Top App Bar:
   - Leading back arrow "←", title "Edit Group", live calculated total time pill badge "28:15" in Surface Container High, and trailing Save checkmark icon button "✓".

2. Group Header Controls:
   - Material 3 OutlinedTextField for Group Name containing "Full Body B".
   - Compact M3 Surface card row for "Group Rounds" (how many times the entire sequence repeats): label "Rounds" on the left, circular "-" and "+" stepper buttons flanking bold monospace "1" (default 1) on the right.

3. Reorderable Sequence List (Drag-and-Drop enabled):
   - Section header: "Sequence (6 items)" with helper hint "Drag to reorder".
   - Visually distinguish Exercise Timers from Standalone Time Blocks:
     * Item 1 (Standalone Time Block — placed before exercises): Compact tonal card with a Slate/Amber left accent bar, leading 6-dot drag handle "⋮⋮", stopwatch icon, title "General Warm-up", single duration pill "03:00", and trailing delete/edit icon.
     * Item 2 (Exercise Timer Card): Elevated M3 Filled Card with leading drag handle "⋮⋮", bold title "Romanian Deadlift", structured summary chips "Sets: 3", "Work: 01:00", "Rest: 01:00", "Cool Down: 01:00", and trailing trash/edit icon.
     * Item 3 (Exercise Timer Card): Drag handle "⋮⋮", title "Push-ups", summary chips "Sets: 3", "Work: 01:00", "Rest: 01:00".
     * Item 4 (Standalone Time Block — placed BETWEEN exercises): Compact tonal card with leading drag handle "⋮⋮", water-drop/clock icon, title "Hydration & Machine Setup", single duration pill "01:30", and trailing trash icon.
     * Item 5 (Exercise Timer Card): Drag handle "⋮⋮", title "Military Press", summary chips "Sets: 3", "Work: 01:00", "Rest: 01:00".

4. Dual Bottom Add Bar (Pinned cleanly above system gesture bar):
   - Two side-by-side Material 3 buttons with full-pill corners:
     * Primary Filled Button: "+ Add Exercise" (lets user create an exercise timer or pick from saved presets).
     * Secondary Tonal Button: "+ Add Time Block" (inserts a standalone single-duration block anywhere in the list).
```

---

## Prompt 5 — Pantalla `Active Running Timer` (Reproductor Circular Interactivo)

Respeta tu captura de referencia, **elimina por completo la barra de volumen superior**, hace clicable el centro del círculo, agrega el botón de lista de ejercicios (exclusivo para rutinas/grupos) y soporta los botones inferiores configurables:

```text
Platform: Android Mobile App (Material Design 3, True OLED Dark Theme #000000 pure black canvas for maximum gym readability and battery savings).

Screen Goal: Full-screen Active Running Timer view currently executing an exercise inside a Group ("Full Body B"). Clean, distraction-free layout with NO volume slider at the top, an interactive tappable center progress ring, a top-right button to inspect the Group's exercise list, and customizable bottom transport controls.

Layout & Component Hierarchy (Top to Bottom):

1. Minimal Top Bar (NO volume slider):
   - Top-Left: Downward chevron icon button "⌄" (minimizes player into the Mini-Player bar).
   - Top-Center: Subtle muted subtitle "Full Body B • Round 1 of 1".
   - Top-Right: Material 3 tonal icon button with a playlist/queue icon labeled or badged "2/6" (opens the Routine Exercise Queue drawer/sheet; this button ONLY appears when running a multi-item Group, hidden for single timers).

2. Phase & Current Exercise Header (Centered):
   - Semantic phase pill badge in Mint-Teal container: "WORK" (changes to Amber for Preparation, Sky-Blue for Rest, Lavender for Cool Down).
   - Large bold title below: "Push-ups" (Headline Medium).
   - Subtitle counter: "Set 2 of 3" in Label Large muted text.

3. Interactive Circular Countdown Ring (Center Hero):
   - Large high-contrast circular progress track (dark grey inactive track, thick rounded Mint-Teal active progress arc).
   - Inside the circle (Tappable Interactive Zone):
     * Primary countdown of the current interval in giant tabular numerals: "00:42" (Display Large, crisp white).
     * Directly underneath in smaller muted tabular numerals: "21:18" (total remaining time of the entire routine).
     * Very subtle micro-hint chip at the bottom inside the ring: "Tap center to Pause" (reflecting the user-configurable center-tap action).

4. Subtle "Up Next" Pill (Below the ring):
   - Compact pill container in Surface Container Low: "Next: Rest • 01:00".

5. Bottom Customizable Transport Controls Row:
   - Horizontally centered row of 5 ergonomic Material 3 controls (visibility of secondary buttons is user-configurable in Settings):
     1) Stop button (square icon "⏹", 48dp tonal icon button)
     2) Previous Interval button (skip-back icon "⏮", 48dp tonal icon button)
     3) Large Central Play / Pause button (prominent 72dp Primary filled pill/circle button showing Pause icon "⏸")
     4) Next Interval button (skip-forward icon "⏭", 48dp tonal icon button)
     5) Restart / Reset button (counter-clockwise arrow "↺", 48dp tonal icon button)
```

### Prompt 5B — Sub-estado: Lista Desplegable de Ejercicios de la Rutina (`Routine Queue Drawer`)

Úsalo como pantalla adicional o como prompt de refinamiento sobre el Prompt 5 para diseñar el panel lateral / acordeón de ejercicios:

```text
Platform: Android Mobile App (Material Design 3, True OLED Dark Theme).

Screen Goal: Active Running Timer screen with the right-side modal Side Sheet (or expandable queue drawer) open after tapping the top-right Routine Queue button during a Group workout ("Full Body B").

Layout Details:
- Background (dimmed on the left): The circular Active Timer ring ("00:42") remains partially visible so the user never loses track of time while checking the routine.
- Right-Side Material 3 Modal Side Sheet (Surface Container High, 28dp left rounded corners, 78% screen width):
  * Header: "Full Body B — Queue" with "Round 1/1" badge and close icon "×".
  * Vertical timeline list of all items in the routine:
    1. "General Warm-up" (03:00) — Completed (muted with checkmark)
    2. "Romanian Deadlift" (3 Sets • 01:00/01:00) — Completed (muted with checkmark)
    3. "Push-ups" (Set 2 of 3 • Active now) — Highlighted in Mint-Teal Primary Container card with live indicator
    4. "Hydration & Machine Setup" (Standalone Block • 01:30) — Upcoming
    5. "Military Press" (3 Sets • 01:00/01:00) — Upcoming
    6. "Plank" (3 Sets • 00:45/00:30) — Upcoming
```

---

## Prompt 6 — Pestaña `Menu` (Hub de Información, Ajustes y Soporte)

```text
Platform: Android Mobile App (Material Design 3, True OLED Dark Theme matching the locked design system).

Screen Goal: Third top-level destination "Menu" (Tab 3 in the Bottom Navigation Bar), acting as a clean, welcoming Material 3 hub screen providing access to Settings, FAQ, About/GitHub Repository, and developer support ("Buy Me a Coffee").

Layout & Component Hierarchy (Top to Bottom):

1. Top App Bar & App Identity Header:
   - Medium M3 TopAppBar titled "Menu".
   - Compact minimal app banner card showing a sleek minimalist stopwatch glyph, app name "Interval Timer", and version pill "v1.0.0 • Android".

2. Primary Hub Cards (Grouped Material 3 Filled List Cards with 20dp rounded corners, leading tonal icon badges, titles, subtitles, and trailing chevrons "›"):
   - Card 1 — "Settings":
     * Leading gear icon in Primary Container; subtitle "Player controls, OLED & color themes, audio, workout rules".
   - Card 2 — "FAQ & How It Works":
     * Leading help/question icon; subtitle "Learn about interval sets, groups, and standalone time blocks".
   - Card 3 — "About & Source Code":
     * Leading code/GitHub icon; subtitle "App credits, open-source licenses, and GitHub repository".

3. Highlighted Support Card:
   - Distinct warm tonal M3 card (Amber/Tertiary Container accent on OLED black) with a coffee cup icon:
     * Title: "Buy Me a Coffee"
     * Subtitle: "Enjoying your workouts? Support independent development."
     * Trailing pill button: "Support ↗"

4. Bottom Navigation Bar:
   - 3 destinations: "Timers", "Groups", "Menu" (active pill indicator).
```

---

## Prompt 7 — Pantalla `Settings` (Controles Configurables + Selector de Temas OLED y Paletas)

```text
Platform: Android Mobile App (Material Design 3, True OLED Dark Theme matching the locked design system).

Screen Goal: Comprehensive "Settings" screen accessed from the Menu tab, allowing the user to customize which buttons appear on the active timer player, assign an action to tapping the center of the timer ring, choose between OLED Dark / Light themes plus extra accent color palettes, and adjust audio/workout behavior.

Layout & Component Hierarchy (Scrollable M3 grouped preference sections):

1. Top App Bar:
   - Back arrow "←" and title "Settings".

2. Section 1 — "Active Player Controls" (M3 Surface Container card):
   - Exposed Dropdown / List Item: "Center Ring Tap Action" — currently set to "Pause / Resume" (subtitle hint: "Options: Pause/Resume, Next Interval, Restart Interval, Disabled").
   - Subheader "Visible Transport Buttons" with Material 3 Checkboxes/Switches:
     * [Checked] "Show Previous & Next buttons (⏮ / ⏭)"
     * [Checked] "Show Stop button (⏹)"
     * [Checked] "Show Restart button (↺)"

3. Section 2 — "Appearance & Color Palettes" (M3 Surface Container card):
   - Segmented Button Row for Base Theme: "OLED Black" (selected), "Dark Gray", "Light", "System".
   - "Accent Color Palette" horizontal swatch picker with circular M3 tonal color previews (selected swatch shows a checkmark ring):
     * "Mint Teal" (selected default)
     * "Dynamic (Material You)"
     * "Electric Coral"
     * "Cobalt Blue"
     * "Amber Gold"
     * "Monochrome White"

4. Section 3 — "Sound & Haptics" (M3 Surface Container card):
   - Toggle Switch (On): "3-2-1 Countdown Beeps"
   - Toggle Switch (On): "Vibration on Phase Change"
   - List Item: "Alert Sound Style" -> "Crisp Bell"

5. Section 4 — "Workout Behavior" (M3 Surface Container card):
   - Toggle Switch (On): "Keep Screen On During Active Timer"
   - Toggle Switch (Off): "Skip Final Rest on Last Set"
```
