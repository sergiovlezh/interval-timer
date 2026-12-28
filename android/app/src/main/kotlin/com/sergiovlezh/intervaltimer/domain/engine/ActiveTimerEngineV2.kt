package com.sergiovlezh.intervaltimer.domain.engine

import com.sergiovlezh.intervaltimer.domain.model.CenterTapAction
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkoutV2
import com.sergiovlezh.intervaltimer.domain.model.IntervalStepV2
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface TimerCueEventV2 {
  data class CountdownBeep(val secondsRemaining: Int) : TimerCueEventV2
  data class PhaseChanged(val step: IntervalStepV2) : TimerCueEventV2
  data class WorkoutCompleted(val workout: ExpandedWorkoutV2) : TimerCueEventV2
}

sealed interface StartResultV2 {
  data class Started(val state: ActiveTimerStateV2) : StartResultV2
  data class ActiveSessionConflict(val activeWorkoutTitle: String) : StartResultV2
}

data class ActiveTimerStateV2(
  val status: TimerStatus = TimerStatus.IDLE,
  val workout: ExpandedWorkoutV2? = null,
  val currentStepIndex: Int = 0,
  val phaseEndRealtimeMs: Long? = null,
  val stepStartRealtimeMs: Long? = null,
  val elapsedInStepMs: Long = 0L,
  val remainingInStepMs: Long = 0L,
  val totalRemainingMs: Long = 0L,
  val lastAnnouncedCountdownSecond: Int? = null,
  val stepActualElapsedMs: List<Long> = emptyList(),
) {
  val isActive: Boolean
    get() = status == TimerStatus.RUNNING || status == TimerStatus.PAUSED

  fun actualStepSeconds(index: Int): Int =
    ((stepActualElapsedMs.getOrNull(index) ?: 0L).coerceAtLeast(0L) / 1000L).toInt()

  val actualTotalDurationSeconds: Int
    get() = stepActualElapsedMs.indices.sumOf { actualStepSeconds(it) }

  val currentStep: IntervalStepV2?
    get() = workout?.steps?.getOrNull(currentStepIndex)

  val nextStep: IntervalStepV2?
    get() = workout?.steps?.getOrNull(currentStepIndex + 1)

  val displayStepSeconds: Int
    get() = if (currentStep?.manualAdvance == true) {
      (elapsedInStepMs.coerceAtLeast(0L) / 1000L).toInt()
    } else {
      millisToDisplaySeconds(remainingInStepMs)
    }

  val displayTotalRemainingSeconds: Int
    get() = millisToDisplaySeconds(totalRemainingMs)

  val stepRemainingFraction: Float
    get() {
      val step = currentStep ?: return 0f
      if (step.manualAdvance) return 1f
      if (step.durationMs <= 0L) return 0f
      return (remainingInStepMs.toFloat() / step.durationMs.toFloat()).coerceIn(0f, 1f)
    }

  val hasRemainingEstimatedSteps: Boolean
    get() {
      val steps = workout?.steps ?: return false
      for (i in currentStepIndex until steps.size) {
        if (steps[i].manualAdvance) return true
      }
      return false
    }
}

/**
 * Timestamp-driven v2.0 interval timer state machine supporting manual-advance count-up steps,
 * solid ring fraction, zero-drift phase rollovers, and single-active-session enforcement.
 */
class ActiveTimerEngineV2(
  private val clock: MonotonicClock = SystemMonotonicClock,
) {
  private val _state = MutableStateFlow(ActiveTimerStateV2())
  val state: StateFlow<ActiveTimerStateV2> = _state.asStateFlow()

  fun start(workout: ExpandedWorkoutV2, forceReplace: Boolean = false): StartResultV2 {
    require(workout.steps.isNotEmpty()) { "Cannot start workout with zero steps" }
    val current = _state.value
    if (current.isActive && !forceReplace) {
      return StartResultV2.ActiveSessionConflict(current.workout?.title.orEmpty())
    }

    val nowMs = clock.elapsedRealtimeMs()
    val firstStep = workout.steps[0]
    val isManual = firstStep.manualAdvance
    val nextState = ActiveTimerStateV2(
      status = TimerStatus.RUNNING,
      workout = workout,
      currentStepIndex = 0,
      phaseEndRealtimeMs = if (isManual) null else nowMs + firstStep.durationMs,
      stepStartRealtimeMs = if (isManual) nowMs else null,
      elapsedInStepMs = 0L,
      remainingInStepMs = firstStep.durationMs,
      totalRemainingMs = workout.totalDurationMs,
      lastAnnouncedCountdownSecond = null,
      stepActualElapsedMs = List(workout.steps.size) { 0L },
    )
    _state.value = nextState
    return StartResultV2.Started(nextState)
  }

  fun tick(): List<TimerCueEventV2> {
    val current = _state.value
    val workout = current.workout ?: return emptyList()
    if (current.status != TimerStatus.RUNNING) return emptyList()

    val nowMs = clock.elapsedRealtimeMs()
    val currentStep = workout.steps.getOrNull(current.currentStepIndex)

    // Manual-advance steps count up indefinitely and never auto-advance or beep 3-2-1.
    if (currentStep?.manualAdvance == true) {
      val startMs = current.stepStartRealtimeMs ?: nowMs
      val elapsedMs = (nowMs - startMs).coerceAtLeast(0L)
      val remainingMs = (currentStep.durationMs - elapsedMs).coerceAtLeast(0L)
      _state.value = current.copy(
        phaseEndRealtimeMs = null,
        stepStartRealtimeMs = startMs,
        elapsedInStepMs = elapsedMs,
        remainingInStepMs = remainingMs,
        totalRemainingMs = remainingMs + futureStepsDurationMs(workout, current.currentStepIndex),
        lastAnnouncedCountdownSecond = null,
      )
      return emptyList()
    }

    val initialEndMs = current.phaseEndRealtimeMs ?: return emptyList()
    var stepIndex = current.currentStepIndex
    var endMs = initialEndMs
    var lastAnnounced = current.lastAnnouncedCountdownSecond
    var actual = current.stepActualElapsedMs
    var advanced = false

    while (nowMs >= endMs) {
      actual = addElapsed(actual, stepIndex, workout.steps[stepIndex].durationMs)
      if (stepIndex + 1 >= workout.steps.size) {
        _state.value = current.copy(
          status = TimerStatus.COMPLETED,
          currentStepIndex = workout.steps.lastIndex,
          phaseEndRealtimeMs = null,
          stepStartRealtimeMs = null,
          elapsedInStepMs = 0L,
          remainingInStepMs = 0L,
          totalRemainingMs = 0L,
          lastAnnouncedCountdownSecond = null,
          stepActualElapsedMs = actual,
        )
        return listOf(TimerCueEventV2.WorkoutCompleted(workout))
      }

      val transitionMs = endMs
      stepIndex += 1
      val nextStep = workout.steps[stepIndex]
      lastAnnounced = null
      advanced = true

      // Stop rolling over immediately when entering a manual-advance step.
      if (nextStep.manualAdvance) {
        val elapsedMs = (nowMs - transitionMs).coerceAtLeast(0L)
        val remainingMs = (nextStep.durationMs - elapsedMs).coerceAtLeast(0L)
        _state.value = current.copy(
          currentStepIndex = stepIndex,
          phaseEndRealtimeMs = null,
          stepStartRealtimeMs = transitionMs,
          elapsedInStepMs = elapsedMs,
          remainingInStepMs = remainingMs,
          totalRemainingMs = remainingMs + futureStepsDurationMs(workout, stepIndex),
          lastAnnouncedCountdownSecond = null,
          stepActualElapsedMs = actual,
        )
        return listOf(TimerCueEventV2.PhaseChanged(nextStep))
      }

      endMs += nextStep.durationMs
    }

    val events = mutableListOf<TimerCueEventV2>()
    if (advanced) {
      events.add(TimerCueEventV2.PhaseChanged(workout.steps[stepIndex]))
    }

    val remainingMs = (endMs - nowMs).coerceAtLeast(0L)
    val totalRemainingMs = remainingMs + futureStepsDurationMs(workout, stepIndex)
    val displaySec = millisToDisplaySeconds(remainingMs)
    if (displaySec in 1..3 && displaySec != lastAnnounced) {
      events.add(TimerCueEventV2.CountdownBeep(displaySec))
      lastAnnounced = displaySec
    }

    _state.value = current.copy(
      currentStepIndex = stepIndex,
      phaseEndRealtimeMs = endMs,
      stepStartRealtimeMs = null,
      elapsedInStepMs = (workout.steps[stepIndex].durationMs - remainingMs).coerceAtLeast(0L),
      remainingInStepMs = remainingMs,
      totalRemainingMs = totalRemainingMs,
      lastAnnouncedCountdownSecond = lastAnnounced,
      stepActualElapsedMs = actual,
    )
    return events
  }

  fun pause(): List<TimerCueEventV2> {
    if (_state.value.status != TimerStatus.RUNNING) return emptyList()
    val events = tick()
    val refreshed = _state.value
    val workout = refreshed.workout ?: return events
    if (refreshed.status != TimerStatus.RUNNING) return events

    val step = workout.steps.getOrNull(refreshed.currentStepIndex)
    val nowMs = clock.elapsedRealtimeMs()

    if (step?.manualAdvance == true) {
      val elapsedMs = (nowMs - (refreshed.stepStartRealtimeMs ?: nowMs)).coerceAtLeast(0L)
      val remainingMs = (step.durationMs - elapsedMs).coerceAtLeast(0L)
      _state.value = refreshed.copy(
        status = TimerStatus.PAUSED,
        phaseEndRealtimeMs = null,
        stepStartRealtimeMs = null,
        elapsedInStepMs = elapsedMs,
        remainingInStepMs = remainingMs,
        totalRemainingMs = remainingMs + futureStepsDurationMs(workout, refreshed.currentStepIndex),
      )
      return events
    }

    val endMs = refreshed.phaseEndRealtimeMs ?: return events
    val remainingMs = (endMs - nowMs).coerceAtLeast(0L)
    _state.value = refreshed.copy(
      status = TimerStatus.PAUSED,
      phaseEndRealtimeMs = null,
      stepStartRealtimeMs = null,
      remainingInStepMs = remainingMs,
      totalRemainingMs = remainingMs + futureStepsDurationMs(workout, refreshed.currentStepIndex),
    )
    return events
  }

  fun resume() {
    val current = _state.value
    if (current.status != TimerStatus.PAUSED) return
    val workout = current.workout ?: return
    val step = workout.steps.getOrNull(current.currentStepIndex) ?: return
    val nowMs = clock.elapsedRealtimeMs()

    _state.value = if (step.manualAdvance) {
      current.copy(
        status = TimerStatus.RUNNING,
        phaseEndRealtimeMs = null,
        stepStartRealtimeMs = nowMs - current.elapsedInStepMs,
      )
    } else {
      current.copy(
        status = TimerStatus.RUNNING,
        phaseEndRealtimeMs = nowMs + current.remainingInStepMs,
        stepStartRealtimeMs = null,
      )
    }
  }

  fun togglePauseResume(): List<TimerCueEventV2> {
    return when (_state.value.status) {
      TimerStatus.RUNNING -> pause()
      TimerStatus.PAUSED -> {
        resume()
        emptyList()
      }
      TimerStatus.IDLE, TimerStatus.COMPLETED -> emptyList()
    }
  }

  fun nextInterval(): List<TimerCueEventV2> {
    val current = _state.value
    if (!current.isActive) return emptyList()
    val workout = current.workout ?: return emptyList()
    val nextIndex = current.currentStepIndex + 1

    val nowMs = clock.elapsedRealtimeMs()
    val updatedActual = addElapsed(
      current.stepActualElapsedMs,
      current.currentStepIndex,
      currentStepLiveElapsedMs(current, nowMs),
    )

    if (nextIndex >= workout.steps.size) {
      _state.value = current.copy(
        status = TimerStatus.COMPLETED,
        currentStepIndex = workout.steps.lastIndex,
        phaseEndRealtimeMs = null,
        stepStartRealtimeMs = null,
        remainingInStepMs = 0L,
        totalRemainingMs = 0L,
        lastAnnouncedCountdownSecond = null,
        stepActualElapsedMs = updatedActual,
      )
      return listOf(TimerCueEventV2.WorkoutCompleted(workout))
    }

    val nextStep = workout.steps[nextIndex]
    applyJump(current, workout, nextIndex, nextStep, updatedActual)
    return listOf(TimerCueEventV2.PhaseChanged(nextStep))
  }

  fun previousInterval() {
    val current = _state.value
    if (!current.isActive) return
    val workout = current.workout ?: return
    val prevIndex = (current.currentStepIndex - 1).coerceAtLeast(0)
    val nowMs = clock.elapsedRealtimeMs()
    val updatedActual = addElapsed(
      current.stepActualElapsedMs,
      current.currentStepIndex,
      currentStepLiveElapsedMs(current, nowMs),
    )
    applyJump(current, workout, prevIndex, workout.steps[prevIndex], updatedActual)
  }

  fun restartInterval() {
    val current = _state.value
    if (!current.isActive) return
    val workout = current.workout ?: return
    val step = workout.steps.getOrNull(current.currentStepIndex) ?: return
    val nowMs = clock.elapsedRealtimeMs()
    val updatedActual = addElapsed(
      current.stepActualElapsedMs,
      current.currentStepIndex,
      currentStepLiveElapsedMs(current, nowMs),
    )
    applyJump(current, workout, current.currentStepIndex, step, updatedActual)
  }

  fun jumpToStep(stepIndex: Int): List<TimerCueEventV2> {
    val current = _state.value
    if (!current.isActive) return emptyList()
    val workout = current.workout ?: return emptyList()
    val targetStep = workout.steps.getOrNull(stepIndex) ?: return emptyList()
    if (stepIndex == current.currentStepIndex) return emptyList()
    val nowMs = clock.elapsedRealtimeMs()
    val updatedActual = addElapsed(
      current.stepActualElapsedMs,
      current.currentStepIndex,
      currentStepLiveElapsedMs(current, nowMs),
    )
    applyJump(current, workout, stepIndex, targetStep, updatedActual)
    return listOf(TimerCueEventV2.PhaseChanged(targetStep))
  }

  fun stop() {
    _state.value = ActiveTimerStateV2()
  }

  fun handleCenterTap(action: CenterTapAction): List<TimerCueEventV2> = when (action) {
    CenterTapAction.PAUSE_RESUME -> togglePauseResume()
    CenterTapAction.NEXT_INTERVAL -> nextInterval()
    CenterTapAction.RESTART_INTERVAL -> {
      restartInterval()
      emptyList()
    }
    CenterTapAction.NONE -> emptyList()
  }

  private fun applyJump(
    current: ActiveTimerStateV2,
    workout: ExpandedWorkoutV2,
    targetIndex: Int,
    targetStep: IntervalStepV2,
    stepActualElapsedMs: List<Long>,
  ) {
    val stepDurationMs = targetStep.durationMs
    val isManual = targetStep.manualAdvance
    val nowMs = clock.elapsedRealtimeMs()
    _state.value = current.copy(
      currentStepIndex = targetIndex,
      phaseEndRealtimeMs = if (!isManual && current.status == TimerStatus.RUNNING) {
        nowMs + stepDurationMs
      } else {
        null
      },
      stepStartRealtimeMs = if (isManual && current.status == TimerStatus.RUNNING) {
        nowMs
      } else {
        null
      },
      elapsedInStepMs = 0L,
      remainingInStepMs = stepDurationMs,
      totalRemainingMs = stepDurationMs + futureStepsDurationMs(workout, targetIndex),
      lastAnnouncedCountdownSecond = null,
      stepActualElapsedMs = stepActualElapsedMs,
    )
  }

  private fun currentStepLiveElapsedMs(state: ActiveTimerStateV2, nowMs: Long): Long {
    val step = state.workout?.steps?.getOrNull(state.currentStepIndex) ?: return 0L
    return if (step.manualAdvance) {
      if (state.status == TimerStatus.RUNNING) {
        (nowMs - (state.stepStartRealtimeMs ?: nowMs)).coerceAtLeast(0L)
      } else {
        state.elapsedInStepMs.coerceAtLeast(0L)
      }
    } else {
      if (state.status == TimerStatus.RUNNING) {
        val rem = ((state.phaseEndRealtimeMs ?: nowMs) - nowMs).coerceAtLeast(0L)
        (step.durationMs - rem).coerceAtLeast(0L)
      } else {
        (step.durationMs - state.remainingInStepMs).coerceAtLeast(0L)
      }
    }
  }

  private fun addElapsed(list: List<Long>, index: Int, deltaMs: Long): List<Long> {
    if (deltaMs <= 0L || index !in list.indices) return list
    val mutable = list.toMutableList()
    mutable[index] += deltaMs
    return mutable
  }

  private fun futureStepsDurationMs(workout: ExpandedWorkoutV2, currentStepIndex: Int): Long {
    var sum = 0L
    for (i in (currentStepIndex + 1) until workout.steps.size) {
      sum += workout.steps[i].durationMs
    }
    return sum
  }
}
