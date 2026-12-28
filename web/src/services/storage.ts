import {
  BUILTIN_BLOCK_TYPES,
  DEFAULT_BLOCK_ICON,
  DEFAULT_GROUP_TYPES,
  DEFAULT_SETTINGS,
  MAX_QUICK_ACCESS_TIMERS,
  MAX_TARGET_REPS,
  VALID_BLOCK_ICONS,
  VALID_SEMANTIC_COLORS,
  type AccentPalette,
  type AlertSoundStyle,
  type AlertVolume,
  type AppLanguage,
  type BaseTheme,
  type BlockRole,
  type BlockTypeDefinition,
  type CenterTapAction,
  type DefaultGroupTypeNameKey,
  type DefaultSeedBlockNameKey,
  type GroupChildItem,
  type GroupTypeDefinition,
  type LibraryItem,
  type Routine,
  type RoutineEntry,
  type SemanticColorKey,
  type SoundCueProfile,
  type TimeBlock,
  type TimeBlockIconKey,
  type TimerSettings,
  type WorkoutGroup,
} from '../domain/models.ts';
import { getBuiltInForRole, resolveBlockType, supportsRepsBlockType } from '../domain/treeUtils.ts';

/** Legacy v1 keys kept read-only for atomic migration. */
export const STORAGE_KEYS = {
  timers: 'interval-timer:timers:v1',
  groups: 'interval-timer:groups:v1',
  settings: 'interval-timer:settings:v1',
  language: 'interval-timer:lang:v1',
} as const;

export const STORAGE_KEYS_V2 = {
  meta: 'interval-timer:meta:v2',
  blockTypes: 'interval-timer:block-types:v2',
  groupTypes: 'interval-timer:group-types:v2',
  library: 'interval-timer:library:v2',
  routines: 'interval-timer:routines:v2',
} as const;

// Minimal internal v1 shapes used strictly for migrating existing localStorage data.
interface V1ExerciseTimer {
  kind: 'exercise';
  id: string;
  name: string;
  sets: number;
  workSeconds: number;
  restSeconds: number;
  prepSeconds: number;
  coolDownSeconds: number;
}

interface V1TimeBlock {
  kind: 'block';
  id: string;
  name: string;
  durationSeconds: number;
  iconName: TimeBlockIconKey;
}

interface V1RoutineGroup {
  id: string;
  name: string;
  rounds: number;
  items: Array<V1ExerciseTimer | V1TimeBlock>;
}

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

function safeWriteRaw(key: string, value: string): boolean {
  const storage = getStorage();
  if (!storage) return false;
  try {
    storage.setItem(key, value);
    requestPersistentStorageOnce();
    return true;
  } catch {
    // Signal failure to callers so multi-key migrations never mask v1 data.
    return false;
  }
}

function safeRemoveKey(key: string): void {
  const storage = getStorage();
  if (!storage) return;
  try {
    storage.removeItem(key);
  } catch {
    // Ignore storage errors during rollback.
  }
}

function writeAndVerifyJson(key: string, value: unknown): boolean {
  const serialized = JSON.stringify(value);
  if (!safeWriteRaw(key, serialized)) return false;
  const storage = getStorage();
  if (!storage) return false;
  try {
    return storage.getItem(key) === serialized;
  } catch {
    return false;
  }
}

function asPositiveInt(value: unknown, fallback: number, min = 1): number {
  if (typeof value !== 'number' || !Number.isFinite(value)) return fallback;
  return Math.max(min, Math.trunc(value));
}

function readV1Exercise(raw: unknown): V1ExerciseTimer | null {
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
  };
}

function readV1Timers(): V1ExerciseTimer[] {
  const parsed = safeReadJson(STORAGE_KEYS.timers);
  if (!Array.isArray(parsed)) return [];
  return parsed.map(readV1Exercise).filter((t): t is V1ExerciseTimer => t !== null);
}

function readV1Groups(): V1RoutineGroup[] {
  const parsed = safeReadJson(STORAGE_KEYS.groups);
  if (!Array.isArray(parsed)) return [];
  const groups: V1RoutineGroup[] = [];
  for (const raw of parsed) {
    if (!raw || typeof raw !== 'object') continue;
    const obj = raw as Record<string, unknown>;
    if (typeof obj.id !== 'string' || !obj.id.trim()) continue;
    if (typeof obj.name !== 'string' || !obj.name.trim()) continue;
    if (!Array.isArray(obj.items)) continue;
    const items: Array<V1ExerciseTimer | V1TimeBlock> = [];
    for (const rawItem of obj.items) {
      if (!rawItem || typeof rawItem !== 'object') continue;
      const itemObj = rawItem as Record<string, unknown>;
      if (itemObj.kind === 'block') {
        if (typeof itemObj.id !== 'string' || !itemObj.id.trim()) continue;
        if (typeof itemObj.name !== 'string' || !itemObj.name.trim()) continue;
        const iconCandidate = itemObj.iconName as TimeBlockIconKey;
        items.push({
          kind: 'block',
          id: itemObj.id,
          name: itemObj.name,
          durationSeconds: asPositiveInt(itemObj.durationSeconds, 60, 1),
          iconName: VALID_BLOCK_ICONS.includes(iconCandidate) ? iconCandidate : DEFAULT_BLOCK_ICON,
        });
      } else {
        const ex = readV1Exercise(rawItem);
        if (ex) items.push(ex);
      }
    }
    if (items.length === 0) continue;
    groups.push({
      id: obj.id,
      name: obj.name,
      rounds: asPositiveInt(obj.rounds, 1, 1),
      items,
    });
  }
  return groups;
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
    skipNestedPrepAndCooldown:
      typeof obj.skipNestedPrepAndCooldown === 'boolean'
        ? obj.skipNestedPrepAndCooldown
        : DEFAULT_SETTINGS.skipNestedPrepAndCooldown,
    compactTimerBuilder:
      typeof obj.compactTimerBuilder === 'boolean'
        ? obj.compactTimerBuilder
        : DEFAULT_SETTINGS.compactTimerBuilder,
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

// --- spec v2.0 persistence, atomic migration, and cascade helpers ---

const VALID_BLOCK_ROLES: readonly BlockRole[] = ['WORK', 'REST', 'TRANSITION'];
const VALID_GROUP_DEFAULT_KEYS: readonly DefaultGroupTypeNameKey[] = [
  'group_type_exercise',
  'group_type_warmup',
  'group_type_stretch',
  'group_type_superset',
];
const VALID_SEED_BLOCK_KEYS: readonly DefaultSeedBlockNameKey[] = [
  'preset_hydration_name',
  'preset_transition_name',
];

function soundProfileForRole(role: BlockRole): SoundCueProfile {
  if (role === 'WORK') return 'WORK';
  if (role === 'REST') return 'REST';
  return 'NEUTRAL';
}

function sanitizeCustomBlockType(raw: unknown): BlockTypeDefinition | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as Record<string, unknown>;
  if (typeof obj.id !== 'string' || !obj.id.trim()) return null;
  if (BUILTIN_BLOCK_TYPES.some((bt) => bt.id === obj.id)) return null;
  const name = typeof obj.name === 'string' ? obj.name.trim().slice(0, 32) : '';
  if (!name) return null;
  const role: BlockRole = VALID_BLOCK_ROLES.includes(obj.role as BlockRole)
    ? (obj.role as BlockRole)
    : 'TRANSITION';
  const colorKey: SemanticColorKey = VALID_SEMANTIC_COLORS.includes(obj.colorKey as SemanticColorKey)
    ? (obj.colorKey as SemanticColorKey)
    : 'SLATE';
  return {
    id: obj.id,
    name,
    role,
    soundProfile: soundProfileForRole(role),
    colorKey,
    isBuiltIn: false,
  };
}

function sanitizeGroupType(raw: unknown): GroupTypeDefinition | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as Record<string, unknown>;
  if (typeof obj.id !== 'string' || !obj.id.trim()) return null;
  const defaultNameKey = VALID_GROUP_DEFAULT_KEYS.includes(
    obj.defaultNameKey as DefaultGroupTypeNameKey,
  )
    ? (obj.defaultNameKey as DefaultGroupTypeNameKey)
    : undefined;
  const name = typeof obj.name === 'string' ? obj.name.trim().slice(0, 32) : '';
  if (!name && !defaultNameKey) return null;
  const colorKey: SemanticColorKey = VALID_SEMANTIC_COLORS.includes(obj.colorKey as SemanticColorKey)
    ? (obj.colorKey as SemanticColorKey)
    : 'MINT_TEAL';
  return defaultNameKey
    ? { id: obj.id, name, defaultNameKey, colorKey }
    : { id: obj.id, name, colorKey };
}

function sanitizeTimeBlock(raw: unknown, requireName: boolean): TimeBlock | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as Record<string, unknown>;
  if (obj.kind !== 'block') return null;
  if (typeof obj.id !== 'string' || !obj.id.trim()) return null;
  const name = typeof obj.name === 'string' ? obj.name : '';
  const defaultNameKey = VALID_SEED_BLOCK_KEYS.includes(
    obj.defaultNameKey as DefaultSeedBlockNameKey,
  )
    ? (obj.defaultNameKey as DefaultSeedBlockNameKey)
    : undefined;
  if (requireName && name.trim().length === 0 && !defaultNameKey) return null;
  const typeId =
    typeof obj.typeId === 'string' && obj.typeId.trim().length > 0
      ? obj.typeId
      : 'builtin:transition';
  const durationSeconds = Math.min(3599, asPositiveInt(obj.durationSeconds, 60, 1));
  const iconCandidate = obj.iconName as TimeBlockIconKey;
  const iconName =
    iconCandidate === 'none' || VALID_BLOCK_ICONS.includes(iconCandidate)
      ? iconCandidate
      : DEFAULT_BLOCK_ICON;
  const iconEmoji =
    typeof obj.iconEmoji === 'string' && obj.iconEmoji.trim().length > 0
      ? obj.iconEmoji.trim().slice(0, 8)
      : undefined;

  const canHaveReps = supportsRepsBlockType(typeId);
  const rawReps =
    canHaveReps && typeof obj.targetReps === 'number' && Number.isFinite(obj.targetReps)
      ? Math.trunc(obj.targetReps)
      : 0;
  const targetReps = rawReps >= 1 ? Math.min(MAX_TARGET_REPS, rawReps) : undefined;
  const manualAdvance = canHaveReps && targetReps !== undefined && obj.manualAdvance === true;

  const lastUsedAt =
    typeof obj.lastUsedAt === 'number' && Number.isFinite(obj.lastUsedAt) && obj.lastUsedAt >= 0
      ? obj.lastUsedAt
      : undefined;

  const tagIds = Array.isArray(obj.tagIds)
    ? Array.from(
        new Set(
          obj.tagIds
            .filter((x): x is string => typeof x === 'string' && x.trim().length > 0)
            .map((x) => x.trim()),
        ),
      )
    : [];

  const base: TimeBlock = defaultNameKey
    ? { kind: 'block', id: obj.id, name, defaultNameKey, typeId, durationSeconds, iconName }
    : { kind: 'block', id: obj.id, name, typeId, durationSeconds, iconName };
  return {
    ...base,
    ...(tagIds.length > 0 ? { tagIds } : {}),
    ...(iconEmoji !== undefined ? { iconEmoji } : {}),
    ...(targetReps !== undefined ? { targetReps } : {}),
    ...(manualAdvance ? { manualAdvance: true } : {}),
    ...(lastUsedAt !== undefined ? { lastUsedAt } : {}),
  };
}

function sanitizeWorkoutGroup(raw: unknown, depth: 1 | 2): WorkoutGroup | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as Record<string, unknown>;
  if (obj.kind !== 'group') return null;
  if (typeof obj.id !== 'string' || !obj.id.trim()) return null;
  const name = typeof obj.name === 'string' ? obj.name.trim() : '';
  if (!name) return null;
  if (!Array.isArray(obj.items)) return null;

  const items: GroupChildItem[] = [];
  for (const rawChild of obj.items) {
    if (!rawChild || typeof rawChild !== 'object') continue;
    const childObj = rawChild as Record<string, unknown>;
    if (childObj.kind === 'block') {
      const sanitized = sanitizeTimeBlock(rawChild, false);
      if (sanitized) items.push(sanitized);
    } else if (childObj.kind === 'group' && depth === 1) {
      // Enforce max nesting depth of 2: drop any Level-3 groups silently.
      const sanitized = sanitizeWorkoutGroup(rawChild, 2);
      if (sanitized) items.push(sanitized);
    }
  }
  if (items.length === 0) return null;

  let tagIds: string[] = [];
  if (Array.isArray(obj.tagIds)) {
    tagIds = Array.from(
      new Set(
        obj.tagIds.filter((x): x is string => typeof x === 'string' && x.trim().length > 0),
      ),
    );
  } else if (typeof obj.groupTypeId === 'string' && obj.groupTypeId.trim().length > 0) {
    // Legacy single groupTypeId -> multi tagIds.
    tagIds = [obj.groupTypeId.trim()];
  }
  const isCompound =
    depth === 1 && (obj.isCompound === true || items.some((c) => c.kind === 'group'));
  const sets = Math.min(99, asPositiveInt(obj.sets, 1, 1));
  const startBlock = obj.startBlock ? sanitizeTimeBlock(obj.startBlock, false) : null;
  const endBlock = obj.endBlock ? sanitizeTimeBlock(obj.endBlock, false) : null;

  const lastUsedAt =
    typeof obj.lastUsedAt === 'number' && Number.isFinite(obj.lastUsedAt) && obj.lastUsedAt >= 0
      ? obj.lastUsedAt
      : undefined;

  const iconCandidate = obj.iconName as TimeBlockIconKey;
  const iconName: TimeBlockIconKey | undefined =
    iconCandidate === 'none' || VALID_BLOCK_ICONS.includes(iconCandidate)
      ? iconCandidate
      : undefined;
  const iconEmoji =
    typeof obj.iconEmoji === 'string' && obj.iconEmoji.trim().length > 0
      ? obj.iconEmoji.trim().slice(0, 8)
      : undefined;

  const group: WorkoutGroup = {
    kind: 'group',
    id: obj.id,
    name,
    tagIds,
    ...(iconName !== undefined ? { iconName } : {}),
    ...(iconEmoji !== undefined ? { iconEmoji } : {}),
    ...(isCompound ? { isCompound: true } : {}),
    sets,
    startBlock,
    items,
    endBlock,
    pinnedToQuickAccess: depth === 1 && obj.pinnedToQuickAccess === true,
  };
  return lastUsedAt !== undefined ? { ...group, lastUsedAt } : group;
}

function sanitizeRoutineEntry(raw: unknown): RoutineEntry | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as Record<string, unknown>;
  if (obj.kind === 'block') return sanitizeTimeBlock(raw, true);
  if (obj.kind === 'group') {
    const grp = sanitizeWorkoutGroup(raw, 1);
    return grp ? { ...grp, pinnedToQuickAccess: false } : null;
  }
  return null;
}

function sanitizeRoutine(raw: unknown): Routine | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as Record<string, unknown>;
  if (typeof obj.id !== 'string' || !obj.id.trim()) return null;
  const name = typeof obj.name === 'string' ? obj.name.trim() : '';
  if (!name) return null;

  const startItems = Array.isArray(obj.startItems)
    ? obj.startItems.map(sanitizeRoutineEntry).filter((x): x is RoutineEntry => x !== null)
    : [];
  const mainItems = Array.isArray(obj.mainItems)
    ? obj.mainItems.map(sanitizeRoutineEntry).filter((x): x is RoutineEntry => x !== null)
    : [];
  const endItems = Array.isArray(obj.endItems)
    ? obj.endItems.map(sanitizeRoutineEntry).filter((x): x is RoutineEntry => x !== null)
    : [];

  if (startItems.length + mainItems.length + endItems.length === 0) return null;
  const rounds = mainItems.length === 0 ? 1 : Math.min(99, asPositiveInt(obj.rounds, 1, 1));
  const tagIds = Array.isArray(obj.tagIds)
    ? Array.from(
        new Set(
          obj.tagIds.filter((x): x is string => typeof x === 'string' && x.trim().length > 0),
        ),
      )
    : [];

  const iconCandidate = obj.iconName as TimeBlockIconKey;
  const iconName: TimeBlockIconKey | undefined =
    iconCandidate === 'none' || VALID_BLOCK_ICONS.includes(iconCandidate)
      ? iconCandidate
      : undefined;
  const iconEmoji =
    typeof obj.iconEmoji === 'string' && obj.iconEmoji.trim().length > 0
      ? obj.iconEmoji.trim().slice(0, 8)
      : undefined;

  return {
    id: obj.id,
    name,
    rounds,
    tagIds,
    ...(iconName !== undefined ? { iconName } : {}),
    ...(iconEmoji !== undefined ? { iconEmoji } : {}),
    startItems,
    mainItems,
    endItems,
  };
}

function convertV1ExerciseToGroup(
  timer: V1ExerciseTimer,
  pinnedToQuickAccess: boolean,
): WorkoutGroup {
  const items: TimeBlock[] = [
    {
      kind: 'block',
      id: generateId(),
      name: '',
      typeId: 'builtin:work',
      durationSeconds: Math.min(3599, Math.max(1, timer.workSeconds)),
      iconName: 'timer',
    },
  ];
  if (timer.restSeconds > 0) {
    items.push({
      kind: 'block',
      id: generateId(),
      name: '',
      typeId: 'builtin:rest',
      durationSeconds: Math.min(3599, timer.restSeconds),
      iconName: 'timer',
    });
  }

  return {
    kind: 'group',
    id: timer.id,
    name: timer.name.trim() || 'Timer',
    tagIds: ['gt-exercise'],
    sets: Math.min(99, Math.max(1, timer.sets)),
    startBlock:
      timer.prepSeconds > 0
        ? {
            kind: 'block',
            id: generateId(),
            name: '',
            typeId: 'builtin:prep',
            durationSeconds: Math.min(3599, timer.prepSeconds),
            iconName: 'timer',
          }
        : null,
    items,
    endBlock:
      timer.coolDownSeconds > 0
        ? {
            kind: 'block',
            id: generateId(),
            name: '',
            typeId: 'builtin:cooldown',
            durationSeconds: Math.min(3599, timer.coolDownSeconds),
            iconName: 'timer',
          }
        : null,
    pinnedToQuickAccess,
  };
}

function buildCleanInstallLibrarySeeds(): TimeBlock[] {
  return [
    {
      kind: 'block',
      id: 'seed-hydration',
      name: '',
      defaultNameKey: 'preset_hydration_name',
      typeId: 'builtin:transition',
      durationSeconds: 90,
      iconName: 'water_drop',
    },
    {
      kind: 'block',
      id: 'seed-transition',
      name: '',
      defaultNameKey: 'preset_transition_name',
      typeId: 'builtin:transition',
      durationSeconds: 60,
      iconName: 'fitness_center',
    },
  ];
}

export function loadCustomBlockTypes(): BlockTypeDefinition[] {
  const parsed = safeReadJson(STORAGE_KEYS_V2.blockTypes);
  if (!Array.isArray(parsed)) return [];
  return parsed
    .map(sanitizeCustomBlockType)
    .filter((bt): bt is BlockTypeDefinition => bt !== null);
}

export function saveCustomBlockTypes(types: BlockTypeDefinition[]): boolean {
  return safeWriteRaw(STORAGE_KEYS_V2.blockTypes, JSON.stringify(types));
}

export function loadGroupTypes(): GroupTypeDefinition[] {
  const parsed = safeReadJson(STORAGE_KEYS_V2.groupTypes);
  if (!Array.isArray(parsed)) return [...DEFAULT_GROUP_TYPES];
  return parsed.map(sanitizeGroupType).filter((gt): gt is GroupTypeDefinition => gt !== null);
}

export function saveGroupTypes(types: GroupTypeDefinition[]): boolean {
  return safeWriteRaw(STORAGE_KEYS_V2.groupTypes, JSON.stringify(types));
}

export function loadLibrary(): LibraryItem[] {
  const parsed = safeReadJson(STORAGE_KEYS_V2.library);
  if (!Array.isArray(parsed)) return [];
  const items: LibraryItem[] = [];
  for (const raw of parsed) {
    if (!raw || typeof raw !== 'object') continue;
    const obj = raw as Record<string, unknown>;
    if (obj.kind === 'block') {
      const sanitized = sanitizeTimeBlock(raw, true);
      if (sanitized) items.push(sanitized);
    } else if (obj.kind === 'group') {
      const sanitized = sanitizeWorkoutGroup(raw, 1);
      if (sanitized) items.push(sanitized);
    }
  }
  return items;
}

export function saveLibrary(items: LibraryItem[]): boolean {
  return safeWriteRaw(STORAGE_KEYS_V2.library, JSON.stringify(items));
}

export function loadRoutines(): Routine[] {
  const parsed = safeReadJson(STORAGE_KEYS_V2.routines);
  if (!Array.isArray(parsed)) return [];
  return parsed.map(sanitizeRoutine).filter((r): r is Routine => r !== null);
}

export function saveRoutines(routines: Routine[]): boolean {
  return safeWriteRaw(STORAGE_KEYS_V2.routines, JSON.stringify(routines));
}

export interface V2StorageBootstrapResult {
  customBlockTypes: BlockTypeDefinition[];
  groupTypes: GroupTypeDefinition[];
  library: LibraryItem[];
  routines: Routine[];
  storageWarning: boolean;
}

/**
 * Idempotent v1 -> v2 migration.
 * Writes and read-verifies `groupTypes`, `library`, and `routines` BEFORE committing `meta:v2`.
 * On quota/write failure, rolls back partial :v2 keys and returns migrated in-memory state
 * with `storageWarning: true` so existing :v1 backups are never masked.
 */
export function migrateV1ToV2IfNeeded(): V2StorageBootstrapResult {
  const meta = safeReadJson(STORAGE_KEYS_V2.meta) as Record<string, unknown> | null;
  if (meta && meta.migratedFromV1 === true) {
    return {
      customBlockTypes: loadCustomBlockTypes(),
      groupTypes: loadGroupTypes(),
      library: loadLibrary(),
      routines: loadRoutines(),
      storageWarning: false,
    };
  }

  const v1Timers = readV1Timers();
  const v1Groups = readV1Groups();
  const hadV1Data = v1Timers.length > 0 || v1Groups.length > 0;

  const groupTypes: GroupTypeDefinition[] = DEFAULT_GROUP_TYPES.map((gt) => ({ ...gt }));
  const library: LibraryItem[] = hadV1Data
    ? v1Timers.map((t, idx) => convertV1ExerciseToGroup(t, idx < MAX_QUICK_ACCESS_TIMERS))
    : buildCleanInstallLibrarySeeds();

  const routines: Routine[] = v1Groups.map((group) => {
    const mainItems: RoutineEntry[] = group.items.map((item) => {
      if (item.kind === 'block') {
        return {
          kind: 'block',
          id: item.id,
          name: item.name,
          typeId: 'builtin:transition',
          durationSeconds: Math.min(3599, Math.max(1, item.durationSeconds)),
          iconName: item.iconName,
        };
      }
      return convertV1ExerciseToGroup(item, false);
    });
    return {
      id: group.id,
      name: group.name,
      rounds: Math.min(99, Math.max(1, group.rounds)),
      startItems: [],
      mainItems,
      endItems: [],
    };
  });

  const wroteGroupTypes = writeAndVerifyJson(STORAGE_KEYS_V2.groupTypes, groupTypes);
  const wroteLibrary = wroteGroupTypes && writeAndVerifyJson(STORAGE_KEYS_V2.library, library);
  const wroteRoutines = wroteLibrary && writeAndVerifyJson(STORAGE_KEYS_V2.routines, routines);
  const wroteBlockTypes = wroteRoutines && writeAndVerifyJson(STORAGE_KEYS_V2.blockTypes, []);

  if (!wroteBlockTypes) {
    safeRemoveKey(STORAGE_KEYS_V2.groupTypes);
    safeRemoveKey(STORAGE_KEYS_V2.library);
    safeRemoveKey(STORAGE_KEYS_V2.routines);
    safeRemoveKey(STORAGE_KEYS_V2.blockTypes);
    return {
      customBlockTypes: [],
      groupTypes,
      library,
      routines,
      storageWarning: true,
    };
  }

  const wroteMeta = writeAndVerifyJson(STORAGE_KEYS_V2.meta, {
    migratedFromV1: true,
    librarySeeded: true,
  });

  return {
    customBlockTypes: [],
    groupTypes,
    library,
    routines,
    storageWarning: !wroteMeta,
  };
}

function countBlockTypeInNode(node: LibraryItem, blockTypeId: string): number {
  if (node.kind === 'block') return node.typeId === blockTypeId ? 1 : 0;
  let count = 0;
  if (node.startBlock?.typeId === blockTypeId) count += 1;
  if (node.endBlock?.typeId === blockTypeId) count += 1;
  for (const child of node.items) {
    count += countBlockTypeInNode(child, blockTypeId);
  }
  return count;
}

export function countBlockTypeReferences(
  blockTypeId: string,
  library: readonly LibraryItem[],
  routines: readonly Routine[],
): number {
  let count = 0;
  for (const item of library) count += countBlockTypeInNode(item, blockTypeId);
  for (const routine of routines) {
    for (const entry of [...routine.startItems, ...routine.mainItems, ...routine.endItems]) {
      count += countBlockTypeInNode(entry, blockTypeId);
    }
  }
  return count;
}

function reassignBlockTypeInNode<T extends LibraryItem>(
  node: T,
  removedId: string,
  replacementId: string,
): T {
  if (node.kind === 'block') {
    return node.typeId === removedId ? ({ ...node, typeId: replacementId } as T) : node;
  }
  return {
    ...node,
    startBlock:
      node.startBlock && node.startBlock.typeId === removedId
        ? { ...node.startBlock, typeId: replacementId }
        : node.startBlock,
    endBlock:
      node.endBlock && node.endBlock.typeId === removedId
        ? { ...node.endBlock, typeId: replacementId }
        : node.endBlock,
    items: node.items.map((child) => reassignBlockTypeInNode(child, removedId, replacementId)),
  } as T;
}

export function deleteBlockTypeAndReassign(
  removedId: string,
  customBlockTypes: readonly BlockTypeDefinition[],
  library: readonly LibraryItem[],
  routines: readonly Routine[],
): {
  customBlockTypes: BlockTypeDefinition[];
  library: LibraryItem[];
  routines: Routine[];
  replacementId: string;
} {
  const target = resolveBlockType(removedId, customBlockTypes);
  const replacementId = getBuiltInForRole(target.role).id;
  const nextTypes = customBlockTypes.filter((bt) => bt.id !== removedId);
  const nextLibrary = library.map((item) =>
    reassignBlockTypeInNode(item, removedId, replacementId),
  );
  const nextRoutines = routines.map((routine) => ({
    ...routine,
    startItems: routine.startItems.map((e) => reassignBlockTypeInNode(e, removedId, replacementId)),
    mainItems: routine.mainItems.map((e) => reassignBlockTypeInNode(e, removedId, replacementId)),
    endItems: routine.endItems.map((e) => reassignBlockTypeInNode(e, removedId, replacementId)),
  }));
  return {
    customBlockTypes: nextTypes,
    library: nextLibrary,
    routines: nextRoutines,
    replacementId,
  };
}

function nullifyGroupTypeInNode<T extends LibraryItem>(node: T, removedId: string): T {
  if (node.kind === 'block') {
    if (!node.tagIds || !node.tagIds.includes(removedId)) return node;
    const nextTagIds = node.tagIds.filter((id) => id !== removedId);
    const { tagIds: _dropped, ...rest } = node;
    return (nextTagIds.length > 0 ? { ...rest, tagIds: nextTagIds } : rest) as T;
  }
  return {
    ...node,
    tagIds: node.tagIds.filter((id) => id !== removedId),
    items: node.items.map((child) => nullifyGroupTypeInNode(child, removedId)),
  } as T;
}

export function deleteGroupTypeAndNullify(
  removedId: string,
  groupTypes: readonly GroupTypeDefinition[],
  library: readonly LibraryItem[],
  routines: readonly Routine[],
): {
  groupTypes: GroupTypeDefinition[];
  library: LibraryItem[];
  routines: Routine[];
} {
  return {
    groupTypes: groupTypes.filter((gt) => gt.id !== removedId),
    library: library.map((item) => nullifyGroupTypeInNode(item, removedId)),
    routines: routines.map((routine) => ({
      ...routine,
      tagIds: (routine.tagIds ?? []).filter((id) => id !== removedId),
      startItems: routine.startItems.map((e) => nullifyGroupTypeInNode(e, removedId)),
      mainItems: routine.mainItems.map((e) => nullifyGroupTypeInNode(e, removedId)),
      endItems: routine.endItems.map((e) => nullifyGroupTypeInNode(e, removedId)),
    })),
  };
}
