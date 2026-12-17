package com.sergiovlezh.intervaltimer.ui.timers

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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class TimersViewModelTest {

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

    override suspend fun deleteTimer(id: String) {
      timersFlow.value = timersFlow.value.filterNot { it.id == id }
    }

    override suspend fun setTimerPinned(id: String, pinned: Boolean) {
      timersFlow.value = timersFlow.value.map {
        if (it.id == id) it.copy(pinnedToQuickAccess = pinned) else it
      }
    }

    override suspend fun getGroup(id: String): RoutineGroup? =
      groupsFlow.value.firstOrNull { it.id == id }

    override suspend fun saveGroup(group: RoutineGroup) {
      groupsFlow.value = groupsFlow.value.filterNot { it.id == group.id } + group
    }

    override suspend fun deleteGroup(id: String) {
      groupsFlow.value = groupsFlow.value.filterNot { it.id == id }
    }

    override suspend fun duplicateGroup(id: String, copySuffix: String): RoutineGroup? = null

    override suspend fun setGroupPinned(id: String, pinned: Boolean) {
      groupsFlow.value = groupsFlow.value.map {
        if (it.id == id) it.copy(pinnedToQuickAccess = pinned) else it
      }
    }
  }

  @Test
  fun defaultBuilderAndStepAdjustmentsRespectBounds() = runTest {
    val repo = FakeWorkoutRepository()
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.newFolder(), "timers_vm.preferences_pb") },
    )
    val settingsStore = SettingsDataStore(dataStore)
    settingsStore.settings.first()
    val viewModel = TimersViewModel(repo, settingsStore)
    val collectJob = backgroundScope.launch { viewModel.uiState.collect() }
    advanceUntilIdle()

    assertEquals(3, viewModel.uiState.value.sets)
    assertEquals(5, viewModel.uiState.value.prepSeconds)
    assertEquals(60, viewModel.uiState.value.workSeconds)
    assertEquals(60, viewModel.uiState.value.restSeconds)
    assertEquals(0, viewModel.uiState.value.coolDownSeconds)
    assertEquals(305, viewModel.uiState.value.totalDurationSeconds) // 05:05

    viewModel.adjustSets(-10)
    advanceUntilIdle()
    assertEquals(1, viewModel.uiState.value.sets)

    viewModel.adjustWork(-100)
    advanceUntilIdle()
    assertEquals(1, viewModel.uiState.value.workSeconds)

    viewModel.adjustRest(-100)
    advanceUntilIdle()
    assertEquals(0, viewModel.uiState.value.restSeconds)

    viewModel.enableCoolDown()
    advanceUntilIdle()
    assertEquals(30, viewModel.uiState.value.coolDownSeconds)
    assertEquals(36, viewModel.uiState.value.totalDurationSeconds) // 5 + 1 + 30

    viewModel.disablePrep()
    viewModel.disableCoolDown()
    advanceUntilIdle()
    assertEquals(0, viewModel.uiState.value.prepSeconds)
    assertEquals(0, viewModel.uiState.value.coolDownSeconds)
    assertEquals(1, viewModel.uiState.value.totalDurationSeconds)

    collectJob.cancel()
  }

  @Test
  fun saveSelectDeleteAndGroupSelectionUpdateStateCorrectly() = runTest {
    val repo = FakeWorkoutRepository()
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.newFolder(), "timers_vm_crud.preferences_pb") },
    )
    val settingsStore = SettingsDataStore(dataStore)
    settingsStore.settings.first()
    var nextId = 0
    val viewModel = TimersViewModel(
      workoutRepository = repo,
      settingsDataStore = settingsStore,
      idGenerator = { "timer-${++nextId}" },
    )
    val collectJob = backgroundScope.launch { viewModel.uiState.collect() }
    advanceUntilIdle()

    viewModel.saveCurrentTimer(name = "Kettlebell Swings", pinToQuickAccess = true)
    val afterSave = viewModel.uiState.first { it.selectedTimerId == "timer-1" }

    assertEquals(1, repo.timersFlow.value.size)
    assertEquals("timer-1", afterSave.selectedTimerId)
    assertEquals("Kettlebell Swings", afterSave.selectedTimer?.name)

    val group = RoutineGroup(
      id = "g-1",
      name = "Full Body A",
      rounds = 1,
      pinnedToQuickAccess = true,
      items = listOf(
        TimeBlock(id = "b-1", name = "Warm-up", durationSeconds = 180),
        ExerciseTimer(id = "e-1", name = "Squat", sets = 2, workSeconds = 40, restSeconds = 20),
      ),
    )
    repo.saveGroup(group)
    advanceUntilIdle()

    viewModel.selectGroup(group)
    val afterGroup = viewModel.uiState.first { it.selectedGroupId == "g-1" }
    assertEquals("g-1", afterGroup.selectedGroupId)
    assertNull(afterGroup.selectedTimerId)
    // 180 + (40 + 20 + 40) = 280s (skipFinalRestOnLastSet = true)
    assertEquals(280, afterGroup.totalDurationSeconds)

    viewModel.selectTimer(repo.timersFlow.value.first())
    val afterReselect = viewModel.uiState.first { it.selectedTimerId == "timer-1" }
    assertNull(afterReselect.selectedGroupId)
    assertEquals("timer-1", afterReselect.selectedTimerId)

    viewModel.deleteSelectedTimer()
    val afterDelete = viewModel.uiState.first { it.selectedTimerId == null && it.savedTimers.isEmpty() }
    assertEquals(0, repo.timersFlow.value.size)
    assertNull(afterDelete.selectedTimerId)

    collectJob.cancel()
  }
}
