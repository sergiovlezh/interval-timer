package com.sergiovlezh.intervaltimer.data.local.db

import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.RoutineItem
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock

fun SavedTimerEntity.toDomain(): ExerciseTimer =
  ExerciseTimer(
    id = id,
    name = name,
    sets = sets,
    workSeconds = workSeconds,
    restSeconds = restSeconds,
    prepSeconds = prepSeconds,
    coolDownSeconds = coolDownSeconds,
    pinnedToQuickAccess = pinnedToQuickAccess,
  )

fun ExerciseTimer.toEntity(
  sortOrder: Int = 0,
  createdAtEpochMs: Long = System.currentTimeMillis(),
): SavedTimerEntity =
  SavedTimerEntity(
    id = id,
    name = name,
    sets = sets,
    workSeconds = workSeconds,
    restSeconds = restSeconds,
    prepSeconds = prepSeconds,
    coolDownSeconds = coolDownSeconds,
    pinnedToQuickAccess = pinnedToQuickAccess,
    sortOrder = sortOrder,
    createdAtEpochMs = createdAtEpochMs,
  )

fun RoutineGroupItemEntity.toDomain(): RoutineItem =
  when (kind) {
    ITEM_KIND_EXERCISE -> ExerciseTimer(
      id = id,
      name = name,
      sets = requireNotNull(sets) { "Missing sets for exercise item $id" },
      workSeconds = requireNotNull(workSeconds) { "Missing workSeconds for exercise item $id" },
      restSeconds = restSeconds ?: 0,
      prepSeconds = prepSeconds ?: 0,
      coolDownSeconds = coolDownSeconds ?: 0,
    )
    ITEM_KIND_BLOCK -> TimeBlock(
      id = id,
      name = name,
      durationSeconds = requireNotNull(durationSeconds) { "Missing durationSeconds for block item $id" },
      iconName = iconName.ifBlank { TimeBlock.DEFAULT_BLOCK_ICON },
    )
    else -> error("Unknown routine item kind '$kind' for item $id")
  }

fun RoutineItem.toEntity(
  groupId: String,
  position: Int,
): RoutineGroupItemEntity =
  when (this) {
    is ExerciseTimer -> RoutineGroupItemEntity(
      id = id,
      groupId = groupId,
      position = position,
      kind = ITEM_KIND_EXERCISE,
      name = name,
      sets = sets,
      workSeconds = workSeconds,
      restSeconds = restSeconds,
      prepSeconds = prepSeconds,
      coolDownSeconds = coolDownSeconds,
    )
    is TimeBlock -> RoutineGroupItemEntity(
      id = id,
      groupId = groupId,
      position = position,
      kind = ITEM_KIND_BLOCK,
      name = name,
      durationSeconds = durationSeconds,
      iconName = iconName,
    )
  }

fun RoutineGroupWithItems.toDomain(): RoutineGroup =
  RoutineGroup(
    id = group.id,
    name = group.name,
    rounds = group.rounds,
    pinnedToQuickAccess = group.pinnedToQuickAccess,
    items = items.sortedBy { it.position }.map { it.toDomain() },
  )

fun RoutineGroup.toEntity(
  sortOrder: Int = 0,
  createdAtEpochMs: Long = System.currentTimeMillis(),
): RoutineGroupEntity =
  RoutineGroupEntity(
    id = id,
    name = name,
    rounds = rounds,
    pinnedToQuickAccess = pinnedToQuickAccess,
    sortOrder = sortOrder,
    createdAtEpochMs = createdAtEpochMs,
  )
