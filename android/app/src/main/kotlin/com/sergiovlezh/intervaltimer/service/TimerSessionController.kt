package com.sergiovlezh.intervaltimer.service

import android.content.Context
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerEngineV2
import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerStateV2
import com.sergiovlezh.intervaltimer.domain.engine.StartResultV2
import com.sergiovlezh.intervaltimer.domain.engine.TimerCueEventV2
import com.sergiovlezh.intervaltimer.domain.engine.TimerStatus
import com.sergiovlezh.intervaltimer.domain.model.AlertVolume
import com.sergiovlezh.intervaltimer.domain.model.CenterTapAction
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkoutV2
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Coordinates [ActiveTimerEngineV2] ticks, [TimerForegroundService] lifecycle, and [TimerFeedbackManager] cues.
 */
class TimerSessionController(
  context: Context,
  private val engine: ActiveTimerEngineV2,
  private val settingsDataStore: SettingsDataStore,
  private val feedbackManager: TimerFeedbackManager,
) {
  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  @Volatile
  private var latestSettings: TimerSettings = TimerSettings()

  @Volatile
  private var lastStartedWorkout: ExpandedWorkoutV2? = null

  private var tickJob: Job? = null

  val state: StateFlow<ActiveTimerStateV2> = engine.state

  init {
    scope.launch {
      settingsDataStore.settings.collect { settings ->
        latestSettings = settings
        if (!settings.audioDuckingEnabled || settings.alertVolume == AlertVolume.MUTE) {
          feedbackManager.releaseAudioFocus()
        }
      }
    }
  }

  fun startWorkout(
    workout: ExpandedWorkoutV2,
    forceReplace: Boolean = false,
  ): StartResultV2 {
    val result = engine.start(workout = workout, forceReplace = forceReplace)
    if (result is StartResultV2.Started) {
      lastStartedWorkout = workout
      ensureTicking()
      TimerForegroundService.start(appContext)
    }
    return result
  }

  fun repeatLastWorkout(): StartResultV2? {
    val workout = lastStartedWorkout ?: engine.state.value.workout ?: return null
    return startWorkout(workout = workout, forceReplace = true)
  }

  fun pause() {
    val events = engine.pause()
    feedbackManager.releaseAudioFocus()
    dispatchCueEvents(events)
    syncTickLoopToState()
  }

  fun resume() {
    engine.resume()
    syncTickLoopToState()
  }

  fun togglePauseResume() {
    val events = engine.togglePauseResume()
    if (engine.state.value.status != TimerStatus.RUNNING) {
      feedbackManager.releaseAudioFocus()
    }
    dispatchCueEvents(events)
    syncTickLoopToState()
  }

  fun nextInterval() {
    val events = engine.nextInterval()
    dispatchCueEvents(events)
    syncTickLoopToState()
  }

  fun previousInterval() {
    engine.previousInterval()
    feedbackManager.releaseAudioFocus()
    syncTickLoopToState()
  }

  fun restartInterval() {
    engine.restartInterval()
    feedbackManager.releaseAudioFocus()
    syncTickLoopToState()
  }

  fun jumpToStep(stepIndex: Int) {
    val events = engine.jumpToStep(stepIndex)
    dispatchCueEvents(events)
    syncTickLoopToState()
  }

  fun handleCenterTap() {
    val action = latestSettings.centerTapAction
    val events = engine.handleCenterTap(action)
    if (
      (action == CenterTapAction.PAUSE_RESUME && engine.state.value.status == TimerStatus.PAUSED) ||
      action == CenterTapAction.RESTART_INTERVAL
    ) {
      feedbackManager.releaseAudioFocus()
    }
    dispatchCueEvents(events)
    syncTickLoopToState()
  }

  fun stop() {
    tickJob?.cancel()
    tickJob = null
    engine.stop()
    feedbackManager.releaseAudioFocus()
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

  private fun dispatchCueEvents(events: List<TimerCueEventV2>) {
    if (events.isEmpty()) return
    val settings = latestSettings
    for (event in events) {
      when (event) {
        is TimerCueEventV2.CountdownBeep -> {
          if (settings.countdownBeepsEnabled) {
            feedbackManager.playCountdownBeep(
              style = settings.alertSoundStyle,
              volume = settings.alertVolume,
              duckAudio = settings.audioDuckingEnabled,
            )
            if (settings.vibrationEnabled) {
              feedbackManager.vibrateCountdownTick()
            }
          }
        }
        is TimerCueEventV2.PhaseChanged -> {
          feedbackManager.playPhaseChanged(
            style = settings.alertSoundStyle,
            soundProfile = event.step.soundProfile,
            volume = settings.alertVolume,
            duckAudio = settings.audioDuckingEnabled,
          )
          if (settings.vibrationEnabled) {
            feedbackManager.vibratePhaseChange()
          }
        }
        is TimerCueEventV2.WorkoutCompleted -> {
          feedbackManager.playWorkoutCompleted(
            style = settings.alertSoundStyle,
            volume = settings.alertVolume,
            duckAudio = settings.audioDuckingEnabled,
          )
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
