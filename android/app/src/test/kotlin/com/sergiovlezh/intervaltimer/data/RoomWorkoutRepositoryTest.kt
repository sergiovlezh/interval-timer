package com.sergiovlezh.intervaltimer.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupEntity
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupItemEntity
import com.sergiovlezh.intervaltimer.data.local.db.RoutineGroupWithItems
import com.sergiovlezh.intervaltimer.data.local.db.SavedTimerEntity
import com.sergiovlezh.intervaltimer.data.local.db.WorkoutDao
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.data.repository.RoomWorkoutRepository
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RoomWorkoutRepositoryTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  private class FakeWorkoutDao : WorkoutDao {
    private val timersFlow = MutableStateFlow<List<SavedTimerEntity>>(emptyList())
    private val groupsFlow = MutableStateFlow<List<RoutineGroupEntity>>(emptyList())
    private val itemsFlow = MutableStateFlow<List<RoutineGroupItemEntity>>(emptyList())

    override fun observeSavedTimers(): Flow<List<SavedTimerEntity>> =
      timersFlow.map { list ->
        list.sortedWith(compareBy<SavedTimerEntity> { it.sortOrder }.thenByDescending { it.createdAtEpochMs })
      }

    override suspend fun getAllSavedTimers(): List<SavedTimerEntity> =
      timersFlow.value.sortedWith(compareBy<SavedTimerEntity> { it.sortOrder }.thenByDescending { it.createdAtEpochMs })

    override suspend fun getMinSavedTimerSortOrder(): Int? =
      timersFlow.value.minOfOrNull { it.sortOrder }

    override suspend fun getSavedTimer(id: String): SavedTimerEntity? =
      timersFlow.value.firstOrNull { it.id == id }

    override suspend fun getSavedTimerCount(): Int = timersFlow.value.size

    override suspend fun upsertSavedTimer(timer: SavedTimerEntity) {
      timersFlow.value = timersFlow.value.filterNot { it.id == timer.id } + timer
    }

    override suspend fun updateTimerPinned(id: String, pinned: Boolean) {
      timersFlow.value = timersFlow.value.map {
        if (it.id == id) it.copy(pinnedToQuickAccess = pinned) else it
      }
    }

    override suspend fun deleteSavedTimer(id: String) {
      timersFlow.value = timersFlow.value.filterNot { it.id == id }
    }

    override fun observeGroupsWithItems(): Flow<List<RoutineGroupWithItems>> =
      groupsFlow.map { groups ->
        groups
          .sortedWith(compareBy({ it.sortOrder }, { it.createdAtEpochMs }))
          .map { group ->
            RoutineGroupWithItems(
              group = group,
              items = itemsFlow.value.filter { it.groupId == group.id },
            )
          }
      }

    override suspend fun getAllGroupsWithItems(): List<RoutineGroupWithItems> =
      groupsFlow.value
        .sortedWith(compareBy({ it.sortOrder }, { it.createdAtEpochMs }))
        .map { group ->
          RoutineGroupWithItems(
            group = group,
            items = itemsFlow.value.filter { it.groupId == group.id },
          )
        }

    override suspend fun getGroupWithItems(id: String): RoutineGroupWithItems? {
      val group = groupsFlow.value.firstOrNull { it.id == id } ?: return null
      return RoutineGroupWithItems(group, itemsFlow.value.filter { it.groupId == id })
    }

    override suspend fun getGroupCount(): Int = groupsFlow.value.size

    override suspend fun upsertGroup(group: RoutineGroupEntity) {
      groupsFlow.value = groupsFlow.value.filterNot { it.id == group.id } + group
    }

    override suspend fun updateGroupPinned(id: String, pinned: Boolean) {
      groupsFlow.value = groupsFlow.value.map {
        if (it.id == id) it.copy(pinnedToQuickAccess = pinned) else it
      }
    }

    override suspend fun deleteItemsForGroup(groupId: String) {
      itemsFlow.value = itemsFlow.value.filterNot { it.groupId == groupId }
    }

    override suspend fun insertGroupItems(items: List<RoutineGroupItemEntity>) {
      itemsFlow.value = itemsFlow.value + items
    }

    override suspend fun deleteGroup(id: String) {
      groupsFlow.value = groupsFlow.value.filterNot { it.id == id }
      deleteItemsForGroup(id)
    }
  }

  @Test
  fun cleansLegacyStarterOnceAndPrependsNewlySavedTimers() = runTest {
    val dao = FakeWorkoutDao()
    // Simulate an existing install that had the legacy default pill
    dao.upsertSavedTimer(
      SavedTimerEntity(
        id = "starter-default-3x1",
        name = "Default 3x1:00",
        sets = 3,
        workSeconds = 60,
        restSeconds = 60,
        prepSeconds = 5,
        coolDownSeconds = 0,
        pinnedToQuickAccess = true,
        sortOrder = 0,
        createdAtEpochMs = 1L,
      )
    )
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.newFolder(), "seed_test.preferences_pb") },
    )
    val repo = RoomWorkoutRepository(dao, SettingsDataStore(dataStore))

    repo.seedStarterDataIfNeeded()
    assertTrue(repo.savedTimers.first().isEmpty())

    // Save two timers and confirm the newest is prepended first
    repo.saveTimer(ExerciseTimer(id = "t-1", name = "First", sets = 3, workSeconds = 45, restSeconds = 15))
    repo.saveTimer(ExerciseTimer(id = "t-2", name = "Second", sets = 4, workSeconds = 30, restSeconds = 30))
    assertEquals(listOf("Second", "First"), repo.savedTimers.first().map { it.name })
  }

  @Test
  fun saveAndDuplicateGroupGeneratesFreshIdsAndPreservesItemsAndIcons() = runTest {
    val dao = FakeWorkoutDao()
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.newFolder(), "group_test.preferences_pb") },
    )
    var counter = 0
    val repo = RoomWorkoutRepository(
      dao = dao,
      settingsDataStore = SettingsDataStore(dataStore),
      idGenerator = { "gen-${++counter}" },
    )

    val original = RoutineGroup(
      id = "g-orig",
      name = "Full Body A",
      rounds = 2,
      pinnedToQuickAccess = false,
      items = listOf(
        TimeBlock(id = "b-1", name = "Warm-up", durationSeconds = 180, iconName = "water_drop"),
        ExerciseTimer(id = "e-1", name = "Squat", sets = 3, workSeconds = 60, restSeconds = 60),
      ),
    )
    repo.saveGroup(original)

    val copy = repo.duplicateGroup("g-orig", copySuffix = "Copy")
    assertNotNull(copy)
    requireNotNull(copy)
    assertNotEquals(original.id, copy.id)
    assertEquals("Full Body A (Copy)", copy.name)
    assertFalse(copy.pinnedToQuickAccess)
    assertEquals(2, copy.rounds)
    assertEquals(2, copy.items.size)
    assertNotEquals(original.items[0].id, copy.items[0].id)
    assertNotEquals(original.items[1].id, copy.items[1].id)
    assertEquals(listOf("Warm-up", "Squat"), copy.items.map { it.name })
    assertEquals("water_drop", (copy.items[0] as TimeBlock).iconName)
    assertEquals(2, repo.groups.first().size)
  }
}
