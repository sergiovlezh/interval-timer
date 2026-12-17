package com.sergiovlezh.intervaltimer.data

import com.sergiovlezh.intervaltimer.data.local.db.ITEM_KIND_BLOCK
import com.sergiovlezh.intervaltimer.data.local.db.ITEM_KIND_EXERCISE
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupEntity
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupItemEntity
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupWithItems
import com.sergiovlezh.intervaltimer.data.local.db.toDomain
import com.sergiovlezh.intervaltimer.data.local.db.toEntity
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import org.junit.Assert.assertEquals
import org.junit.Test

class EntityMappersTest {

  @Test
  fun savedTimerRoundTripPreservesAllFields() {
    val timer = ExerciseTimer(
      id = "t-plank",
      name = "Plank Hold",
      sets = 4,
      workSeconds = 45,
      restSeconds = 15,
      prepSeconds = 5,
      coolDownSeconds = 20,
      pinnedToQuickAccess = true,
    )

    val entity = timer.toEntity(sortOrder = 2, createdAtEpochMs = 12345L)
    assertEquals(2, entity.sortOrder)
    assertEquals(12345L, entity.createdAtEpochMs)
    assertEquals(timer, entity.toDomain())
  }

  @Test
  fun routineGroupWithOutOfOrderItemsSortsByPositionAndPreservesMixedKinds() {
    val groupEntity = RoutineGroupEntity(
      id = "g-1",
      name = "Full Body A",
      rounds = 2,
      pinnedToQuickAccess = true,
      sortOrder = 0,
      createdAtEpochMs = 999L,
    )
    // Intentionally out of order: position 2, position 0, position 1
    val itemEntities = listOf(
      RoutineGroupItemEntity(
        id = "b-2",
        groupId = "g-1",
        position = 2,
        kind = ITEM_KIND_BLOCK,
        name = "Hydration",
        durationSeconds = 90,
      ),
      RoutineGroupItemEntity(
        id = "b-0",
        groupId = "g-1",
        position = 0,
        kind = ITEM_KIND_BLOCK,
        name = "Warm-up",
        durationSeconds = 180,
      ),
      RoutineGroupItemEntity(
        id = "e-1",
        groupId = "g-1",
        position = 1,
        kind = ITEM_KIND_EXERCISE,
        name = "Squat",
        sets = 3,
        workSeconds = 60,
        restSeconds = 60,
        prepSeconds = 5,
        coolDownSeconds = 10,
      ),
    )

    val domain = RoutineGroupWithItems(groupEntity, itemEntities).toDomain()
    val expected = RoutineGroup(
      id = "g-1",
      name = "Full Body A",
      rounds = 2,
      pinnedToQuickAccess = true,
      items = listOf(
        TimeBlock(id = "b-0", name = "Warm-up", durationSeconds = 180),
        ExerciseTimer(
          id = "e-1",
          name = "Squat",
          sets = 3,
          workSeconds = 60,
          restSeconds = 60,
          prepSeconds = 5,
          coolDownSeconds = 10,
        ),
        TimeBlock(id = "b-2", name = "Hydration", durationSeconds = 90),
      ),
    )
    assertEquals(expected, domain)

    val remappedItems = domain.items.mapIndexed { idx, item -> item.toEntity(domain.id, idx) }
    assertEquals(listOf(0, 1, 2), remappedItems.map { it.position })
  }
}
