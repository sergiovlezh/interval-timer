import { describe, expect, it } from 'vitest';
import type { WorkoutGroup } from '../domain/models.ts';
import {
  groupToQuickBuilderValues,
  isQuickAccessCompatible,
  isQuickBuilderCompatible,
  quickBuilderValuesToGroup,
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
      'gt-exercise',
    );

    expect(isQuickBuilderCompatible(created)).toBe(true);
    expect(isQuickAccessCompatible(created)).toBe(true);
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
      { ...created, groupTypeId: 'gt-custom' },
      'gt-exercise',
    );
    expect(patched.id).toBe(created.id);
    expect(patched.groupTypeId).toBe('gt-custom');
    expect(patched.pinnedToQuickAccess).toBe(true);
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
      groupTypeId: 'gt-exercise',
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
});
