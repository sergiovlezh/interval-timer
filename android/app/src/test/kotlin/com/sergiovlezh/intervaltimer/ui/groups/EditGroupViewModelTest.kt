package com.sergiovlezh.intervaltimer.ui.groups

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepository
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class EditGroupViewModelTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  private val testDispatcher = UnconfinedTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private class FakeWorkoutRepository : WorkoutRepository {
    val timersFlow = MutableStateFlow<List<ExerciseTimer>>(emptyList())
    val groupsFlow = MutableStateFlow<List<RoutineGroup>>(emptyList())

    override val savedTimers: Flow<List<ExerciseTimer>> = timersFlow
    override val groups: Flow<List<RoutineGroup>> = groupsFlow

    override suspend fun seedStarterDataIfNeeded() = Unit
    override suspend fun saveTimer(timer: ExerciseTimer) {
      timersFlow.value = timersFlow.value.filterNot { it.id == timer.id } + timer
    }

    override suspend fun deleteTimer(id: String) = Unit
    override suspend fun setTimerPinned(id: String, pinned: Boolean) = Unit
    override suspend fun getGroup(id: String): RoutineGroup? =
      groupsFlow.value.firstOrNull { it.id == id }

    override suspend fun saveGroup(group: RoutineGroup) {
      groupsFlow.value = groupsFlow.value.filterNot { it.id == group.id } + group
    }

    override suspend fun deleteGroup(id: String) = Unit
    override suspend fun duplicateGroup(id: String, copySuffix: String): RoutineGroup? = null
    override suspend fun setGroupPinned(id: String, pinned: Boolean) = Unit
  }

  @Test
  fun createReorderEditAndSaveGroupPersistsCorrectly() = runTest {
    val repo = FakeWorkoutRepository()
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.newFolder(), "edit_group_vm.preferences_pb") },
    )
    val settingsStore = SettingsDataStore(dataStore)
    settingsStore.settings.first()

    var seq = 0
    val vm = EditGroupViewModel(repo, settingsStore, idGenerator = { "id-${++seq}" })
    val collectJob = backgroundScope.launch { vm.uiState.collect() }
    vm.loadGroup(null)
    advanceUntilIdle()

    assertTrue(vm.uiState.value.isNewGroup)
    assertFalse(vm.uiState.value.canSave)

    vm.setName("Full Body B")
    vm.adjustRounds(1) // 2 rounds
    vm.setPinned(true)
    advanceUntilIdle()
    assertFalse(vm.uiState.value.canSave) // still 0 items

    vm.openAddExercise()
    val draftEx = requireNotNull(vm.uiState.value.editingExercise)
    vm.saveExercise(draftEx.copy(name = "Push-ups", sets = 2, workSeconds = 30, restSeconds = 15))

    vm.openAddTimeBlock("Warm-up", 90)
    val draftBlock = requireNotNull(vm.uiState.value.editingTimeBlock)
    vm.saveTimeBlock(draftBlock.copy(iconName = "water_drop"))
    advanceUntilIdle()

    assertTrue(vm.uiState.value.canSave)
    assertEquals(listOf("Push-ups", "Warm-up"), vm.uiState.value.items.map { it.name })

    // Reorder: move Warm-up up to index 0
    vm.moveItemUp(1)
    advanceUntilIdle()
    assertEquals(listOf("Warm-up", "Push-ups"), vm.uiState.value.items.map { it.name })

    // Total = 2 rounds * (90 + (30 + 15 + 30)) = 2 * 165 = 330s
    assertEquals(330, vm.uiState.value.totalDurationSeconds)

    // Edit Push-ups sets -> 1 set (30s)
    val pushups = vm.uiState.value.items[1] as ExerciseTimer
    vm.openEditExercise(pushups)
    vm.saveExercise(pushups.copy(sets = 1))
    advanceUntilIdle()
    // Total = 2 * (90 + 30) = 240s
    assertEquals(240, vm.uiState.value.totalDurationSeconds)

    var savedCallbackCalled = false
    vm.saveGroup { savedCallbackCalled = true }
    advanceUntilIdle()

    assertTrue(savedCallbackCalled)
    assertEquals(1, repo.groupsFlow.value.size)
    val persisted = repo.groupsFlow.value.first()
    assertEquals("Full Body B", persisted.name)
    assertEquals(2, persisted.rounds)
    assertEquals(listOf("Warm-up", "Push-ups"), persisted.items.map { it.name })
    assertEquals("water_drop", (persisted.items[0] as TimeBlock).iconName)

    collectJob.cancel()
  }

  @Test
  fun loadExistingGroupPopulatesStateAndAllowsRemoval() = runTest {
    val repo = FakeWorkoutRepository()
    val existing = RoutineGroup(
      id = "g-existing",
      name = "Core Circuit",
      rounds = 3,
      pinnedToQuickAccess = false,
      items = listOf(
        TimeBlock(id = "b-1", name = "Setup", durationSeconds = 30),
        ExerciseTimer(id = "e-1", name = "Plank", sets = 2, workSeconds = 45, restSeconds = 15),
      ),
    )
    repo.saveGroup(existing)

    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.newFolder(), "edit_group_existing.preferences_pb") },
    )
    val settingsStore = SettingsDataStore(dataStore)
    settingsStore.settings.first()

    val vm = EditGroupViewModel(repo, settingsStore)
    val collectJob = backgroundScope.launch { vm.uiState.collect() }
    vm.loadGroup("g-existing")
    val loaded = vm.uiState.first { !it.isNewGroup && it.items.size == 2 }

    assertEquals("Core Circuit", loaded.name)
    assertEquals(3, loaded.rounds)

    vm.removeItem("b-1")
    advanceUntilIdle()
    assertEquals(listOf("Plank"), vm.uiState.value.items.map { it.name })

    vm.removeItem("e-1")
    advanceUntilIdle()
    assertFalse(vm.uiState.value.canSave)

    collectJob.cancel()
  }
}
