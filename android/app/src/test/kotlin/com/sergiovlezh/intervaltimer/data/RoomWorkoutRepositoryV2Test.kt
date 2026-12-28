package com.sergiovlezh.intervaltimer.data

import com.sergiovlezh.intervaltimer.data.local.db.CustomBlockTypeV2Entity
import com.sergiovlezh.intervaltimer.data.local.db.GroupTypeV2Entity
import com.sergiovlezh.intervaltimer.data.local.db.LibraryItemV2Entity
import com.sergiovlezh.intervaltimer.data.local.db.MigrationMetaV2Entity
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupEntity
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupItemEntity
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupWithItems
import com.sergiovlezh.intervaltimer.data.local.db.RoutineV2Entity
import com.sergiovlezh.intervaltimer.data.local.db.SavedTimerEntity
import com.sergiovlezh.intervaltimer.data.local.db.WorkoutDao
import com.sergiovlezh.intervaltimer.data.local.db.WorkoutDaoV2
import com.sergiovlezh.intervaltimer.data.repository.PinResult
import com.sergiovlezh.intervaltimer.data.repository.RoomWorkoutRepositoryV2
import com.sergiovlezh.intervaltimer.domain.engine.QuickBuilderValues
import com.sergiovlezh.intervaltimer.domain.engine.quickBuilderValuesToGroup
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
import com.sergiovlezh.intervaltimer.domain.model.Routine
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeWorkoutDaoV1(
  val timers: List<SavedTimerEntity> = emptyList(),
  val groups: List<RoutineGroupWithItems> = emptyList(),
) : WorkoutDao {
  override fun observeSavedTimers(): Flow<List<SavedTimerEntity>> = MutableStateFlow(timers)
  override suspend fun getAllSavedTimers(): List<SavedTimerEntity> = timers
  override suspend fun getMinSavedTimerSortOrder(): Int? = timers.minOfOrNull { it.sortOrder }
  override suspend fun getSavedTimer(id: String): SavedTimerEntity? = timers.firstOrNull { it.id == id }
  override suspend fun getSavedTimerCount(): Int = timers.size
  override suspend fun upsertSavedTimer(timer: SavedTimerEntity) = Unit
  override suspend fun updateTimerPinned(id: String, pinned: Boolean) = Unit
  override suspend fun deleteSavedTimer(id: String) = Unit
  override fun observeGroupsWithItems(): Flow<List<RoutineGroupWithItems>> = MutableStateFlow(groups)
  override suspend fun getAllGroupsWithItems(): List<RoutineGroupWithItems> = groups
  override suspend fun getGroupWithItems(id: String): RoutineGroupWithItems? = groups.firstOrNull { it.group.id == id }
  override suspend fun getGroupCount(): Int = groups.size
  override suspend fun upsertGroup(group: RoutineGroupEntity) = Unit
  override suspend fun updateGroupPinned(id: String, pinned: Boolean) = Unit
  override suspend fun deleteItemsForGroup(groupId: String) = Unit
  override suspend fun insertGroupItems(items: List<RoutineGroupItemEntity>) = Unit
  override suspend fun deleteGroup(id: String) = Unit
}

private class FakeWorkoutDaoV2 : WorkoutDaoV2 {
  var failNextCommit = false
  var meta: MigrationMetaV2Entity? = null
  val groupTypes = MutableStateFlow<Map<String, GroupTypeV2Entity>>(emptyMap())
  val library = MutableStateFlow<Map<String, LibraryItemV2Entity>>(emptyMap())
  val routines = MutableStateFlow<Map<String, RoutineV2Entity>>(emptyMap())
  val customBlockTypes = MutableStateFlow<Map<String, CustomBlockTypeV2Entity>>(emptyMap())

  override suspend fun getMigrationMeta(): MigrationMetaV2Entity? = meta
  override suspend fun upsertMigrationMeta(meta: MigrationMetaV2Entity) {
    this.meta = meta
  }

  override fun observeGroupTypes(): Flow<List<GroupTypeV2Entity>> =
    groupTypes.map { it.values.sortedBy { e -> e.sortOrder } }
  override suspend fun getAllGroupTypes(): List<GroupTypeV2Entity> =
    groupTypes.value.values.sortedBy { it.sortOrder }
  override suspend fun getGroupType(id: String): GroupTypeV2Entity? = groupTypes.value[id]
  override suspend fun getMaxGroupTypeSortOrder(): Int? = groupTypes.value.values.maxOfOrNull { it.sortOrder }
  override suspend fun upsertGroupType(entity: GroupTypeV2Entity) {
    groupTypes.value = groupTypes.value + (entity.id to entity)
  }
  override suspend fun upsertGroupTypes(entities: List<GroupTypeV2Entity>) {
    groupTypes.value = groupTypes.value + entities.associateBy { it.id }
  }
  override suspend fun deleteGroupType(id: String) {
    groupTypes.value = groupTypes.value - id
  }

  override fun observeLibraryItems(): Flow<List<LibraryItemV2Entity>> =
    library.map { it.values.sortedBy { e -> e.sortOrder } }
  override suspend fun getAllLibraryItems(): List<LibraryItemV2Entity> =
    library.value.values.sortedBy { it.sortOrder }
  override suspend fun getLibraryItem(id: String): LibraryItemV2Entity? = library.value[id]
  override suspend fun getMinLibrarySortOrder(): Int? = library.value.values.minOfOrNull { it.sortOrder }
  override suspend fun upsertLibraryItem(entity: LibraryItemV2Entity) {
    library.value = library.value + (entity.id to entity)
  }
  override suspend fun upsertLibraryItems(entities: List<LibraryItemV2Entity>) {
    library.value = library.value + entities.associateBy { it.id }
  }
  override suspend fun deleteLibraryItem(id: String) {
    library.value = library.value - id
  }

  override fun observeRoutines(): Flow<List<RoutineV2Entity>> =
    routines.map { it.values.sortedBy { e -> e.sortOrder } }
  override suspend fun getAllRoutines(): List<RoutineV2Entity> =
    routines.value.values.sortedBy { it.sortOrder }
  override suspend fun getRoutine(id: String): RoutineV2Entity? = routines.value[id]
  override suspend fun getMaxRoutineSortOrder(): Int? = routines.value.values.maxOfOrNull { it.sortOrder }
  override suspend fun upsertRoutine(entity: RoutineV2Entity) {
    routines.value = routines.value + (entity.id to entity)
  }
  override suspend fun upsertRoutines(entities: List<RoutineV2Entity>) {
    routines.value = routines.value + entities.associateBy { it.id }
  }
  override suspend fun deleteRoutine(id: String) {
    routines.value = routines.value - id
  }

  override fun observeCustomBlockTypes(): Flow<List<CustomBlockTypeV2Entity>> =
    customBlockTypes.map { it.values.sortedBy { e -> e.sortOrder } }
  override suspend fun getAllCustomBlockTypes(): List<CustomBlockTypeV2Entity> =
    customBlockTypes.value.values.sortedBy { it.sortOrder }
  override suspend fun upsertCustomBlockTypes(entities: List<CustomBlockTypeV2Entity>) {
    customBlockTypes.value = customBlockTypes.value + entities.associateBy { it.id }
  }

  override suspend fun commitV1ToV2Migration(
    groupTypes: List<GroupTypeV2Entity>,
    libraryItems: List<LibraryItemV2Entity>,
    routines: List<RoutineV2Entity>,
    customBlockTypes: List<CustomBlockTypeV2Entity>,
    meta: MigrationMetaV2Entity,
  ) {
    if (failNextCommit) {
      failNextCommit = false
      error("Simulated SQLite write failure")
    }
    super.commitV1ToV2Migration(groupTypes, libraryItems, routines, customBlockTypes, meta)
  }
}

class RoomWorkoutRepositoryV2Test {

  private var seq = 0
  private fun nextId(): String = "id-${++seq}"

  @Test
  fun migrationIsAtomicAndIdempotent() = runTest {
    val daoV1 = FakeWorkoutDaoV1(
      timers = listOf(
        SavedTimerEntity("t1", "HIIT", 3, 45, 15, 5, 0, true, 0, 100L),
      ),
    )
    val daoV2 = FakeWorkoutDaoV2().apply { failNextCommit = true }
    val repo = RoomWorkoutRepositoryV2(daoV1, daoV2, nowEpochMs = { 500L }, idGenerator = ::nextId)

    // First attempt fails -> v2 meta must NOT be committed, v1 remains intact
    assertFalse(repo.ensureMigratedAndSeeded())
    assertTrue(repo.library.first().isEmpty())

    // Retry succeeds
    assertTrue(repo.ensureMigratedAndSeeded())
    assertEquals(1, repo.library.first().size)
    assertEquals(4, repo.groupTypes.first().size)

    // Second call is idempotent no-op
    assertTrue(repo.ensureMigratedAndSeeded())
    assertEquals(1, repo.library.first().size)
  }

  @Test
  fun enforces10PinLimitAndTagDeleteUndoRestoresReferences() = runTest {
    val daoV1 = FakeWorkoutDaoV1()
    val daoV2 = FakeWorkoutDaoV2()
    val repo = RoomWorkoutRepositoryV2(daoV1, daoV2, nowEpochMs = { 1000L }, idGenerator = ::nextId)
    assertTrue(repo.ensureMigratedAndSeeded())

    // Create 11 quick-builder groups
    val groups = (1..11).map { i ->
      quickBuilderValuesToGroup(
        values = QuickBuilderValues(),
        name = "T$i",
        genId = ::nextId,
        defaultTagIds = listOf("gt-exercise"),
        now = i * 10L,
      )
    }
    groups.forEach { repo.saveLibraryItem(it) }

    groups.take(10).forEach {
      assertEquals(PinResult.Ok, repo.setLibraryItemPinned(it.id, true))
    }
    assertEquals(PinResult.LimitReached, repo.setLibraryItemPinned(groups[10].id, true))

    // Editing a pinned group to compound automatically clears pinnedToQuickAccess
    val first = repo.getLibraryItem(groups[0].id) as WorkoutGroup
    assertTrue(first.pinnedToQuickAccess)
    repo.saveLibraryItem(first.copy(isCompound = true))
    assertFalse((repo.getLibraryItem(groups[0].id) as WorkoutGroup).pinnedToQuickAccess)

    // Delete tag and verify cascade + undo snapshot restoration
    val undo = repo.deleteGroupTypeWithUndoSnapshot("gt-exercise")
    assertNotNull(undo)
    assertTrue((repo.getLibraryItem(groups[1].id) as WorkoutGroup).tagIds.isEmpty())

    repo.restoreTagDeleteSnapshot(undo!!)
    assertEquals(listOf("gt-exercise"), (repo.getLibraryItem(groups[1].id) as WorkoutGroup).tagIds)
  }

  @Test
  fun duplicateLibraryItemsAndRoutinesUseCopySuffixAndSupportUndoDelete() = runTest {
    val daoV1 = FakeWorkoutDaoV1()
    val daoV2 = FakeWorkoutDaoV2()
    val repo = RoomWorkoutRepositoryV2(daoV1, daoV2, nowEpochMs = { 2000L }, idGenerator = ::nextId)
    assertTrue(repo.ensureMigratedAndSeeded())

    val originalGroup = quickBuilderValuesToGroup(
      values = QuickBuilderValues(),
      name = "HIIT",
      genId = ::nextId,
      defaultTagIds = listOf("gt-exercise"),
      now = 100L,
    ).copy(pinnedToQuickAccess = true)
    repo.saveLibraryItem(originalGroup)

    val groupCopy = repo.duplicateLibraryItem(originalGroup.id, "HIIT", "copia") as? WorkoutGroup
    assertNotNull(groupCopy)
    assertNotEquals(originalGroup.id, groupCopy!!.id)
    assertEquals("HIIT (copia)", groupCopy.name)
    assertFalse(groupCopy.pinnedToQuickAccess)
    assertTrue((repo.getLibraryItem(originalGroup.id) as WorkoutGroup).pinnedToQuickAccess)

    repo.deleteLibraryItem(groupCopy.id)
    assertNull(repo.getLibraryItem(groupCopy.id))
    assertNotNull(repo.getLibraryItem(originalGroup.id))

    val originalBlock = TimeBlockV2(
      id = nextId(),
      name = "",
      defaultNameKey = "seed_block_hydration",
      typeId = BUILTIN_BLOCK_TYPE_TRANSITION,
      durationSeconds = 60,
    )
    repo.saveLibraryItem(originalBlock)

    val blockCopy = repo.duplicateLibraryItem(originalBlock.id, "Hydration", "copy") as? TimeBlockV2
    assertNotNull(blockCopy)
    assertNotEquals(originalBlock.id, blockCopy!!.id)
    assertEquals("Hydration (copy)", blockCopy.name)
    assertNull(blockCopy.defaultNameKey)
    assertEquals("seed_block_hydration", (repo.getLibraryItem(originalBlock.id) as TimeBlockV2).defaultNameKey)

    repo.deleteLibraryItem(blockCopy.id)
    assertNull(repo.getLibraryItem(blockCopy.id))
    assertNotNull(repo.getLibraryItem(originalBlock.id))

    val originalRoutine = Routine(
      id = nextId(),
      name = "Morning Flow",
      rounds = 2,
      startItems = emptyList(),
      mainItems = listOf(originalGroup),
      endItems = emptyList(),
    )
    repo.saveRoutine(originalRoutine)

    val routineCopy = repo.duplicateRoutine(originalRoutine.id, "copia")
    assertNotNull(routineCopy)
    assertNotEquals(originalRoutine.id, routineCopy!!.id)
    assertEquals("Morning Flow (copia)", routineCopy.name)

    repo.deleteRoutine(routineCopy.id)
    assertNull(repo.getRoutine(routineCopy.id))
    assertNotNull(repo.getRoutine(originalRoutine.id))
  }
}
