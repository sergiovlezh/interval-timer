import {
  DEFAULT_BLOCK_ICON,
  DEFAULT_SETTINGS,
  VALID_BLOCK_ICONS,
  type AccentPalette,
  type AlertSoundStyle,
  type AlertVolume,
  type AppLanguage,
  type BaseTheme,
  type CenterTapAction,
  type ExerciseTimer,
  type RoutineGroup,
  type RoutineItem,
  type TimeBlockIconKey,
  type TimerSettings,
} from '../domain/models.ts';

export const STORAGE_KEYS = {
  timers: 'interval-timer:timers:v1',
  groups: 'interval-timer:groups:v1',
  settings: 'interval-timer:settings:v1',
  language: 'interval-timer:lang:v1',
} as const;

let requestedPersistence = false;

function requestPersistentStorageOnce(): void {
  if (requestedPersistence) return;
  requestedPersistence = true;
  if (typeof navigator !== 'undefined' && navigator.storage?.persist) {
    void navigator.storage.persist().catch(() => {});
  }
}

function getStorage(): Storage | null {
  try {
    return typeof localStorage !== 'undefined' ? localStorage : null;
  } catch {
    return null;
  }
}

function safeReadJson(key: string): unknown {
  const storage = getStorage();
  if (!storage) return null;
  try {
    const raw = storage.getItem(key);
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

function safeWriteRaw(key: string, value: string): void {
  const storage = getStorage();
  if (!storage) return;
  try {
    storage.setItem(key, value);
    requestPersistentStorageOnce();
  } catch {
    // Ignore storage quota or private-mode errors gracefully.
  }
}

function asPositiveInt(value: unknown, fallback: number, min = 1): number {
  if (typeof value !== 'number' || !Number.isFinite(value)) return fallback;
  return Math.max(min, Math.trunc(value));
}

function sanitizeExerciseTimer(raw: unknown): ExerciseTimer | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as Record<string, unknown>;
  if (typeof obj.id !== 'string' || obj.id.trim().length === 0) return null;
  return {
    kind: 'exercise',
    id: obj.id,
    name: typeof obj.name === 'string' ? obj.name : '',
    sets: asPositiveInt(obj.sets, 3, 1),
    workSeconds: asPositiveInt(obj.workSeconds, 60, 1),
    restSeconds: asPositiveInt(obj.restSeconds, 60, 0),
    prepSeconds: asPositiveInt(obj.prepSeconds, 0, 0),
    coolDownSeconds: asPositiveInt(obj.coolDownSeconds, 0, 0),
    pinnedToQuickAccess: obj.pinnedToQuickAccess === true,
  };
}

function sanitizeRoutineItem(raw: unknown): RoutineItem | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as Record<string, unknown>;
  if (obj.kind === 'block') {
    if (typeof obj.id !== 'string' || !obj.id.trim()) return null;
    if (typeof obj.name !== 'string' || !obj.name.trim()) return null;
    const iconCandidate = obj.iconName as TimeBlockIconKey;
    return {
      kind: 'block',
      id: obj.id,
      name: obj.name,
      durationSeconds: asPositiveInt(obj.durationSeconds, 60, 1),
      iconName: VALID_BLOCK_ICONS.includes(iconCandidate) ? iconCandidate : DEFAULT_BLOCK_ICON,
    };
  }
  return sanitizeExerciseTimer(raw);
}

export function loadTimers(): ExerciseTimer[] {
  const parsed = safeReadJson(STORAGE_KEYS.timers);
  if (!Array.isArray(parsed)) return [];
  return parsed.map(sanitizeExerciseTimer).filter((t): t is ExerciseTimer => t !== null);
}

export function saveTimers(timers: ExerciseTimer[]): void {
  safeWriteRaw(STORAGE_KEYS.timers, JSON.stringify(timers));
}

export function loadGroups(): RoutineGroup[] {
  const parsed = safeReadJson(STORAGE_KEYS.groups);
  if (!Array.isArray(parsed)) return [];
  const groups: RoutineGroup[] = [];
  for (const raw of parsed) {
    if (!raw || typeof raw !== 'object') continue;
    const obj = raw as Record<string, unknown>;
    if (typeof obj.id !== 'string' || !obj.id.trim()) continue;
    if (typeof obj.name !== 'string' || !obj.name.trim()) continue;
    if (!Array.isArray(obj.items)) continue;
    const items = obj.items
      .map(sanitizeRoutineItem)
      .filter((item): item is RoutineItem => item !== null);
    if (items.length === 0) continue;
    groups.push({
      id: obj.id,
      name: obj.name,
      rounds: asPositiveInt(obj.rounds, 1, 1),
      pinnedToQuickAccess: obj.pinnedToQuickAccess === true,
      items,
    });
  }
  return groups;
}

export function saveGroups(groups: RoutineGroup[]): void {
  safeWriteRaw(STORAGE_KEYS.groups, JSON.stringify(groups));
}

const VALID_TAP_ACTIONS: readonly CenterTapAction[] = [
  'PAUSE_RESUME',
  'NEXT_INTERVAL',
  'RESTART_INTERVAL',
  'NONE',
];
const VALID_THEMES: readonly BaseTheme[] = ['OLED_BLACK', 'LIGHT', 'SYSTEM'];
const VALID_ACCENTS: readonly AccentPalette[] = [
  'MINT_TEAL',
  'ELECTRIC_CORAL',
  'COBALT_BLUE',
  'AMBER_GOLD',
  'MONOCHROME_WHITE',
];
const VALID_SOUND_STYLES: readonly AlertSoundStyle[] = [
  'CRISP_BELL',
  'SOFT_CHIME',
  'DIGITAL_BEEP',
];
const VALID_VOLUMES: readonly AlertVolume[] = ['MUTE', 'LOW', 'NORMAL', 'LOUD', 'EXTRA_LOUD'];

export function loadSettings(): TimerSettings {
  const parsed = safeReadJson(STORAGE_KEYS.settings);
  if (!parsed || typeof parsed !== 'object') return { ...DEFAULT_SETTINGS };
  const obj = parsed as Record<string, unknown>;

  return {
    centerTapAction: VALID_TAP_ACTIONS.includes(obj.centerTapAction as CenterTapAction)
      ? (obj.centerTapAction as CenterTapAction)
      : DEFAULT_SETTINGS.centerTapAction,
    showPrevNextButtons:
      typeof obj.showPrevNextButtons === 'boolean'
        ? obj.showPrevNextButtons
        : DEFAULT_SETTINGS.showPrevNextButtons,
    showStopButton:
      typeof obj.showStopButton === 'boolean' ? obj.showStopButton : DEFAULT_SETTINGS.showStopButton,
    showRestartButton:
      typeof obj.showRestartButton === 'boolean'
        ? obj.showRestartButton
        : DEFAULT_SETTINGS.showRestartButton,
    baseTheme: VALID_THEMES.includes(obj.baseTheme as BaseTheme)
      ? (obj.baseTheme as BaseTheme)
      : DEFAULT_SETTINGS.baseTheme,
    accentPalette: VALID_ACCENTS.includes(obj.accentPalette as AccentPalette)
      ? (obj.accentPalette as AccentPalette)
      : DEFAULT_SETTINGS.accentPalette,
    countdownBeepsEnabled:
      typeof obj.countdownBeepsEnabled === 'boolean'
        ? obj.countdownBeepsEnabled
        : DEFAULT_SETTINGS.countdownBeepsEnabled,
    vibrationEnabled:
      typeof obj.vibrationEnabled === 'boolean'
        ? obj.vibrationEnabled
        : DEFAULT_SETTINGS.vibrationEnabled,
    alertSoundStyle: VALID_SOUND_STYLES.includes(obj.alertSoundStyle as AlertSoundStyle)
      ? (obj.alertSoundStyle as AlertSoundStyle)
      : DEFAULT_SETTINGS.alertSoundStyle,
    alertVolume: VALID_VOLUMES.includes(obj.alertVolume as AlertVolume)
      ? (obj.alertVolume as AlertVolume)
      : DEFAULT_SETTINGS.alertVolume,
    keepScreenOn:
      typeof obj.keepScreenOn === 'boolean' ? obj.keepScreenOn : DEFAULT_SETTINGS.keepScreenOn,
    skipFinalRestOnLastSet:
      typeof obj.skipFinalRestOnLastSet === 'boolean'
        ? obj.skipFinalRestOnLastSet
        : DEFAULT_SETTINGS.skipFinalRestOnLastSet,
  };
}

export function saveSettings(settings: TimerSettings): void {
  safeWriteRaw(STORAGE_KEYS.settings, JSON.stringify(settings));
}

export function loadLanguage(): AppLanguage {
  const storage = getStorage();
  if (!storage) return 'system';
  try {
    const raw = storage.getItem(STORAGE_KEYS.language);
    if (raw === 'en' || raw === 'es') return raw;
  } catch {
    // Ignore storage read errors.
  }
  return 'system';
}

export function saveLanguage(language: AppLanguage): void {
  const storage = getStorage();
  if (!storage) return;
  try {
    if (language === 'system') {
      storage.removeItem(STORAGE_KEYS.language);
    } else {
      storage.setItem(STORAGE_KEYS.language, language);
    }
  } catch {
    // Ignore storage write errors.
  }
}

export function generateId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`;
}
