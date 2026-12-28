package com.sergiovlezh.intervaltimer.domain.engine

import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_COOLDOWN
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_PREP
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_REST
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_BLOCK_ICON
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_TYPE_EXERCISE
import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.MAX_QUICK_ACCESS_TIMERS
import com.sergiovlezh.intervaltimer.domain.model.MAX_TARGET_REPS
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup

data class QuickBuilderValues(
  val sets: Int = 3,
  val prepSeconds: Int = 5,
  val workSeconds: Int = 60,
  val restSeconds: Int = 60,
  val coolDownSeconds: Int = 0,
  val workTargetReps: Int? = null,
  val workManualAdvance: Boolean = false,
)

/**
 * Returns true iff a WorkoutGroup maps cleanly to the flat 5-field Quick Builder
 * (optional unnamed PREP, 1 unnamed WORK block, optional unnamed REST block,
 * optional unnamed COOL_DOWN, no nested groups, not compound).
 */
fun isQuickBuilderCompatible(group: WorkoutGroup): Boolean {
  if (group.isCompound == true) return false
  if (group.items.size !in 1..2) return false
  for (child in group.items) {
    if (child !is TimeBlockV2) return false
    if (isNamedBlock(child)) return false
  }

  val first = group.items[0] as TimeBlockV2
  val second = group.items.getOrNull(1) as? TimeBlockV2
  if (first.typeId != BUILTIN_BLOCK_TYPE_WORK) return false
  if (second != null && second.typeId != BUILTIN_BLOCK_TYPE_REST) return false

  val start = group.startBlock
  if (start != null && (start.typeId != BUILTIN_BLOCK_TYPE_PREP || isNamedBlock(start))) {
    return false
  }

  val end = group.endBlock
  if (end != null && (end.typeId != BUILTIN_BLOCK_TYPE_COOLDOWN || isNamedBlock(end))) {
    return false
  }

  return true
}

/** Predicate for pinned compatible chips in Quick Access. */
fun isQuickAccessCompatible(item: LibraryItem): Boolean =
  item is WorkoutGroup && item.pinnedToQuickAccess && isQuickBuilderCompatible(item)

/** Counts compatible root groups currently pinned to Quick Access. */
fun countPinnedQuickAccess(library: List<LibraryItem>): Int =
  library.count { isQuickAccessCompatible(it) }

data class QuickAccessSelection(
  val visible: List<WorkoutGroup>,
  val totalCompatible: Int,
  val pinnedCount: Int,
  val hasMore: Boolean,
)

/**
 * Selects up to `limit` compatible 5-part exercises for the Timer tab Quick Access bar:
 * pinned items first (by lastUsedAt desc), then most-recent unpinned compatible items
 * (by lastUsedAt desc) to fill up to `limit`.
 */
fun selectQuickAccessTimers(
  library: List<LibraryItem>,
  limit: Int = MAX_QUICK_ACCESS_TIMERS,
): QuickAccessSelection {
  val indexed = library.mapIndexedNotNull { index, item ->
    if (item is WorkoutGroup && isQuickBuilderCompatible(item)) index to item else null
  }

  val byRecent = Comparator<Pair<Int, WorkoutGroup>> { a, b ->
    val timeCmp = (b.second.lastUsedAt ?: 0L).compareTo(a.second.lastUsedAt ?: 0L)
    if (timeCmp != 0) timeCmp else b.first.compareTo(a.first)
  }

  val pinned = indexed.filter { it.second.pinnedToQuickAccess }.sortedWith(byRecent)
  val recent = indexed.filter { !it.second.pinnedToQuickAccess }.sortedWith(byRecent)

  val takePinned = pinned.take(limit).map { it.second }
  val remaining = (limit - takePinned.size).coerceAtLeast(0)
  val takeRecent = recent.take(remaining).map { it.second }
  val visible = takePinned + takeRecent

  return QuickAccessSelection(
    visible = visible,
    totalCompatible = indexed.size,
    pinnedCount = pinned.size,
    hasMore = indexed.size > visible.size,
  )
}

/** Extracts 5-field Quick Builder values from a compatible WorkoutGroup. */
fun groupToQuickBuilderValues(group: WorkoutGroup): QuickBuilderValues {
  val workBlock = group.items.filterIsInstance<TimeBlockV2>()
    .firstOrNull { it.typeId == BUILTIN_BLOCK_TYPE_WORK }
  val restBlock = group.items.filterIsInstance<TimeBlockV2>()
    .firstOrNull { it.typeId == BUILTIN_BLOCK_TYPE_REST }
  val manual = workBlock?.manualAdvance == true && (workBlock.targetReps ?: 0) >= 1
  return QuickBuilderValues(
    sets = group.sets,
    prepSeconds = group.startBlock?.durationSeconds ?: 0,
    workSeconds = workBlock?.durationSeconds ?: 60,
    restSeconds = restBlock?.durationSeconds ?: 0,
    coolDownSeconds = group.endBlock?.durationSeconds ?: 0,
    workTargetReps = workBlock?.targetReps,
    workManualAdvance = manual,
  )
}

/**
 * Builds or patches a Quick Builder WorkoutGroup, preserving existing IDs, tagIds,
 * and pinnedToQuickAccess when updating an already-saved item.
 * Newly saved timers default to `pinnedToQuickAccess = false`.
 */
fun quickBuilderValuesToGroup(
  values: QuickBuilderValues,
  name: String,
  genId: () -> String,
  existing: WorkoutGroup? = null,
  defaultTagIds: List<String> = listOf(DEFAULT_GROUP_TYPE_EXERCISE),
  now: Long = System.currentTimeMillis(),
): WorkoutGroup {
  val existingWork = existing?.items?.filterIsInstance<TimeBlockV2>()
    ?.firstOrNull { it.typeId == BUILTIN_BLOCK_TYPE_WORK }
  val existingRest = existing?.items?.filterIsInstance<TimeBlockV2>()
    ?.firstOrNull { it.typeId == BUILTIN_BLOCK_TYPE_REST }

  val targetReps = values.workTargetReps?.takeIf { it >= 1 }?.coerceAtMost(MAX_TARGET_REPS)
  val manualAdvance = if (values.workManualAdvance && targetReps != null) true else null

  val items = buildList {
    add(
      TimeBlockV2(
        id = existingWork?.id ?: genId(),
        name = "",
        typeId = BUILTIN_BLOCK_TYPE_WORK,
        durationSeconds = values.workSeconds.coerceAtLeast(1),
        iconName = existingWork?.iconName ?: DEFAULT_BLOCK_ICON,
        targetReps = targetReps,
        manualAdvance = manualAdvance,
      ),
    )
    val restSec = values.restSeconds.coerceAtLeast(0)
    if (restSec > 0) {
      add(
        TimeBlockV2(
          id = existingRest?.id ?: genId(),
          name = "",
          typeId = BUILTIN_BLOCK_TYPE_REST,
          durationSeconds = restSec,
          iconName = existingRest?.iconName ?: DEFAULT_BLOCK_ICON,
        ),
      )
    }
  }

  val prepSec = values.prepSeconds.coerceAtLeast(0)
  val startBlock = if (prepSec > 0) {
    TimeBlockV2(
      id = existing?.startBlock?.id ?: genId(),
      name = "",
      typeId = BUILTIN_BLOCK_TYPE_PREP,
      durationSeconds = prepSec,
      iconName = existing?.startBlock?.iconName ?: DEFAULT_BLOCK_ICON,
    )
  } else {
    null
  }

  val coolSec = values.coolDownSeconds.coerceAtLeast(0)
  val endBlock = if (coolSec > 0) {
    TimeBlockV2(
      id = existing?.endBlock?.id ?: genId(),
      name = "",
      typeId = BUILTIN_BLOCK_TYPE_COOLDOWN,
      durationSeconds = coolSec,
      iconName = existing?.endBlock?.iconName ?: DEFAULT_BLOCK_ICON,
    )
  } else {
    null
  }

  return WorkoutGroup(
    id = existing?.id ?: genId(),
    name = name.trim(),
    tagIds = existing?.tagIds ?: defaultTagIds,
    sets = values.sets.coerceAtLeast(1),
    startBlock = startBlock,
    items = items,
    endBlock = endBlock,
    pinnedToQuickAccess = existing?.pinnedToQuickAccess ?: false,
    lastUsedAt = now,
  )
}
