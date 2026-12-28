package com.sergiovlezh.intervaltimer.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutDao {

  @Query("SELECT * FROM saved_timers ORDER BY sortOrder ASC, createdAtEpochMs DESC")
  fun observeSavedTimers(): Flow<List<SavedTimerEntity>>

  @Query("SELECT * FROM saved_timers ORDER BY sortOrder ASC, createdAtEpochMs DESC")
  suspend fun getAllSavedTimers(): List<SavedTimerEntity>

  @Query("SELECT MIN(sortOrder) FROM saved_timers")
  suspend fun getMinSavedTimerSortOrder(): Int?

  @Query("SELECT * FROM saved_timers WHERE id = :id")
  suspend fun getSavedTimer(id: String): SavedTimerEntity?

  @Query("SELECT COUNT(*) FROM saved_timers")
  suspend fun getSavedTimerCount(): Int

  @Upsert
  suspend fun upsertSavedTimer(timer: SavedTimerEntity)

  @Query("UPDATE saved_timers SET pinnedToQuickAccess = :pinned WHERE id = :id")
  suspend fun updateTimerPinned(id: String, pinned: Boolean)

  @Query("DELETE FROM saved_timers WHERE id = :id")
  suspend fun deleteSavedTimer(id: String)

  @Transaction
  @Query("SELECT * FROM routine_groups ORDER BY sortOrder ASC, createdAtEpochMs ASC")
  fun observeGroupsWithItems(): Flow<List<RoutineGroupWithItems>>

  @Transaction
  @Query("SELECT * FROM routine_groups ORDER BY sortOrder ASC, createdAtEpochMs ASC")
  suspend fun getAllGroupsWithItems(): List<RoutineGroupWithItems>

  @Transaction
  @Query("SELECT * FROM routine_groups WHERE id = :id")
  suspend fun getGroupWithItems(id: String): RoutineGroupWithItems?

  @Query("SELECT COUNT(*) FROM routine_groups")
  suspend fun getGroupCount(): Int

  @Upsert
  suspend fun upsertGroup(group: RoutineGroupEntity)

  @Query("UPDATE routine_groups SET pinnedToQuickAccess = :pinned WHERE id = :id")
  suspend fun updateGroupPinned(id: String, pinned: Boolean)

  @Query("DELETE FROM routine_group_items WHERE groupId = :groupId")
  suspend fun deleteItemsForGroup(groupId: String)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertGroupItems(items: List<RoutineGroupItemEntity>)

  @Query("DELETE FROM routine_groups WHERE id = :id")
  suspend fun deleteGroup(id: String)

  @Transaction
  suspend fun upsertGroupWithItems(
    group: RoutineGroupEntity,
    items: List<RoutineGroupItemEntity>,
  ) {
    upsertGroup(group)
    deleteItemsForGroup(group.id)
    insertGroupItems(items)
  }
}
