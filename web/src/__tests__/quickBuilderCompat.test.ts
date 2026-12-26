import { describe, expect, it } from 'vitest';
import type { WorkoutGroup } from '../domain/models.ts';
import {
  countPinnedQuickAccess,
  groupToQuickBuilderValues,
  isQuickAccessCompatible,
  isQuickBuilderCompatible,
  quickBuilderValuesToGroup,
  selectQuickAccessTimers,
} from '../domain/quickBuilderCompat.ts';

let seq = 0;
const nextId = () => `id-${(seq += 1)}`;

describe('quickBuilderCompat', () => {
  it('round-trips a 5-part group with and without rest/prep/cooldown preserving IDs', () => {
    const created = quickBuilderValuesToGroup(
      { sets: 3, prepSeconds: 5, workSeconds: 45, restSeconds: 15, coolDownSeconds: 30 },
      'Swings',
      nextId,
      null,
      ['gt-exercise'],
      1000,
    );

    expect(isQuickBuilderCompatible(created)).toBe(true);
    // New quick-builder timers default to unpinned so they appear via lastUsedAt.
    expect(created.pinnedToQuickAccess).toBe(false);
    expect(created.lastUsedAt).toBe(1000);
    expect(isQuickAccessCompatible(created)).toBe(false);
    expect(isQuickAccessCompatible({ ...created, pinnedToQuickAccess: true })).toBe(true);
    expect(groupToQuickBuilderValues(created)).toEqual({
      sets: 3,
      prepSeconds: 5,
      workSeconds: 45,
      restSeconds: 15,
      coolDownSeconds: 30,
    });

    const patched = quickBuilderValuesToGroup(
      { sets: 4, prepSeconds: 0, workSeconds: 60, restSeconds: 0, coolDownSeconds: 0 },
      'Swings',
      nextId,
      { ...created, tagIds: ['gt-custom'], pinnedToQuickAccess: true },
      ['gt-exercise'],
      2000,
    );
    expect(patched.id).toBe(created.id);
    expect(patched.tagIds).toEqual(['gt-custom']);
    expect(patched.pinnedToQuickAccess).toBe(true);
    expect(patched.lastUsedAt).toBe(2000);
    expect(patched.items).toHaveLength(1);
    expect(patched.items[0].id).toBe(created.items[0].id);
    expect(patched.startBlock).toBeNull();
    expect(patched.endBlock).toBeNull();
    expect(isQuickBuilderCompatible(patched)).toBe(true);
  });

  it('rejects incompatible compound, named, custom-typed, or nested groups', () => {
    const base: WorkoutGroup = {
      kind: 'group',
      id: 'g1',
      name: 'Base',
      tagIds: ['gt-exercise'],
      sets: 1,
      startBlock: null,
      items: [
        {
          kind: 'block',
          id: 'b1',
          name: '',
          typeId: 'builtin:work',
          durationSeconds: 30,
          iconName: 'timer',
        },
      ],
      endBlock: null,
      pinnedToQuickAccess: true,
    };

    expect(isQuickAccessCompatible({ ...base, pinnedToQuickAccess: false })).toBe(false);
    expect(
      isQuickBuilderCompatible({
        ...base,
        items: [{ ...(base.items[0] as Extract<typeof base.items[0], { kind: 'block' }>), name: 'Jumping jacks' }],
      }),
    ).toBe(false);
    expect(
      isQuickBuilderCompatible({
        ...base,
        items: [{ ...(base.items[0] as Extract<typeof base.items[0], { kind: 'block' }>), typeId: 'bt:work:custom' }],
      }),
    ).toBe(false);
    expect(
      isQuickBuilderCompatible({
        ...base,
        items: [
          base.items[0],
          { kind: 'block', id: 'b2', name: '', typeId: 'builtin:rest', durationSeconds: 10, iconName: 'timer' },
          { kind: 'block', id: 'b3', name: '', typeId: 'builtin:work', durationSeconds: 20, iconName: 'timer' },
        ],
      }),
    ).toBe(false);
    expect(
      isQuickBuilderCompatible({
        ...base,
        items: [{ ...base, id: 'nested', pinnedToQuickAccess: false }],
      }),
    ).toBe(false);
  });

  it('selects at most 10 compatible timers with pinned first then most recent', () => {
    const mk = (id: string, pinned: boolean, lastUsedAt: number): WorkoutGroup => ({
      kind: 'group',
      id,
      name: id,
      tagIds: ['gt-exercise'],
      sets: 1,
      startBlock: null,
      items: [
        {
          kind: 'block',
          id: `${id}-w`,
          name: '',
          typeId: 'builtin:work',
          durationSeconds: 30,
          iconName: 'timer',
        },
      ],
      endBlock: null,
      pinnedToQuickAccess: pinned,
      lastUsedAt,
    });

    const compound: WorkoutGroup = {
      ...mk('compound', true, 9999),
      items: [
        {
          kind: 'block',
          id: 'cw',
          name: 'Named step',
          typeId: 'builtin:work',
          durationSeconds: 30,
          iconName: 'timer',
        },
      ],
    };

    const items = [
      compound,
      mk('r-old', false, 100),
      mk('p-1', true, 200),
      mk('p-2', true, 500),
      ...Array.from({ length: 10 }, (_, i) => mk(`r-${i}`, false, 300 + i)),
    ];

    expect(countPinnedQuickAccess(items)).toBe(2);
    const sel = selectQuickAccessTimers(items, 10);
    expect(sel.totalCompatible).toBe(13);
    expect(sel.pinnedCount).toBe(2);
    expect(sel.hasMore).toBe(true);
    expect(sel.visible).toHaveLength(10);
    expect(sel.visible.slice(0, 2).map((x) => x.id)).toEqual(['p-2', 'p-1']);
    expect(sel.visible.slice(2).map((x) => x.id)).toEqual([
      'r-9',
      'r-8',
      'r-7',
      'r-6',
      'r-5',
      'r-4',
      'r-3',
      'r-2',
    ]);
  });

  it('round-trips workTargetReps and workManualAdvance in Quick Builder', () => {
    const g = quickBuilderValuesToGroup(
      {
        sets: 3,
        prepSeconds: 0,
        workSeconds: 45,
        restSeconds: 60,
        coolDownSeconds: 0,
        workTargetReps: 12,
        workManualAdvance: true,
      },
      'Squat',
      nextId,
    );
    expect(isQuickBuilderCompatible(g)).toBe(true);
    expect(groupToQuickBuilderValues(g)).toMatchObject({
      workTargetReps: 12,
      workManualAdvance: true,
    });
  });
});
