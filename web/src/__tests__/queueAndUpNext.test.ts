import { describe, expect, it } from 'vitest';
import type { IntervalStep, Routine, WorkoutGroup } from '../domain/models.ts';
import {
  findActiveQueueSectionPosition,
  isQueueRangeActive,
  isQueueRangeCompleted,
} from '../domain/queueModel.ts';
import { formatStepSubtitle, formatStepTitle, resolveUpNextTitle } from '../domain/upNext.ts';
import { expandLibraryItem, expandRoutine } from '../domain/workoutExpander.ts';

const warmupGroup: WorkoutGroup = {
  kind: 'group',
  id: 'g-wu',
  name: 'Warm-up',
  groupTypeId: 'gt-warmup',
  sets: 1,
  startBlock: null,
  items: [
    {
      kind: 'group',
      id: 'sg-jog',
      name: 'Jogging in place',
      groupTypeId: null,
      sets: 1,
      startBlock: null,
      items: [
        {
          kind: 'block',
          id: 'b-jog',
          name: '',
          typeId: 'builtin:work',
          durationSeconds: 60,
          iconName: 'timer',
        },
      ],
      endBlock: null,
      pinnedToQuickAccess: false,
    },
    {
      kind: 'group',
      id: 'sg-jacks',
      name: 'Jumping jacks',
      groupTypeId: null,
      sets: 1,
      startBlock: null,
      items: [
        {
          kind: 'block',
          id: 'b-jacks',
          name: '',
          typeId: 'builtin:work',
          durationSeconds: 45,
          iconName: 'timer',
        },
      ],
      endBlock: null,
      pinnedToQuickAccess: false,
    },
  ],
  endBlock: null,
  pinnedToQuickAccess: false,
};

const squatsGroup: WorkoutGroup = {
  kind: 'group',
  id: 'e-1',
  name: 'Squats',
  groupTypeId: null,
  sets: 2,
  startBlock: {
    kind: 'block',
    id: 'e-1-p',
    name: '',
    typeId: 'builtin:prep',
    durationSeconds: 5,
    iconName: 'timer',
  },
  items: [
    {
      kind: 'block',
      id: 'e-1-w',
      name: '',
      typeId: 'builtin:work',
      durationSeconds: 30,
      iconName: 'timer',
    },
    {
      kind: 'block',
      id: 'e-1-r',
      name: '',
      typeId: 'builtin:rest',
      durationSeconds: 15,
      iconName: 'timer',
    },
  ],
  endBlock: null,
  pinnedToQuickAccess: false,
};

const sampleRoutine: Routine = {
  id: 'r-1',
  name: 'Circuit',
  rounds: 2,
  startItems: [warmupGroup],
  mainItems: [squatsGroup],
  endItems: [
    {
      kind: 'block',
      id: 'b-end',
      name: 'Stretch',
      typeId: 'builtin:cooldown',
      durationSeconds: 90,
      iconName: 'timer',
    },
  ],
};

describe('queueModel & upNext', () => {
  it('builds START / MAIN / END queue zones with expandable compound groups', () => {
    const workout = expandRoutine(sampleRoutine, { skipFinalRestOnLastSet: true });

    expect(workout.hasQueue).toBe(true);
    expect(workout.queue.map((q) => q.zone)).toEqual(['START', 'MAIN', 'MAIN', 'END']);
    expect(workout.queue[0].items[0].isExpandable).toBe(true);
    expect(workout.queue[0].items[0].subItems).toHaveLength(2);
    expect(workout.queue[1].roundIndex).toBe(1);
    expect(workout.queue[2].roundIndex).toBe(2);
    expect(workout.queue[3].items[0].kind).toBe('block');

    const posStart = findActiveQueueSectionPosition(workout.queue, 1);
    expect(posStart).toEqual({ zoneIndex: 0, itemIndex: 0 });
    expect(isQueueRangeActive(0, 1, 1)).toBe(true);
    expect(isQueueRangeCompleted(1, 2)).toBe(true);
  });

  it('builds a queue for a standalone compound group launched from Library', () => {
    const workout = expandLibraryItem(warmupGroup);
    expect(workout.hasQueue).toBe(true);
    expect(workout.queue).toHaveLength(1);
    expect(workout.queue[0].items[0].isExpandable).toBe(true);
    expect(workout.queue[0].items[0].subItems).toHaveLength(2);
  });

  it('formats active titles, adaptive subtitles, and Up Next labels', () => {
    const base: IntervalStep = {
      index: 0,
      blockTypeId: 'builtin:work',
      role: 'WORK',
      soundProfile: 'WORK',
      colorKey: 'MINT_TEAL',
      customBadgeLabel: null,
      origin: 'GROUP_STEP',
      durationSeconds: 30,
      durationMs: 30_000,
      groupName: 'Push-ups',
      subGroupName: null,
      blockName: '',
      zone: 'MAIN',
      roundIndex: 1,
      totalRounds: 2,
      outerSetIndex: null,
      outerTotalSets: null,
      outerStepUnitIndex: null,
      outerTotalStepUnits: null,
      setIndex: 1,
      totalSets: 3,
      stepUnitIndex: 1,
      totalStepUnits: 1,
      activityItemId: 'e-1',
      queueSectionIndex: 0,
      queueSubItemIndex: null,
    };

    const prepFmt = (n: string) => `Preparation - ${n}`;
    expect(formatStepTitle(base, 'Quick Timer')).toBe('Push-ups');
    expect(
      formatStepTitle(
        { ...base, groupName: 'Warm-up', subGroupName: 'Jogging in place' },
        'Quick Timer',
      ),
    ).toBe('Warm-up - Jogging in place');
    expect(
      formatStepTitle(
        { ...base, groupName: 'Superset', blockName: 'Remo' },
        'Quick Timer',
      ),
    ).toBe('Superset - Remo');

    expect(
      formatStepSubtitle(base, 'WORK', {
        standaloneBlock: 'Standalone',
        setOf: (i, n) => `Set ${i} of ${n}`,
        stepOf: (i, n) => `Step ${i} of ${n}`,
      }),
    ).toBe('Set 1 of 3');

    expect(resolveUpNextTitle(base, 'WORK', prepFmt)).toBe('Push-ups');
    expect(resolveUpNextTitle({ ...base, groupName: '' }, 'WORK', prepFmt)).toBe('WORK');
    expect(
      resolveUpNextTitle(
        { ...base, origin: 'GROUP_START', blockTypeId: 'builtin:prep', role: 'REST' },
        'PREPARATION',
        prepFmt,
      ),
    ).toBe('Preparation - Push-ups');
    expect(
      resolveUpNextTitle({ ...base, role: 'REST', blockName: '' }, 'REST', prepFmt),
    ).toBe('REST');
    expect(
      resolveUpNextTitle(
        {
          ...base,
          origin: 'STANDALONE_BLOCK',
          role: 'REST',
          groupName: '',
          blockName: 'Hydration',
        },
        'TIME BLOCK',
        prepFmt,
      ),
    ).toBe('Hydration');
  });
});
