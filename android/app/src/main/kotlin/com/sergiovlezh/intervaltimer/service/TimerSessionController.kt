package com.sergiovlezh.intervaltimer.service

import android.content.Context
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerEngine
import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerState
import com.sergiovlezh.intervaltimer.domain.engine.StartResult
import com.sergiovlezh.intervaltimer.domain.engine.TimerCueEvent
import com.sergiovlezh.intervaltimer.domain.engine.TimerStatus
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkout
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates [ActiveTimerEngine] ticks, [TimerForegroundService] lifecycle, and [TimerFeedbackManager] cues.
 */
class TimerSessionController(
  context: Context,
  private val engine: ActiveTimerEngine,
  private val settingsDataStore: SettingsDataStore,
  private val feedbackManager: TimerFeedbackManager,
) {
  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  @Volatile
  private var latestSettings: TimerSettings = TimerSettings()

  @Volatile
  private var lastStartedWorkout: ExpandedWorkout? = null

  private var tickJob: Job? = null

  val state: StateFlow<ActiveTimerState> = engine.state

  init {
    scope.launch {
      settingsDataStore.settings.collect { settings ->
        latestSettings = settings
      }
    }
  }

  fun startWorkout(
    workout: ExpandedWorkout,
    forceReplace: Boolean = false,
  ): StartResult {
    val result = engine.start(workout = workout, forceReplace = forceReplace)
    if (result is StartResult.Started) {
      lastStartedWorkout = workout
      ensureTicking()
      TimerForegroundService.start(appContext)
    }
    return result
  }

  fun repeatLastWorkout(): StartResult? {
    val workout = lastStartedWorkout ?: engine.state.value.workout ?: return null
    return startWorkout(workout = workout, forceReplace = true)
  }

  fun pause() {
    engine.pause()
    syncTickLoopToState()
  }

  fun resume() {
    engine.resume()
    syncTickLoopToState()
  }

  fun togglePauseResume() {
    engine.togglePauseResume()
    syncTickLoopToState()
  }

  fun nextInterval() {
    val events = engine.nextInterval()
    dispatchCueEvents(events)
    syncTickLoopToState()
  }

  fun previousInterval() {
    engine.previousInterval()
    syncTickLoopToState()
  }

  fun restartInterval() {
    engine.restartInterval()
    syncTickLoopToState()
  }

  fun jumpToStep(stepIndex: Int) {
    val events = engine.jumpToStep(stepIndex)
    dispatchCueEvents(events)
    syncTickLoopToState()
  }

  fun handleCenterTap() {
    val events = engine.handleCenterTap(latestSettings.centerTapAction)
    dispatchCueEvents(events)
    syncTickLoopToState()
  }

  fun stop() {
    tickJob?.cancel()
    tickJob = null
    engine.stop()
    TimerForegroundService.stop(appContext)
  }

  private fun syncTickLoopToState() {
    when (engine.state.value.status) {
      TimerStatus.RUNNING -> ensureTicking()
      TimerStatus.PAUSED -> {
        tickJob?.cancel()
        tickJob = null
      }
      TimerStatus.IDLE, TimerStatus.COMPLETED -> {
        tickJob?.cancel()
        tickJob = null
        TimerForegroundService.stop(appContext)
      }
    }
  }

  private fun ensureTicking() {
    if (tickJob?.isActive == true) return
    tickJob = scope.launch {
      while (engine.state.value.status == TimerStatus.RUNNING) {
        delay(TICK_INTERVAL_MS)
        val events = engine.tick()
        dispatchCueEvents(events)
        if (engine.state.value.status == TimerStatus.COMPLETED) {
          TimerForegroundService.stop(appContext)
          break
        }
      }
    }
  }

  private fun dispatchCueEvents(events: List<TimerCueEvent>) {
    if (events.isEmpty()) return
    val settings = latestSettings
    for (event in events) {
      when (event) {
        is TimerCueEvent.CountdownBeep -> {
          if (settings.countdownBeepsEnabled) {
            feedbackManager.playCountdownBeep(settings.alertSoundStyle, event.secondsRemaining)
          }
        }
        is TimerCueEvent.PhaseChanged -> {
          feedbackManager.playPhaseChanged(settings.alertSoundStyle, event.step.phase)
          if (settings.vibrationEnabled) {
            feedbackManager.vibratePhaseChange()
          }
        }
        is TimerCueEvent.WorkoutCompleted -> {
          feedbackManager.playWorkoutCompleted(settings.alertSoundStyle)
          if (settings.vibrationEnabled) {
            feedbackManager.vibrateWorkoutComplete()
          }
        }
      }
    }
  }

  private companion object {
    const val TICK_INTERVAL_MS = 50L
  }
}
