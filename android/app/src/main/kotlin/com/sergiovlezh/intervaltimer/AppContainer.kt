package com.sergiovlezh.intervaltimer

import android.content.Context
import androidx.room.Room
import com.sergiovlezh.intervaltimer.data.local.db.IntervalTimerDatabase
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.data.local.prefs.intervalTimerDataStore
import com.sergiovlezh.intervaltimer.data.repository.RoomWorkoutRepository
import com.sergiovlezh.intervaltimer.data.repository.RoomWorkoutRepositoryV2
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepository
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepositoryV2
import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerEngineV2
import com.sergiovlezh.intervaltimer.domain.engine.SystemMonotonicClock
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import com.sergiovlezh.intervaltimer.service.TimerFeedbackManager
import com.sergiovlezh.intervaltimer.service.TimerSessionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Manual DI container holding application-scoped storage, timer engine, and session controller. */
class AppContainer(context: Context) {
  private val appContext = context.applicationContext
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  private val database: IntervalTimerDatabase = Room.databaseBuilder(
    appContext,
    IntervalTimerDatabase::class.java,
    "interval_timer.db",
  ).addMigrations(
    IntervalTimerDatabase.MIGRATION_1_2,
    IntervalTimerDatabase.MIGRATION_2_3,
  ).build()

  val settingsDataStore: SettingsDataStore = SettingsDataStore(appContext.intervalTimerDataStore)

  val settingsState: StateFlow<TimerSettings> = settingsDataStore.settings.stateIn(
    scope = appScope,
    started = SharingStarted.Eagerly,
    initialValue = TimerSettings(),
  )

  val workoutRepository: WorkoutRepository = RoomWorkoutRepository(
    dao = database.workoutDao(),
    settingsDataStore = settingsDataStore,
  )

  val workoutRepositoryV2: WorkoutRepositoryV2 = RoomWorkoutRepositoryV2(
    daoV1 = database.workoutDao(),
    daoV2 = database.workoutDaoV2(),
  )

  val timerEngine: ActiveTimerEngineV2 = ActiveTimerEngineV2(SystemMonotonicClock)

  val timerFeedbackManager: TimerFeedbackManager = TimerFeedbackManager(appContext)

  val timerSessionController: TimerSessionController = TimerSessionController(
    context = appContext,
    engine = timerEngine,
    settingsDataStore = settingsDataStore,
    feedbackManager = timerFeedbackManager,
  )
}
