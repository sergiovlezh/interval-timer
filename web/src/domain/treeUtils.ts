import {
  BUILTIN_BLOCK_TYPES,
  DEFAULT_COMPOUND_ICON,
  DEFAULT_GROUP_ICON,
  DEFAULT_ROUTINE_ICON,
  ESTIMATED_SECONDS_PER_REP,
  MAX_EXPANDED_STEPS,
  type BlockRole,
  type BlockTypeDefinition,
  type LibraryItem,
  type Routine,
  type TimeBlockIconKey,
  type TimeBlockV2,
  type WorkoutGroup,
} from './models.ts';

export interface TreeEvalOptions {
  skipFinalRestOnLastSet?: boolean;
  skipNestedPrepAndCooldown?: boolean;
  blockTypes?: readonly BlockTypeDefinition[];
}

export function getBuiltInForRole(role: BlockRole): BlockTypeDefinition {
  if (role === 'WORK') return BUILTIN_BLOCK_TYPES[0];
  if (role === 'REST') return BUILTIN_BLOCK_TYPES[1];
  return BUILTIN_BLOCK_TYPES[4]; // builtin:transition
}

/**
 * Resolves a blockTypeId against the 5 built-ins plus custom block types.
 * Unknown/orphaned IDs fall back deterministically via role prefix (`bt:<role>:`),
 * defaulting to `builtin:transition`.
 */
export function resolveBlockType(
  typeId: string,
  allBlockTypes: readonly BlockTypeDefinition[] = [],
): BlockTypeDefinition {
  const builtin = BUILTIN_BLOCK_TYPES.find((bt) => bt.id === typeId);
  if (builtin) return builtin;

  const custom = allBlockTypes.find((bt) => bt.id === typeId);
  if (custom) return custom;

  if (typeId.startsWith('bt:work:')) return BUILTIN_BLOCK_TYPES[0];
  if (typeId.startsWith('bt:rest:')) return BUILTIN_BLOCK_TYPES[1];
  if (typeId.startsWith('bt:transition:')) return BUILTIN_BLOCK_TYPES[4];
  return BUILTIN_BLOCK_TYPES[4];
}

/** A group is compound when flagged explicitly or when it already nests subgroups. */
export function isCompoundGroup(group: WorkoutGroup): boolean {
  return group.isCompound === true || group.items.some((c) => c.kind === 'group');
}

/** Resolves a group's effective icon/emoji, falling back to natural structural defaults. */
export function resolveGroupIcon(group: WorkoutGroup): {
  iconName: TimeBlockIconKey;
  iconEmoji?: string;
} {
  const iconName: TimeBlockIconKey =
    group.iconName ?? (isCompoundGroup(group) ? DEFAULT_COMPOUND_ICON : DEFAULT_GROUP_ICON);
  return group.iconEmoji ? { iconName, iconEmoji: group.iconEmoji } : { iconName };
}

/** Resolves a routine's effective icon/emoji, falling back to layers. */
export function resolveRoutineIcon(routine: Routine): {
  iconName: TimeBlockIconKey;
  iconEmoji?: string;
} {
  const iconName: TimeBlockIconKey = routine.iconName ?? DEFAULT_ROUTINE_ICON;
  return routine.iconEmoji ? { iconName, iconEmoji: routine.iconEmoji } : { iconName };
}

/** Repetitions and manual advance apply to Work and General blocks. */
export function supportsRepsBlockType(typeId: string): boolean {
  return typeId === 'builtin:work' || typeId === 'builtin:transition';
}

export function isManualBlock(block: TimeBlockV2): boolean {
  return Boolean(
    block.manualAdvance &&
      block.targetReps &&
      block.targetReps >= 1 &&
      supportsRepsBlockType(block.typeId),
  );
}

/** Timed duration, or estimated `targetReps * 6s` for manual-advance blocks. */
export function getEffectiveBlockDurationSeconds(block: TimeBlockV2): number {
  return isManualBlock(block) ? block.targetReps! * ESTIMATED_SECONDS_PER_REP : block.durationSeconds;
}

export function isNamedBlock(block: TimeBlockV2): boolean {
  return block.name.trim().length > 0 || Boolean(block.defaultNameKey);
}

/**
 * Single shared predicate used by both analytical duration calculation and timeline expansion.
 * Explicitly named REST blocks and single-item groups are never silently skipped.
 */
export function shouldSkipFinalTrailingRest(
  group: WorkoutGroup,
  skipFinalRestOnLastSet: boolean,
  blockTypes: readonly BlockTypeDefinition[] = [],
): boolean {
  if (!skipFinalRestOnLastSet) return false;
  if (group.items.length <= 1) return false;
  const lastChild = group.items[group.items.length - 1];
  if (lastChild.kind !== 'block') return false;
  if (isNamedBlock(lastChild)) return false;
  return resolveBlockType(lastChild.typeId, blockTypes).role === 'REST';
}

export function countGroupActivityStepUnits(
  group: WorkoutGroup,
  blockTypes: readonly BlockTypeDefinition[] = [],
): number {
  let count = 0;
  for (const child of group.items) {
    if (child.kind === 'group') {
      count += 1;
    } else {
      const bt = resolveBlockType(child.typeId, blockTypes);
      if (bt.role !== 'REST' || isNamedBlock(child)) {
        count += 1;
      }
    }
  }
  return count;
}

/** Returns true when a WorkoutGroup should expose expandable sub-items in the Queue drawer. */
export function isExpandableGroup(
  group: WorkoutGroup,
  blockTypes: readonly BlockTypeDefinition[] = [],
): boolean {
  if (group.items.some((child) => child.kind === 'group')) return true;
  return countGroupActivityStepUnits(group, blockTypes) > 1;
}

export function computeGroupDurationSeconds(
  group: WorkoutGroup,
  options: TreeEvalOptions = {},
  depth: 1 | 2 = 1,
): number {
  const skipFinalRest = options.skipFinalRestOnLastSet ?? true;
  const skipNested = options.skipNestedPrepAndCooldown ?? true;
  const blockTypes = options.blockTypes ?? [];
  const skipStartEnd = depth === 2 && skipNested;

  let total = 0;
  if (!skipStartEnd && group.startBlock) {
    total += getEffectiveBlockDurationSeconds(group.startBlock);
  }

  const dropLastOnFinalSet = shouldSkipFinalTrailingRest(group, skipFinalRest, blockTypes);
  let singleSetDuration = 0;
  let lastChildDuration = 0;

  group.items.forEach((child, idx) => {
    const dur =
      child.kind === 'block'
        ? getEffectiveBlockDurationSeconds(child)
        : computeGroupDurationSeconds(child, options, 2);
    singleSetDuration += dur;
    if (idx === group.items.length - 1) {
      lastChildDuration = dur;
    }
  });

  total += singleSetDuration * group.sets;
  if (dropLastOnFinalSet && group.sets >= 1) {
    total -= lastChildDuration;
  }

  if (!skipStartEnd && group.endBlock) {
    total += getEffectiveBlockDurationSeconds(group.endBlock);
  }
  return total;
}

export function computeLibraryItemDurationSeconds(
  item: LibraryItem,
  options: TreeEvalOptions = {},
): number {
  if (item.kind === 'block') return getEffectiveBlockDurationSeconds(item);
  return computeGroupDurationSeconds(item, options, 1);
}

export function hasEstimatedGroupDuration(
  group: WorkoutGroup,
  options: TreeEvalOptions = {},
  depth: 1 | 2 = 1,
): boolean {
  const skipFinalRest = options.skipFinalRestOnLastSet ?? true;
  const skipNested = options.skipNestedPrepAndCooldown ?? true;
  const blockTypes = options.blockTypes ?? [];
  const skipStartEnd = depth === 2 && skipNested;

  if (!skipStartEnd && group.startBlock && isManualBlock(group.startBlock)) return true;
  if (!skipStartEnd && group.endBlock && isManualBlock(group.endBlock)) return true;

  const dropLastOnFinalSet = shouldSkipFinalTrailingRest(group, skipFinalRest, blockTypes);
  for (let i = 0; i < group.items.length; i += 1) {
    const isLast = i === group.items.length - 1;
    if (dropLastOnFinalSet && group.sets === 1 && isLast) continue;
    const child = group.items[i];
    if (child.kind === 'block') {
      if (isManualBlock(child)) return true;
    } else if (hasEstimatedGroupDuration(child, options, 2)) {
      return true;
    }
  }
  return false;
}

export function hasEstimatedLibraryItemDuration(
  item: LibraryItem,
  options: TreeEvalOptions = {},
): boolean {
  if (item.kind === 'block') return isManualBlock(item);
  return hasEstimatedGroupDuration(item, options, 1);
}

export function hasEstimatedRoutineDuration(
  routine: Routine,
  options: TreeEvalOptions = {},
): boolean {
  return [...routine.startItems, ...routine.mainItems, ...routine.endItems].some((item) =>
    hasEstimatedLibraryItemDuration(item, options),
  );
}

export function computeRoutineDurationSeconds(
  routine: Routine,
  options: TreeEvalOptions = {},
): number {
  const startSec = routine.startItems.reduce(
    (sum, item) => sum + computeLibraryItemDurationSeconds(item, options),
    0,
  );
  const mainPerRoundSec = routine.mainItems.reduce(
    (sum, item) => sum + computeLibraryItemDurationSeconds(item, options),
    0,
  );
  const endSec = routine.endItems.reduce(
    (sum, item) => sum + computeLibraryItemDurationSeconds(item, options),
    0,
  );
  return startSec + mainPerRoundSec * routine.rounds + endSec;
}

export function computeGroupExpandedStepCount(
  group: WorkoutGroup,
  options: TreeEvalOptions = {},
  depth: 1 | 2 = 1,
): number {
  const skipFinalRest = options.skipFinalRestOnLastSet ?? true;
  const skipNested = options.skipNestedPrepAndCooldown ?? true;
  const blockTypes = options.blockTypes ?? [];
  const skipStartEnd = depth === 2 && skipNested;

  let total = 0;
  if (!skipStartEnd && group.startBlock) total += 1;

  const dropLastOnFinalSet = shouldSkipFinalTrailingRest(group, skipFinalRest, blockTypes);
  let singleSetSteps = 0;

  for (const child of group.items) {
    singleSetSteps +=
      child.kind === 'block' ? 1 : computeGroupExpandedStepCount(child, options, 2);
  }

  total += singleSetSteps * group.sets;
  if (dropLastOnFinalSet && group.sets >= 1) {
    total -= 1;
  }

  if (!skipStartEnd && group.endBlock) total += 1;
  return total;
}

export function computeLibraryItemExpandedStepCount(
  item: LibraryItem,
  options: TreeEvalOptions = {},
): number {
  if (item.kind === 'block') return 1;
  return computeGroupExpandedStepCount(item, options, 1);
}

export function computeRoutineExpandedStepCount(
  routine: Routine,
  options: TreeEvalOptions = {},
): number {
  const startSteps = routine.startItems.reduce(
    (sum, item) => sum + computeLibraryItemExpandedStepCount(item, options),
    0,
  );
  const mainPerRound = routine.mainItems.reduce(
    (sum, item) => sum + computeLibraryItemExpandedStepCount(item, options),
    0,
  );
  const endSteps = routine.endItems.reduce(
    (sum, item) => sum + computeLibraryItemExpandedStepCount(item, options),
    0,
  );
  return startSteps + mainPerRound * routine.rounds + endSteps;
}

function cloneBlockWithFreshId(block: TimeBlockV2, genId: () => string): TimeBlockV2 {
  return {
    ...block,
    id: genId(),
    ...(block.tagIds ? { tagIds: [...block.tagIds] } : {}),
  };
}

/** Deep-clones a TimeBlock or WorkoutGroup tree assigning new IDs to every node. */
export function cloneTreeWithFreshIds<T extends LibraryItem>(node: T, genId: () => string): T {
  if (node.kind === 'block') {
    return cloneBlockWithFreshId(node, genId) as T;
  }
  return {
    ...node,
    id: genId(),
    pinnedToQuickAccess: false,
    startBlock: node.startBlock ? cloneBlockWithFreshId(node.startBlock, genId) : null,
    endBlock: node.endBlock ? cloneBlockWithFreshId(node.endBlock, genId) : null,
    items: node.items.map((child) => cloneTreeWithFreshIds(child, genId)),
  } as T;
}

export function cloneRoutineWithFreshIds(routine: Routine, genId: () => string): Routine {
  return {
    ...routine,
    id: genId(),
    startItems: routine.startItems.map((item) => cloneTreeWithFreshIds(item, genId)),
    mainItems: routine.mainItems.map((item) => cloneTreeWithFreshIds(item, genId)),
    endItems: routine.endItems.map((item) => cloneTreeWithFreshIds(item, genId)),
  };
}

export type GroupValidationError = 'EMPTY_NAME' | 'EMPTY_ITEMS' | 'DEPTH_EXCEEDED' | 'INVALID_CHILD';

export function validateWorkoutGroup(
  group: WorkoutGroup,
  depth: 1 | 2 = 1,
): GroupValidationError | null {
  if (group.name.trim().length === 0) return 'EMPTY_NAME';
  if (group.items.length === 0) return 'EMPTY_ITEMS';
  for (const child of group.items) {
    if (child.kind === 'group') {
      if (depth >= 2) return 'DEPTH_EXCEEDED';
      if (validateWorkoutGroup(child, 2) !== null) return 'INVALID_CHILD';
    }
  }
  return null;
}

export type RoutineValidationError =
  | 'EMPTY_NAME'
  | 'EMPTY_ROUTINE'
  | 'INVALID_ROUNDS'
  | 'INVALID_ENTRY'
  | 'MAX_STEPS_EXCEEDED';

export function validateRoutine(
  routine: Routine,
  options: TreeEvalOptions = {},
): RoutineValidationError | null {
  if (routine.name.trim().length === 0) return 'EMPTY_NAME';
  const totalEntries =
    routine.startItems.length + routine.mainItems.length + routine.endItems.length;
  if (totalEntries === 0) return 'EMPTY_ROUTINE';
  if (routine.mainItems.length === 0 && routine.rounds !== 1) return 'INVALID_ROUNDS';

  for (const entry of [...routine.startItems, ...routine.mainItems, ...routine.endItems]) {
    if (entry.kind === 'block') {
      if (!isNamedBlock(entry)) return 'INVALID_ENTRY';
    } else if (validateWorkoutGroup(entry, 1) !== null) {
      return 'INVALID_ENTRY';
    }
  }

  if (computeRoutineExpandedStepCount(routine, options) > MAX_EXPANDED_STEPS) {
    return 'MAX_STEPS_EXCEEDED';
  }
  return null;
}
