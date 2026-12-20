import { describe, expect, it } from 'vitest';
import type { IntervalStep, RoutineGroup } from '../domain/models.ts';
import { buildQueueRounds, computeInitialQueueScrollIndex } from '../domain/queueModel.ts';
import { resolveUpNextTitle } from '../domain/upNext.ts';
import { expandGroup } from '../domain/workoutExpander.ts';

const sampleGroup: RoutineGroup = {
  id: 'g-1',
  name: 'Circuit',
  rounds: 2,
  pinnedToQuickAccess: false,
  items: [
    { kind: 'block', id: 'b-1', name: 'Warm-up', durationSeconds: 60, iconName: 'timer' },
    {
      kind: 'exercise',
      id: 'e-1',
      name: 'Squats',
      sets: 2,
      workSeconds: 30,
      restSeconds: 15,
      prepSeconds: 5,
      coolDownSeconds: 0,
      pinnedToQuickAccess: false,
    },
  ],
};

describe('queueModel & upNext', () => {
  it('groups routine steps by round and calculates scroll index', () => {
    const workout = expandGroup(sampleGroup, true);
    const rounds = buildQueueRounds(workout, sampleGroup);

    expect(rounds).toHaveLength(2);
    expect(rounds[0].items).toHaveLength(2);
    expect(rounds[0].items[0].metadata).toEqual({ kind: 'block', durationSeconds: 60 });
    expect(rounds[0].items[1].metadata).toEqual({
      kind: 'exercise',
      sets: 2,
      workSeconds: 30,
      restSeconds: 15,
    });
    expect(rounds[1].items[0].firstStepIndex).toBe(5);
    expect(computeInitialQueueScrollIndex(rounds, 2, 0)).toBe(3);
  });

  it('resolves Up Next title with exercise names for WORK and PREP', () => {
    const base: IntervalStep = {
      index: 0,
      phase: 'WORK',
      durationSeconds: 30,
      durationMs: 30_000,
      label: 'Push-ups',
      setIndex: 1,
      totalSets: 3,
      roundIndex: null,
      totalRounds: null,
      itemIndex: null,
      totalItems: null,
      sourceItemId: 'e-1',
    };

    expect(resolveUpNextTitle(base, 'WORK', 'Preparation - Push-ups')).toBe('Push-ups');
    expect(resolveUpNextTitle({ ...base, label: '  ' }, 'WORK', 'WORK')).toBe('WORK');
    expect(
      resolveUpNextTitle({ ...base, phase: 'PREP' }, 'PREPARATION', 'Preparation - Push-ups'),
    ).toBe('Preparation - Push-ups');
    expect(resolveUpNextTitle({ ...base, phase: 'REST' }, 'REST', 'Preparation - Push-ups')).toBe(
      'REST',
    );
    expect(
      resolveUpNextTitle({ ...base, phase: 'COOL_DOWN' }, 'COOL DOWN', 'Preparation - Push-ups'),
    ).toBe('COOL DOWN');
    expect(
      resolveUpNextTitle(
        { ...base, phase: 'BLOCK', label: 'Hydration' },
        'TIME BLOCK',
        'Preparation - Hydration',
      ),
    ).toBe('Hydration');
  });
});
