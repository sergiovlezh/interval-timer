export type TimeBlockIconKey =
  | 'timer'
  | 'water_drop'
  | 'self_improvement'
  | 'fitness_center'
  | 'bolt'
  | 'pause_circle'
  | 'layers'
  | 'none';

export const DEFAULT_BLOCK_ICON: TimeBlockIconKey = 'timer';
export const DEFAULT_GROUP_ICON: TimeBlockIconKey = 'fitness_center';
export const DEFAULT_COMPOUND_ICON: TimeBlockIconKey = 'layers';
export const DEFAULT_ROUTINE_ICON: TimeBlockIconKey = 'layers';

export const VALID_BLOCK_ICONS: readonly TimeBlockIconKey[] = [
  'timer',
  'water_drop',
  'self_improvement',
  'fitness_center',
  'bolt',
  'pause_circle',
  'layers',
];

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
  { id: 'builtin:work', name: '', role: 'WORK', soundProfile: 'WORK', colorKey: 'MINT_TEAL', isBuiltIn: true },
  { id: 'builtin:rest', name: '', role: 'REST', soundProfile: 'REST', colorKey: 'SKY_BLUE', isBuiltIn: true },
  { id: 'builtin:prep', name: '', role: 'TRANSITION', soundProfile: 'NEUTRAL', colorKey: 'AMBER', isBuiltIn: true },
  { id: 'builtin:cooldown', name: '', role: 'TRANSITION', soundProfile: 'REST', colorKey: 'LAVENDER', isBuiltIn: true },
  { id: 'builtin:transition', name: '', role: 'TRANSITION', soundProfile: 'NEUTRAL', colorKey: 'SLATE', isBuiltIn: true },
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

export interface TimeBlock {
  kind: 'block';
  id: string;
  name: string;
  defaultNameKey?: DefaultSeedBlockNameKey;
  tagIds?: string[];
  typeId: string;
  durationSeconds: number;
  iconName: TimeBlockIconKey;
  iconEmoji?: string;
  targetReps?: number;
  manualAdvance?: boolean;
  lastUsedAt?: number;
}

export type TimeBlockV2 = TimeBlock;

export type GroupChildItem = TimeBlock | WorkoutGroup;

export interface WorkoutGroup {
  kind: 'group';
  id: string;
  name: string;
  tagIds: string[];
  iconName?: TimeBlockIconKey;
  iconEmoji?: string;
  isCompound?: boolean;
  sets: number;
  startBlock: TimeBlock | null;
  items: GroupChildItem[];
  endBlock: TimeBlock | null;
  pinnedToQuickAccess: boolean;
  lastUsedAt?: number;
}

export type RoutineEntry = TimeBlock | WorkoutGroup;

export type RoutineZone = 'START' | 'MAIN' | 'END';

export interface Routine {
  id: string;
  name: string;
  rounds: number;
  tagIds?: string[];
  iconName?: TimeBlockIconKey;
  iconEmoji?: string;
  startItems: RoutineEntry[];
  mainItems: RoutineEntry[];
  endItems: RoutineEntry[];
}

export type LibraryItem = TimeBlock | WorkoutGroup;

export interface IntervalTimerExportBundle {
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
  isEstimated?: boolean;
  targetReps?: number;
}

export interface QueueSectionItem {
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
  isEstimated?: boolean;
  targetReps?: number;
}

export interface QueueZoneSection {
  zone: RoutineZone | null;
  roundIndex: number | null;
  items: QueueSectionItem[];
}

export interface IntervalStep {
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
  targetReps?: number;
  manualAdvance?: boolean;
}

export type IntervalStepV2 = IntervalStep;

export interface ExpandedWorkout {
  id: string;
  title: string;
  hasQueue: boolean;
  hasMainZone: boolean;
  hasEstimatedDuration: boolean;
  totalRounds: number;
  queue: QueueZoneSection[];
  steps: IntervalStep[];
  totalDurationSeconds: number;
  totalDurationMs: number;
}

export type ExpandedWorkoutV2 = ExpandedWorkout;

export const MAX_EXPANDED_STEPS = 5_000;

export const MAX_QUICK_ACCESS_TIMERS = 10;

export const ESTIMATED_SECONDS_PER_REP = 6;

export const MAX_TARGET_REPS = 999;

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
  compactTimerBuilder: boolean;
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
  compactTimerBuilder: false,
};

export const DEFAULT_BUILDER_VALUES = {
  sets: 3,
  prepSeconds: 5,
  workSeconds: 60,
  restSeconds: 60,
  coolDownSeconds: 0,
} as const;
