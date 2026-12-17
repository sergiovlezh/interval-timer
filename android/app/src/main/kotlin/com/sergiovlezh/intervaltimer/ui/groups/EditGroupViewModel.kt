package com.sergiovlezh.intervaltimer.ui.groups

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepository
import com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.RoutineItem
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditGroupUiState(
  val groupId: String = "",
  val isNewGroup: Boolean = true,
  val name: String = "",
  val rounds: Int = 1,
  val pinnedToQuickAccess: Boolean = false,
  val items: List<RoutineItem> = emptyList(),
  val savedTimers: List<ExerciseTimer> = emptyList(),
  val skipFinalRestOnLastSet: Boolean = true,
  val editingExercise: ExerciseTimer? = null,
  val isAddingNewExercise: Boolean = false,
  val editingTimeBlock: TimeBlock? = null,
  val isAddingNewTimeBlock: Boolean = false,
) {
  val canSave: Boolean
    get() = name.trim().isNotEmpty() && items.isNotEmpty()

  val totalDurationSeconds: Int
    get() = if (items.isEmpty() || name.trim().isEmpty()) {
      if (items.isEmpty()) 0 else WorkoutExpander.expand(
        RoutineGroup(id = "preview", name = "Preview", rounds = rounds, items = items),
        skipFinalRestOnLastSet = skipFinalRestOnLastSet,
      ).totalDurationSeconds
    } else {
      WorkoutExpander.expand(
        RoutineGroup(id = groupId.ifBlank { "preview" }, name = name.trim(), rounds = rounds, items = items),
        skipFinalRestOnLastSet = skipFinalRestOnLastSet,
      ).totalDurationSeconds
    }
}

private data class GroupDraft(
  val loadedKey: String? = null,
  val groupId: String = "",
  val isNewGroup: Boolean = true,
  val name: String = "",
  val rounds: Int = 1,
  val pinnedToQuickAccess: Boolean = false,
  val items: List<RoutineItem> = emptyList(),
  val editingExercise: ExerciseTimer? = null,
  val isAddingNewExercise: Boolean = false,
  val editingTimeBlock: TimeBlock? = null,
  val isAddingNewTimeBlock: Boolean = false,
)

class EditGroupViewModel(
  private val workoutRepository: WorkoutRepository,
  settingsDataStore: SettingsDataStore,
  private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {

  private val draft = MutableStateFlow(GroupDraft(groupId = idGenerator()))

  val uiState: StateFlow<EditGroupUiState> = combine(
    draft,
    workoutRepository.savedTimers,
    settingsDataStore.settings,
  ) { currentDraft, timers, settings ->
    EditGroupUiState(
      groupId = currentDraft.groupId,
      isNewGroup = currentDraft.isNewGroup,
      name = currentDraft.name,
      rounds = currentDraft.rounds,
      pinnedToQuickAccess = currentDraft.pinnedToQuickAccess,
      items = currentDraft.items,
      savedTimers = timers,
      skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
      editingExercise = currentDraft.editingExercise,
      isAddingNewExercise = currentDraft.isAddingNewExercise,
      editingTimeBlock = currentDraft.editingTimeBlock,
      isAddingNewTimeBlock = currentDraft.isAddingNewTimeBlock,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = EditGroupUiState(),
  )

  fun loadGroup(groupId: String?) {
    val key = groupId ?: "__new__"
    if (draft.value.loadedKey == key) return
    if (groupId == null) {
      draft.value = GroupDraft(
        loadedKey = key,
        groupId = idGenerator(),
        isNewGroup = true,
      )
      return
    }
    viewModelScope.launch {
      val existing = workoutRepository.getGroup(groupId)
      if (existing != null) {
        draft.value = GroupDraft(
          loadedKey = key,
          groupId = existing.id,
          isNewGroup = false,
          name = existing.name,
          rounds = existing.rounds,
          pinnedToQuickAccess = existing.pinnedToQuickAccess,
          items = existing.items,
        )
      } else {
        draft.value = GroupDraft(
          loadedKey = key,
          groupId = idGenerator(),
          isNewGroup = true,
        )
      }
    }
  }

  fun setName(name: String) {
    draft.update { it.copy(name = name) }
  }

  fun adjustRounds(delta: Int) {
    draft.update { it.copy(rounds = (it.rounds + delta).coerceIn(1, 99)) }
  }

  fun setPinned(pinned: Boolean) {
    draft.update { it.copy(pinnedToQuickAccess = pinned) }
  }

  fun moveItemUp(index: Int) {
    draft.update { current ->
      if (index <= 0 || index >= current.items.size) return@update current
      val mutable = current.items.toMutableList()
      val item = mutable.removeAt(index)
      mutable.add(index - 1, item)
      current.copy(items = mutable)
    }
  }

  fun moveItemDown(index: Int) {
    draft.update { current ->
      if (index < 0 || index >= current.items.lastIndex) return@update current
      val mutable = current.items.toMutableList()
      val item = mutable.removeAt(index)
      mutable.add(index + 1, item)
      current.copy(items = mutable)
    }
  }

  fun removeItem(itemId: String) {
    draft.update { current ->
      current.copy(items = current.items.filterNot { it.id == itemId })
    }
  }

  fun openAddExercise() {
    draft.update {
      it.copy(
        editingExercise = ExerciseTimer(
          id = idGenerator(),
          name = "",
          sets = 3,
          workSeconds = 60,
          restSeconds = 60,
          prepSeconds = 0,
          coolDownSeconds = 0,
        ),
        isAddingNewExercise = true,
      )
    }
  }

  fun openEditExercise(exercise: ExerciseTimer) {
    draft.update {
      it.copy(
        editingExercise = exercise,
        isAddingNewExercise = false,
      )
    }
  }

  fun dismissExerciseEditor() {
    draft.update { it.copy(editingExercise = null, isAddingNewExercise = false) }
  }

  fun saveExercise(exercise: ExerciseTimer) {
    draft.update { current ->
      val updatedList = if (current.isAddingNewExercise) {
        current.items + exercise
      } else {
        current.items.map { if (it.id == exercise.id) exercise else it }
      }
      current.copy(
        items = updatedList,
        editingExercise = null,
        isAddingNewExercise = false,
      )
    }
  }

  fun openAddTimeBlock(defaultName: String, defaultDurationSeconds: Int = 90) {
    draft.update {
      it.copy(
        editingTimeBlock = TimeBlock(
          id = idGenerator(),
          name = defaultName,
          durationSeconds = defaultDurationSeconds,
        ),
        isAddingNewTimeBlock = true,
      )
    }
  }

  fun openEditTimeBlock(block: TimeBlock) {
    draft.update {
      it.copy(
        editingTimeBlock = block,
        isAddingNewTimeBlock = false,
      )
    }
  }

  fun dismissTimeBlockEditor() {
    draft.update { it.copy(editingTimeBlock = null, isAddingNewTimeBlock = false) }
  }

  fun saveTimeBlock(block: TimeBlock) {
    draft.update { current ->
      val updatedList = if (current.isAddingNewTimeBlock) {
        current.items + block
      } else {
        current.items.map { if (it.id == block.id) block else it }
      }
      current.copy(
        items = updatedList,
        editingTimeBlock = null,
        isAddingNewTimeBlock = false,
      )
    }
  }

  fun saveGroup(onSaved: () -> Unit) {
    val current = draft.value
    val trimmedName = current.name.trim()
    if (trimmedName.isEmpty() || current.items.isEmpty()) return

    val group = RoutineGroup(
      id = current.groupId.ifBlank { idGenerator() },
      name = trimmedName,
      rounds = current.rounds,
      pinnedToQuickAccess = current.pinnedToQuickAccess,
      items = current.items,
    )
    viewModelScope.launch {
      workoutRepository.saveGroup(group)
      onSaved()
    }
  }

  companion object {
    fun factory(
      workoutRepository: WorkoutRepository,
      settingsDataStore: SettingsDataStore,
    ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
      @Suppress("UNCHECKED_CAST")
      override fun <T : ViewModel> create(modelClass: Class<T>): T =
        EditGroupViewModel(workoutRepository, settingsDataStore) as T
    }
  }
}
