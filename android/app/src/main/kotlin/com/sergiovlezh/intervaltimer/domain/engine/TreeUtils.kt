package com.sergiovlezh.intervaltimer.domain.engine

import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPES
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.BlockRole
import com.sergiovlezh.intervaltimer.domain.model.BlockTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_COMPOUND_ICON
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_ICON
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_ROUTINE_ICON
import com.sergiovlezh.intervaltimer.domain.model.ESTIMATED_SECONDS_PER_REP
import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.MAX_EXPANDED_STEPS
import com.sergiovlezh.intervaltimer.domain.model.Routine
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup

data class TreeEvalOptions(
  val skipFinalRestOnLastSet: Boolean = true,
  val skipNestedPrepAndCooldown: Boolean = true,
  val blockTypes: List<BlockTypeDefinition> = emptyList(),
)

fun getBuiltInForRole(role: BlockRole): BlockTypeDefinition = when (role) {
  BlockRole.WORK -> BUILTIN_BLOCK_TYPES[0]
  BlockRole.REST -> BUILTIN_BLOCK_TYPES[1]
  BlockRole.TRANSITION -> BUILTIN_BLOCK_TYPES[4]
}

/**
 * Resolves a blockTypeId against the 5 built-ins plus legacy custom block types.
 * Unknown/orphaned IDs fall back deterministically via role prefix (`bt:<role>:`),
 * defaulting to `builtin:transition`.
 */
fun resolveBlockType(
  typeId: String,
  allBlockTypes: List<BlockTypeDefinition> = emptyList(),
): BlockTypeDefinition {
  BUILTIN_BLOCK_TYPES.firstOrNull { it.id == typeId }?.let { return it }
  allBlockTypes.firstOrNull { it.id == typeId }?.let { return it }
  return when {
    typeId.startsWith("bt:work:") -> BUILTIN_BLOCK_TYPES[0]
    typeId.startsWith("bt:rest:") -> BUILTIN_BLOCK_TYPES[1]
    typeId.startsWith("bt:transition:") -> BUILTIN_BLOCK_TYPES[4]
    else -> BUILTIN_BLOCK_TYPES[4]
  }
}

/** A group is compound when flagged explicitly or when it already nests subgroups. */
fun isCompoundGroup(group: WorkoutGroup): Boolean =
  group.isCompound == true || group.items.any { it is WorkoutGroup }

/** Resolves a group's effective icon key, falling back to natural structural defaults. */
fun resolveGroupIconName(group: WorkoutGroup): String =
  group.iconName ?: if (isCompoundGroup(group)) DEFAULT_COMPOUND_ICON else DEFAULT_GROUP_ICON

/** Resolves a routine's effective icon key, falling back to layers. */
fun resolveRoutineIconName(routine: Routine): String =
  routine.iconName ?: DEFAULT_ROUTINE_ICON

/** Repetitions and manual advance apply to Work and General blocks. */
fun supportsRepsBlockType(typeId: String): Boolean =
  typeId == BUILTIN_BLOCK_TYPE_WORK || typeId == BUILTIN_BLOCK_TYPE_TRANSITION

fun isManualBlock(block: TimeBlockV2): Boolean =
  block.manualAdvance == true &&
    (block.targetReps ?: 0) >= 1 &&
    supportsRepsBlockType(block.typeId)

/** Timed duration, or estimated `targetReps * 6s` for manual-advance blocks. */
fun getEffectiveBlockDurationSeconds(block: TimeBlockV2): Int =
  if (isManualBlock(block)) block.targetReps!! * ESTIMATED_SECONDS_PER_REP else block.durationSeconds

fun isNamedBlock(block: TimeBlockV2): Boolean =
  block.name.trim().isNotEmpty() || !block.defaultNameKey.isNullOrBlank()

/**
 * Single shared predicate used by both analytical duration calculation and timeline expansion.
 * Explicitly named REST blocks and single-item groups are never silently skipped.
 */
fun shouldSkipFinalTrailingRest(
  group: WorkoutGroup,
  skipFinalRestOnLastSet: Boolean,
  blockTypes: List<BlockTypeDefinition> = emptyList(),
): Boolean {
  if (!skipFinalRestOnLastSet) return false
  if (group.items.size <= 1) return false
  val lastChild = group.items.lastOrNull() as? TimeBlockV2 ?: return false
  if (isNamedBlock(lastChild)) return false
  return resolveBlockType(lastChild.typeId, blockTypes).role == BlockRole.REST
}

fun countGroupActivityStepUnits(
  group: WorkoutGroup,
  blockTypes: List<BlockTypeDefinition> = emptyList(),
): Int {
  var count = 0
  for (child in group.items) {
    when (child) {
      is WorkoutGroup -> count += 1
      is TimeBlockV2 -> {
        val bt = resolveBlockType(child.typeId, blockTypes)
        if (bt.role != BlockRole.REST || isNamedBlock(child)) {
          count += 1
        }
      }
    }
  }
  return count
}

/** Returns true when a WorkoutGroup should expose expandable sub-items in the Queue drawer. */
fun isExpandableGroup(
  group: WorkoutGroup,
  blockTypes: List<BlockTypeDefinition> = emptyList(),
): Boolean {
  if (group.items.any { it is WorkoutGroup }) return true
  return countGroupActivityStepUnits(group, blockTypes) > 1
}

fun computeGroupDurationSeconds(
  group: WorkoutGroup,
  options: TreeEvalOptions = TreeEvalOptions(),
  depth: Int = 1,
): Int {
  val skipStartEnd = depth == 2 && options.skipNestedPrepAndCooldown
  var total = 0
  if (!skipStartEnd && group.startBlock != null) {
    total += getEffectiveBlockDurationSeconds(group.startBlock)
  }

  val dropLastOnFinalSet = shouldSkipFinalTrailingRest(
    group = group,
    skipFinalRestOnLastSet = options.skipFinalRestOnLastSet,
    blockTypes = options.blockTypes,
  )
  var singleSetDuration = 0
  var lastChildDuration = 0

  group.items.forEachIndexed { idx, child ->
    val dur = when (child) {
      is TimeBlockV2 -> getEffectiveBlockDurationSeconds(child)
      is WorkoutGroup -> computeGroupDurationSeconds(child, options, depth = 2)
    }
    singleSetDuration += dur
    if (idx == group.items.lastIndex) {
      lastChildDuration = dur
    }
  }

  total += singleSetDuration * group.sets
  if (dropLastOnFinalSet && group.sets >= 1) {
    total -= lastChildDuration
  }

  if (!skipStartEnd && group.endBlock != null) {
    total += getEffectiveBlockDurationSeconds(group.endBlock)
  }
  return total
}

fun computeLibraryItemDurationSeconds(
  item: LibraryItem,
  options: TreeEvalOptions = TreeEvalOptions(),
): Int = when (item) {
  is TimeBlockV2 -> getEffectiveBlockDurationSeconds(item)
  is WorkoutGroup -> computeGroupDurationSeconds(item, options, depth = 1)
}

fun hasEstimatedGroupDuration(
  group: WorkoutGroup,
  options: TreeEvalOptions = TreeEvalOptions(),
  depth: Int = 1,
): Boolean {
  val skipStartEnd = depth == 2 && options.skipNestedPrepAndCooldown
  if (!skipStartEnd && group.startBlock != null && isManualBlock(group.startBlock)) return true
  if (!skipStartEnd && group.endBlock != null && isManualBlock(group.endBlock)) return true

  val dropLastOnFinalSet = shouldSkipFinalTrailingRest(
    group = group,
    skipFinalRestOnLastSet = options.skipFinalRestOnLastSet,
    blockTypes = options.blockTypes,
  )
  group.items.forEachIndexed { idx, child ->
    val isLast = idx == group.items.lastIndex
    if (dropLastOnFinalSet && group.sets == 1 && isLast) return@forEachIndexed
    when (child) {
      is TimeBlockV2 -> if (isManualBlock(child)) return true
      is WorkoutGroup -> if (hasEstimatedGroupDuration(child, options, depth = 2)) return true
    }
  }
  return false
}

fun hasEstimatedLibraryItemDuration(
  item: LibraryItem,
  options: TreeEvalOptions = TreeEvalOptions(),
): Boolean = when (item) {
  is TimeBlockV2 -> isManualBlock(item)
  is WorkoutGroup -> hasEstimatedGroupDuration(item, options, depth = 1)
}

fun hasEstimatedRoutineDuration(
  routine: Routine,
  options: TreeEvalOptions = TreeEvalOptions(),
): Boolean =
  (routine.startItems + routine.mainItems + routine.endItems).any {
    hasEstimatedLibraryItemDuration(it, options)
  }

fun computeRoutineDurationSeconds(
  routine: Routine,
  options: TreeEvalOptions = TreeEvalOptions(),
): Int {
  val startSec = routine.startItems.sumOf { computeLibraryItemDurationSeconds(it, options) }
  val mainPerRoundSec = routine.mainItems.sumOf { computeLibraryItemDurationSeconds(it, options) }
  val endSec = routine.endItems.sumOf { computeLibraryItemDurationSeconds(it, options) }
  return startSec + mainPerRoundSec * routine.rounds + endSec
}

fun computeGroupExpandedStepCount(
  group: WorkoutGroup,
  options: TreeEvalOptions = TreeEvalOptions(),
  depth: Int = 1,
): Int {
  val skipStartEnd = depth == 2 && options.skipNestedPrepAndCooldown
  var total = 0
  if (!skipStartEnd && group.startBlock != null) total += 1

  val dropLastOnFinalSet = shouldSkipFinalTrailingRest(
    group = group,
    skipFinalRestOnLastSet = options.skipFinalRestOnLastSet,
    blockTypes = options.blockTypes,
  )
  var singleSetSteps = 0
  for (child in group.items) {
    singleSetSteps += when (child) {
      is TimeBlockV2 -> 1
      is WorkoutGroup -> computeGroupExpandedStepCount(child, options, depth = 2)
    }
  }

  total += singleSetSteps * group.sets
  if (dropLastOnFinalSet && group.sets >= 1) {
    total -= 1
  }

  if (!skipStartEnd && group.endBlock != null) total += 1
  return total
}

fun computeLibraryItemExpandedStepCount(
  item: LibraryItem,
  options: TreeEvalOptions = TreeEvalOptions(),
): Int = when (item) {
  is TimeBlockV2 -> 1
  is WorkoutGroup -> computeGroupExpandedStepCount(item, options, depth = 1)
}

fun computeRoutineExpandedStepCount(
  routine: Routine,
  options: TreeEvalOptions = TreeEvalOptions(),
): Int {
  val startSteps = routine.startItems.sumOf { computeLibraryItemExpandedStepCount(it, options) }
  val mainPerRound = routine.mainItems.sumOf { computeLibraryItemExpandedStepCount(it, options) }
  val endSteps = routine.endItems.sumOf { computeLibraryItemExpandedStepCount(it, options) }
  return startSteps + mainPerRound * routine.rounds + endSteps
}

/** Deep-clones a TimeBlockV2 or WorkoutGroup tree assigning new IDs to every node. */
fun cloneTreeWithFreshIds(node: LibraryItem, genId: () -> String): LibraryItem = when (node) {
  is TimeBlockV2 -> node.copy(id = genId())
  is WorkoutGroup -> node.copy(
    id = genId(),
    pinnedToQuickAccess = false,
    startBlock = node.startBlock?.copy(id = genId()),
    endBlock = node.endBlock?.copy(id = genId()),
    items = node.items.map { cloneTreeWithFreshIds(it, genId) },
  )
}

fun cloneRoutineWithFreshIds(routine: Routine, genId: () -> String): Routine =
  routine.copy(
    id = genId(),
    startItems = routine.startItems.map { cloneTreeWithFreshIds(it, genId) },
    mainItems = routine.mainItems.map { cloneTreeWithFreshIds(it, genId) },
    endItems = routine.endItems.map { cloneTreeWithFreshIds(it, genId) },
  )

enum class GroupValidationError {
  EMPTY_NAME,
  EMPTY_ITEMS,
  DEPTH_EXCEEDED,
  INVALID_CHILD,
}

fun validateWorkoutGroup(group: WorkoutGroup, depth: Int = 1): GroupValidationError? {
  if (group.name.trim().isEmpty()) return GroupValidationError.EMPTY_NAME
  if (group.items.isEmpty()) return GroupValidationError.EMPTY_ITEMS
  for (child in group.items) {
    if (child is WorkoutGroup) {
      if (depth >= 2) return GroupValidationError.DEPTH_EXCEEDED
      if (validateWorkoutGroup(child, depth = 2) != null) {
        return GroupValidationError.INVALID_CHILD
      }
    }
  }
  return null
}

enum class RoutineValidationError {
  EMPTY_NAME,
  EMPTY_ROUTINE,
  INVALID_ROUNDS,
  INVALID_ENTRY,
  MAX_STEPS_EXCEEDED,
}

fun validateRoutine(
  routine: Routine,
  options: TreeEvalOptions = TreeEvalOptions(),
): RoutineValidationError? {
  if (routine.name.trim().isEmpty()) return RoutineValidationError.EMPTY_NAME
  val totalEntries = routine.startItems.size + routine.mainItems.size + routine.endItems.size
  if (totalEntries == 0) return RoutineValidationError.EMPTY_ROUTINE
  if (routine.mainItems.isEmpty() && routine.rounds != 1) {
    return RoutineValidationError.INVALID_ROUNDS
  }

  for (entry in routine.startItems + routine.mainItems + routine.endItems) {
    when (entry) {
      is TimeBlockV2 -> if (!isNamedBlock(entry)) return RoutineValidationError.INVALID_ENTRY
      is WorkoutGroup -> if (validateWorkoutGroup(entry, depth = 1) != null) {
        return RoutineValidationError.INVALID_ENTRY
      }
    }
  }

  if (computeRoutineExpandedStepCount(routine, options) > MAX_EXPANDED_STEPS) {
    return RoutineValidationError.MAX_STEPS_EXCEEDED
  }
  return null
}
