import type { QueueZoneSection } from './models.ts';

/** Finds the 0-based queue section index containing the given step index. */
export function findActiveQueueSectionPosition(
  queue: readonly QueueZoneSection[],
  currentStepIndex: number,
): { zoneIndex: number; itemIndex: number } | null {
  for (let zi = 0; zi < queue.length; zi += 1) {
    const items = queue[zi].items;
    for (let ii = 0; ii < items.length; ii += 1) {
      if (
        currentStepIndex >= items[ii].firstStepIndex &&
        currentStepIndex <= items[ii].lastStepIndex
      ) {
        return { zoneIndex: zi, itemIndex: ii };
      }
    }
  }
  return null;
}

/** Returns whether a queue section item or sub-item is completed relative to currentStepIndex. */
export function isQueueRangeCompleted(lastStepIndex: number, currentStepIndex: number): boolean {
  return currentStepIndex > lastStepIndex;
}

/** Returns whether a queue section item or sub-item is active relative to currentStepIndex. */
export function isQueueRangeActive(
  firstStepIndex: number,
  lastStepIndex: number,
  currentStepIndex: number,
): boolean {
  return currentStepIndex >= firstStepIndex && currentStepIndex <= lastStepIndex;
}
