import {
  MAX_QUICK_ACCESS_TIMERS,
  MAX_TARGET_REPS,
  type LibraryItem,
  type TimeBlockV2,
  type WorkoutGroup,
} from './models.ts';

export interface QuickBuilderValues {
  sets: number;
  prepSeconds: number;
  workSeconds: number;
  restSeconds: number;
  coolDownSeconds: number;
  workTargetReps?: number;
  workManualAdvance?: boolean;
}

/**
 * Returns true iff a WorkoutGroup maps cleanly to the flat 5-field Quick Builder
 * (optional unnamed PREP, 1 unnamed WORK block, optional unnamed REST block,
 * optional unnamed COOL_DOWN, no nested groups).
 */
export function isQuickBuilderCompatible(group: WorkoutGroup): boolean {
  if (group.isCompound === true) return false;
  if (group.items.length < 1 || group.items.length > 2) return false;
  for (const child of group.items) {
    if (child.kind !== 'block') return false;
    if (child.name.trim().length > 0 || child.defaultNameKey) return false;
  }

  const first = group.items[0] as TimeBlockV2;
  const second = group.items[1] as TimeBlockV2 | undefined;
  if (first.typeId !== 'builtin:work') return false;
  if (second && second.typeId !== 'builtin:rest') return false;

  if (
    group.startBlock &&
    (group.startBlock.typeId !== 'builtin:prep' ||
      group.startBlock.name.trim().length > 0 ||
      Boolean(group.startBlock.defaultNameKey))
  ) {
    return false;
  }

  if (
    group.endBlock &&
    (group.endBlock.typeId !== 'builtin:cooldown' ||
      group.endBlock.name.trim().length > 0 ||
      Boolean(group.endBlock.defaultNameKey))
  ) {
    return false;
  }

  return true;
}

/** Type-guard for chips displayed in the Timers tab Quick Access bar. */
export function isQuickAccessCompatible(item: LibraryItem): item is WorkoutGroup {
  return item.kind === 'group' && item.pinnedToQuickAccess && isQuickBuilderCompatible(item);
}

/** Counts compatible root groups currently pinned to Quick Access. */
export function countPinnedQuickAccess(library: readonly LibraryItem[]): number {
  let count = 0;
  for (const item of library) {
    if (item.kind === 'group' && item.pinnedToQuickAccess && isQuickBuilderCompatible(item)) {
      count += 1;
    }
  }
  return count;
}

export interface QuickAccessSelection {
  visible: WorkoutGroup[];
  totalCompatible: number;
  pinnedCount: number;
  hasMore: boolean;
}

/**
 * Selects up to `limit` compatible 5-part exercises for the Timer tab Quick Access bar:
 * pinned items first (by lastUsedAt desc), then most-recent unpinned compatible items
 * (by lastUsedAt desc) to fill up to `limit`.
 */
export function selectQuickAccessTimers(
  library: readonly LibraryItem[],
  limit = MAX_QUICK_ACCESS_TIMERS,
): QuickAccessSelection {
  const indexed: Array<{ item: WorkoutGroup; index: number }> = [];
  for (let i = 0; i < library.length; i += 1) {
    const item = library[i];
    if (item.kind === 'group' && isQuickBuilderCompatible(item)) {
      indexed.push({ item, index: i });
    }
  }

  const byRecent = (
    a: { item: WorkoutGroup; index: number },
    b: { item: WorkoutGroup; index: number },
  ) => (b.item.lastUsedAt ?? 0) - (a.item.lastUsedAt ?? 0) || b.index - a.index;

  const pinned = indexed.filter((e) => e.item.pinnedToQuickAccess).sort(byRecent);
  const recent = indexed.filter((e) => !e.item.pinnedToQuickAccess).sort(byRecent);

  const takePinned = pinned.slice(0, limit).map((e) => e.item);
  const remaining = Math.max(0, limit - takePinned.length);
  const takeRecent = recent.slice(0, remaining).map((e) => e.item);
  const visible = [...takePinned, ...takeRecent];

  return {
    visible,
    totalCompatible: indexed.length,
    pinnedCount: pinned.length,
    hasMore: indexed.length > visible.length,
  };
}

/** Extracts 5-field Quick Builder values from a compatible WorkoutGroup. */
export function groupToQuickBuilderValues(group: WorkoutGroup): QuickBuilderValues {
  const workBlock = group.items.find(
    (c): c is TimeBlockV2 => c.kind === 'block' && c.typeId === 'builtin:work',
  );
  const restBlock = group.items.find(
    (c): c is TimeBlockV2 => c.kind === 'block' && c.typeId === 'builtin:rest',
  );

  const manual = Boolean(workBlock?.manualAdvance && workBlock?.targetReps);
  return {
    sets: group.sets,
    prepSeconds: group.startBlock?.durationSeconds ?? 0,
    workSeconds: workBlock?.durationSeconds ?? 60,
    restSeconds: restBlock?.durationSeconds ?? 0,
    coolDownSeconds: group.endBlock?.durationSeconds ?? 0,
    ...(workBlock?.targetReps !== undefined ? { workTargetReps: workBlock.targetReps } : {}),
    ...(manual ? { workManualAdvance: true } : {}),
  };
}

/**
 * Builds or patches a Quick Builder WorkoutGroup, preserving existing IDs, groupTypeId,
 * and pinnedToQuickAccess when updating an already-saved item.
 */
export function quickBuilderValuesToGroup(
  values: QuickBuilderValues,
  name: string,
  genId: () => string,
  existing?: WorkoutGroup | null,
  defaultTagIds: string[] = ['gt-exercise'],
  now: number = Date.now(),
): WorkoutGroup {
  const existingWork = existing?.items.find(
    (c): c is TimeBlockV2 => c.kind === 'block' && c.typeId === 'builtin:work',
  );
  const existingRest = existing?.items.find(
    (c): c is TimeBlockV2 => c.kind === 'block' && c.typeId === 'builtin:rest',
  );

  const targetReps =
    values.workTargetReps !== undefined &&
    Number.isFinite(values.workTargetReps) &&
    Math.trunc(values.workTargetReps) >= 1
      ? Math.min(MAX_TARGET_REPS, Math.trunc(values.workTargetReps))
      : undefined;
  const manualAdvance = Boolean(values.workManualAdvance && targetReps !== undefined);

  const items: TimeBlockV2[] = [
    {
      kind: 'block',
      id: existingWork?.id ?? genId(),
      name: '',
      typeId: 'builtin:work',
      durationSeconds: Math.max(1, Math.trunc(values.workSeconds)),
      iconName: existingWork?.iconName ?? 'timer',
      ...(targetReps !== undefined ? { targetReps } : {}),
      ...(manualAdvance ? { manualAdvance: true } : {}),
    },
  ];

  const restSec = Math.max(0, Math.trunc(values.restSeconds));
  if (restSec > 0) {
    items.push({
      kind: 'block',
      id: existingRest?.id ?? genId(),
      name: '',
      typeId: 'builtin:rest',
      durationSeconds: restSec,
      iconName: existingRest?.iconName ?? 'timer',
    });
  }

  const prepSec = Math.max(0, Math.trunc(values.prepSeconds));
  const startBlock: TimeBlockV2 | null =
    prepSec > 0
      ? {
          kind: 'block',
          id: existing?.startBlock?.id ?? genId(),
          name: '',
          typeId: 'builtin:prep',
          durationSeconds: prepSec,
          iconName: existing?.startBlock?.iconName ?? 'timer',
        }
      : null;

  const coolSec = Math.max(0, Math.trunc(values.coolDownSeconds));
  const endBlock: TimeBlockV2 | null =
    coolSec > 0
      ? {
          kind: 'block',
          id: existing?.endBlock?.id ?? genId(),
          name: '',
          typeId: 'builtin:cooldown',
          durationSeconds: coolSec,
          iconName: existing?.endBlock?.iconName ?? 'timer',
        }
      : null;

  return {
    kind: 'group',
    id: existing?.id ?? genId(),
    name: name.trim(),
    tagIds: existing ? existing.tagIds : defaultTagIds,
    sets: Math.max(1, Math.trunc(values.sets)),
    startBlock,
    items,
    endBlock,
    pinnedToQuickAccess: existing ? existing.pinnedToQuickAccess : false,
    lastUsedAt: now,
  };
}
