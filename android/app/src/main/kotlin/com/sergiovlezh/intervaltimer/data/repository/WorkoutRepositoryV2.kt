package com.sergiovlezh.intervaltimer.data.repository

import com.sergiovlezh.intervaltimer.data.local.db.CustomBlockTypeV2Entity
import com.sergiovlezh.intervaltimer.data.local.db.GroupTypeV2Entity
import com.sergiovlezh.intervaltimer.data.local.db.LibraryItemV2Entity
import com.sergiovlezh.intervaltimer.data.local.db.MigrationMetaV2Entity
import com.sergiovlezh.intervaltimer.data.local.db.RoutineV2Entity
import com.sergiovlezh.intervaltimer.data.local.db.WorkoutDao
import com.sergiovlezh.intervaltimer.data.local.db.WorkoutDaoV2
import com.sergiovlezh.intervaltimer.domain.engine.cloneRoutineWithFreshIds
import com.sergiovlezh.intervaltimer.domain.engine.cloneTreeWithFreshIds
import com.sergiovlezh.intervaltimer.domain.engine.countPinnedQuickAccess
import com.sergiovlezh.intervaltimer.domain.engine.isQuickBuilderCompatible
import com.sergiovlezh.intervaltimer.domain.model.BlockTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.MAX_QUICK_ACCESS_TIMERS
import com.sergiovlezh.intervaltimer.domain.model.Routine
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.V2Json
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface PinResult {
  data object Ok : PinResult
  data object LimitReached : PinResult
  data object NotCompatible : PinResult
  data object NotFound : PinResult
}

data class TagDeleteUndoSnapshot(
  val tagEntity: GroupTypeV2Entity,
  val tag: GroupTypeDefinition,
  val affectedLibraryEntities: List<LibraryItemV2Entity>,
  val affectedRoutineEntities: List<RoutineV2Entity>,
)

/** Repository exposing v2.0 Library, 3-zone Routines, Tags, and legacy custom block types. */
interface WorkoutRepositoryV2 {
  val groupTypes: Flow<List<GroupTypeDefinition>>
  val library: Flow<List<LibraryItem>>
  val routines: Flow<List<Routine>>
  val customBlockTypes: Flow<List<BlockTypeDefinition>>

  /** Idempotently migrates v1 tables (or seeds clean-install defaults) in one atomic transaction. */
  suspend fun ensureMigratedAndSeeded(): Boolean

  // Library
  suspend fun getLibraryItem(id: String): LibraryItem?
  suspend fun saveLibraryItem(item: LibraryItem)
  suspend fun deleteLibraryItem(id: String)
  suspend fun setLibraryItemPinned(id: String, pinned: Boolean): PinResult
  suspend fun touchLibraryItemUsed(id: String)
  suspend fun duplicateLibraryItem(id: String, baseDisplayName: String, copySuffix: String): LibraryItem?

  // Routines
  suspend fun getRoutine(id: String): Routine?
  suspend fun saveRoutine(routine: Routine)
  suspend fun deleteRoutine(id: String)
  suspend fun duplicateRoutine(id: String, copySuffix: String): Routine?

  // Tags (GroupTypeDefinition)
  suspend fun saveGroupType(tag: GroupTypeDefinition)
  suspend fun deleteGroupTypeWithUndoSnapshot(id: String): TagDeleteUndoSnapshot?
  suspend fun restoreTagDeleteSnapshot(snapshot: TagDeleteUndoSnapshot)
}

class RoomWorkoutRepositoryV2(
  private val daoV1: WorkoutDao,
  private val daoV2: WorkoutDaoV2,
  private val nowEpochMs: () -> Long = System::currentTimeMillis,
  private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) : WorkoutRepositoryV2 {

  private val migrationMutex = Mutex()

  override val groupTypes: Flow<List<GroupTypeDefinition>> =
    daoV2.observeGroupTypes().map { list ->
      list.mapNotNull { runCatching { V2Json.decodeFromString<GroupTypeDefinition>(it.payloadJson) }.getOrNull() }
    }

  override val library: Flow<List<LibraryItem>> =
    daoV2.observeLibraryItems().map { list ->
      list.mapNotNull { runCatching { decodeAndSanitizeLibraryItem(it.payloadJson) }.getOrNull() }
    }

  override val routines: Flow<List<Routine>> =
    daoV2.observeRoutines().map { list ->
      list.mapNotNull { runCatching { decodeAndSanitizeRoutine(it.payloadJson) }.getOrNull() }
    }

  override val customBlockTypes: Flow<List<BlockTypeDefinition>> =
    daoV2.observeCustomBlockTypes().map { list ->
      list.mapNotNull { runCatching { V2Json.decodeFromString<BlockTypeDefinition>(it.payloadJson) }.getOrNull() }
    }

  override suspend fun ensureMigratedAndSeeded(): Boolean = migrationMutex.withLock {
    if (daoV2.getMigrationMeta()?.librarySeeded == true) return true
    return runCatching {
      val v1Timers = daoV1.getAllSavedTimers()
      val v1Groups = daoV1.getAllGroupsWithItems()
      val snapshot = migrateV1ToV2(
        v1Timers = v1Timers,
        v1Groups = v1Groups,
        idGenerator = idGenerator,
        nowEpochMs = nowEpochMs,
      )
      val now = nowEpochMs()
      val groupTypeEntities = snapshot.groupTypes.mapIndexed { idx, gt ->
        GroupTypeV2Entity(
          id = gt.id,
          payloadJson = V2Json.encodeToString(GroupTypeDefinition.serializer(), gt),
          sortOrder = idx,
        )
      }
      val libraryEntities = snapshot.library.mapIndexed { idx, item ->
        item.toEntity(sortOrder = idx, fallbackNow = now)
      }
      val routineEntities = snapshot.routines.mapIndexed { idx, routine ->
        RoutineV2Entity(
          id = routine.id,
          payloadJson = encodeRoutine(routine),
          sortOrder = idx,
        )
      }
      val customBlockTypeEntities = snapshot.customBlockTypes.mapIndexed { idx, bt ->
        CustomBlockTypeV2Entity(
          id = bt.id,
          payloadJson = V2Json.encodeToString(BlockTypeDefinition.serializer(), bt),
          sortOrder = idx,
        )
      }
      daoV2.commitV1ToV2Migration(
        groupTypes = groupTypeEntities,
        libraryItems = libraryEntities,
        routines = routineEntities,
        customBlockTypes = customBlockTypeEntities,
        meta = MigrationMetaV2Entity(
          migratedFromV1 = snapshot.migratedFromV1,
          librarySeeded = true,
          migratedAtEpochMs = now,
        ),
      )
      true
    }.getOrDefault(false)
  }

  override suspend fun getLibraryItem(id: String): LibraryItem? =
    daoV2.getLibraryItem(id)?.let { runCatching { decodeAndSanitizeLibraryItem(it.payloadJson) }.getOrNull() }

  override suspend fun saveLibraryItem(item: LibraryItem) {
    val existing = daoV2.getLibraryItem(item.id)
    val now = nowEpochMs()
    val sanitized = when (val clean = sanitizeNode(item)) {
      is WorkoutGroup -> clean.copy(
        pinnedToQuickAccess = clean.pinnedToQuickAccess && isQuickBuilderCompatible(clean),
        lastUsedAt = clean.lastUsedAt ?: now,
      )
      is TimeBlockV2 -> clean.copy(lastUsedAt = clean.lastUsedAt ?: now)
    }
    val sortOrder = existing?.sortOrder ?: ((daoV2.getMinLibrarySortOrder() ?: 0) - 1)
    daoV2.upsertLibraryItem(sanitized.toEntity(sortOrder = sortOrder, fallbackNow = now))
  }

  override suspend fun deleteLibraryItem(id: String) {
    daoV2.deleteLibraryItem(id)
  }

  override suspend fun setLibraryItemPinned(id: String, pinned: Boolean): PinResult {
    val entity = daoV2.getLibraryItem(id) ?: return PinResult.NotFound
    val item = decodeAndSanitizeLibraryItem(entity.payloadJson)
    if (item !is WorkoutGroup || !isQuickBuilderCompatible(item)) {
      return PinResult.NotCompatible
    }
    if (pinned && !item.pinnedToQuickAccess) {
      val allLibrary = daoV2.getAllLibraryItems()
        .mapNotNull { runCatching { decodeAndSanitizeLibraryItem(it.payloadJson) }.getOrNull() }
      if (countPinnedQuickAccess(allLibrary) >= MAX_QUICK_ACCESS_TIMERS) {
        return PinResult.LimitReached
      }
    }
    val updated = item.copy(pinnedToQuickAccess = pinned)
    daoV2.upsertLibraryItem(
      updated.toEntity(sortOrder = entity.sortOrder, fallbackNow = entity.lastUsedAt),
    )
    return PinResult.Ok
  }

  override suspend fun touchLibraryItemUsed(id: String) {
    val entity = daoV2.getLibraryItem(id) ?: return
    val item = decodeAndSanitizeLibraryItem(entity.payloadJson)
    val now = nowEpochMs()
    val updated = when (item) {
      is WorkoutGroup -> item.copy(lastUsedAt = now)
      is TimeBlockV2 -> item.copy(lastUsedAt = now)
    }
    daoV2.upsertLibraryItem(updated.toEntity(sortOrder = entity.sortOrder, fallbackNow = now))
  }

  override suspend fun duplicateLibraryItem(id: String, baseDisplayName: String, copySuffix: String): LibraryItem? {
    val original = getLibraryItem(id) ?: return null
    val cloned = cloneTreeWithFreshIds(original, idGenerator)
    val now = nowEpochMs()
    val copyName = if (baseDisplayName.isNotBlank()) "$baseDisplayName ($copySuffix)" else ""
    val copyItem: LibraryItem = when (cloned) {
      is WorkoutGroup -> cloned.copy(name = copyName, pinnedToQuickAccess = false, lastUsedAt = now)
      is TimeBlockV2 -> cloned.copy(name = copyName, defaultNameKey = null, lastUsedAt = now)
    }
    saveLibraryItem(copyItem)
    return copyItem
  }

  override suspend fun getRoutine(id: String): Routine? =
    daoV2.getRoutine(id)?.let { runCatching { decodeAndSanitizeRoutine(it.payloadJson) }.getOrNull() }

  override suspend fun saveRoutine(routine: Routine) {
    val existing = daoV2.getRoutine(routine.id)
    val sortOrder = existing?.sortOrder ?: ((daoV2.getMaxRoutineSortOrder() ?: -1) + 1)
    daoV2.upsertRoutine(
      RoutineV2Entity(
        id = routine.id,
        payloadJson = encodeRoutine(routine),
        sortOrder = sortOrder,
      ),
    )
  }

  override suspend fun deleteRoutine(id: String) {
    daoV2.deleteRoutine(id)
  }

  override suspend fun duplicateRoutine(id: String, copySuffix: String): Routine? {
    val original = getRoutine(id) ?: return null
    val cloned = cloneRoutineWithFreshIds(original, idGenerator).copy(
      name = "${original.name} ($copySuffix)",
    )
    saveRoutine(cloned)
    return cloned
  }

  override suspend fun saveGroupType(tag: GroupTypeDefinition) {
    val existing = daoV2.getGroupType(tag.id)
    val trimmedName = tag.name.trim().take(32)
    val cleanTag = tag.copy(
      name = trimmedName,
      defaultNameKey = if (trimmedName.isNotEmpty()) null else tag.defaultNameKey,
    )
    val sortOrder = existing?.sortOrder ?: ((daoV2.getMaxGroupTypeSortOrder() ?: -1) + 1)
    daoV2.upsertGroupType(
      GroupTypeV2Entity(
        id = cleanTag.id,
        payloadJson = V2Json.encodeToString(GroupTypeDefinition.serializer(), cleanTag),
        sortOrder = sortOrder,
      ),
    )
  }

  override suspend fun deleteGroupTypeWithUndoSnapshot(id: String): TagDeleteUndoSnapshot? {
    val tagEntity = daoV2.getGroupType(id) ?: return null
    val tag = V2Json.decodeFromString<GroupTypeDefinition>(tagEntity.payloadJson)

    val allLibEntities = daoV2.getAllLibraryItems()
    val allRoutineEntities = daoV2.getAllRoutines()
    val allLib = allLibEntities.map { decodeAndSanitizeLibraryItem(it.payloadJson) }
    val allRoutines = allRoutineEntities.map { decodeAndSanitizeRoutine(it.payloadJson) }

    val cascaded = deleteGroupTypeAndCascade(
      removedId = id,
      groupTypes = listOf(tag),
      library = allLib,
      routines = allRoutines,
    )

    val affectedLibPrev = mutableListOf<LibraryItemV2Entity>()
    val affectedLibNext = mutableListOf<LibraryItemV2Entity>()
    allLibEntities.forEachIndexed { idx, entity ->
      if (allLib[idx] != cascaded.library[idx]) {
        affectedLibPrev.add(entity)
        affectedLibNext.add(
          cascaded.library[idx].toEntity(sortOrder = entity.sortOrder, fallbackNow = entity.lastUsedAt),
        )
      }
    }

    val affectedRoutinePrev = mutableListOf<RoutineV2Entity>()
    val affectedRoutineNext = mutableListOf<RoutineV2Entity>()
    allRoutineEntities.forEachIndexed { idx, entity ->
      if (allRoutines[idx] != cascaded.routines[idx]) {
        affectedRoutinePrev.add(entity)
        affectedRoutineNext.add(
          RoutineV2Entity(
            id = entity.id,
            payloadJson = encodeRoutine(cascaded.routines[idx]),
            sortOrder = entity.sortOrder,
          ),
        )
      }
    }

    daoV2.deleteTagCascadeAtomic(
      tagId = id,
      updatedLibraryItems = affectedLibNext,
      updatedRoutines = affectedRoutineNext,
    )
    return TagDeleteUndoSnapshot(
      tagEntity = tagEntity,
      tag = tag,
      affectedLibraryEntities = affectedLibPrev,
      affectedRoutineEntities = affectedRoutinePrev,
    )
  }

  override suspend fun restoreTagDeleteSnapshot(snapshot: TagDeleteUndoSnapshot) {
    daoV2.restoreTagCascadeAtomic(
      tag = snapshot.tagEntity,
      restoredLibraryItems = snapshot.affectedLibraryEntities,
      restoredRoutines = snapshot.affectedRoutineEntities,
    )
  }

  private fun LibraryItem.toEntity(sortOrder: Int, fallbackNow: Long): LibraryItemV2Entity {
    val kind = if (this is WorkoutGroup) "group" else "block"
    val usedAt = when (this) {
      is WorkoutGroup -> lastUsedAt ?: fallbackNow
      is TimeBlockV2 -> lastUsedAt ?: fallbackNow
    }
    return LibraryItemV2Entity(
      id = id,
      kind = kind,
      payloadJson = encodeLibraryItem(this),
      sortOrder = sortOrder,
      lastUsedAt = usedAt,
    )
  }
}
