package com.sergiovlezh.intervaltimer.ui.timers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepository
import com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkout
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DurationField {
  PREP,
  WORK,
  REST,
  COOL_DOWN,
}

data class TimersUiState(
  val sets: Int = DEFAULT_SETS,
  val prepSeconds: Int = DEFAULT_PREP_SECONDS,
  val workSeconds: Int = DEFAULT_WORK_SECONDS,
  val restSeconds: Int = DEFAULT_REST_SECONDS,
  val coolDownSeconds: Int = DEFAULT_COOL_DOWN_SECONDS,
  val selectedTimerId: String? = null,
  val selectedGroupId: String? = null,
  val quickAccessExpanded: Boolean = true,
  val showSaveModal: Boolean = false,
  val editingDurationField: DurationField? = null,
  val pendingReplaceWorkout: ExpandedWorkout? = null,
  val savedTimers: List<ExerciseTimer> = emptyList(),
  val groups: List<RoutineGroup> = emptyList(),
  val skipFinalRestOnLastSet: Boolean = true,
) {
  val selectedTimer: ExerciseTimer?
    get() = savedTimers.firstOrNull { it.id == selectedTimerId }

  val selectedGroup: RoutineGroup?
    get() = groups.firstOrNull { it.id == selectedGroupId }

  val quickAccessTimers: List<ExerciseTimer>
    get() = savedTimers

  val quickAccessGroups: List<RoutineGroup>
    get() = groups.filter { it.pinnedToQuickAccess || it.id == selectedGroupId }

  val totalDurationSeconds: Int
    get() = selectedGroup?.let {
      WorkoutExpander.expand(it, skipFinalRestOnLastSet).totalDurationSeconds
    } ?: WorkoutExpander.expand(
      ExerciseTimer(
        id = selectedTimerId ?: "preview",
        name = selectedTimer?.name.orEmpty(),
        sets = sets,
        workSeconds = workSeconds,
        restSeconds = restSeconds,
        prepSeconds = prepSeconds,
        coolDownSeconds = coolDownSeconds,
      ),
      skipFinalRestOnLastSet = skipFinalRestOnLastSet,
    ).totalDurationSeconds

  companion object {
    const val DEFAULT_SETS = 3
    const val DEFAULT_PREP_SECONDS = 5
    const val DEFAULT_WORK_SECONDS = 60
    const val DEFAULT_REST_SECONDS = 60
    const val DEFAULT_COOL_DOWN_SECONDS = 0
  }
}

private data class BuilderDraft(
  val sets: Int = TimersUiState.DEFAULT_SETS,
  val prepSeconds: Int = TimersUiState.DEFAULT_PREP_SECONDS,
  val workSeconds: Int = TimersUiState.DEFAULT_WORK_SECONDS,
  val restSeconds: Int = TimersUiState.DEFAULT_REST_SECONDS,
  val coolDownSeconds: Int = TimersUiState.DEFAULT_COOL_DOWN_SECONDS,
  val selectedTimerId: String? = null,
  val selectedGroupId: String? = null,
  val quickAccessExpanded: Boolean = true,
  val showSaveModal: Boolean = false,
  val editingDurationField: DurationField? = null,
  val pendingReplaceWorkout: ExpandedWorkout? = null,
)

class TimersViewModel(
  private val workoutRepository: WorkoutRepository,
  settingsDataStore: SettingsDataStore,
  private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {

  private val draft = MutableStateFlow(BuilderDraft())

  val uiState: StateFlow<TimersUiState> = combine(
    draft,
    workoutRepository.savedTimers,
    workoutRepository.groups,
    settingsDataStore.settings,
  ) { currentDraft, timers, groups, settings ->
    val validTimerId = currentDraft.selectedTimerId?.takeIf { id -> timers.any { it.id == id } }
    val validGroupId = currentDraft.selectedGroupId?.takeIf { id -> groups.any { it.id == id } }
    TimersUiState(
      sets = currentDraft.sets,
      prepSeconds = currentDraft.prepSeconds,
      workSeconds = currentDraft.workSeconds,
      restSeconds = currentDraft.restSeconds,
      coolDownSeconds = currentDraft.coolDownSeconds,
      selectedTimerId = validTimerId,
      selectedGroupId = validGroupId,
      quickAccessExpanded = currentDraft.quickAccessExpanded,
      showSaveModal = currentDraft.showSaveModal,
      editingDurationField = currentDraft.editingDurationField,
      pendingReplaceWorkout = currentDraft.pendingReplaceWorkout,
      savedTimers = timers,
      groups = groups,
      skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = TimersUiState(),
  )

  fun toggleQuickAccessExpanded() {
    draft.update { it.copy(quickAccessExpanded = !it.quickAccessExpanded) }
  }

  fun adjustSets(delta: Int) {
    draft.update {
      it.copy(
        sets = (it.sets + delta).coerceIn(1, 99),
        selectedGroupId = null,
      )
    }
  }

  fun adjustWork(deltaSeconds: Int) {
    draft.update {
      it.copy(
        workSeconds = (it.workSeconds + deltaSeconds).coerceIn(1, 5999),
        selectedGroupId = null,
      )
    }
  }

  fun adjustRest(deltaSeconds: Int) {
    draft.update {
      it.copy(
        restSeconds = (it.restSeconds + deltaSeconds).coerceIn(0, 5999),
        selectedGroupId = null,
      )
    }
  }

  fun enablePrep() {
    draft.update {
      it.copy(
        prepSeconds = if (it.prepSeconds > 0) it.prepSeconds else TimersUiState.DEFAULT_PREP_SECONDS,
        selectedGroupId = null,
      )
    }
  }

  fun disablePrep() {
    draft.update { it.copy(prepSeconds = 0, selectedGroupId = null) }
  }

  fun enableCoolDown() {
    draft.update {
      it.copy(
        coolDownSeconds = if (it.coolDownSeconds > 0) it.coolDownSeconds else 30,
        selectedGroupId = null,
      )
    }
  }

  fun disableCoolDown() {
    draft.update { it.copy(coolDownSeconds = 0, selectedGroupId = null) }
  }

  fun openDurationKeypad(field: DurationField) {
    draft.update { it.copy(editingDurationField = field) }
  }

  fun dismissDurationKeypad() {
    draft.update { it.copy(editingDurationField = null) }
  }

  fun confirmDuration(field: DurationField, seconds: Int) {
    draft.update { current ->
      val updated = when (field) {
        DurationField.PREP -> current.copy(prepSeconds = seconds.coerceIn(0, 5999))
        DurationField.WORK -> current.copy(workSeconds = seconds.coerceIn(1, 5999))
        DurationField.REST -> current.copy(restSeconds = seconds.coerceIn(0, 5999))
        DurationField.COOL_DOWN -> current.copy(coolDownSeconds = seconds.coerceIn(0, 5999))
      }
      updated.copy(editingDurationField = null, selectedGroupId = null)
    }
  }

  fun selectTimer(timer: ExerciseTimer) {
    draft.update { current ->
      if (current.selectedTimerId == timer.id) {
        BuilderDraft(quickAccessExpanded = current.quickAccessExpanded)
      } else {
        current.copy(
          sets = timer.sets,
          prepSeconds = timer.prepSeconds,
          workSeconds = timer.workSeconds,
          restSeconds = timer.restSeconds,
          coolDownSeconds = timer.coolDownSeconds,
          selectedTimerId = timer.id,
          selectedGroupId = null,
        )
      }
    }
  }

  fun selectGroup(group: RoutineGroup) {
    draft.update { current ->
      if (current.selectedGroupId == group.id) {
        current.copy(selectedGroupId = null)
      } else {
        current.copy(
          selectedGroupId = group.id,
          selectedTimerId = null,
        )
      }
    }
  }

  fun clearSelectionAndReset() {
    draft.update { current ->
      BuilderDraft(quickAccessExpanded = current.quickAccessExpanded)
    }
  }

  fun openSaveModal() {
    draft.update { it.copy(showSaveModal = true) }
  }

  fun dismissSaveModal() {
    draft.update { it.copy(showSaveModal = false) }
  }

  fun saveCurrentTimer(name: String, pinToQuickAccess: Boolean) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    val current = uiState.value
    val existingId = current.selectedTimerId
    val timer = ExerciseTimer(
      id = existingId ?: idGenerator(),
      name = trimmed,
      sets = current.sets,
      workSeconds = current.workSeconds,
      restSeconds = current.restSeconds,
      prepSeconds = current.prepSeconds,
      coolDownSeconds = current.coolDownSeconds,
      pinnedToQuickAccess = pinToQuickAccess,
    )
    viewModelScope.launch {
      workoutRepository.saveTimer(timer)
      draft.update {
        it.copy(
          selectedTimerId = timer.id,
          selectedGroupId = null,
          showSaveModal = false,
        )
      }
    }
  }

  fun deleteSelectedTimer() {
    val timerId = uiState.value.selectedTimerId ?: return
    viewModelScope.launch {
      workoutRepository.deleteTimer(timerId)
      draft.update { BuilderDraft(quickAccessExpanded = it.quickAccessExpanded) }
    }
  }

  fun buildWorkoutToStart(defaultQuickTimerName: String): ExpandedWorkout {
    val current = uiState.value
    val group = current.selectedGroup
    if (group != null) {
      return WorkoutExpander.expand(group, skipFinalRestOnLastSet = current.skipFinalRestOnLastSet)
    }
    val selectedName = current.selectedTimer?.name?.takeIf { it.isNotBlank() } ?: defaultQuickTimerName
    val timer = ExerciseTimer(
      id = current.selectedTimerId ?: "quick-${idGenerator()}",
      name = selectedName,
      sets = current.sets,
      workSeconds = current.workSeconds,
      restSeconds = current.restSeconds,
      prepSeconds = current.prepSeconds,
      coolDownSeconds = current.coolDownSeconds,
    )
    return WorkoutExpander.expand(timer, skipFinalRestOnLastSet = current.skipFinalRestOnLastSet)
  }

  fun setPendingReplaceWorkout(workout: ExpandedWorkout?) {
    draft.update { it.copy(pendingReplaceWorkout = workout) }
  }

  companion object {
    fun factory(
      workoutRepository: WorkoutRepository,
      settingsDataStore: SettingsDataStore,
    ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T =
        TimersViewModel(workoutRepository, settingsDataStore) as T
    }
  }
}
