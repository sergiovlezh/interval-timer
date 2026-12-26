import {
  MAX_EXPANDED_STEPS,
  type BlockTypeDefinition,
  type ExpandedWorkoutV2,
  type IntervalStepV2,
  type LibraryItem,
  type QueueSectionItem,
  type QueueSubItem,
  type QueueZoneSection,
  type Routine,
  type RoutineEntry,
  type RoutineZone,
  type TimeBlockV2,
  type WorkoutGroup,
} from './models.ts';
import {
  computeGroupDurationSeconds,
  computeLibraryItemExpandedStepCount,
  computeRoutineExpandedStepCount,
  countGroupActivityStepUnits,
  getEffectiveBlockDurationSeconds,
  hasEstimatedGroupDuration,
  isExpandableGroup,
  isManualBlock,
  isNamedBlock,
  resolveBlockType,
  shouldSkipFinalTrailingRest,
  supportsRepsBlockType,
} from './treeUtils.ts';

export interface ExpanderOptions {
  skipFinalRestOnLastSet?: boolean;
  skipNestedPrepAndCooldown?: boolean;
  blockTypes?: readonly BlockTypeDefinition[];
  resolveName?: (defaultNameKey: string) => string;
}

function getBlockDisplayName(
  block: TimeBlockV2,
  resolveName?: (key: string) => string,
): string {
  const trimmed = block.name.trim();
  if (trimmed.length > 0) return trimmed;
  if (block.defaultNameKey && resolveName) return resolveName(block.defaultNameKey);
  return '';
}

function buildStep(
  index: number,
  block: TimeBlockV2,
  blockType: BlockTypeDefinition,
  options: ExpanderOptions,
  ctx: {
    origin: IntervalStepV2['origin'];
    groupName: string;
    subGroupName: string | null;
    setIndex: number | null;
    totalSets: number | null;
    outerSetIndex: number | null;
    outerTotalSets: number | null;
    stepUnitIndex: number | null;
    totalStepUnits: number | null;
    outerStepUnitIndex: number | null;
    outerTotalStepUnits: number | null;
    zone: RoutineZone | null;
    roundIndex: number | null;
    totalRounds: number | null;
    activityItemId: string;
    queueSectionIndex: number | null;
    queueSubItemIndex: number | null;
  },
): IntervalStepV2 {
  const blockName = getBlockDisplayName(block, options.resolveName);
  const effectiveDurationSeconds = getEffectiveBlockDurationSeconds(block);
  const validReps =
    supportsRepsBlockType(block.typeId) && block.targetReps && block.targetReps >= 1
      ? block.targetReps
      : undefined;
  const manualAdvance = isManualBlock(block);
  return {
    index,
    durationSeconds: effectiveDurationSeconds,
    durationMs: effectiveDurationSeconds * 1000,
    origin: ctx.origin,
    blockTypeId: blockType.id,
    customBadgeLabel: blockType.isBuiltIn ? null : blockType.name,
    role: blockType.role,
    soundProfile: blockType.soundProfile,
    colorKey: blockType.colorKey,
    groupName: ctx.groupName,
    subGroupName: ctx.subGroupName,
    blockName,
    setIndex: ctx.setIndex,
    totalSets: ctx.totalSets,
    outerSetIndex: ctx.outerSetIndex,
    outerTotalSets: ctx.outerTotalSets,
    stepUnitIndex: ctx.stepUnitIndex,
    totalStepUnits: ctx.totalStepUnits,
    outerStepUnitIndex: ctx.outerStepUnitIndex,
    outerTotalStepUnits: ctx.outerTotalStepUnits,
    zone: ctx.zone,
    roundIndex: ctx.roundIndex,
    totalRounds: ctx.totalRounds,
    activityItemId: ctx.activityItemId,
    queueSectionIndex: ctx.queueSectionIndex,
    queueSubItemIndex: ctx.queueSubItemIndex,
    ...(validReps !== undefined ? { targetReps: validReps } : {}),
    ...(manualAdvance ? { manualAdvance: true } : {}),
  };
}

interface SubItemAccumulator {
  key: string;
  name: string;
  colorKey: QueueSubItem['colorKey'];
  durationSeconds: number;
  isSubGroup: boolean;
  sets?: number;
  isEstimated?: boolean;
  targetReps?: number;
  stepIndices: number[];
}

function expandGroupInto(
  steps: IntervalStepV2[],
  group: WorkoutGroup,
  options: ExpanderOptions,
  depth: 1 | 2,
  zone: RoutineZone | null,
  roundIndex: number | null,
  totalRounds: number | null,
  queueSectionIndex: number | null,
  parentCtx?: {
    groupName: string;
    outerSetIndex: number;
    outerTotalSets: number;
    outerStepUnitIndex: number;
    outerTotalStepUnits: number;
    subItemIndex: number;
    subItemAcc?: SubItemAccumulator;
  },
): QueueSubItem[] | undefined {
  const skipFinalRest = options.skipFinalRestOnLastSet ?? true;
  const skipNested = options.skipNestedPrepAndCooldown ?? true;
  const blockTypes = options.blockTypes ?? [];
  const skipStartEnd = depth === 2 && skipNested;

  const totalStepUnits = countGroupActivityStepUnits(group, blockTypes);
  const dropLastOnFinalSet = shouldSkipFinalTrailingRest(group, skipFinalRest, blockTypes);
  const trackSubItems = depth === 1 && isExpandableGroup(group, blockTypes);
  const subItemMap = trackSubItems ? new Map<string, SubItemAccumulator>() : null;
  const subItemOrder: string[] = [];

  const groupName = depth === 1 ? group.name : parentCtx!.groupName;
  const subGroupName = depth === 2 ? group.name : null;

  const pushStartOrEnd = (block: TimeBlockV2, origin: 'GROUP_START' | 'GROUP_END') => {
    const bt = resolveBlockType(block.typeId, blockTypes);
    const stepIdx = steps.length;
    steps.push(
      buildStep(stepIdx, block, bt, options, {
        origin,
        groupName,
        subGroupName,
        setIndex: null,
        totalSets: null,
        outerSetIndex: parentCtx?.outerSetIndex ?? null,
        outerTotalSets: parentCtx?.outerTotalSets ?? null,
        stepUnitIndex: null,
        totalStepUnits: null,
        outerStepUnitIndex: parentCtx?.outerStepUnitIndex ?? null,
        outerTotalStepUnits: parentCtx?.outerTotalStepUnits ?? null,
        zone,
        roundIndex,
        totalRounds,
        activityItemId: group.id,
        queueSectionIndex,
        queueSubItemIndex: parentCtx?.subItemIndex ?? null,
      }),
    );
    parentCtx?.subItemAcc?.stepIndices.push(stepIdx);
  };

  if (!skipStartEnd && group.startBlock) {
    pushStartOrEnd(group.startBlock, 'GROUP_START');
  }

  for (let setIndex = 1; setIndex <= group.sets; setIndex += 1) {
    let unitCounter = 0;
    let lastUnitIndex: number | null = null;

    for (let childIdx = 0; childIdx < group.items.length; childIdx += 1) {
      const child = group.items[childIdx];
      const isLastChild = childIdx === group.items.length - 1;
      if (dropLastOnFinalSet && setIndex === group.sets && isLastChild) {
        continue;
      }

      if (child.kind === 'block') {
        const bt = resolveBlockType(child.typeId, blockTypes);
        const named = isNamedBlock(child);
        const isActivityUnit = bt.role !== 'REST' || named;
        if (isActivityUnit) {
          unitCounter += 1;
          lastUnitIndex = unitCounter;
        }
        const currentUnit = lastUnitIndex;

        let subItemAcc: SubItemAccumulator | undefined;
        let subItemIdx: number | null = parentCtx?.subItemIndex ?? null;
        if (subItemMap && isActivityUnit) {
          const key = `s${setIndex}_c${childIdx}_${child.id}`;
          const label = getBlockDisplayName(child, options.resolveName) || child.name;
          subItemAcc = {
            key,
            name: label,
            colorKey: bt.colorKey,
            durationSeconds: getEffectiveBlockDurationSeconds(child),
            isSubGroup: false,
            isEstimated: isManualBlock(child),
            targetReps:
              supportsRepsBlockType(child.typeId) && child.targetReps && child.targetReps >= 1
                ? child.targetReps
                : undefined,
            stepIndices: [],
          };
          subItemMap.set(key, subItemAcc);
          subItemIdx = subItemOrder.length;
          subItemOrder.push(key);
        }

        const stepIdx = steps.length;
        steps.push(
          buildStep(stepIdx, child, bt, options, {
            origin: 'GROUP_STEP',
            groupName,
            subGroupName,
            setIndex,
            totalSets: group.sets,
            outerSetIndex: parentCtx?.outerSetIndex ?? null,
            outerTotalSets: parentCtx?.outerTotalSets ?? null,
            stepUnitIndex: currentUnit,
            totalStepUnits: totalStepUnits > 0 ? totalStepUnits : null,
            outerStepUnitIndex: parentCtx?.outerStepUnitIndex ?? null,
            outerTotalStepUnits: parentCtx?.outerTotalStepUnits ?? null,
            zone,
            roundIndex,
            totalRounds,
            activityItemId: named ? child.id : group.id,
            queueSectionIndex,
            queueSubItemIndex: subItemIdx,
          }),
        );
        subItemAcc?.stepIndices.push(stepIdx);
        parentCtx?.subItemAcc?.stepIndices.push(stepIdx);
      } else {
        unitCounter += 1;
        lastUnitIndex = unitCounter;

        let subItemAcc: SubItemAccumulator | undefined;
        let subItemIdx = 0;
        if (subItemMap) {
          const key = `s${setIndex}_c${childIdx}_${child.id}`;
          const firstChildBt =
            child.items[0]?.kind === 'block'
              ? resolveBlockType(child.items[0].typeId, blockTypes)
              : null;
          subItemAcc = {
            key,
            name: child.name,
            colorKey: firstChildBt?.colorKey ?? 'MINT_TEAL',
            durationSeconds: computeGroupDurationSeconds(child, options, 2),
            isSubGroup: true,
            sets: child.sets,
            isEstimated: hasEstimatedGroupDuration(child, options, 2),
            stepIndices: [],
          };
          subItemMap.set(key, subItemAcc);
          subItemIdx = subItemOrder.length;
          subItemOrder.push(key);
        }

        expandGroupInto(
          steps,
          child,
          options,
          2,
          zone,
          roundIndex,
          totalRounds,
          queueSectionIndex,
          {
            groupName: group.name,
            outerSetIndex: setIndex,
            outerTotalSets: group.sets,
            outerStepUnitIndex: unitCounter,
            outerTotalStepUnits: totalStepUnits,
            subItemIndex: subItemIdx,
            subItemAcc,
          },
        );
      }
    }
  }

  if (!skipStartEnd && group.endBlock) {
    pushStartOrEnd(group.endBlock, 'GROUP_END');
  }

  if (!subItemMap) return undefined;
  return subItemOrder
    .map((key) => subItemMap.get(key)!)
    .filter((acc) => acc.stepIndices.length > 0)
    .map((acc) => ({
      key: acc.key,
      name: acc.name,
      firstStepIndex: acc.stepIndices[0],
      lastStepIndex: acc.stepIndices[acc.stepIndices.length - 1],
      colorKey: acc.colorKey,
      durationSeconds: acc.durationSeconds,
      stepIndices: acc.stepIndices,
      isSubGroup: acc.isSubGroup,
      sets: acc.sets,
      ...(acc.isEstimated ? { isEstimated: true } : {}),
      ...(acc.targetReps !== undefined ? { targetReps: acc.targetReps } : {}),
    }));
}

function expandZoneEntries(
  steps: IntervalStepV2[],
  entries: readonly RoutineEntry[],
  options: ExpanderOptions,
  zone: RoutineZone | null,
  roundIndex: number | null,
  totalRounds: number | null,
): QueueSectionItem[] {
  const blockTypes = options.blockTypes ?? [];
  const sectionItems: QueueSectionItem[] = [];

  entries.forEach((entry, itemIndex) => {
    const firstStepIndex = steps.length;
    const queueSectionIndex = sectionItems.length;

    if (entry.kind === 'block') {
      const bt = resolveBlockType(entry.typeId, blockTypes);
      const stepIdx = steps.length;
      steps.push(
        buildStep(stepIdx, entry, bt, options, {
          origin: 'STANDALONE_BLOCK',
          groupName: '',
          subGroupName: null,
          setIndex: null,
          totalSets: null,
          outerSetIndex: null,
          outerTotalSets: null,
          stepUnitIndex: null,
          totalStepUnits: null,
          outerStepUnitIndex: null,
          outerTotalStepUnits: null,
          zone,
          roundIndex,
          totalRounds,
          activityItemId: entry.id,
          queueSectionIndex,
          queueSubItemIndex: null,
        }),
      );
      sectionItems.push({
        zone,
        roundIndex,
        itemIndex,
        firstStepIndex,
        lastStepIndex: steps.length - 1,
        name: getBlockDisplayName(entry, options.resolveName),
        kind: 'block',
        colorKey: bt.colorKey,
        durationSeconds: getEffectiveBlockDurationSeconds(entry),
        stepCount: 1,
        isExpandable: false,
        subItems: [],
        ...(isManualBlock(entry) ? { isEstimated: true } : {}),
        ...(supportsRepsBlockType(entry.typeId) && entry.targetReps && entry.targetReps >= 1
          ? { targetReps: entry.targetReps }
          : {}),
      });
    } else {
      const subItems =
        expandGroupInto(
          steps,
          entry,
          options,
          1,
          zone,
          roundIndex,
          totalRounds,
          queueSectionIndex,
        ) ?? [];
      const firstBlock = entry.items.find((c): c is TimeBlockV2 => c.kind === 'block');
      const colorKey = firstBlock
        ? resolveBlockType(firstBlock.typeId, blockTypes).colorKey
        : 'MINT_TEAL';
      const stepCount = steps.length - firstStepIndex;
      const durationSeconds = computeGroupDurationSeconds(entry, options, 1);

      sectionItems.push({
        zone,
        roundIndex,
        itemIndex,
        firstStepIndex,
        lastStepIndex: steps.length - 1,
        name: entry.name,
        kind: 'group',
        colorKey,
        durationSeconds,
        sets: entry.sets,
        stepCount,
        isExpandable: subItems.length > 0,
        subItems,
        ...(hasEstimatedGroupDuration(entry, options, 1) ? { isEstimated: true } : {}),
      });
    }
  });

  return sectionItems;
}

function finalizeExpanded(
  id: string,
  title: string,
  hasQueue: boolean,
  hasMainZone: boolean,
  totalRounds: number,
  queue: QueueZoneSection[],
  steps: IntervalStepV2[],
): ExpandedWorkoutV2 {
  const totalDurationSeconds = steps.reduce((sum, s) => sum + s.durationSeconds, 0);
  const hasEstimatedDuration = steps.some((s) => s.manualAdvance === true);
  return {
    id,
    title,
    hasQueue,
    hasMainZone,
    hasEstimatedDuration,
    totalRounds,
    queue,
    steps,
    totalDurationSeconds,
    totalDurationMs: totalDurationSeconds * 1000,
  };
}

/** Expands a standalone LibraryItem (TimeBlock or WorkoutGroup) into a flat timeline + optional queue. */
export function expandLibraryItem(
  item: LibraryItem,
  options: ExpanderOptions = {},
): ExpandedWorkoutV2 {
  const estimated = computeLibraryItemExpandedStepCount(item, options);
  if (estimated > MAX_EXPANDED_STEPS) {
    throw new Error(
      `Workout exceeds maximum allowed expanded steps (${estimated} > ${MAX_EXPANDED_STEPS})`,
    );
  }

  const steps: IntervalStepV2[] = [];
  const items = expandZoneEntries(steps, [item], options, null, null, null);
  const queue: QueueZoneSection[] = [{ zone: null, roundIndex: null, items }];
  const title =
    item.kind === 'block' ? getBlockDisplayName(item, options.resolveName) : item.name;
  const hasQueue = item.kind === 'group' && items[0]?.isExpandable === true && steps.length > 1;

  return finalizeExpanded(item.id, title, hasQueue, false, 1, queue, steps);
}

/** Expands a 3-zone Routine (START once, MAIN × rounds, END once) into a flat timeline + precomputed queue. */
export function expandRoutine(
  routine: Routine,
  options: ExpanderOptions = {},
): ExpandedWorkoutV2 {
  const estimated = computeRoutineExpandedStepCount(routine, options);
  if (estimated > MAX_EXPANDED_STEPS) {
    throw new Error(
      `Routine exceeds maximum allowed expanded steps (${estimated} > ${MAX_EXPANDED_STEPS})`,
    );
  }

  const steps: IntervalStepV2[] = [];
  const queue: QueueZoneSection[] = [];

  if (routine.startItems.length > 0) {
    const startSectionItems = expandZoneEntries(
      steps,
      routine.startItems,
      options,
      'START',
      null,
      null,
    );
    queue.push({ zone: 'START', roundIndex: null, items: startSectionItems });
  }

  if (routine.mainItems.length > 0) {
    for (let roundIndex = 1; roundIndex <= routine.rounds; roundIndex += 1) {
      const mainSectionItems = expandZoneEntries(
        steps,
        routine.mainItems,
        options,
        'MAIN',
        roundIndex,
        routine.rounds,
      );
      queue.push({ zone: 'MAIN', roundIndex, items: mainSectionItems });
    }
  }

  if (routine.endItems.length > 0) {
    const endSectionItems = expandZoneEntries(
      steps,
      routine.endItems,
      options,
      'END',
      null,
      null,
    );
    queue.push({ zone: 'END', roundIndex: null, items: endSectionItems });
  }

  return finalizeExpanded(
    routine.id,
    routine.name,
    true,
    routine.mainItems.length > 0,
    routine.mainItems.length > 0 ? routine.rounds : 1,
    queue,
    steps,
  );
}

import {
  formatStepSubtitle,
  formatStepTitle,
  resolveUpNextTitle,
  type StepSubtitleFormatters,
} from './upNext.ts';
export {
  formatStepSubtitle,
  formatStepTitle,
  resolveUpNextTitle,
  type StepSubtitleFormatters,
};

/** Computes Workout Complete summary counters per spec/rules.v2.md. */
export function computeWorkoutSummaryCounts(workout: ExpandedWorkoutV2): {
  distinctElements: number;
  workSets: number;
} {
  const distinctElements = new Set(workout.steps.map((s) => s.activityItemId)).size;
  const workSets = workout.steps.filter(
    (s) => s.role === 'WORK' && s.origin === 'GROUP_STEP',
  ).length;
  return { distinctElements, workSets };
}
