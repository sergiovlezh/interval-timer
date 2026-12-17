package com.sergiovlezh.intervaltimer.data.local.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock

const val ITEM_KIND_EXERCISE = "exercise"
const val ITEM_KIND_BLOCK = "block"

/** Persisted single-exercise timer preset. */
@Entity(tableName = "saved_timers")
data class SavedTimerEntity(
  @PrimaryKey val id: String,
  val name: String,
  val sets: Int,
  val workSeconds: Int,
  val restSeconds: Int,
  val prepSeconds: Int,
  val coolDownSeconds: Int,
  val pinnedToQuickAccess: Boolean,
  val sortOrder: Int,
  val createdAtEpochMs: Long,
)

/** Persisted multi-item workout routine group. */
@Entity(tableName = "routine_groups")
data class RoutineGroupEntity(
  @PrimaryKey val id: String,
  val name: String,
  val rounds: Int,
  val pinnedToQuickAccess: Boolean,
  val sortOrder: Int,
  val createdAtEpochMs: Long,
)

/** Ordered child item belonging to a [RoutineGroupEntity]. */
@Entity(
  tableName = "routine_group_items",
  foreignKeys = [
    ForeignKey(
      entity = RoutineGroupEntity::class,
      parentColumns = ["id"],
      childColumns = ["groupId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index("groupId")],
)
data class RoutineGroupItemEntity(
  @PrimaryKey val id: String,
  val groupId: String,
  val position: Int,
  val kind: String,
  val name: String,
  val sets: Int? = null,
  val workSeconds: Int? = null,
  val restSeconds: Int? = null,
  val prepSeconds: Int? = null,
  val coolDownSeconds: Int? = null,
  val durationSeconds: Int? = null,
  @ColumnInfo(defaultValue = "timer")
  val iconName: String = TimeBlock.DEFAULT_BLOCK_ICON,
)

/** Room relation aggregating a [RoutineGroupEntity] with all of its ordered items. */
data class RoutineGroupWithItems(
  @Embedded val group: RoutineGroupEntity,
  @Relation(parentColumn = "id", entityColumn = "groupId")
  val items: List<RoutineGroupItemEntity>,
)
