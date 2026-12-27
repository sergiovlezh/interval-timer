package com.sergiovlezh.intervaltimer.data

import com.sergiovlezh.intervaltimer.data.local.db.ITEM_KIND_BLOCK
import com.sergiovlezh.intervaltimer.data.local.db.ITEM_KIND_EXERCISE
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupEntity
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupItemEntity
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupWithItems
import com.sergiovlezh.intervaltimer.data.local.db.SavedTimerEntity
import com.sergiovlezh.intervaltimer.data.repository.decodeAndSanitizeLibraryItem
import com.sergiovlezh.intervaltimer.data.repository.decodeAndSanitizeRoutine
import com.sergiovlezh.intervaltimer.data.repository.deleteGroupTypeAndCascade
import com.sergiovlezh.intervaltimer.data.repository.encodeLibraryItem
import com.sergiovlezh.intervaltimer.data.repository.encodeRoutine
import com.sergiovlezh.intervaltimer.data.repository.migrateV1ToV2
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_TYPES
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_TYPE_EXERCISE
import com.sergiovlezh.intervaltimer.domain.model.Routine
import com.sergiovlezh.intervaltimer.domain.model.SEED_BLOCK_HYDRATION_KEY
import com.sergiovlezh.intervaltimer.domain.model.SEED_BLOCK_TRANSITION_KEY
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V1ToV2MigratorTest {

  private var seq = 0
  private fun nextId(): String = "gen-${++seq}"

  @Test
  fun cleanInstallSeedsDefaultTagsAndLocalizedBlocks() {
    val snapshot = migrateV1ToV2(
      v1Timers = emptyList(),
      v1Groups = emptyList(),
      idGenerator = ::nextId,
      nowEpochMs = { 5_000L },
    )
    assertFalse(snapshot.migratedFromV1)
    assertEquals(4, snapshot.groupTypes.size)
    assertEquals(2, snapshot.library.size)
    assertTrue(snapshot.routines.isEmpty())

    val b1 = snapshot.library[0] as TimeBlockV2
    val b2 = snapshot.library[1] as TimeBlockV2
    assertEquals(SEED_BLOCK_HYDRATION_KEY, b1.defaultNameKey)
    assertEquals(BUILTIN_BLOCK_TYPE_TRANSITION, b1.typeId)
    assertEquals(90, b1.durationSeconds)
    assertEquals("water_drop", b1.iconName)
    assertEquals(SEED_BLOCK_TRANSITION_KEY, b2.defaultNameKey)
    assertEquals(BUILTIN_BLOCK_TYPE_TRANSITION, b2.typeId)
    assertEquals(60, b2.durationSeconds)
    assertEquals("fitness_center", b2.iconName)
  }

  @Test
  fun migratesV1TimersPinningFirst10AndGroupsToThreeZoneRoutines() {
    val v1Timers = (1..12).map { i ->
      SavedTimerEntity(
        id = "t-$i",
        name = "Timer $i",
        sets = 3,
        workSeconds = 45,
        restSeconds = 15,
        prepSeconds = if (i == 1) 5 else 0,
        coolDownSeconds = if (i == 1) 10 else 0,
        pinnedToQuickAccess = true,
        sortOrder = i,
        createdAtEpochMs = 1_000L + i,
      )
    }
    val v1Groups = listOf(
      RoutineGroupWithItems(
        group = RoutineGroupEntity(
          id = "g-1",
          name = "Leg Day",
          rounds = 2,
          pinnedToQuickAccess = true,
          sortOrder = 0,
          createdAtEpochMs = 2_000L,
        ),
        items = listOf(
          RoutineGroupItemEntity(
            id = "bi-1",
            groupId = "g-1",
            position = 0,
            kind = ITEM_KIND_BLOCK,
            name = "Water",
            durationSeconds = 60,
            iconName = "water_drop",
          ),
          RoutineGroupItemEntity(
            id = "ei-1",
            groupId = "g-1",
            position = 1,
            kind = ITEM_KIND_EXERCISE,
            name = "Squat",
            sets = 4,
            workSeconds = 40,
            restSeconds = 20,
          ),
        ),
      ),
    )

    val snapshot = migrateV1ToV2(v1Timers, v1Groups, ::nextId) { 9_999L }
    assertTrue(snapshot.migratedFromV1)
    assertEquals(12, snapshot.library.size)

    val groups = snapshot.library.map { it as WorkoutGroup }
    assertEquals(10, groups.count { it.pinnedToQuickAccess })
    assertTrue(groups.take(10).all { it.pinnedToQuickAccess })
    assertTrue(groups.drop(10).none { it.pinnedToQuickAccess })
    assertTrue(groups.all { it.tagIds == listOf(DEFAULT_GROUP_TYPE_EXERCISE) })

    val first = groups[0]
    assertEquals(5, first.startBlock?.durationSeconds)
    assertEquals(10, first.endBlock?.durationSeconds)
    assertEquals(2, first.items.size)

    assertEquals(1, snapshot.routines.size)
    val routine = snapshot.routines[0]
    assertEquals(2, routine.rounds)
    assertTrue(routine.startItems.isEmpty())
    assertTrue(routine.endItems.isEmpty())
    assertEquals(2, routine.mainItems.size)
    val migratedBlock = routine.mainItems[0] as TimeBlockV2
    assertEquals(BUILTIN_BLOCK_TYPE_TRANSITION, migratedBlock.typeId)
    assertEquals("water_drop", migratedBlock.iconName)
  }

  @Test
  fun legacySingleGroupTypeIdMigratesToTagIdsArrayAndEncodesRequiredNulls() {
    val legacyJson = """
      {
        "kind": "group",
        "id": "g-legacy",
        "name": "Warmup Flow",
        "groupTypeId": "gt-warmup",
        "sets": 2,
        "startBlock": null,
        "items": [
          { "kind": "block", "id": "b1", "name": "", "typeId": "builtin:work", "durationSeconds": 30, "iconName": "timer" }
        ],
        "endBlock": null,
        "pinnedToQuickAccess": false
      }
    """.trimIndent()
    val decoded = decodeAndSanitizeLibraryItem(legacyJson) as WorkoutGroup
    assertEquals(listOf("gt-warmup"), decoded.tagIds)

    val encoded = encodeLibraryItem(decoded)
    assertTrue(encoded.contains("\"startBlock\":null"))
    assertTrue(encoded.contains("\"endBlock\":null"))
    assertTrue(encoded.contains("\"tagIds\":[\"gt-warmup\"]"))
    assertFalse(encoded.contains("groupTypeId"))
  }

  @Test
  fun deletingTagRemovesOnlyThatIdFromGroupsAndRoutines() {
    val lib = listOf(
      WorkoutGroup(
        id = "g1",
        name = "Compound",
        tagIds = listOf("gt-exercise", "gt-superset"),
        sets = 2,
        items = listOf(
          WorkoutGroup(
            id = "sub1",
            name = "Sub",
            tagIds = listOf("gt-superset", "gt-warmup"),
            sets = 1,
            items = listOf(TimeBlockV2(id = "b1", name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 30)),
          ),
        ),
      ),
    )
    val routines = listOf(
      Routine(
        id = "r1",
        name = "Upper",
        rounds = 1,
        tagIds = listOf("gt-superset", "gt-exercise"),
        mainItems = lib,
      ),
    )

    val result = deleteGroupTypeAndCascade("gt-superset", DEFAULT_GROUP_TYPES, lib, routines)
    assertEquals(3, result.groupTypes.size)
    assertNull(result.groupTypes.firstOrNull { it.id == "gt-superset" })

    val updatedGroup = result.library[0] as WorkoutGroup
    assertEquals(listOf("gt-exercise"), updatedGroup.tagIds)
    val updatedSub = updatedGroup.items[0] as WorkoutGroup
    assertEquals(listOf("gt-warmup"), updatedSub.tagIds)

    val updatedRoutine = result.routines[0]
    assertEquals(listOf("gt-exercise"), updatedRoutine.tagIds)
    assertEquals(listOf("gt-exercise"), (updatedRoutine.mainItems[0] as WorkoutGroup).tagIds)
  }

  @Test
  fun deletingTagRemovesIdFromStandaloneSimpleBlocksToo() {
    val taggedBlock = TimeBlockV2(
      id = "blk-1",
      name = "Hydration",
      tagIds = listOf("gt-warmup", "gt-stretch"),
      durationSeconds = 60,
    )
    val result = deleteGroupTypeAndCascade("gt-warmup", DEFAULT_GROUP_TYPES, listOf(taggedBlock), emptyList())
    val updated = result.library[0] as TimeBlockV2
    assertEquals(listOf("gt-stretch"), updated.tagIds)
  }

  @Test
  fun groupAndRoutineIconsPersistBackwardCompatibly() {
    val compound = WorkoutGroup(
      id = "g-ico",
      name = "Upper",
      iconName = "layers",
      iconEmoji = "🔥",
      isCompound = true,
      sets = 1,
      items = listOf(
        WorkoutGroup(
          id = "sub-ico",
          name = "Push",
          iconName = "none",
          sets = 2,
          items = listOf(
            TimeBlockV2(id = "b-in", name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 30, iconName = "none"),
          ),
        ),
      ),
    )
    val encodedGroup = encodeLibraryItem(compound)
    val decodedGroup = decodeAndSanitizeLibraryItem(encodedGroup) as WorkoutGroup
    assertEquals("layers", decodedGroup.iconName)
    assertEquals("🔥", decodedGroup.iconEmoji)
    assertEquals("none", (decodedGroup.items[0] as WorkoutGroup).iconName)

    val routine = Routine(
      id = "r-ico",
      name = "Full",
      rounds = 1,
      iconName = "fitness_center",
      iconEmoji = "⚡",
      mainItems = listOf(compound),
    )
    val decodedRoutine = decodeAndSanitizeRoutine(encodeRoutine(routine))
    assertEquals("fitness_center", decodedRoutine.iconName)
    assertEquals("⚡", decodedRoutine.iconEmoji)

    val legacyJson = """{"kind":"group","id":"g-old","name":"Old","tagIds":[],"sets":1,"startBlock":null,"items":[{"kind":"block","id":"b1","name":"","typeId":"builtin:work","durationSeconds":30,"iconName":"timer"}],"endBlock":null,"pinnedToQuickAccess":false}"""
    val decodedLegacy = decodeAndSanitizeLibraryItem(legacyJson) as WorkoutGroup
    assertNull(decodedLegacy.iconName)
    assertNull(decodedLegacy.iconEmoji)
  }
}
