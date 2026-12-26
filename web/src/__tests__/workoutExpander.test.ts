import { describe, expect, it } from 'vitest';
import rawVectors from '../../../spec/test-vectors.v2.json';
import {
  MAX_EXPANDED_STEPS,
  type BlockTypeDefinition,
  type LibraryItem,
  type Routine,
} from '../domain/models.ts';
import {
  computeLibraryItemDurationSeconds,
  computeRoutineDurationSeconds,
  hasEstimatedRoutineDuration,
} from '../domain/treeUtils.ts';
import {
  formatStepSubtitle,
  formatStepTitle,
  resolveUpNextTitle,
} from '../domain/upNext.ts';
import {
  computeWorkoutSummaryCounts,
  expandLibraryItem,
  expandRoutine,
} from '../domain/workoutExpander.ts';

interface ExpectedStep {
  blockTypeId: string;
  role: string;
  soundProfile: string;
  origin: string;
  durationSeconds: number;
  title: string;
  setIndex?: number;
  stepUnitIndex?: number;
  zone?: string;
  roundIndex?: number;
}

interface VectorV2 {
  id: string;
  description: string;
  settings: {
    skipFinalRestOnLastSet: boolean;
    skipNestedPrepAndCooldown: boolean;
  };
  blockTypes?: BlockTypeDefinition[];
  input:
    | { type: 'libraryItem'; item: LibraryItem }
    | { type: 'routine'; routine: Routine };
  expected: {
    totalDurationSeconds: number;
    stepCount: number;
    distinctElements: number;
    workSets: number;
    steps: ExpectedStep[];
  };
}

const file = rawVectors as { schemaVersion: number; vectors: VectorV2[] };

describe('workoutExpander against spec/test-vectors.v2.json', () => {
  it('uses schemaVersion 2', () => {
    expect(file.schemaVersion).toBe(2);
    expect(file.vectors.length).toBeGreaterThanOrEqual(9);
  });

  for (const vector of file.vectors) {
    it(vector.id, () => {
      const options = {
        skipFinalRestOnLastSet: vector.settings.skipFinalRestOnLastSet,
        skipNestedPrepAndCooldown: vector.settings.skipNestedPrepAndCooldown,
        blockTypes: vector.blockTypes ?? [],
      };

      const workout =
        vector.input.type === 'libraryItem'
          ? expandLibraryItem(vector.input.item, options)
          : expandRoutine(vector.input.routine, options);

      const analyticalDuration =
        vector.input.type === 'libraryItem'
          ? computeLibraryItemDurationSeconds(vector.input.item, options)
          : computeRoutineDurationSeconds(vector.input.routine, options);

      expect(analyticalDuration).toBe(vector.expected.totalDurationSeconds);
      expect(workout.totalDurationSeconds).toBe(vector.expected.totalDurationSeconds);
      expect(workout.totalDurationMs).toBe(vector.expected.totalDurationSeconds * 1000);
      expect(workout.steps).toHaveLength(vector.expected.stepCount);

      const counts = computeWorkoutSummaryCounts(workout);
      expect(counts.distinctElements).toBe(vector.expected.distinctElements);
      expect(counts.workSets).toBe(vector.expected.workSets);

      vector.expected.steps.forEach((exp, idx) => {
        const actual = workout.steps[idx];
        expect(actual.index).toBe(idx);
        expect(actual.blockTypeId).toBe(exp.blockTypeId);
        expect(actual.role).toBe(exp.role);
        expect(actual.soundProfile).toBe(exp.soundProfile);
        expect(actual.origin).toBe(exp.origin);
        expect(actual.durationSeconds).toBe(exp.durationSeconds);
        expect(formatStepTitle(actual, 'Quick Timer')).toBe(exp.title);
        if (exp.setIndex !== undefined) expect(actual.setIndex).toBe(exp.setIndex);
        if (exp.stepUnitIndex !== undefined) expect(actual.stepUnitIndex).toBe(exp.stepUnitIndex);
        if (exp.zone !== undefined) expect(actual.zone).toBe(exp.zone);
        if (exp.roundIndex !== undefined) expect(actual.roundIndex).toBe(exp.roundIndex);
      });
    });
  }

  it('builds expandable queue for standalone compound groups and routines', () => {
    const routineVector = file.vectors.find(
      (v) => v.id === 'routine-3-zones-multi-round-warmup-stretch',
    )!;
    const routineWorkout = expandRoutine(
      (routineVector.input as { type: 'routine'; routine: Routine }).routine,
    );
    expect(routineWorkout.hasQueue).toBe(true);
    expect(routineWorkout.queue.map((q) => q.zone)).toEqual(['START', 'MAIN', 'MAIN', 'END']);
    expect(routineWorkout.queue[0].items[0].isExpandable).toBe(true);
    expect(routineWorkout.queue[0].items[0].subItems).toHaveLength(3);

    const supersetVector = file.vectors.find((v) => v.id === 'superset-3-sets-named-blocks')!;
    const supersetWorkout = expandLibraryItem(
      (supersetVector.input as { type: 'libraryItem'; item: LibraryItem }).item,
    );
    expect(supersetWorkout.hasQueue).toBe(true);
    expect(supersetWorkout.queue[0].items[0].subItems).toHaveLength(6);
  });

  it('rejects workouts exceeding MAX_EXPANDED_STEPS instead of truncating', () => {
    const huge: Routine = {
      id: 'huge',
      name: 'Huge',
      rounds: 99,
      startItems: [],
      mainItems: [
        {
          kind: 'group',
          id: 'g1',
          name: 'L1',
          tagIds: [],
          sets: 99,
          startBlock: null,
          items: [
            {
              kind: 'block',
              id: 'b1',
              name: '',
              typeId: 'builtin:work',
              durationSeconds: 1,
              iconName: 'timer',
            },
          ],
          endBlock: null,
          pinnedToQuickAccess: false,
        },
      ],
      endItems: [],
    };
    expect(() => expandRoutine(huge)).toThrow(String(MAX_EXPANDED_STEPS));
  });

  it('formats subtitles and Up Next labels cleanly', () => {
    const fmt = {
      standaloneBlock: 'Standalone',
      setOf: (i: number, n: number) => `Set ${i} of ${n}`,
      stepOf: (i: number, n: number) => `Step ${i} of ${n}`,
    };

    const supersetVector = file.vectors.find((v) => v.id === 'superset-3-sets-named-blocks')!;
    const superset = expandLibraryItem(
      (supersetVector.input as { type: 'libraryItem'; item: LibraryItem }).item,
    );
    expect(formatStepSubtitle(superset.steps[0], 'WORK', fmt)).toBe('Set 1 of 3 • Step 1 of 2');
    expect(resolveUpNextTitle(superset.steps[2], 'REST', (n) => `Prep - ${n}`)).toBe('REST');
    expect(resolveUpNextTitle(superset.steps[1], 'WORK', (n) => `Prep - ${n}`)).toBe(
      'Empuje-Tirón - Remo',
    );

    const unnamedQuick = expandLibraryItem({
      kind: 'group',
      id: 'q',
      name: '',
      tagIds: [],
      sets: 1,
      startBlock: {
        kind: 'block',
        id: 'qp',
        name: '',
        typeId: 'builtin:prep',
        durationSeconds: 5,
        iconName: 'timer',
      },
      items: [
        {
          kind: 'block',
          id: 'qw',
          name: '',
          typeId: 'builtin:work',
          durationSeconds: 30,
          iconName: 'timer',
        },
      ],
      endBlock: null,
      pinnedToQuickAccess: false,
    });
    expect(formatStepTitle(unnamedQuick.steps[1], 'Quick Timer')).toBe('Quick Timer');
    expect(resolveUpNextTitle(unnamedQuick.steps[0], 'PREPARATION', (n) => `Prep - ${n}`)).toBe(
      'PREPARATION',
    );
  });

  it('computes estimated ~6s/rep durations identically for analytical and expanded routines', () => {
    const routine: Routine = {
      id: 'r-mixed-reps',
      name: 'Strength',
      rounds: 2,
      startItems: [],
      mainItems: [
        {
          kind: 'block',
          id: 'b-timed-reps',
          name: 'Warm-up squats',
          typeId: 'builtin:work',
          durationSeconds: 45,
          iconName: 'timer',
          targetReps: 15,
        },
        {
          kind: 'block',
          id: 'b-manual-reps',
          name: 'Bench press',
          typeId: 'builtin:work',
          durationSeconds: 20, // ignored when manual
          iconName: 'timer',
          targetReps: 8,
          manualAdvance: true,
        },
      ],
      endItems: [],
    };
    expect(hasEstimatedRoutineDuration(routine)).toBe(true);
    // Per round: 45 (timed w/ visual reps) + 8*6=48 (manual estimated) = 93s; ×2 = 186s
    expect(computeRoutineDurationSeconds(routine)).toBe(186);
    const expanded = expandRoutine(routine);
    expect(expanded.hasEstimatedDuration).toBe(true);
    expect(expanded.totalDurationSeconds).toBe(186);
    expect(expanded.steps[0].targetReps).toBe(15);
    expect(expanded.steps[0].manualAdvance).toBeUndefined();
    expect(expanded.steps[1].targetReps).toBe(8);
    expect(expanded.steps[1].manualAdvance).toBe(true);
  });
});
