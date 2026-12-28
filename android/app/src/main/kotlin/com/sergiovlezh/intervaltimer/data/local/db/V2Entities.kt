package com.sergiovlezh.intervaltimer.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Room entity storing a v2 GroupTypeDefinition (Tag) as schema-aligned JSON. */
@Entity(tableName = "group_types_v2")
data class GroupTypeV2Entity(
  @PrimaryKey val id: String,
  val payloadJson: String,
  val sortOrder: Int,
)

/** Room entity storing a v2 LibraryItem (TimeBlockV2 or Level-1 WorkoutGroup) as JSON. */
@Entity(tableName = "library_items_v2")
data class LibraryItemV2Entity(
  @PrimaryKey val id: String,
  val kind: String,
  val payloadJson: String,
  val sortOrder: Int,
  val lastUsedAt: Long,
)

/** Room entity storing a v2 3-zone Routine as JSON. */
@Entity(tableName = "routines_v2")
data class RoutineV2Entity(
  @PrimaryKey val id: String,
  val payloadJson: String,
  val sortOrder: Int,
)

/** Room entity storing a legacy custom BlockTypeDefinition (`bt:*`) as JSON. */
@Entity(tableName = "custom_block_types_v2")
data class CustomBlockTypeV2Entity(
  @PrimaryKey val id: String,
  val payloadJson: String,
  val sortOrder: Int,
)

/** Single-row metadata marker committed atomically at the end of v1 -> v2 migration. */
@Entity(tableName = "migration_meta_v2")
data class MigrationMetaV2Entity(
  @PrimaryKey val id: Int = SINGLETON_ID,
  val migratedFromV1: Boolean,
  val librarySeeded: Boolean,
  val migratedAtEpochMs: Long,
) {
  companion object {
    const val SINGLETON_ID = 1
  }
}
