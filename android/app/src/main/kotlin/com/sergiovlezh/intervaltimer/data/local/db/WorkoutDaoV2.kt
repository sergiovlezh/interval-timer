package com.sergiovlezh.intervaltimer.data.local.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDaoV2 {

  @Query("SELECT * FROM migration_meta_v2 WHERE id = 1")
  suspend fun getMigrationMeta(): MigrationMetaV2Entity?

  @Upsert
  suspend fun upsertMigrationMeta(meta: MigrationMetaV2Entity)

  // Group Types (Tags)
  @Query("SELECT * FROM group_types_v2 ORDER BY sortOrder ASC")
  fun observeGroupTypes(): Flow<List<GroupTypeV2Entity>>

  @Query("SELECT * FROM group_types_v2 ORDER BY sortOrder ASC")
  suspend fun getAllGroupTypes(): List<GroupTypeV2Entity>

  @Query("SELECT * FROM group_types_v2 WHERE id = :id")
  suspend fun getGroupType(id: String): GroupTypeV2Entity?

  @Query("SELECT MAX(sortOrder) FROM group_types_v2")
  suspend fun getMaxGroupTypeSortOrder(): Int?

  @Upsert
  suspend fun upsertGroupType(entity: GroupTypeV2Entity)

  @Upsert
  suspend fun upsertGroupTypes(entities: List<GroupTypeV2Entity>)

  @Query("DELETE FROM group_types_v2 WHERE id = :id")
  suspend fun deleteGroupType(id: String)

  // Library Items
  @Query("SELECT * FROM library_items_v2 ORDER BY sortOrder ASC")
  fun observeLibraryItems(): Flow<List<LibraryItemV2Entity>>

  @Query("SELECT * FROM library_items_v2 ORDER BY sortOrder ASC")
  suspend fun getAllLibraryItems(): List<LibraryItemV2Entity>

  @Query("SELECT * FROM library_items_v2 WHERE id = :id")
  suspend fun getLibraryItem(id: String): LibraryItemV2Entity?

  @Query("SELECT MIN(sortOrder) FROM library_items_v2")
  suspend fun getMinLibrarySortOrder(): Int?

  @Upsert
  suspend fun upsertLibraryItem(entity: LibraryItemV2Entity)

  @Upsert
  suspend fun upsertLibraryItems(entities: List<LibraryItemV2Entity>)

  @Query("DELETE FROM library_items_v2 WHERE id = :id")
  suspend fun deleteLibraryItem(id: String)

  // Routines
  @Query("SELECT * FROM routines_v2 ORDER BY sortOrder ASC")
  fun observeRoutines(): Flow<List<RoutineV2Entity>>

  @Query("SELECT * FROM routines_v2 ORDER BY sortOrder ASC")
  suspend fun getAllRoutines(): List<RoutineV2Entity>

  @Query("SELECT * FROM routines_v2 WHERE id = :id")
  suspend fun getRoutine(id: String): RoutineV2Entity?

  @Query("SELECT MAX(sortOrder) FROM routines_v2")
  suspend fun getMaxRoutineSortOrder(): Int?

  @Upsert
  suspend fun upsertRoutine(entity: RoutineV2Entity)

  @Upsert
  suspend fun upsertRoutines(entities: List<RoutineV2Entity>)

  @Query("DELETE FROM routines_v2 WHERE id = :id")
  suspend fun deleteRoutine(id: String)

  // Legacy custom block types
  @Query("SELECT * FROM custom_block_types_v2 ORDER BY sortOrder ASC")
  fun observeCustomBlockTypes(): Flow<List<CustomBlockTypeV2Entity>>

  @Query("SELECT * FROM custom_block_types_v2 ORDER BY sortOrder ASC")
  suspend fun getAllCustomBlockTypes(): List<CustomBlockTypeV2Entity>

  @Upsert
  suspend fun upsertCustomBlockTypes(entities: List<CustomBlockTypeV2Entity>)

  /** Commits the full v1 -> v2 migration atomically; any failure rolls back leaving v1 intact. */
  @Transaction
  suspend fun commitV1ToV2Migration(
    groupTypes: List<GroupTypeV2Entity>,
    libraryItems: List<LibraryItemV2Entity>,
    routines: List<RoutineV2Entity>,
    customBlockTypes: List<CustomBlockTypeV2Entity>,
    meta: MigrationMetaV2Entity,
  ) {
    if (getMigrationMeta()?.librarySeeded == true) return
    if (groupTypes.isNotEmpty()) upsertGroupTypes(groupTypes)
    if (libraryItems.isNotEmpty()) upsertLibraryItems(libraryItems)
    if (routines.isNotEmpty()) upsertRoutines(routines)
    if (customBlockTypes.isNotEmpty()) upsertCustomBlockTypes(customBlockTypes)
    upsertMigrationMeta(meta)
  }

  /** Atomically deletes a tag and updates affected library items and routines. */
  @Transaction
  suspend fun deleteTagCascadeAtomic(
    tagId: String,
    updatedLibraryItems: List<LibraryItemV2Entity>,
    updatedRoutines: List<RoutineV2Entity>,
  ) {
    deleteGroupType(tagId)
    if (updatedLibraryItems.isNotEmpty()) upsertLibraryItems(updatedLibraryItems)
    if (updatedRoutines.isNotEmpty()) upsertRoutines(updatedRoutines)
  }

  /** Atomically restores a deleted tag and its previous library/routine references (Undo). */
  @Transaction
  suspend fun restoreTagCascadeAtomic(
    tag: GroupTypeV2Entity,
    restoredLibraryItems: List<LibraryItemV2Entity>,
    restoredRoutines: List<RoutineV2Entity>,
  ) {
    upsertGroupType(tag)
    if (restoredLibraryItems.isNotEmpty()) upsertLibraryItems(restoredLibraryItems)
    if (restoredRoutines.isNotEmpty()) upsertRoutines(restoredRoutines)
  }
}
