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
