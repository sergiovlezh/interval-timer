package com.sergiovlezh.intervaltimer.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
  entities = [
    SavedTimerEntity::class,
    RoutineGroupEntity::class,
    RoutineGroupItemEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class IntervalTimerDatabase : RoomDatabase() {
  abstract fun workoutDao(): WorkoutDao
}
