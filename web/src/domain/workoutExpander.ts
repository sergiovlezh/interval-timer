import type {
  ExerciseTimer,
  ExpandedWorkout,
  IntervalStep,
  RoutineGroup,
} from './models.ts';

function reindex(steps: IntervalStep[]): IntervalStep[] {
  return steps.map((step, index) => ({ ...step, index }));
}

function appendExerciseSteps(
  destination: IntervalStep[],
  timer: ExerciseTimer,
  skipFinalRestOnLastSet: boolean,
  roundIndex: number | null,
  totalRounds: number | null,
  itemIndex: number | null,
  totalItems: number | null,
): void {
  if (timer.prepSeconds > 0) {
    destination.push({
      index: destination.length,
      phase: 'PREP',
      durationSeconds: timer.prepSeconds,
      durationMs: timer.prepSeconds * 1000,
      label: timer.name,
      setIndex: null,
      totalSets: null,
      roundIndex,
      totalRounds,
      itemIndex,
      totalItems,
      sourceItemId: timer.id,
    });
  }

  for (let setIndex = 1; setIndex <= timer.sets; setIndex += 1) {
    destination.push({
      index: destination.length,
      phase: 'WORK',
      durationSeconds: timer.workSeconds,
      durationMs: timer.workSeconds * 1000,
      label: timer.name,
      setIndex,
      totalSets: timer.sets,
      roundIndex,
      totalRounds,
      itemIndex,
      totalItems,
      sourceItemId: timer.id,
    });

    const shouldEmitRest =
      timer.restSeconds > 0 && (setIndex < timer.sets || !skipFinalRestOnLastSet);
    if (shouldEmitRest) {
      destination.push({
        index: destination.length,
        phase: 'REST',
        durationSeconds: timer.restSeconds,
        durationMs: timer.restSeconds * 1000,
        label: timer.name,
        setIndex,
        totalSets: timer.sets,
        roundIndex,
        totalRounds,
        itemIndex,
        totalItems,
        sourceItemId: timer.id,
      });
    }
  }

  if (timer.coolDownSeconds > 0) {
    destination.push({
      index: destination.length,
      phase: 'COOL_DOWN',
      durationSeconds: timer.coolDownSeconds,
      durationMs: timer.coolDownSeconds * 1000,
      label: timer.name,
      setIndex: null,
      totalSets: null,
      roundIndex,
      totalRounds,
      itemIndex,
      totalItems,
      sourceItemId: timer.id,
    });
  }
}

function finalizeWorkout(
  id: string,
  title: string,
  isGroup: boolean,
  totalRounds: number,
  rawSteps: IntervalStep[],
): ExpandedWorkout {
  const steps = reindex(rawSteps);
  const totalDurationSeconds = steps.reduce((sum, step) => sum + step.durationSeconds, 0);
  return {
    id,
    title,
    isGroup,
    totalRounds,
    steps,
    totalDurationSeconds,
    totalDurationMs: totalDurationSeconds * 1000,
  };
}

/** Expands a single ExerciseTimer into a flat timeline per spec/rules.md. */
export function expandTimer(
  timer: ExerciseTimer,
  skipFinalRestOnLastSet = true,
): ExpandedWorkout {
  const steps: IntervalStep[] = [];
  appendExerciseSteps(steps, timer, skipFinalRestOnLastSet, null, null, null, null);
  return finalizeWorkout(timer.id, timer.name, false, 1, steps);
}

/** Expands a RoutineGroup into a flat timeline per spec/rules.md. */
export function expandGroup(
  group: RoutineGroup,
  skipFinalRestOnLastSet = true,
): ExpandedWorkout {
  const steps: IntervalStep[] = [];
  const totalItems = group.items.length;

  for (let roundIndex = 1; roundIndex <= group.rounds; roundIndex += 1) {
    group.items.forEach((item, itemIndex) => {
      if (item.kind === 'block') {
        steps.push({
          index: steps.length,
          phase: 'BLOCK',
          durationSeconds: item.durationSeconds,
          durationMs: item.durationSeconds * 1000,
          label: item.name,
          setIndex: null,
          totalSets: null,
          roundIndex,
          totalRounds: group.rounds,
          itemIndex,
          totalItems,
          sourceItemId: item.id,
        });
      } else {
        appendExerciseSteps(
          steps,
          item,
          skipFinalRestOnLastSet,
          roundIndex,
          group.rounds,
          itemIndex,
          totalItems,
        );
      }
    });
  }

  return finalizeWorkout(group.id, group.name, true, group.rounds, steps);
}
