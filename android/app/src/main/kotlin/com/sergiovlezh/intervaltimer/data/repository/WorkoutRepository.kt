package com.sergiovlezh.intervaltimer.data.repository

import com.sergiovlezh.intervaltimer.data.local.db.WorkoutDao
import com.sergiovlezh.intervaltimer.data.local.db.toDomain
import com.sergiovlezh.intervaltimer.data.local.db.toEntity
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Repository exposing persisted timers and routine groups. */
interface WorkoutRepository {
  val savedTimers: Flow<List<ExerciseTimer>>
  val groups: Flow<List<RoutineGroup>>

  suspend fun seedStarterDataIfNeeded()
  suspend fun saveTimer(timer: ExerciseTimer)
  suspend fun deleteTimer(id: String)
  suspend fun setTimerPinned(id: String, pinned: Boolean)

  suspend fun getGroup(id: String): RoutineGroup?
  suspend fun saveGroup(group: RoutineGroup)
  suspend fun deleteGroup(id: String)
  suspend fun duplicateGroup(id: String, copySuffix: String = "Copy"): RoutineGroup?
  suspend fun setGroupPinned(id: String, pinned: Boolean)
}

/** Room + DataStore implementation of [WorkoutRepository]. */
class RoomWorkoutRepository(
  private val dao: WorkoutDao,
  private val settingsDataStore: SettingsDataStore,
  private val nowEpochMs: () -> Long = System::currentTimeMillis,
  private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : WorkoutRepository {

  override val savedTimers: Flow<List<ExerciseTimer>> =
    dao.observeSavedTimers().map { entities -> entities.map { it.toDomain() } }

  override val groups: Flow<List<RoutineGroup>> =
    dao.observeGroupsWithItems().map { entities ->
      entities.mapNotNull { relation ->
        if (relation.items.isEmpty()) null else relation.toDomain()
      }
    }

  override suspend fun seedStarterDataIfNeeded() {
    if (settingsDataStore.isSeedInitialized()) return
    if (dao.getSavedTimerCount() == 0 && dao.getGroupCount() == 0) {
      saveTimer(
        ExerciseTimer(
          id = STARTER_TIMER_ID,
          name = "Default 3x1:00",
          sets = 3,
          workSeconds = 60,
          restSeconds = 60,
          prepSeconds = 5,
          coolDownSeconds = 0,
          pinnedToQuickAccess = true,
        )
      )
    }
    settingsDataStore.markSeedInitialized()
  }

  override suspend fun saveTimer(timer: ExerciseTimer) {
    val existing = dao.getSavedTimer(timer.id)
    val sortOrder = existing?.sortOrder ?: dao.getSavedTimerCount()
    val createdAt = existing?.createdAtEpochMs ?: nowEpochMs()
    dao.upsertSavedTimer(timer.toEntity(sortOrder = sortOrder, createdAtEpochMs = createdAt))
  }

  override suspend fun deleteTimer(id: String) {
    dao.deleteSavedTimer(id)
  }

  override suspend fun setTimerPinned(id: String, pinned: Boolean) {
    dao.updateTimerPinned(id, pinned)
  }

  override suspend fun getGroup(id: String): RoutineGroup? {
    val relation = dao.getGroupWithItems(id) ?: return null
    return if (relation.items.isEmpty()) null else relation.toDomain()
  }

  override suspend fun saveGroup(group: RoutineGroup) {
    val existing = dao.getGroupWithItems(group.id)?.group
    val sortOrder = existing?.sortOrder ?: dao.getGroupCount()
    val createdAt = existing?.createdAtEpochMs ?: nowEpochMs()
    val groupEntity = group.toEntity(sortOrder = sortOrder, createdAtEpochMs = createdAt)
    val itemEntities = group.items.mapIndexed { position, item ->
      item.toEntity(groupId = group.id, position = position)
    }
    dao.upsertGroupWithItems(groupEntity, itemEntities)
  }

  override suspend fun deleteGroup(id: String) {
    dao.deleteGroup(id)
  }

  override suspend fun duplicateGroup(id: String, copySuffix: String): RoutineGroup? {
    val original = getGroup(id) ?: return null
    val duplicatedItems = original.items.map { item ->
      val freshId = idGenerator()
      when (item) {
        is ExerciseTimer -> item.copy(id = freshId)
        is TimeBlock -> item.copy(id = freshId)
      }
    }
    val duplicated = original.copy(
      id = idGenerator(),
      name = "${original.name} ($copySuffix)",
      pinnedToQuickAccess = false,
      items = duplicatedItems,
    )
    saveGroup(duplicated)
    return duplicated
  }

  override suspend fun setGroupPinned(id: String, pinned: Boolean) {
    dao.updateGroupPinned(id, pinned)
  }

  private companion object {
    const val STARTER_TIMER_ID = "starter-default-3x1"
  }
}
