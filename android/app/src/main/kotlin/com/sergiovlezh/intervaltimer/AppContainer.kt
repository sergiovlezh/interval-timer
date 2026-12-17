package com.sergiovlezh.intervaltimer

import android.content.Context
import androidx.room.Room
import com.sergiovlezh.intervaltimer.data.local.db.IntervalTimerDatabase
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.data.local.prefs.intervalTimerDataStore
import com.sergiovlezh.intervaltimer.data.repository.RoomWorkoutRepository
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepository
import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerEngine
import com.sergiovlezh.intervaltimer.domain.engine.SystemMonotonicClock

/** Manual DI container holding application-scoped storage and timer engine instances. */
class AppContainer(context: Context) {
  private val appContext = context.applicationContext

  private val database: IntervalTimerDatabase = Room.databaseBuilder(
    appContext,
    IntervalTimerDatabase::class.java,
    "interval_timer.db",
  ).build()

  val settingsDataStore: SettingsDataStore = SettingsDataStore(appContext.intervalTimerDataStore)

  val workoutRepository: WorkoutRepository = RoomWorkoutRepository(
    dao = database.workoutDao(),
    settingsDataStore = settingsDataStore,
  )

  val timerEngine: ActiveTimerEngine = ActiveTimerEngine(SystemMonotonicClock)
}
