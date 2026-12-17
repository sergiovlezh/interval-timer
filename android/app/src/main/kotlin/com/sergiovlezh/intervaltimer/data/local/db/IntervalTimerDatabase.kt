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
  ],
  version = 2,
  exportSchema = false,
)
abstract class IntervalTimerDatabase : RoomDatabase() {
  abstract fun workoutDao(): WorkoutDao

  companion object {
    val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          "ALTER TABLE routine_group_items ADD COLUMN iconName TEXT NOT NULL DEFAULT 'timer'"
        )
      }
    }
  }
}
