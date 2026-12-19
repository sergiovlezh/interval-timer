package com.sergiovlezh.intervaltimer.domain.engine

import com.sergiovlezh.intervaltimer.domain.model.CenterTapAction
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkout
import com.sergiovlezh.intervaltimer.domain.model.IntervalStep
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Lifecycle status of the single active workout timer. */
enum class TimerStatus {
  IDLE,
  RUNNING,
  PAUSED,
  COMPLETED,
}

/** One-shot audio/haptic cue emitted by [ActiveTimerEngine]. */
sealed interface TimerCueEvent {
  data class CountdownBeep(val secondsRemaining: Int) : TimerCueEvent
  data class PhaseChanged(val step: IntervalStep) : TimerCueEvent
  data class WorkoutCompleted(val workout: ExpandedWorkout) : TimerCueEvent
}

/** Result of attempting to start a new workout session. */
sealed interface StartResult {
  data class Started(val state: ActiveTimerState) : StartResult
  data class ActiveSessionConflict(val activeWorkoutTitle: String) : StartResult
}

/** Immutable snapshot of the active timer engine. */
data class ActiveTimerState(
  val status: TimerStatus = TimerStatus.IDLE,
  val workout: ExpandedWorkout? = null,
  val currentStepIndex: Int = 0,
  val phaseEndRealtimeMs: Long? = null,
  val remainingInStepMs: Long = 0L,
  val totalRemainingMs: Long = 0L,
  val lastAnnouncedCountdownSecond: Int? = null,
) {
  val isActive: Boolean
    get() = status == TimerStatus.RUNNING || status == TimerStatus.PAUSED

  val currentStep: IntervalStep?
    get() = workout?.steps?.getOrNull(currentStepIndex)

  val nextStep: IntervalStep?
    get() = workout?.steps?.getOrNull(currentStepIndex + 1)

  val isGroup: Boolean
    get() = workout?.isGroup == true

  val displayStepSeconds: Int
    get() = millisToDisplaySeconds(remainingInStepMs)

  val displayTotalRemainingSeconds: Int
    get() = millisToDisplaySeconds(totalRemainingMs)

  val stepRemainingFraction: Float
    get() {
      val step = currentStep ?: return 0f
      if (step.durationMs <= 0L) return 0f
      return (remainingInStepMs.toFloat() / step.durationMs.toFloat()).coerceIn(0f, 1f)
    }
}

/**
 * Timestamp-driven interval timer state machine enforcing a single active workout and zero-drift
 * phase rollovers via [MonotonicClock].
 */
class ActiveTimerEngine(
  private val clock: MonotonicClock = SystemMonotonicClock,
) {
  private val _state = MutableStateFlow(ActiveTimerState())
  val state: StateFlow<ActiveTimerState> = _state.asStateFlow()

  fun start(
    workout: ExpandedWorkout,
    forceReplace: Boolean = false,
  ): StartResult {
    val current = _state.value
    if (current.isActive && !forceReplace) {
      return StartResult.ActiveSessionConflict(current.workout?.title.orEmpty())
    }

    val nowMs = clock.elapsedRealtimeMs()
    val firstStep = workout.steps.first()
    val nextState = ActiveTimerState(
      status = TimerStatus.RUNNING,
      workout = workout,
      currentStepIndex = 0,
      phaseEndRealtimeMs = nowMs + firstStep.durationMs,
      remainingInStepMs = firstStep.durationMs,
      totalRemainingMs = workout.totalDurationMs,
      lastAnnouncedCountdownSecond = null,
    )
    _state.value = nextState
    return StartResult.Started(nextState)
  }

  fun tick(): List<TimerCueEvent> {
    val current = _state.value
    val workout = current.workout ?: return emptyList()
    val initialEndMs = current.phaseEndRealtimeMs ?: return emptyList()
    if (current.status != TimerStatus.RUNNING) return emptyList()

    val nowMs = clock.elapsedRealtimeMs()
    var stepIndex = current.currentStepIndex
    var endMs = initialEndMs
    var lastAnnounced = current.lastAnnouncedCountdownSecond
    var advanced = false

    while (nowMs >= endMs) {
      if (stepIndex + 1 >= workout.steps.size) {
        _state.value = current.copy(
          status = TimerStatus.COMPLETED,
          currentStepIndex = workout.steps.lastIndex,
          phaseEndRealtimeMs = null,
          remainingInStepMs = 0L,
          totalRemainingMs = 0L,
          lastAnnouncedCountdownSecond = null,
        )
        return listOf(TimerCueEvent.WorkoutCompleted(workout))
      }
      stepIndex += 1
      endMs += workout.steps[stepIndex].durationMs
      lastAnnounced = null
      advanced = true
    }

    val events = mutableListOf<TimerCueEvent>()
    if (advanced) {
      events += TimerCueEvent.PhaseChanged(workout.steps[stepIndex])
    }

    val remainingMs = (endMs - nowMs).coerceAtLeast(0L)
    val totalRemaining = remainingMs + futureStepsDurationMs(workout, stepIndex)
    val displaySec = millisToDisplaySeconds(remainingMs)
    if (displaySec in 1..3 && displaySec != lastAnnounced) {
      events += TimerCueEvent.CountdownBeep(displaySec)
      lastAnnounced = displaySec
    }

    _state.value = current.copy(
      currentStepIndex = stepIndex,
      phaseEndRealtimeMs = endMs,
      remainingInStepMs = remainingMs,
      totalRemainingMs = totalRemaining,
      lastAnnouncedCountdownSecond = lastAnnounced,
    )
    return events
  }

  fun pause() {
    if (_state.value.status != TimerStatus.RUNNING) return
    tick()
    val refreshed = _state.value
    if (refreshed.status != TimerStatus.RUNNING) return
    val workout = refreshed.workout ?: return
    val endMs = refreshed.phaseEndRealtimeMs ?: return
    val remainingMs = (endMs - clock.elapsedRealtimeMs()).coerceAtLeast(0L)
    _state.value = refreshed.copy(
      status = TimerStatus.PAUSED,
      phaseEndRealtimeMs = null,
      remainingInStepMs = remainingMs,
      totalRemainingMs = remainingMs + futureStepsDurationMs(workout, refreshed.currentStepIndex),
    )
  }

  fun resume() {
    val current = _state.value
    if (current.status != TimerStatus.PAUSED) return
    val nowMs = clock.elapsedRealtimeMs()
    _state.value = current.copy(
      status = TimerStatus.RUNNING,
      phaseEndRealtimeMs = nowMs + current.remainingInStepMs,
    )
  }

  fun togglePauseResume() {
    when (_state.value.status) {
      TimerStatus.RUNNING -> pause()
      TimerStatus.PAUSED -> resume()
      TimerStatus.IDLE, TimerStatus.COMPLETED -> Unit
    }
  }

  fun nextInterval(): List<TimerCueEvent> {
    val current = _state.value
    if (!current.isActive) return emptyList()
    val workout = current.workout ?: return emptyList()

    val nextIndex = current.currentStepIndex + 1
    if (nextIndex >= workout.steps.size) {
      _state.value = current.copy(
        status = TimerStatus.COMPLETED,
        currentStepIndex = workout.steps.lastIndex,
        phaseEndRealtimeMs = null,
        remainingInStepMs = 0L,
        totalRemainingMs = 0L,
        lastAnnouncedCountdownSecond = null,
      )
      return listOf(TimerCueEvent.WorkoutCompleted(workout))
    }

    val nextStep = workout.steps[nextIndex]
    jumpToStep(current, workout, nextIndex, nextStep)
    return listOf(TimerCueEvent.PhaseChanged(nextStep))
  }

  fun previousInterval() {
    val current = _state.value
    if (!current.isActive) return
    val workout = current.workout ?: return

    val prevIndex = (current.currentStepIndex - 1).coerceAtLeast(0)
    val prevStep = workout.steps[prevIndex]
    jumpToStep(current, workout, prevIndex, prevStep)
  }

  fun restartInterval() {
    val current = _state.value
    if (!current.isActive) return
    val workout = current.workout ?: return
    val step = workout.steps.getOrNull(current.currentStepIndex) ?: return
    jumpToStep(current, workout, current.currentStepIndex, step)
  }

  fun jumpToStep(stepIndex: Int): List<TimerCueEvent> {
    val current = _state.value
    if (!current.isActive) return emptyList()
    val workout = current.workout ?: return emptyList()
    val targetStep = workout.steps.getOrNull(stepIndex) ?: return emptyList()
    if (stepIndex == current.currentStepIndex) return emptyList()

    jumpToStep(current, workout, stepIndex, targetStep)
    return listOf(TimerCueEvent.PhaseChanged(targetStep))
  }

  fun stop() {
    _state.value = ActiveTimerState()
  }

  fun handleCenterTap(action: CenterTapAction): List<TimerCueEvent> =
    when (action) {
      CenterTapAction.PAUSE_RESUME -> {
        togglePauseResume()
        emptyList()
      }
      CenterTapAction.NEXT_INTERVAL -> nextInterval()
      CenterTapAction.RESTART_INTERVAL -> {
        restartInterval()
        emptyList()
      }
      CenterTapAction.NONE -> emptyList()
    }

  private fun jumpToStep(
    current: ActiveTimerState,
    workout: ExpandedWorkout,
    targetIndex: Int,
    targetStep: IntervalStep,
  ) {
    val stepDurationMs = targetStep.durationMs
    val newEndMs = if (current.status == TimerStatus.RUNNING) {
      clock.elapsedRealtimeMs() + stepDurationMs
    } else {
      null
    }
    _state.value = current.copy(
      currentStepIndex = targetIndex,
      phaseEndRealtimeMs = newEndMs,
      remainingInStepMs = stepDurationMs,
      totalRemainingMs = stepDurationMs + futureStepsDurationMs(workout, targetIndex),
      lastAnnouncedCountdownSecond = null,
    )
  }

  private fun futureStepsDurationMs(
    workout: ExpandedWorkout,
    currentStepIndex: Int,
  ): Long {
    if (currentStepIndex + 1 >= workout.steps.size) return 0L
    var sum = 0L
    for (i in (currentStepIndex + 1) until workout.steps.size) {
      sum += workout.steps[i].durationMs
    }
    return sum
  }
}
