package com.sergiovlezh.intervaltimer.domain.engine

import com.sergiovlezh.intervaltimer.domain.model.BlockRole
import com.sergiovlezh.intervaltimer.domain.model.BlockTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkoutV2
import com.sergiovlezh.intervaltimer.domain.model.IntervalStepV2
import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.MAX_EXPANDED_STEPS
import com.sergiovlezh.intervaltimer.domain.model.QueueSectionItem
import com.sergiovlezh.intervaltimer.domain.model.QueueSubItem
import com.sergiovlezh.intervaltimer.domain.model.QueueZoneSection
import com.sergiovlezh.intervaltimer.domain.model.Routine
import com.sergiovlezh.intervaltimer.domain.model.RoutineEntry
import com.sergiovlezh.intervaltimer.domain.model.RoutineZone
import com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey
import com.sergiovlezh.intervaltimer.domain.model.StepOrigin
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup

data class ExpanderOptions(
  val skipFinalRestOnLastSet: Boolean = true,
  val skipNestedPrepAndCooldown: Boolean = true,
  val blockTypes: List<BlockTypeDefinition> = emptyList(),
  val resolveName: ((String) -> String)? = null,
) {
  fun toTreeEvalOptions(): TreeEvalOptions = TreeEvalOptions(
    skipFinalRestOnLastSet = skipFinalRestOnLastSet,
    skipNestedPrepAndCooldown = skipNestedPrepAndCooldown,
    blockTypes = blockTypes,
  )
}

data class WorkoutSummaryCounts(
  val distinctElements: Int,
  val workSets: Int,
)

private data class SubItemAccumulator(
  val key: String,
  val name: String,
  val colorKey: SemanticColorKey,
  val durationSeconds: Int,
  val isSubGroup: Boolean,
  val sets: Int? = null,
  val isEstimated: Boolean = false,
  val targetReps: Int? = null,
  val stepIndices: MutableList<Int> = mutableListOf(),
)

private data class ParentContext(
  val groupName: String,
  val outerSetIndex: Int,
  val outerTotalSets: Int,
  val outerStepUnitIndex: Int,
  val outerTotalStepUnits: Int,
  val subItemIndex: Int,
  val subItemAcc: SubItemAccumulator? = null,
)

private fun getBlockDisplayName(
  block: TimeBlockV2,
  resolveName: ((String) -> String)?,
): String {
  val trimmed = block.name.trim()
  if (trimmed.isNotEmpty()) return trimmed
  val key = block.defaultNameKey
  if (!key.isNullOrBlank() && resolveName != null) return resolveName(key)
  return ""
}

private fun buildStep(
  index: Int,
  block: TimeBlockV2,
  blockType: BlockTypeDefinition,
  options: ExpanderOptions,
  origin: StepOrigin,
  groupName: String,
  subGroupName: String?,
  setIndex: Int?,
  totalSets: Int?,
  outerSetIndex: Int?,
  outerTotalSets: Int?,
  stepUnitIndex: Int?,
  totalStepUnits: Int?,
  outerStepUnitIndex: Int?,
  outerTotalStepUnits: Int?,
  zone: RoutineZone?,
  roundIndex: Int?,
  totalRounds: Int?,
  activityItemId: String,
  queueSectionIndex: Int?,
  queueSubItemIndex: Int?,
): IntervalStepV2 {
  val blockName = getBlockDisplayName(block, options.resolveName)
  val effectiveDurationSeconds = getEffectiveBlockDurationSeconds(block)
  val validReps = if (supportsRepsBlockType(block.typeId) && (block.targetReps ?: 0) >= 1) {
    block.targetReps
  } else {
    null
  }
  return IntervalStepV2(
    index = index,
    durationSeconds = effectiveDurationSeconds,
    durationMs = effectiveDurationSeconds * 1000L,
    origin = origin,
    blockTypeId = blockType.id,
    customBadgeLabel = if (blockType.isBuiltIn) null else blockType.name,
    role = blockType.role,
    soundProfile = blockType.soundProfile,
    colorKey = blockType.colorKey,
    groupName = groupName,
    subGroupName = subGroupName,
    blockName = blockName,
    setIndex = setIndex,
    totalSets = totalSets,
    outerSetIndex = outerSetIndex,
    outerTotalSets = outerTotalSets,
    stepUnitIndex = stepUnitIndex,
    totalStepUnits = totalStepUnits,
    outerStepUnitIndex = outerStepUnitIndex,
    outerTotalStepUnits = outerTotalStepUnits,
    zone = zone,
    roundIndex = roundIndex,
    totalRounds = totalRounds,
    activityItemId = activityItemId,
    queueSectionIndex = queueSectionIndex,
    queueSubItemIndex = queueSubItemIndex,
    targetReps = validReps,
    manualAdvance = isManualBlock(block),
  )
}

private fun expandGroupInto(
  steps: MutableList<IntervalStepV2>,
  group: WorkoutGroup,
  options: ExpanderOptions,
  depth: Int,
  zone: RoutineZone?,
  roundIndex: Int?,
  totalRounds: Int?,
  queueSectionIndex: Int?,
  parentCtx: ParentContext? = null,
): List<QueueSubItem>? {
  val evalOpts = options.toTreeEvalOptions()
  val skipStartEnd = depth == 2 && options.skipNestedPrepAndCooldown

  val totalStepUnits = countGroupActivityStepUnits(group, options.blockTypes)
  val dropLastOnFinalSet = shouldSkipFinalTrailingRest(
    group = group,
    skipFinalRestOnLastSet = options.skipFinalRestOnLastSet,
    blockTypes = options.blockTypes,
  )
  val trackSubItems = depth == 1 && isExpandableGroup(group, options.blockTypes)
  val subItemMap = if (trackSubItems) mutableMapOf<String, SubItemAccumulator>() else null
  val subItemOrder = mutableListOf<String>()

  val groupName = if (depth == 1) group.name else requireNotNull(parentCtx).groupName
  val subGroupName = if (depth == 2) group.name else null

  fun pushStartOrEnd(block: TimeBlockV2, origin: StepOrigin) {
    val bt = resolveBlockType(block.typeId, options.blockTypes)
    val stepIdx = steps.size
    steps.add(
      buildStep(
        index = stepIdx,
        block = block,
        blockType = bt,
        options = options,
        origin = origin,
        groupName = groupName,
        subGroupName = subGroupName,
        setIndex = null,
        totalSets = null,
        outerSetIndex = parentCtx?.outerSetIndex,
        outerTotalSets = parentCtx?.outerTotalSets,
        stepUnitIndex = null,
        totalStepUnits = null,
        outerStepUnitIndex = parentCtx?.outerStepUnitIndex,
        outerTotalStepUnits = parentCtx?.outerTotalStepUnits,
        zone = zone,
        roundIndex = roundIndex,
        totalRounds = totalRounds,
        activityItemId = group.id,
        queueSectionIndex = queueSectionIndex,
        queueSubItemIndex = parentCtx?.subItemIndex,
      ),
    )
    parentCtx?.subItemAcc?.stepIndices?.add(stepIdx)
  }

  if (!skipStartEnd && group.startBlock != null) {
    pushStartOrEnd(group.startBlock, StepOrigin.GROUP_START)
  }

  for (setIndex in 1..group.sets) {
    var unitCounter = 0
    var lastUnitIndex: Int? = null

    group.items.forEachIndexed { childIdx, child ->
      val isLastChild = childIdx == group.items.lastIndex
      if (dropLastOnFinalSet && setIndex == group.sets && isLastChild) {
        return@forEachIndexed
      }

      when (child) {
        is TimeBlockV2 -> {
          val bt = resolveBlockType(child.typeId, options.blockTypes)
          val named = isNamedBlock(child)
          val isActivityUnit = bt.role != BlockRole.REST || named
          if (isActivityUnit) {
            unitCounter += 1
            lastUnitIndex = unitCounter
          }
          val currentUnit = lastUnitIndex

          var subItemAcc: SubItemAccumulator? = null
          var subItemIdx: Int? = parentCtx?.subItemIndex
          if (subItemMap != null && isActivityUnit) {
            val key = "s${setIndex}_c${childIdx}_${child.id}"
            val label = getBlockDisplayName(child, options.resolveName).ifEmpty { child.name }
            val validReps =
              if (supportsRepsBlockType(child.typeId) && (child.targetReps ?: 0) >= 1) {
                child.targetReps
              } else {
                null
              }
            subItemAcc = SubItemAccumulator(
              key = key,
              name = label,
              colorKey = bt.colorKey,
              durationSeconds = getEffectiveBlockDurationSeconds(child),
              isSubGroup = false,
              isEstimated = isManualBlock(child),
              targetReps = validReps,
            )
            subItemMap[key] = subItemAcc
            subItemIdx = subItemOrder.size
            subItemOrder.add(key)
          }

          val stepIdx = steps.size
          steps.add(
            buildStep(
              index = stepIdx,
              block = child,
              blockType = bt,
              options = options,
              origin = StepOrigin.GROUP_STEP,
              groupName = groupName,
              subGroupName = subGroupName,
              setIndex = setIndex,
              totalSets = group.sets,
              outerSetIndex = parentCtx?.outerSetIndex,
              outerTotalSets = parentCtx?.outerTotalSets,
              stepUnitIndex = currentUnit,
              totalStepUnits = if (totalStepUnits > 0) totalStepUnits else null,
              outerStepUnitIndex = parentCtx?.outerStepUnitIndex,
              outerTotalStepUnits = parentCtx?.outerTotalStepUnits,
              zone = zone,
              roundIndex = roundIndex,
              totalRounds = totalRounds,
              activityItemId = if (named) child.id else group.id,
              queueSectionIndex = queueSectionIndex,
              queueSubItemIndex = subItemIdx,
            ),
          )
          subItemAcc?.stepIndices?.add(stepIdx)
          parentCtx?.subItemAcc?.stepIndices?.add(stepIdx)
        }

        is WorkoutGroup -> {
          unitCounter += 1
          lastUnitIndex = unitCounter

          var subItemAcc: SubItemAccumulator? = null
          var subItemIdx = 0
          if (subItemMap != null) {
            val key = "s${setIndex}_c${childIdx}_${child.id}"
            val firstChildBlock = child.items.firstOrNull() as? TimeBlockV2
            val firstChildBt = firstChildBlock?.let {
              resolveBlockType(it.typeId, options.blockTypes)
            }
            subItemAcc = SubItemAccumulator(
              key = key,
              name = child.name,
              colorKey = firstChildBt?.colorKey ?: SemanticColorKey.MINT_TEAL,
              durationSeconds = computeGroupDurationSeconds(child, evalOpts, depth = 2),
              isSubGroup = true,
              sets = child.sets,
              isEstimated = hasEstimatedGroupDuration(child, evalOpts, depth = 2),
            )
            subItemMap[key] = subItemAcc
            subItemIdx = subItemOrder.size
            subItemOrder.add(key)
          }

          expandGroupInto(
            steps = steps,
            group = child,
            options = options,
            depth = 2,
            zone = zone,
            roundIndex = roundIndex,
            totalRounds = totalRounds,
            queueSectionIndex = queueSectionIndex,
            parentCtx = ParentContext(
              groupName = group.name,
              outerSetIndex = setIndex,
              outerTotalSets = group.sets,
              outerStepUnitIndex = unitCounter,
              outerTotalStepUnits = totalStepUnits,
              subItemIndex = subItemIdx,
              subItemAcc = subItemAcc,
            ),
          )
        }
      }
    }
  }

  if (!skipStartEnd && group.endBlock != null) {
    pushStartOrEnd(group.endBlock, StepOrigin.GROUP_END)
  }

  if (subItemMap == null) return null
  return subItemOrder
    .mapNotNull { subItemMap[it] }
    .filter { it.stepIndices.isNotEmpty() }
    .map { acc ->
      QueueSubItem(
        key = acc.key,
        name = acc.name,
        firstStepIndex = acc.stepIndices.first(),
        lastStepIndex = acc.stepIndices.last(),
        colorKey = acc.colorKey,
        durationSeconds = acc.durationSeconds,
        stepIndices = acc.stepIndices.toList(),
        isSubGroup = acc.isSubGroup,
        sets = acc.sets,
        isEstimated = acc.isEstimated,
        targetReps = acc.targetReps,
      )
    }
}

private fun expandZoneEntries(
  steps: MutableList<IntervalStepV2>,
  entries: List<RoutineEntry>,
  options: ExpanderOptions,
  zone: RoutineZone?,
  roundIndex: Int?,
  totalRounds: Int?,
): List<QueueSectionItem> {
  val evalOpts = options.toTreeEvalOptions()
  val sectionItems = mutableListOf<QueueSectionItem>()

  entries.forEachIndexed { itemIndex, entry ->
    val firstStepIndex = steps.size
    val queueSectionIndex = sectionItems.size

    when (entry) {
      is TimeBlockV2 -> {
        val bt = resolveBlockType(entry.typeId, options.blockTypes)
        val stepIdx = steps.size
        steps.add(
          buildStep(
            index = stepIdx,
            block = entry,
            blockType = bt,
            options = options,
            origin = StepOrigin.STANDALONE_BLOCK,
            groupName = "",
            subGroupName = null,
            setIndex = null,
            totalSets = null,
            outerSetIndex = null,
            outerTotalSets = null,
            stepUnitIndex = null,
            totalStepUnits = null,
            outerStepUnitIndex = null,
            outerTotalStepUnits = null,
            zone = zone,
            roundIndex = roundIndex,
            totalRounds = totalRounds,
            activityItemId = entry.id,
            queueSectionIndex = queueSectionIndex,
            queueSubItemIndex = null,
          ),
        )
        val validReps =
          if (supportsRepsBlockType(entry.typeId) && (entry.targetReps ?: 0) >= 1) {
            entry.targetReps
          } else {
            null
          }
        sectionItems.add(
          QueueSectionItem(
            zone = zone,
            roundIndex = roundIndex,
            itemIndex = itemIndex,
            firstStepIndex = firstStepIndex,
            lastStepIndex = steps.lastIndex,
            name = getBlockDisplayName(entry, options.resolveName),
            isGroup = false,
            colorKey = bt.colorKey,
            durationSeconds = getEffectiveBlockDurationSeconds(entry),
            stepCount = 1,
            isExpandable = false,
            subItems = emptyList(),
            isEstimated = isManualBlock(entry),
            targetReps = validReps,
          ),
        )
      }

      is WorkoutGroup -> {
        val subItems = expandGroupInto(
          steps = steps,
          group = entry,
          options = options,
          depth = 1,
          zone = zone,
          roundIndex = roundIndex,
          totalRounds = totalRounds,
          queueSectionIndex = queueSectionIndex,
        ).orEmpty()
        val firstBlock = entry.items.filterIsInstance<TimeBlockV2>().firstOrNull()
        val colorKey = firstBlock
          ?.let { resolveBlockType(it.typeId, options.blockTypes).colorKey }
          ?: SemanticColorKey.MINT_TEAL
        val stepCount = steps.size - firstStepIndex
        val durationSeconds = computeGroupDurationSeconds(entry, evalOpts, depth = 1)

        sectionItems.add(
          QueueSectionItem(
            zone = zone,
            roundIndex = roundIndex,
            itemIndex = itemIndex,
            firstStepIndex = firstStepIndex,
            lastStepIndex = steps.lastIndex,
            name = entry.name,
            isGroup = true,
            colorKey = colorKey,
            durationSeconds = durationSeconds,
            sets = entry.sets,
            stepCount = stepCount,
            isExpandable = subItems.isNotEmpty(),
            subItems = subItems,
            isEstimated = hasEstimatedGroupDuration(entry, evalOpts, depth = 1),
          ),
        )
      }
    }
  }

  return sectionItems
}

private fun finalizeExpanded(
  id: String,
  title: String,
  hasQueue: Boolean,
  hasMainZone: Boolean,
  totalRounds: Int,
  queue: List<QueueZoneSection>,
  steps: List<IntervalStepV2>,
): ExpandedWorkoutV2 {
  val totalDurationSeconds = steps.sumOf { it.durationSeconds }
  val hasEstimatedDuration = steps.any { it.manualAdvance }
  return ExpandedWorkoutV2(
    id = id,
    title = title,
    hasQueue = hasQueue,
    hasMainZone = hasMainZone,
    hasEstimatedDuration = hasEstimatedDuration,
    totalRounds = totalRounds,
    queue = queue,
    steps = steps,
    totalDurationSeconds = totalDurationSeconds,
    totalDurationMs = totalDurationSeconds * 1000L,
  )
}

/** Expands a standalone LibraryItem (TimeBlockV2 or WorkoutGroup) into a flat timeline + optional queue. */
fun expandLibraryItem(
  item: LibraryItem,
  options: ExpanderOptions = ExpanderOptions(),
): ExpandedWorkoutV2 {
  val estimated = computeLibraryItemExpandedStepCount(item, options.toTreeEvalOptions())
  require(estimated <= MAX_EXPANDED_STEPS) {
    "Workout exceeds maximum allowed expanded steps ($estimated > $MAX_EXPANDED_STEPS)"
  }

  val steps = mutableListOf<IntervalStepV2>()
  val items = expandZoneEntries(steps, listOf(item), options, zone = null, roundIndex = null, totalRounds = null)
  val queue = listOf(QueueZoneSection(zone = null, roundIndex = null, items = items))
  val title = when (item) {
    is TimeBlockV2 -> getBlockDisplayName(item, options.resolveName)
    is WorkoutGroup -> item.name
  }
  val hasQueue = item is WorkoutGroup && items.firstOrNull()?.isExpandable == true && steps.size > 1

  return finalizeExpanded(
    id = item.id,
    title = title,
    hasQueue = hasQueue,
    hasMainZone = false,
    totalRounds = 1,
    queue = queue,
    steps = steps,
  )
}

/** Expands a 3-zone Routine (START once, MAIN × rounds, END once) into a flat timeline + precomputed queue. */
fun expandRoutine(
  routine: Routine,
  options: ExpanderOptions = ExpanderOptions(),
): ExpandedWorkoutV2 {
  val estimated = computeRoutineExpandedStepCount(routine, options.toTreeEvalOptions())
  require(estimated <= MAX_EXPANDED_STEPS) {
    "Routine exceeds maximum allowed expanded steps ($estimated > $MAX_EXPANDED_STEPS)"
  }

  val steps = mutableListOf<IntervalStepV2>()
  val queue = mutableListOf<QueueZoneSection>()

  if (routine.startItems.isNotEmpty()) {
    val startSectionItems = expandZoneEntries(
      steps = steps,
      entries = routine.startItems,
      options = options,
      zone = RoutineZone.START,
      roundIndex = null,
      totalRounds = null,
    )
    queue.add(QueueZoneSection(zone = RoutineZone.START, roundIndex = null, items = startSectionItems))
  }

  if (routine.mainItems.isNotEmpty()) {
    for (roundIndex in 1..routine.rounds) {
      val mainSectionItems = expandZoneEntries(
        steps = steps,
        entries = routine.mainItems,
        options = options,
        zone = RoutineZone.MAIN,
        roundIndex = roundIndex,
        totalRounds = routine.rounds,
      )
      queue.add(QueueZoneSection(zone = RoutineZone.MAIN, roundIndex = roundIndex, items = mainSectionItems))
    }
  }

  if (routine.endItems.isNotEmpty()) {
    val endSectionItems = expandZoneEntries(
      steps = steps,
      entries = routine.endItems,
      options = options,
      zone = RoutineZone.END,
      roundIndex = null,
      totalRounds = null,
    )
    queue.add(QueueZoneSection(zone = RoutineZone.END, roundIndex = null, items = endSectionItems))
  }

  return finalizeExpanded(
    id = routine.id,
    title = routine.name,
    hasQueue = true,
    hasMainZone = routine.mainItems.isNotEmpty(),
    totalRounds = if (routine.mainItems.isNotEmpty()) routine.rounds else 1,
    queue = queue,
    steps = steps,
  )
}

/** Computes Workout Complete summary counters per `spec/rules.v2.md`. */
fun computeWorkoutSummaryCounts(workout: ExpandedWorkoutV2): WorkoutSummaryCounts {
  val distinctElements = workout.steps.mapTo(mutableSetOf()) { it.activityItemId }.size
  val workSets = workout.steps.count { it.role == BlockRole.WORK && it.origin == StepOrigin.GROUP_STEP }
  return WorkoutSummaryCounts(distinctElements = distinctElements, workSets = workSets)
}
