package com.sergiovlezh.intervaltimer.ui.timers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepository
import com.sergiovlezh.intervaltimer.domain.engine.MAX_DURATION_SECONDS
import com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkout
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
  val savedTimersExpanded: Boolean = false,
  val showSaveModal: Boolean = false,
  val showDeleteConfirmModal: Boolean = false,
  val editingDurationField: DurationField? = null,
  val updatedTimerBannerName: String? = null,
  val savedTimers: List<ExerciseTimer> = emptyList(),
  val skipFinalRestOnLastSet: Boolean = true,
) {
  val selectedTimer: ExerciseTimer?
    get() = savedTimers.firstOrNull { it.id == selectedTimerId }

  val totalDurationSeconds: Int
    get() = WorkoutExpander.expand(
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
  val savedTimersExpanded: Boolean = false,
  val showSaveModal: Boolean = false,
  val showDeleteConfirmModal: Boolean = false,
  val editingDurationField: DurationField? = null,
  val updatedTimerBannerName: String? = null,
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
    settingsDataStore.settings,
  ) { currentDraft, timers, settings ->
    val validTimerId = currentDraft.selectedTimerId?.takeIf { id -> timers.any { it.id == id } }
    TimersUiState(
      sets = currentDraft.sets,
      prepSeconds = currentDraft.prepSeconds,
      workSeconds = currentDraft.workSeconds,
      restSeconds = currentDraft.restSeconds,
      coolDownSeconds = currentDraft.coolDownSeconds,
      selectedTimerId = validTimerId,
      savedTimersExpanded = currentDraft.savedTimersExpanded,
      showSaveModal = currentDraft.showSaveModal,
      showDeleteConfirmModal = currentDraft.showDeleteConfirmModal,
      editingDurationField = currentDraft.editingDurationField,
      updatedTimerBannerName = currentDraft.updatedTimerBannerName,
      savedTimers = timers,
      skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = TimersUiState(),
  )

  fun toggleSavedTimersExpanded() {
    draft.update { it.copy(savedTimersExpanded = !it.savedTimersExpanded) }
  }

  fun adjustSets(delta: Int) {
    draft.update { it.copy(sets = (it.sets + delta).coerceIn(1, 99)) }
  }

  fun adjustWork(deltaSeconds: Int) {
    draft.update { it.copy(workSeconds = (it.workSeconds + deltaSeconds).coerceIn(1, MAX_DURATION_SECONDS)) }
  }

  fun adjustRest(deltaSeconds: Int) {
    draft.update { it.copy(restSeconds = (it.restSeconds + deltaSeconds).coerceIn(0, MAX_DURATION_SECONDS)) }
  }

  fun enablePrep() {
    draft.update {
      it.copy(
        prepSeconds = if (it.prepSeconds > 0) it.prepSeconds else TimersUiState.DEFAULT_PREP_SECONDS,
      )
    }
  }

  fun disablePrep() {
    draft.update { it.copy(prepSeconds = 0) }
  }

  fun enableCoolDown() {
    draft.update {
      it.copy(
        coolDownSeconds = if (it.coolDownSeconds > 0) it.coolDownSeconds else 30,
      )
    }
  }

  fun disableCoolDown() {
    draft.update { it.copy(coolDownSeconds = 0) }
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
        DurationField.PREP -> current.copy(prepSeconds = seconds.coerceIn(0, MAX_DURATION_SECONDS))
        DurationField.WORK -> current.copy(workSeconds = seconds.coerceIn(1, MAX_DURATION_SECONDS))
        DurationField.REST -> current.copy(restSeconds = seconds.coerceIn(0, MAX_DURATION_SECONDS))
        DurationField.COOL_DOWN -> current.copy(coolDownSeconds = seconds.coerceIn(0, MAX_DURATION_SECONDS))
      }
      updated.copy(editingDurationField = null)
    }
  }

  /**
   * Selects [timer] and loads its durations into the builder; tapping the already-selected chip
   * unselects it while keeping the current values intact so the user can tweak and save as new.
   */
  fun selectTimer(timer: ExerciseTimer) {
    draft.update { current ->
      if (current.selectedTimerId == timer.id) {
        current.copy(selectedTimerId = null)
      } else {
        current.copy(
          sets = timer.sets,
          prepSeconds = timer.prepSeconds,
          workSeconds = timer.workSeconds,
          restSeconds = timer.restSeconds,
          coolDownSeconds = timer.coolDownSeconds,
          selectedTimerId = timer.id,
        )
      }
    }
  }

  fun clearSelectionAndReset() {
    draft.update { current ->
      BuilderDraft(savedTimersExpanded = current.savedTimersExpanded)
    }
  }

  fun onSaveButtonClicked() {
    val selected = uiState.value.selectedTimer
    if (selected != null) {
      val current = draft.value
      val updated = selected.copy(
        sets = current.sets,
        workSeconds = current.workSeconds,
        restSeconds = current.restSeconds,
        prepSeconds = current.prepSeconds,
        coolDownSeconds = current.coolDownSeconds,
      )
      viewModelScope.launch {
        workoutRepository.saveTimer(updated)
        draft.update { it.copy(updatedTimerBannerName = updated.name) }
      }
    } else {
      draft.update { it.copy(showSaveModal = true) }
    }
  }

  fun consumeUpdatedBanner() {
    draft.update { it.copy(updatedTimerBannerName = null) }
  }

  fun dismissSaveModal() {
    draft.update { it.copy(showSaveModal = false) }
  }

  fun saveNewTimer(name: String) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    val current = uiState.value
    val timer = ExerciseTimer(
      id = idGenerator(),
      name = trimmed,
      sets = current.sets,
      workSeconds = current.workSeconds,
      restSeconds = current.restSeconds,
      prepSeconds = current.prepSeconds,
      coolDownSeconds = current.coolDownSeconds,
      pinnedToQuickAccess = true,
    )
    viewModelScope.launch {
      workoutRepository.saveTimer(timer)
      draft.update {
        it.copy(
          selectedTimerId = timer.id,
          showSaveModal = false,
        )
      }
    }
  }

  fun openDeleteConfirmModal() {
    if (uiState.value.selectedTimer != null) {
      draft.update { it.copy(showDeleteConfirmModal = true) }
    }
  }

  fun dismissDeleteConfirmModal() {
    draft.update { it.copy(showDeleteConfirmModal = false) }
  }

  fun confirmDeleteSelectedTimer() {
    val timerId = uiState.value.selectedTimerId ?: return
    viewModelScope.launch {
      workoutRepository.deleteTimer(timerId)
      draft.update {
        it.copy(
          selectedTimerId = null,
          showDeleteConfirmModal = false,
        )
      }
    }
  }

  fun buildWorkoutToStart(defaultQuickTimerName: String): ExpandedWorkout {
    val current = uiState.value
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
