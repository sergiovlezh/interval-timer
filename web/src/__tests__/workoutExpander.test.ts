import { describe, expect, it } from 'vitest';
import rawVectors from '../../../spec/test-vectors.json';
import type { ExerciseTimer, RoutineGroup } from '../domain/models.ts';
import { expandGroup, expandTimer } from '../domain/workoutExpander.ts';

interface ExpectedPhase {
  phase: string;
  durationSeconds: number;
  setIndex?: number;
  roundIndex?: number;
}

interface TestVector {
  id: string;
  description: string;
  settings: { skipFinalRestOnLastSet: boolean };
  input:
    | {
        type: 'timer';
        timer: Omit<ExerciseTimer, 'pinnedToQuickAccess'> & { pinnedToQuickAccess?: boolean };
      }
    | {
        type: 'group';
        group: {
          id: string;
          name: string;
          rounds: number;
          items: Array<
            | {
                kind: 'exercise';
                id: string;
                name: string;
                sets: number;
                workSeconds: number;
                restSeconds: number;
                prepSeconds?: number;
                coolDownSeconds?: number;
              }
            | {
                kind: 'block';
                id: string;
                name: string;
                durationSeconds: number;
              }
          >;
        };
      };
  expected: {
    totalDurationSeconds: number;
    stepCount: number;
    phases: ExpectedPhase[];
  };
}

interface TestVectorsFile {
  schemaVersion: number;
  vectors: TestVector[];
}

const vectorsFile = rawVectors as TestVectorsFile;

describe('workoutExpander against spec/test-vectors.json', () => {
  for (const vector of vectorsFile.vectors) {
    it(vector.id, () => {
      const skipFinalRest = vector.settings.skipFinalRestOnLastSet;
      const workout =
        vector.input.type === 'timer'
          ? expandTimer({
              ...vector.input.timer,
              prepSeconds: vector.input.timer.prepSeconds ?? 0,
              coolDownSeconds: vector.input.timer.coolDownSeconds ?? 0,
              pinnedToQuickAccess: vector.input.timer.pinnedToQuickAccess ?? false,
            }, skipFinalRest)
          : expandGroup(
              {
                id: vector.input.group.id,
                name: vector.input.group.name,
                rounds: vector.input.group.rounds,
                pinnedToQuickAccess: false,
                items: vector.input.group.items.map((item) =>
                  item.kind === 'block'
                    ? { ...item, iconName: 'timer' }
                    : {
                        ...item,
                        prepSeconds: item.prepSeconds ?? 0,
                        coolDownSeconds: item.coolDownSeconds ?? 0,
                        pinnedToQuickAccess: false,
                      },
                ),
              } satisfies RoutineGroup,
              skipFinalRest,
            );

      expect(workout.totalDurationSeconds).toBe(vector.expected.totalDurationSeconds);
      expect(workout.totalDurationMs).toBe(vector.expected.totalDurationSeconds * 1000);
      expect(workout.steps).toHaveLength(vector.expected.stepCount);

      workout.steps.forEach((step, idx) => {
        const expected = vector.expected.phases[idx];
        expect(step.index).toBe(idx);
        expect(step.phase).toBe(expected.phase);
        expect(step.durationSeconds).toBe(expected.durationSeconds);
        if (expected.setIndex !== undefined) {
          expect(step.setIndex).toBe(expected.setIndex);
        }
        if (expected.roundIndex !== undefined) {
          expect(step.roundIndex).toBe(expected.roundIndex);
        }
      });
    });
  }

  it('omits rest steps when restSeconds is 0', () => {
    const workout = expandTimer({
      kind: 'exercise',
      id: 't-no-rest',
      name: 'Plank',
      sets: 3,
      prepSeconds: 0,
      workSeconds: 30,
      restSeconds: 0,
      coolDownSeconds: 0,
      pinnedToQuickAccess: false,
    });

    expect(workout.steps.map((s) => s.phase)).toEqual(['WORK', 'WORK', 'WORK']);
    expect(workout.totalDurationSeconds).toBe(90);
    expect(workout.isGroup).toBe(false);
  });
});
