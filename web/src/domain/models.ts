export type IntervalPhase = 'PREP' | 'WORK' | 'REST' | 'COOL_DOWN' | 'BLOCK';

export type TimeBlockIconKey =
  | 'timer'
  | 'water_drop'
  | 'self_improvement'
  | 'fitness_center'
  | 'bolt'
  | 'pause_circle';

export interface ExerciseTimer {
  kind: 'exercise';
  id: string;
  name: string;
  sets: number;
  workSeconds: number;
  restSeconds: number;
  prepSeconds: number;
  coolDownSeconds: number;
  pinnedToQuickAccess: boolean;
}

export interface TimeBlock {
  kind: 'block';
  id: string;
  name: string;
  durationSeconds: number;
  iconName: TimeBlockIconKey;
}

export type RoutineItem = ExerciseTimer | TimeBlock;

export interface RoutineGroup {
  id: string;
  name: string;
  rounds: number;
  pinnedToQuickAccess: boolean;
  items: RoutineItem[];
}

export interface IntervalTimerExportBundle {
  schemaVersion: 1;
  timers: ExerciseTimer[];
  groups: RoutineGroup[];
}

export interface IntervalStep {
  index: number;
  phase: IntervalPhase;
  durationSeconds: number;
  durationMs: number;
  label: string;
  setIndex: number | null;
  totalSets: number | null;
  roundIndex: number | null;
  totalRounds: number | null;
  itemIndex: number | null;
  totalItems: number | null;
  sourceItemId: string;
}

export interface ExpandedWorkout {
  id: string;
  title: string;
  isGroup: boolean;
  totalRounds: number;
  steps: IntervalStep[];
  totalDurationSeconds: number;
  totalDurationMs: number;
}

export type CenterTapAction = 'PAUSE_RESUME' | 'NEXT_INTERVAL' | 'RESTART_INTERVAL' | 'NONE';

export type BaseTheme = 'OLED_BLACK' | 'LIGHT' | 'SYSTEM';

export type AccentPalette =
  | 'MINT_TEAL'
  | 'ELECTRIC_CORAL'
  | 'COBALT_BLUE'
  | 'AMBER_GOLD'
  | 'MONOCHROME_WHITE';

export type AlertSoundStyle = 'CRISP_BELL' | 'SOFT_CHIME' | 'DIGITAL_BEEP';

export type AlertVolume = 'MUTE' | 'LOW' | 'NORMAL' | 'LOUD' | 'EXTRA_LOUD';

export type AppLanguage = 'system' | 'en' | 'es';

export interface TimerSettings {
  centerTapAction: CenterTapAction;
  showPrevNextButtons: boolean;
  showStopButton: boolean;
  showRestartButton: boolean;
  baseTheme: BaseTheme;
  accentPalette: AccentPalette;
  countdownBeepsEnabled: boolean;
  vibrationEnabled: boolean;
  alertSoundStyle: AlertSoundStyle;
  alertVolume: AlertVolume;
  keepScreenOn: boolean;
  skipFinalRestOnLastSet: boolean;
  skipNestedPrepAndCooldown: boolean;
}

export const DEFAULT_SETTINGS: TimerSettings = {
  centerTapAction: 'PAUSE_RESUME',
  showPrevNextButtons: true,
  showStopButton: true,
  showRestartButton: true,
  baseTheme: 'OLED_BLACK',
  accentPalette: 'MINT_TEAL',
  countdownBeepsEnabled: true,
  vibrationEnabled: true,
  alertSoundStyle: 'CRISP_BELL',
  alertVolume: 'LOUD',
  keepScreenOn: true,
  skipFinalRestOnLastSet: true,
  skipNestedPrepAndCooldown: true,
};

export const DEFAULT_BUILDER_VALUES = {
  sets: 3,
  prepSeconds: 5,
  workSeconds: 60,
  restSeconds: 60,
  coolDownSeconds: 0,
} as const;

export const DEFAULT_BLOCK_ICON: TimeBlockIconKey = 'timer';

export const VALID_BLOCK_ICONS: readonly TimeBlockIconKey[] = [
  'timer',
  'water_drop',
  'self_improvement',
  'fitness_center',
  'bolt',
  'pause_circle',
];

// --- spec v2.0 unified blocks & groups model (additive during migration) ---

export type SemanticColorKey =
  | 'MINT_TEAL'
  | 'SKY_BLUE'
  | 'AMBER'
  | 'LAVENDER'
  | 'SLATE'
  | 'CORAL'
  | 'CYAN'
  | 'MONO';

export const VALID_SEMANTIC_COLORS: readonly SemanticColorKey[] = [
  'MINT_TEAL',
  'SKY_BLUE',
  'AMBER',
  'LAVENDER',
  'SLATE',
  'CORAL',
  'CYAN',
  'MONO',
];

export type BlockRole = 'WORK' | 'REST' | 'TRANSITION';

export type SoundCueProfile = 'WORK' | 'REST' | 'NEUTRAL';

export type BuiltInBlockTypeId =
  | 'builtin:work'
  | 'builtin:rest'
  | 'builtin:prep'
  | 'builtin:cooldown'
  | 'builtin:transition';

export interface BlockTypeDefinition {
  id: string;
  name: string;
  role: BlockRole;
  soundProfile: SoundCueProfile;
  colorKey: SemanticColorKey;
  isBuiltIn: boolean;
}

export const BUILTIN_BLOCK_TYPES: readonly BlockTypeDefinition[] = [
  {
    id: 'builtin:work',
    name: '',
    role: 'WORK',
    soundProfile: 'WORK',
    colorKey: 'MINT_TEAL',
    isBuiltIn: true,
  },
  {
    id: 'builtin:rest',
    name: '',
    role: 'REST',
    soundProfile: 'REST',
    colorKey: 'SKY_BLUE',
    isBuiltIn: true,
  },
  {
    id: 'builtin:prep',
    name: '',
    role: 'TRANSITION',
    soundProfile: 'NEUTRAL',
    colorKey: 'AMBER',
    isBuiltIn: true,
  },
  {
    id: 'builtin:cooldown',
    name: '',
    role: 'TRANSITION',
    soundProfile: 'REST',
    colorKey: 'LAVENDER',
    isBuiltIn: true,
  },
  {
    id: 'builtin:transition',
    name: '',
    role: 'TRANSITION',
    soundProfile: 'NEUTRAL',
    colorKey: 'SLATE',
    isBuiltIn: true,
  },
];

export type DefaultGroupTypeNameKey =
  | 'group_type_exercise'
  | 'group_type_warmup'
  | 'group_type_stretch'
  | 'group_type_superset';

export interface GroupTypeDefinition {
  id: string;
  name: string;
  defaultNameKey?: DefaultGroupTypeNameKey;
  colorKey: SemanticColorKey;
}

export const DEFAULT_GROUP_TYPES: readonly GroupTypeDefinition[] = [
  { id: 'gt-exercise', name: '', defaultNameKey: 'group_type_exercise', colorKey: 'MINT_TEAL' },
  { id: 'gt-warmup', name: '', defaultNameKey: 'group_type_warmup', colorKey: 'AMBER' },
  { id: 'gt-stretch', name: '', defaultNameKey: 'group_type_stretch', colorKey: 'LAVENDER' },
  { id: 'gt-superset', name: '', defaultNameKey: 'group_type_superset', colorKey: 'CORAL' },
];

export type DefaultSeedBlockNameKey = 'preset_hydration_name' | 'preset_transition_name';

export interface TimeBlockV2 {
  kind: 'block';
  id: string;
  name: string;
  defaultNameKey?: DefaultSeedBlockNameKey;
  typeId: string;
  durationSeconds: number;
  iconName: TimeBlockIconKey;
}

export type GroupChildItem = TimeBlockV2 | WorkoutGroup;

export interface WorkoutGroup {
  kind: 'group';
  id: string;
  name: string;
  groupTypeId: string | null;
  sets: number;
  startBlock: TimeBlockV2 | null;
  items: GroupChildItem[];
  endBlock: TimeBlockV2 | null;
  pinnedToQuickAccess: boolean;
}

export type RoutineEntry = TimeBlockV2 | WorkoutGroup;

export type RoutineZone = 'START' | 'MAIN' | 'END';

export interface Routine {
  id: string;
  name: string;
  rounds: number;
  startItems: RoutineEntry[];
  mainItems: RoutineEntry[];
  endItems: RoutineEntry[];
}

export type LibraryItem = TimeBlockV2 | WorkoutGroup;

export interface IntervalTimerExportBundleV2 {
  schemaVersion: 2;
  blockTypes?: BlockTypeDefinition[];
  groupTypes?: GroupTypeDefinition[];
  library?: LibraryItem[];
  routines?: Routine[];
}

export type StepOrigin = 'STANDALONE_BLOCK' | 'GROUP_START' | 'GROUP_STEP' | 'GROUP_END';

export interface QueueSubItem {
  key: string;
  name: string;
  firstStepIndex: number;
  lastStepIndex: number;
  colorKey: SemanticColorKey;
  durationSeconds: number;
  stepIndices: number[];
  isSubGroup: boolean;
  sets?: number;
}

export interface QueueSectionItemV2 {
  zone: RoutineZone | null;
  roundIndex: number | null;
  itemIndex: number;
  firstStepIndex: number;
  lastStepIndex: number;
  name: string;
  kind: 'block' | 'group';
  colorKey: SemanticColorKey;
  durationSeconds: number;
  sets?: number;
  stepCount: number;
  isExpandable: boolean;
  subItems: QueueSubItem[];
}

export interface QueueZoneSection {
  zone: RoutineZone | null;
  roundIndex: number | null;
  items: QueueSectionItemV2[];
}

export interface IntervalStepV2 {
  index: number;
  durationSeconds: number;
  durationMs: number;
  origin: StepOrigin;
  blockTypeId: string;
  customBadgeLabel: string | null;
  role: BlockRole;
  soundProfile: SoundCueProfile;
  colorKey: SemanticColorKey;
  groupName: string;
  subGroupName: string | null;
  blockName: string;
  setIndex: number | null;
  totalSets: number | null;
  outerSetIndex: number | null;
  outerTotalSets: number | null;
  stepUnitIndex: number | null;
  totalStepUnits: number | null;
  outerStepUnitIndex: number | null;
  outerTotalStepUnits: number | null;
  zone: RoutineZone | null;
  roundIndex: number | null;
  totalRounds: number | null;
  activityItemId: string;
  queueSectionIndex: number | null;
  queueSubItemIndex: number | null;
}

export interface ExpandedWorkoutV2 {
  id: string;
  title: string;
  hasQueue: boolean;
  hasMainZone: boolean;
  totalRounds: number;
  queue: QueueZoneSection[];
  steps: IntervalStepV2[];
  totalDurationSeconds: number;
  totalDurationMs: number;
}

export const MAX_EXPANDED_STEPS = 5_000;
