import type { ExpandedWorkout, RoutineGroup } from './models.ts';

export type QueueItemMetadata =
  | { kind: 'block'; durationSeconds: number }
  | { kind: 'exercise'; sets: number; workSeconds: number; restSeconds: number };

export interface QueueSectionItem {
  roundIndex: number;
  itemIndex: number;
  firstStepIndex: number;
  name: string;
  metadata: QueueItemMetadata;
}

export interface QueueRoundGroup {
  roundIndex: number;
  items: QueueSectionItem[];
}

/** Builds grouped round sections for the Routine Queue drawer, matching ActiveTimerScreen.kt. */
export function buildQueueRounds(
  workout: ExpandedWorkout,
  group: RoutineGroup | null,
): QueueRoundGroup[] {
  const byRound = new Map<number, typeof workout.steps>();

  for (const step of workout.steps) {
    if (step.roundIndex === null || step.itemIndex === null) continue;
    const list = byRound.get(step.roundIndex) ?? [];
    list.push(step);
    byRound.set(step.roundIndex, list);
  }

  const sortedRounds = Array.from(byRound.entries()).sort(([a], [b]) => a - b);

  return sortedRounds.map(([roundIndex, roundSteps]) => {
    const byItem = new Map<number, typeof roundSteps>();
    for (const step of roundSteps) {
      const idx = step.itemIndex as number;
      const list = byItem.get(idx) ?? [];
      list.push(step);
      byItem.set(idx, list);
    }

    const sortedItems = Array.from(byItem.entries()).sort(([a], [b]) => a - b);
    const items: QueueSectionItem[] = sortedItems.map(([itemIndex, itemSteps]) => {
      const firstStep = itemSteps[0];
      const candidate = group?.items[itemIndex];
      const matched = candidate && candidate.id === firstStep.sourceItemId ? candidate : null;

      let metadata: QueueItemMetadata;
      if (matched?.kind === 'block') {
        metadata = { kind: 'block', durationSeconds: matched.durationSeconds };
      } else if (matched?.kind === 'exercise') {
        metadata = {
          kind: 'exercise',
          sets: matched.sets,
          workSeconds: matched.workSeconds,
          restSeconds: matched.restSeconds,
        };
      } else if (firstStep.phase === 'BLOCK') {
        metadata = { kind: 'block', durationSeconds: firstStep.durationSeconds };
      } else {
        const workSteps = itemSteps.filter((s) => s.phase === 'WORK');
        metadata = {
          kind: 'exercise',
          sets: workSteps[0]?.totalSets ?? workSteps.length,
          workSeconds: workSteps[0]?.durationSeconds ?? 0,
          restSeconds: itemSteps.find((s) => s.phase === 'REST')?.durationSeconds ?? 0,
        };
      }

      return {
        roundIndex,
        itemIndex,
        firstStepIndex: firstStep.index,
        name: firstStep.label,
        metadata,
      };
    });

    return { roundIndex, items };
  });
}

/** Computes the initial scroll index so the active item appears near the top of the drawer. */
export function computeInitialQueueScrollIndex(
  rounds: QueueRoundGroup[],
  currentRound: number,
  currentItemIndex: number,
): number {
  const showRoundHeaders = rounds.length > 1;
  let flatIndex = 0;

  for (const roundGroup of rounds) {
    if (showRoundHeaders) {
      flatIndex += 1;
    }
    for (const item of roundGroup.items) {
      if (item.roundIndex === currentRound && item.itemIndex === currentItemIndex) {
        return Math.max(0, flatIndex - 1);
      }
      flatIndex += 1;
    }
  }
  return 0;
}
