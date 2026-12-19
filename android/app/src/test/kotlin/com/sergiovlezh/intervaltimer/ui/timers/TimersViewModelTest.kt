package com.sergiovlezh.intervaltimer.ui.timers

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepository
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
      val existingIndex = timersFlow.value.indexOfFirst { it.id == timer.id }
      timersFlow.value = if (existingIndex >= 0) {
        timersFlow.value.toMutableList().apply { set(existingIndex, timer) }
      } else {
        listOf(timer) + timersFlow.value
      }
    }

    override suspend fun deleteTimer(id: String) {
      timersFlow.value = timersFlow.value.filterNot { it.id == id }
    }

    override suspend fun setTimerPinned(id: String, pinned: Boolean) = Unit
    override suspend fun getGroup(id: String): RoutineGroup? = null
    override suspend fun saveGroup(group: RoutineGroup) = Unit
    override suspend fun deleteGroup(id: String) = Unit
    override suspend fun duplicateGroup(id: String, copySuffix: String): RoutineGroup? = null
    override suspend fun setGroupPinned(id: String, pinned: Boolean) = Unit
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

    assertFalse(viewModel.uiState.value.savedTimersExpanded)
    assertEquals(3, viewModel.uiState.value.sets)
    assertEquals(5, viewModel.uiState.value.prepSeconds)
    assertEquals(60, viewModel.uiState.value.workSeconds)
    assertEquals(60, viewModel.uiState.value.restSeconds)
    assertEquals(0, viewModel.uiState.value.coolDownSeconds)
    assertEquals(305, viewModel.uiState.value.totalDurationSeconds)

    viewModel.toggleSavedTimersExpanded()
    viewModel.adjustSets(-10)
    viewModel.adjustWork(-100)
    viewModel.adjustRest(-100)
    advanceUntilIdle()

    assertTrue(viewModel.uiState.value.savedTimersExpanded)
    assertEquals(1, viewModel.uiState.value.sets)
    assertEquals(1, viewModel.uiState.value.workSeconds)
    assertEquals(0, viewModel.uiState.value.restSeconds)

    viewModel.enableCoolDown()
    advanceUntilIdle()
    assertEquals(30, viewModel.uiState.value.coolDownSeconds)
    assertEquals(36, viewModel.uiState.value.totalDurationSeconds)

    viewModel.disablePrep()
    viewModel.disableCoolDown()
    advanceUntilIdle()
    assertEquals(0, viewModel.uiState.value.prepSeconds)
    assertEquals(0, viewModel.uiState.value.coolDownSeconds)
    assertEquals(1, viewModel.uiState.value.totalDurationSeconds)

    collectJob.cancel()
  }

  @Test
  fun saveUpdateUnselectPreservesValuesAndConfirmDeleteRemovesTimer() = runTest {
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

    // No timer selected -> Save opens modal
    viewModel.onSaveButtonClicked()
    assertTrue(viewModel.uiState.first { it.showSaveModal }.showSaveModal)

    viewModel.saveNewTimer(name = "Kettlebell Swings")
    val afterSave = viewModel.uiState.first { it.selectedTimerId == "timer-1" }
    assertFalse(afterSave.showSaveModal)
    assertEquals("Kettlebell Swings", afterSave.selectedTimer?.name)

    // Modify work and click Save again -> updates in place without opening modal
    viewModel.adjustWork(15) // 60 -> 75
    viewModel.onSaveButtonClicked()
    val afterUpdate = viewModel.uiState.first { it.updatedTimerBannerName == "Kettlebell Swings" }
    assertFalse(afterUpdate.showSaveModal)
    assertEquals(75, repo.timersFlow.value.first().workSeconds)

    // Tap selected timer again -> unselects ONLY while keeping current builder values!
    viewModel.selectTimer(repo.timersFlow.value.first())
    val afterUnselect = viewModel.uiState.first { it.selectedTimerId == null }
    assertEquals(75, afterUnselect.workSeconds)

    // Re-select and delete via confirmation modal
    viewModel.selectTimer(repo.timersFlow.value.first())
    viewModel.openDeleteConfirmModal()
    assertTrue(viewModel.uiState.first { it.showDeleteConfirmModal }.showDeleteConfirmModal)

    viewModel.confirmDeleteSelectedTimer()
    val afterDelete = viewModel.uiState.first { it.savedTimers.isEmpty() }
    assertNull(afterDelete.selectedTimerId)
    assertFalse(afterDelete.showDeleteConfirmModal)

    collectJob.cancel()
  }

  @Test
  fun buildWorkoutToStartLeavesQuickTimerUnnamedAndPreservesSavedTimerName() = runTest {
    val repo = FakeWorkoutRepository()
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.newFolder(), "timers_vm_start.preferences_pb") },
    )
    val settingsStore = SettingsDataStore(dataStore)
    settingsStore.settings.first()
    val viewModel = TimersViewModel(
      workoutRepository = repo,
      settingsDataStore = settingsStore,
      idGenerator = { "gen-1" },
    )
    val collectJob = backgroundScope.launch { viewModel.uiState.collect() }
    advanceUntilIdle()

    val quickWorkout = viewModel.buildWorkoutToStart()
    assertEquals("", quickWorkout.title)
    assertTrue(quickWorkout.steps.all { it.label == "" })

    val saved = ExerciseTimer(
      id = "saved-1",
      name = "Plancha",
      sets = 2,
      prepSeconds = 5,
      workSeconds = 45,
      restSeconds = 15,
    )
    repo.saveTimer(saved)
    viewModel.selectTimer(saved)
    viewModel.uiState.first { it.selectedTimerId == "saved-1" }

    val savedWorkout = viewModel.buildWorkoutToStart()
    assertEquals("Plancha", savedWorkout.title)
    assertTrue(savedWorkout.steps.all { it.label == "Plancha" })

    collectJob.cancel()
  }
}
