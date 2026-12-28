package com.sergiovlezh.intervaltimer.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    SavedTimerEntity::class,
    RoutineGroupEntity::class,
    RoutineGroupItemEntity::class,
    GroupTypeV2Entity::class,
    LibraryItemV2Entity::class,
    RoutineV2Entity::class,
    CustomBlockTypeV2Entity::class,
    MigrationMetaV2Entity::class,
  ],
  version = 3,
  exportSchema = false,
)
abstract class IntervalTimerDatabase : RoomDatabase() {
  abstract fun workoutDao(): WorkoutDao
  abstract fun workoutDaoV2(): WorkoutDaoV2

  companion object {
    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          "ALTER TABLE routine_group_items ADD COLUMN iconName TEXT NOT NULL DEFAULT 'timer'"
        )
      }
    }

    /** Additive migration preserving all v1 tables untouched for safe atomic data migration. */
    val MIGRATION_2_3 = object : Migration(2, 3) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `group_types_v2` (
            `id` TEXT NOT NULL,
            `payloadJson` TEXT NOT NULL,
            `sortOrder` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent(),
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `library_items_v2` (
            `id` TEXT NOT NULL,
            `kind` TEXT NOT NULL,
            `payloadJson` TEXT NOT NULL,
            `sortOrder` INTEGER NOT NULL,
            `lastUsedAt` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent(),
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `routines_v2` (
            `id` TEXT NOT NULL,
            `payloadJson` TEXT NOT NULL,
            `sortOrder` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent(),
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `custom_block_types_v2` (
            `id` TEXT NOT NULL,
            `payloadJson` TEXT NOT NULL,
            `sortOrder` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent(),
        )
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS `migration_meta_v2` (
            `id` INTEGER NOT NULL,
            `migratedFromV1` INTEGER NOT NULL,
            `librarySeeded` INTEGER NOT NULL,
            `migratedAtEpochMs` INTEGER NOT NULL,
            PRIMARY KEY(`id`)
          )
          """.trimIndent(),
        )
      }
    }
  }
}
