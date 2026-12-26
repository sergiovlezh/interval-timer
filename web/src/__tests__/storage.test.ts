import { beforeEach, describe, expect, it } from 'vitest';
import {
  DEFAULT_SETTINGS,
  type BlockTypeDefinition,
  type ExerciseTimer,
  type GroupTypeDefinition,
  type Routine,
  type RoutineGroup,
} from '../domain/models.ts';
import {
  countBlockTypeReferences,
  deleteBlockTypeAndReassign,
  deleteGroupTypeAndNullify,
  loadGroups,
  loadLanguage,
  loadLibrary,
  loadRoutines,
  loadSettings,
  loadTimers,
  migrateV1ToV2IfNeeded,
  saveGroups,
  saveLanguage,
  saveLibrary,
  saveRoutines,
  saveSettings,
  saveTimers,
  STORAGE_KEYS,
  STORAGE_KEYS_V2,
} from '../services/storage.ts';

class MemoryStorage implements Storage {
  private map = new Map<string, string>();
  get length(): number {
    return this.map.size;
  }
  clear(): void {
    this.map.clear();
  }
  getItem(key: string): string | null {
    return this.map.get(key) ?? null;
  }
  key(index: number): string | null {
    return Array.from(this.map.keys())[index] ?? null;
  }
  removeItem(key: string): void {
    this.map.delete(key);
  }
  setItem(key: string, value: string): void {
    this.map.set(key, value);
  }
}

describe('storage', () => {
  beforeEach(() => {
    (globalThis as { localStorage?: Storage }).localStorage = new MemoryStorage();
  });

  it('round-trips timers, groups, settings, and language', () => {
    const timer: ExerciseTimer = {
      kind: 'exercise',
      id: 't-1',
      name: 'HIIT',
      sets: 4,
      workSeconds: 40,
      restSeconds: 20,
      prepSeconds: 10,
      coolDownSeconds: 30,
      pinnedToQuickAccess: true,
    };
    const group: RoutineGroup = {
      id: 'g-1',
      name: 'Morning',
      rounds: 2,
      pinnedToQuickAccess: false,
      items: [
        { kind: 'block', id: 'b-1', name: 'Warm-up', durationSeconds: 120, iconName: 'timer' },
        timer,
      ],
    };

    saveTimers([timer]);
    saveGroups([group]);
    saveSettings({ ...DEFAULT_SETTINGS, baseTheme: 'LIGHT', alertVolume: 'NORMAL' });
    saveLanguage('es');

    expect(loadTimers()).toEqual([timer]);
    expect(loadGroups()).toEqual([group]);
    expect(loadSettings()).toEqual({
      ...DEFAULT_SETTINGS,
      baseTheme: 'LIGHT',
      alertVolume: 'NORMAL',
    });
    expect(loadLanguage()).toBe('es');

    saveLanguage('system');
    expect(loadLanguage()).toBe('system');
  });

  it('falls back safely on corrupted JSON or invalid values', () => {
    localStorage.setItem(STORAGE_KEYS.timers, '{broken');
    localStorage.setItem(STORAGE_KEYS.groups, '[{"id":"","name":"x","items":[]}]');
    localStorage.setItem(STORAGE_KEYS.settings, '{"baseTheme":"INVALID","alertVolume":"LOUD"}');
    localStorage.setItem(STORAGE_KEYS.language, 'fr');

    expect(loadTimers()).toEqual([]);
    expect(loadGroups()).toEqual([]);
    expect(loadSettings()).toEqual({
      ...DEFAULT_SETTINGS,
      baseTheme: 'OLED_BLACK',
      alertVolume: 'LOUD',
    });
    expect(loadLanguage()).toBe('system');
  });

  it('migrates v1 timers and routines losslessly and stays idempotent', () => {
    const v1Timer: ExerciseTimer = {
      kind: 'exercise',
      id: 't-legacy',
      name: 'Plank',
      sets: 3,
      workSeconds: 45,
      restSeconds: 15,
      prepSeconds: 5,
      coolDownSeconds: 10,
      pinnedToQuickAccess: false,
    };
    const v1Group: RoutineGroup = {
      id: 'g-legacy',
      name: 'Legacy Circuit',
      rounds: 2,
      pinnedToQuickAccess: true,
      items: [
        { kind: 'block', id: 'b-wu', name: 'Warm-up', durationSeconds: 120, iconName: 'timer' },
        v1Timer,
      ],
    };
    saveTimers([v1Timer]);
    saveGroups([v1Group]);

    const first = migrateV1ToV2IfNeeded();
    expect(first.storageWarning).toBe(false);
    expect(first.library).toHaveLength(1);
    expect(first.library[0].kind).toBe('group');
    if (first.library[0].kind === 'group') {
      // Forced true so no v1 saved timer disappears from Tab 1 Quick Access.
      expect(first.library[0].pinnedToQuickAccess).toBe(true);
      expect(first.library[0].sets).toBe(3);
      expect(first.library[0].startBlock?.durationSeconds).toBe(5);
      expect(first.library[0].endBlock?.durationSeconds).toBe(10);
    }
    expect(first.routines).toHaveLength(1);
    expect(first.routines[0].startItems).toEqual([]);
    expect(first.routines[0].endItems).toEqual([]);
    expect(first.routines[0].mainItems[0].kind).toBe('block');
    if (first.routines[0].mainItems[0].kind === 'block') {
      expect(first.routines[0].mainItems[0].typeId).toBe('builtin:transition');
    }

    // Subsequent call reads :v2 without duplicating or overwriting user edits.
    saveLibrary([]);
    const second = migrateV1ToV2IfNeeded();
    expect(second.library).toEqual([]);
  });

  it('seeds clean-install localized blocks once and rolls back on quota failure', () => {
    const seeded = migrateV1ToV2IfNeeded();
    expect(seeded.library).toHaveLength(2);
    expect(seeded.library[0].kind === 'block' && seeded.library[0].defaultNameKey).toBe(
      'preset_hydration_name',
    );

    // Simulate quota error on routines:v2 while :v1 still exists.
    const backing = new MemoryStorage();
    const origSet = backing.setItem.bind(backing);
    backing.setItem = (k: string, v: string) => {
      if (k === STORAGE_KEYS_V2.routines) {
        throw new Error('QuotaExceededError');
      }
      origSet(k, v);
    };
    (globalThis as { localStorage?: Storage }).localStorage = backing;
    saveTimers([
      {
        kind: 'exercise',
        id: 't-keep',
        name: 'Keep',
        sets: 2,
        workSeconds: 30,
        restSeconds: 10,
        prepSeconds: 0,
        coolDownSeconds: 0,
        pinnedToQuickAccess: true,
      },
    ]);

    const res = migrateV1ToV2IfNeeded();
    expect(res.storageWarning).toBe(true);
    expect(res.library).toHaveLength(1);
    expect(backing.getItem(STORAGE_KEYS_V2.meta)).toBeNull();
    expect(backing.getItem(STORAGE_KEYS_V2.library)).toBeNull();
  });

  it('sanitizes depth > 2 groups and cascades custom block/group type deletion', () => {
    const customBt: BlockTypeDefinition = {
      id: 'bt:rest:breath',
      name: 'BREATH',
      role: 'REST',
      soundProfile: 'REST',
      colorKey: 'CYAN',
      isBuiltIn: false,
    };
    const customGt: GroupTypeDefinition = { id: 'gt-core', name: 'Core', colorKey: 'CORAL' };

    const routine: Routine = {
      id: 'r1',
      name: 'Test',
      rounds: 1,
      startItems: [],
      mainItems: [
        {
          kind: 'group',
          id: 'l1',
          name: 'L1',
          groupTypeId: 'gt-core',
          sets: 1,
          startBlock: null,
          items: [
            {
              kind: 'group',
              id: 'l2',
              name: 'L2',
              groupTypeId: 'gt-core',
              sets: 1,
              startBlock: null,
              items: [
                {
                  kind: 'block',
                  id: 'b-ok',
                  name: 'OK',
                  typeId: 'bt:rest:breath',
                  durationSeconds: 30,
                  iconName: 'timer',
                },
                {
                  kind: 'group',
                  id: 'l3-drop',
                  name: 'ShouldDrop',
                  groupTypeId: null,
                  sets: 1,
                  startBlock: null,
                  items: [
                    {
                      kind: 'block',
                      id: 'b-drop',
                      name: 'Drop',
                      typeId: 'builtin:work',
                      durationSeconds: 10,
                      iconName: 'timer',
                    },
                  ],
                  endBlock: null,
                  pinnedToQuickAccess: false,
                },
              ],
              endBlock: null,
              pinnedToQuickAccess: false,
            },
          ],
          endBlock: null,
          pinnedToQuickAccess: false,
        },
      ],
      endItems: [],
    };
    saveRoutines([routine]);
    const sanitized = loadRoutines();
    const l2 = (sanitized[0].mainItems[0] as Extract<typeof routine.mainItems[0], { kind: 'group' }>)
      .items[0] as Extract<typeof routine.mainItems[0], { kind: 'group' }>;
    expect(l2.items).toHaveLength(1);
    expect(l2.items[0].id).toBe('b-ok');

    expect(countBlockTypeReferences('bt:rest:breath', [], sanitized)).toBe(1);
    const afterBt = deleteBlockTypeAndReassign('bt:rest:breath', [customBt], [], sanitized);
    expect(afterBt.replacementId).toBe('builtin:rest');
    expect(countBlockTypeReferences('bt:rest:breath', afterBt.library, afterBt.routines)).toBe(0);

    const afterGt = deleteGroupTypeAndNullify('gt-core', [customGt], [], afterBt.routines);
    expect(afterGt.groupTypes).toEqual([]);
    const g1 = afterGt.routines[0].mainItems[0];
    expect(g1.kind === 'group' && g1.groupTypeId).toBeNull();
    expect(loadLibrary()).toEqual([]);
  });

  it('defaults skipNestedPrepAndCooldown to true and persists updates', () => {
    expect(loadSettings().skipNestedPrepAndCooldown).toBe(true);
    saveSettings({ ...DEFAULT_SETTINGS, skipNestedPrepAndCooldown: false });
    expect(loadSettings().skipNestedPrepAndCooldown).toBe(false);
  });
});
