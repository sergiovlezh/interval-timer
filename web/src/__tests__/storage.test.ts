import { beforeEach, describe, expect, it } from 'vitest';
import {
  DEFAULT_SETTINGS,
  type BlockTypeDefinition,
  type GroupTypeDefinition,
  type Routine,
} from '../domain/models.ts';
import {
  countBlockTypeReferences,
  deleteBlockTypeAndReassign,
  deleteGroupTypeAndNullify,
  loadLanguage,
  loadLibrary,
  loadRoutines,
  loadSettings,
  migrateV1ToV2IfNeeded,
  saveLanguage,
  saveLibrary,
  saveRoutines,
  saveSettings,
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

  it('round-trips settings and language', () => {
    expect(DEFAULT_SETTINGS.compactTimerBuilder).toBe(false);
    saveSettings({
      ...DEFAULT_SETTINGS,
      baseTheme: 'LIGHT',
      alertVolume: 'NORMAL',
      compactTimerBuilder: true,
    });
    saveLanguage('es');

    expect(loadSettings()).toEqual({
      ...DEFAULT_SETTINGS,
      baseTheme: 'LIGHT',
      alertVolume: 'NORMAL',
      compactTimerBuilder: true,
    });
    expect(loadLanguage()).toBe('es');

    saveLanguage('system');
    expect(loadLanguage()).toBe('system');
  });

  it('falls back safely on corrupted JSON or invalid values', () => {
    localStorage.setItem(STORAGE_KEYS_V2.library, '{broken');
    localStorage.setItem(STORAGE_KEYS_V2.routines, '[{"id":"","name":"x","mainItems":[]}]');
    localStorage.setItem(STORAGE_KEYS.settings, '{"baseTheme":"INVALID","alertVolume":"LOUD"}');
    localStorage.setItem(STORAGE_KEYS.language, 'fr');

    expect(loadLibrary()).toEqual([]);
    expect(loadRoutines()).toEqual([]);
    expect(loadSettings()).toEqual({
      ...DEFAULT_SETTINGS,
      baseTheme: 'OLED_BLACK',
      alertVolume: 'LOUD',
    });
    expect(loadLanguage()).toBe('system');
  });

  it('migrates v1 timers and routines losslessly and stays idempotent', () => {
    const v1Timer = {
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
    const v1Group = {
      id: 'g-legacy',
      name: 'Legacy Circuit',
      rounds: 2,
      pinnedToQuickAccess: true,
      items: [
        { kind: 'block', id: 'b-wu', name: 'Warm-up', durationSeconds: 120, iconName: 'timer' },
        v1Timer,
      ],
    };
    localStorage.setItem(STORAGE_KEYS.timers, JSON.stringify([v1Timer]));
    localStorage.setItem(STORAGE_KEYS.groups, JSON.stringify([v1Group]));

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
    backing.setItem(
      STORAGE_KEYS.timers,
      JSON.stringify([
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
      ]),
    );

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
          tagIds: ['gt-core'],
          sets: 1,
          startBlock: null,
          items: [
            {
              kind: 'group',
              id: 'l2',
              name: 'L2',
              tagIds: ['gt-core'],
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
                  tagIds: [],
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
    expect(g1.kind === 'group' && g1.tagIds).toEqual([]);
    expect(loadLibrary()).toEqual([]);
  });

  it('migrates legacy groupTypeId to tagIds and keeps other tags on tag delete', () => {
    localStorage.setItem(
      STORAGE_KEYS_V2.library,
      JSON.stringify([
        {
          kind: 'group',
          id: 'legacy',
          name: 'Legacy',
          groupTypeId: 'gt-warmup',
          sets: 1,
          startBlock: null,
          items: [{ kind: 'block', id: 'a', name: '', typeId: 'builtin:work', durationSeconds: 10, iconName: 'timer' }],
          endBlock: null,
          pinnedToQuickAccess: false,
        },
        {
          kind: 'group',
          id: 'multi',
          name: 'Multi',
          tagIds: ['gt-a', 'gt-b', 'gt-a'],
          isCompound: true,
          sets: 1,
          startBlock: null,
          items: [
            { kind: 'block', id: 'b', name: 'Emoji', typeId: 'builtin:work', durationSeconds: 10, iconName: 'none', iconEmoji: '🔥' },
          ],
          endBlock: null,
          pinnedToQuickAccess: false,
        },
      ]),
    );
    const lib = loadLibrary();
    const legacy = lib[0];
    const multi = lib[1];
    expect(legacy.kind === 'group' && legacy.tagIds).toEqual(['gt-warmup']);
    expect(legacy.kind === 'group' && legacy.isCompound).toBeUndefined();
    expect(multi.kind === 'group' && multi.tagIds).toEqual(['gt-a', 'gt-b']);
    expect(multi.kind === 'group' && multi.isCompound).toBe(true);
    if (multi.kind === 'group') {
      const block = multi.items[0];
      expect(block.kind === 'block' && block.iconName).toBe('none');
      expect(block.kind === 'block' && block.iconEmoji).toBe('🔥');
    }
    const after = deleteGroupTypeAndNullify('gt-a', [], lib, []);
    const m2 = after.library[1];
    expect(m2.kind === 'group' && m2.tagIds).toEqual(['gt-b']);
  });

  it('persists routine tagIds (deduped) and strips only deleted tag', () => {
    const routine: Routine = {
      id: 'r-tags',
      name: 'Upper',
      rounds: 2,
      tagIds: ['gt-a', 'gt-b', 'gt-a'],
      startItems: [],
      mainItems: [
        {
          kind: 'block',
          id: 'b-1',
          name: 'Work',
          typeId: 'builtin:work',
          durationSeconds: 30,
          iconName: 'timer',
        },
      ],
      endItems: [],
    };
    saveRoutines([routine]);
    const loaded = loadRoutines();
    expect(loaded[0].tagIds).toEqual(['gt-a', 'gt-b']);

    const after = deleteGroupTypeAndNullify('gt-a', [], [], loaded);
    expect(after.routines[0].tagIds).toEqual(['gt-b']);
  });

  it('persists simple block tagIds (deduped) and strips deleted tag in library and routine zones', () => {
    localStorage.setItem(
      STORAGE_KEYS_V2.library,
      JSON.stringify([
        {
          kind: 'block',
          id: 'blk-tags',
          name: 'Hydration',
          tagIds: ['gt-a', 'gt-b', 'gt-a'],
          typeId: 'builtin:transition',
          durationSeconds: 60,
          iconName: 'water_drop',
        },
      ]),
    );
    const lib = loadLibrary();
    expect(lib[0].kind === 'block' && lib[0].tagIds).toEqual(['gt-a', 'gt-b']);

    const routine: Routine = {
      id: 'r-blk-tags',
      name: 'Flow',
      rounds: 1,
      tagIds: [],
      startItems: [lib[0]],
      mainItems: [],
      endItems: [],
    };
    saveRoutines([routine]);
    const loadedRoutines = loadRoutines();
    expect(
      loadedRoutines[0].startItems[0].kind === 'block' && loadedRoutines[0].startItems[0].tagIds,
    ).toEqual(['gt-a', 'gt-b']);

    const after = deleteGroupTypeAndNullify('gt-a', [], lib, loadedRoutines);
    expect(after.library[0].kind === 'block' && after.library[0].tagIds).toEqual(['gt-b']);
    expect(
      after.routines[0].startItems[0].kind === 'block' && after.routines[0].startItems[0].tagIds,
    ).toEqual(['gt-b']);
  });

  it('persists optional iconName and iconEmoji on groups, subgroups, and routines backward-compatibly', () => {
    localStorage.setItem(
      STORAGE_KEYS_V2.library,
      JSON.stringify([
        {
          kind: 'group',
          id: 'g-icons',
          name: 'Upper',
          tagIds: [],
          iconName: 'layers',
          iconEmoji: '🔥',
          isCompound: true,
          sets: 1,
          startBlock: null,
          items: [
            {
              kind: 'group',
              id: 'sub-icons',
              name: 'Push',
              tagIds: [],
              iconName: 'none',
              sets: 2,
              startBlock: null,
              items: [
                {
                  kind: 'block',
                  id: 'b-inner',
                  name: '',
                  typeId: 'builtin:work',
                  durationSeconds: 30,
                  iconName: 'none',
                },
              ],
              endBlock: null,
              pinnedToQuickAccess: false,
            },
          ],
          endBlock: null,
          pinnedToQuickAccess: false,
        },
        {
          kind: 'group',
          id: 'g-legacy',
          name: 'Legacy',
          tagIds: [],
          sets: 1,
          startBlock: null,
          items: [
            {
              kind: 'block',
              id: 'b-leg',
              name: '',
              typeId: 'builtin:work',
              durationSeconds: 30,
              iconName: 'timer',
            },
          ],
          endBlock: null,
          pinnedToQuickAccess: false,
        },
      ]),
    );
    const lib = loadLibrary();
    expect(lib[0].kind === 'group' && lib[0].iconName).toBe('layers');
    expect(lib[0].kind === 'group' && lib[0].iconEmoji).toBe('🔥');
    expect(
      lib[0].kind === 'group' &&
        lib[0].items[0].kind === 'group' &&
        lib[0].items[0].iconName,
    ).toBe('none');
    expect(lib[1].kind === 'group' && lib[1].iconName).toBeUndefined();

    saveRoutines([
      {
        id: 'r-icons',
        name: 'Full',
        rounds: 1,
        tagIds: [],
        iconName: 'fitness_center',
        iconEmoji: '⚡',
        startItems: [],
        mainItems: [lib[1]],
        endItems: [],
      },
    ]);
    const loadedRoutines = loadRoutines();
    expect(loadedRoutines[0].iconName).toBe('fitness_center');
    expect(loadedRoutines[0].iconEmoji).toBe('⚡');
  });

  it('sanitizes targetReps and manualAdvance (allowed on Work/General only)', () => {
    localStorage.setItem(
      STORAGE_KEYS_V2.library,
      JSON.stringify([
        {
          kind: 'block',
          id: 'ok-work',
          name: 'Push-ups',
          typeId: 'builtin:work',
          durationSeconds: 30,
          iconName: 'timer',
          targetReps: 12,
          manualAdvance: true,
        },
        {
          kind: 'block',
          id: 'drop-manual-no-reps',
          name: 'General',
          typeId: 'builtin:transition',
          durationSeconds: 30,
          iconName: 'timer',
          manualAdvance: true,
        },
        {
          kind: 'block',
          id: 'drop-rest-reps',
          name: 'Rest',
          typeId: 'builtin:rest',
          durationSeconds: 30,
          iconName: 'timer',
          targetReps: 10,
          manualAdvance: true,
        },
      ]),
    );
    const lib = loadLibrary();
    expect(lib[0].kind === 'block' && lib[0].targetReps).toBe(12);
    expect(lib[0].kind === 'block' && lib[0].manualAdvance).toBe(true);
    expect(lib[1].kind === 'block' && lib[1].targetReps).toBeUndefined();
    expect(lib[1].kind === 'block' && lib[1].manualAdvance).toBeUndefined();
    expect(lib[2].kind === 'block' && lib[2].targetReps).toBeUndefined();
    expect(lib[2].kind === 'block' && lib[2].manualAdvance).toBeUndefined();
  });

  it('defaults skipNestedPrepAndCooldown to true and persists updates', () => {
    expect(loadSettings().skipNestedPrepAndCooldown).toBe(true);
    saveSettings({ ...DEFAULT_SETTINGS, skipNestedPrepAndCooldown: false });
    expect(loadSettings().skipNestedPrepAndCooldown).toBe(false);
  });

  it('persists lastUsedAt and caps migrated v1 pinned timers at 10', () => {
    const legacy = Array.from({ length: 12 }, (_, i) => ({
      kind: 'exercise',
      id: `v1-${i}`,
      name: `Timer ${i}`,
      sets: 2,
      workSeconds: 30,
      restSeconds: 10,
      prepSeconds: 0,
      coolDownSeconds: 0,
      pinnedToQuickAccess: true,
    }));
    localStorage.setItem(STORAGE_KEYS.timers, JSON.stringify(legacy));

    const migrated = migrateV1ToV2IfNeeded();
    expect(migrated.library).toHaveLength(12);
    const pinnedCount = migrated.library.filter(
      (it) => it.kind === 'group' && it.pinnedToQuickAccess,
    ).length;
    expect(pinnedCount).toBe(10);

    const withTs = { ...migrated.library[0], lastUsedAt: 1700000000000 };
    saveLibrary([withTs]);
    expect(loadLibrary()[0].lastUsedAt).toBe(1700000000000);
  });
});
