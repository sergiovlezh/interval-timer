package com.sergiovlezh.intervaltimer.domain

import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerEngine
import com.sergiovlezh.intervaltimer.domain.engine.MonotonicClock
import com.sergiovlezh.intervaltimer.domain.engine.StartResult
import com.sergiovlezh.intervaltimer.domain.engine.TimerCueEvent
import com.sergiovlezh.intervaltimer.domain.engine.TimerStatus
import com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander
import com.sergiovlezh.intervaltimer.domain.model.CenterTapAction
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveTimerEngineTest {

  private class FakeMonotonicClock(var nowMs: Long = 1_000L) : MonotonicClock {
    override fun elapsedRealtimeMs(): Long = nowMs
  }

  private fun sampleWorkout() = WorkoutExpander.expand(
    ExerciseTimer(
      id = "t-test",
      name = "Push-ups",
      sets = 2,
      prepSeconds = 5,
      workSeconds = 10,
      restSeconds = 5,
      coolDownSeconds = 5,
    ),
    skipFinalRestOnLastSet = true,
  )
  // Steps: PREP(5s), WORK#1(10s), REST#1(5s), WORK#2(10s), COOL_DOWN(5s) -> total 35s

  @Test
  fun startInitializesTimestampsAndTotals() {
    val clock = FakeMonotonicClock(nowMs = 10_000L)
    val engine = ActiveTimerEngine(clock)
    val workout = sampleWorkout()

    val result = engine.start(workout)
    assertTrue(result is StartResult.Started)

    val state = engine.state.value
    assertEquals(TimerStatus.RUNNING, state.status)
    assertEquals(0, state.currentStepIndex)
    assertEquals(15_000L, state.phaseEndRealtimeMs)
    assertEquals(5_000L, state.remainingInStepMs)
    assertEquals(35_000L, state.totalRemainingMs)
    assertEquals(5, state.displayStepSeconds)
    assertEquals(1f, state.stepRemainingFraction, 0.0001f)
  }

  @Test
  fun enforcesSingleActiveTimerUnlessForceReplaced() {
    val clock = FakeMonotonicClock()
    val engine = ActiveTimerEngine(clock)
    val first = sampleWorkout()
    val second = WorkoutExpander.expand(
      ExerciseTimer(id = "t-2", name = "Squats", sets = 1, workSeconds = 20, restSeconds = 0)
    )

    assertTrue(engine.start(first) is StartResult.Started)

    val conflict = engine.start(second, forceReplace = false)
    assertEquals(StartResult.ActiveSessionConflict("Push-ups"), conflict)
    assertEquals("Push-ups", engine.state.value.workout?.title)

    val replaced = engine.start(second, forceReplace = true)
    assertTrue(replaced is StartResult.Started)
    assertEquals("Squats", engine.state.value.workout?.title)
  }

  @Test
  fun pauseAndResumePreserveExactRemainingTimeWithoutDrift() {
    val clock = FakeMonotonicClock(nowMs = 1_000L)
    val engine = ActiveTimerEngine(clock)
    engine.start(sampleWorkout())

    clock.nowMs = 2_750L // 1.75s elapsed in 5s PREP -> 3.25s left
    engine.pause()

    val paused = engine.state.value
    assertEquals(TimerStatus.PAUSED, paused.status)
    assertNull(paused.phaseEndRealtimeMs)
    assertEquals(3_250L, paused.remainingInStepMs)
    assertEquals(33_250L, paused.totalRemainingMs)
    assertEquals(4, paused.displayStepSeconds)

    // Long pause duration does not consume timer time
    clock.nowMs = 100_000L
    assertTrue(engine.tick().isEmpty())
    assertEquals(3_250L, engine.state.value.remainingInStepMs)

    engine.resume()
    val resumed = engine.state.value
    assertEquals(TimerStatus.RUNNING, resumed.status)
    assertEquals(103_250L, resumed.phaseEndRealtimeMs)

    clock.nowMs = 101_000L
    engine.tick()
    assertEquals(2_250L, engine.state.value.remainingInStepMs)
    assertEquals(32_250L, engine.state.value.totalRemainingMs)
  }

  @Test
  fun multiStepRolloverOnBackgroundWakeupMaintainsZeroDrift() {
    val clock = FakeMonotonicClock(nowMs = 0L)
    val engine = ActiveTimerEngine(clock)
    engine.start(sampleWorkout())

    // Jump 17s forward: crosses PREP(5s) and WORK#1(10s), lands 2s into REST#1(5s)
    clock.nowMs = 17_000L
    val events = engine.tick()

    val state = engine.state.value
    assertEquals(TimerStatus.RUNNING, state.status)
    assertEquals(2, state.currentStepIndex)
    assertEquals(IntervalPhase.REST, state.currentStep?.phase)
    assertEquals(20_000L, state.phaseEndRealtimeMs)
    assertEquals(3_000L, state.remainingInStepMs)
    assertEquals(18_000L, state.totalRemainingMs)
    assertTrue(events.any { it is TimerCueEvent.PhaseChanged && it.step.index == 2 })
    assertTrue(events.contains(TimerCueEvent.CountdownBeep(3)))
  }

  @Test
  fun countdownBeepsFireOncePerSecondEvenWithSubSecondTicks() {
    val clock = FakeMonotonicClock(nowMs = 0L)
    val engine = ActiveTimerEngine(clock)
    engine.start(sampleWorkout()) // 5s PREP

    val firedSeconds = mutableListOf<Int>()
    for (t in 100L..4_900L step 100L) {
      clock.nowMs = t
      engine.tick().filterIsInstance<TimerCueEvent.CountdownBeep>().forEach {
        firedSeconds += it.secondsRemaining
      }
    }
    assertEquals(listOf(3, 2, 1), firedSeconds)

    // Cross into WORK#1 (10s) and verify countdown resets for next phase
    clock.nowMs = 5_000L
    val transitionEvents = engine.tick()
    assertTrue(transitionEvents.any { it is TimerCueEvent.PhaseChanged && it.step.phase == IntervalPhase.WORK })

    clock.nowMs = 12_500L // 2.5s left in WORK#1 -> displaySec = 3
    val nextBeep = engine.tick()
    assertEquals(listOf(TimerCueEvent.CountdownBeep(3)), nextBeep)
  }

  @Test
  fun tickCompletesWorkoutWhenPastFinalPhase() {
    val clock = FakeMonotonicClock(nowMs = 0L)
    val engine = ActiveTimerEngine(clock)
    val workout = sampleWorkout()
    engine.start(workout)

    clock.nowMs = 35_000L
    val events = engine.tick()

    assertEquals(listOf(TimerCueEvent.WorkoutCompleted(workout)), events)
    val state = engine.state.value
    assertEquals(TimerStatus.COMPLETED, state.status)
    assertEquals(0L, state.remainingInStepMs)
    assertEquals(0L, state.totalRemainingMs)
    assertNull(state.phaseEndRealtimeMs)
  }

  @Test
  fun transportControlsAndCenterTapActionsWorkInRunningAndPausedStates() {
    val clock = FakeMonotonicClock(nowMs = 1_000L)
    val engine = ActiveTimerEngine(clock)
    engine.start(sampleWorkout())

    // Previous on step 0 restarts step 0
    clock.nowMs = 3_000L
    engine.tick()
    engine.previousInterval()
    assertEquals(0, engine.state.value.currentStepIndex)
    assertEquals(5_000L, engine.state.value.remainingInStepMs)
    assertEquals(8_000L, engine.state.value.phaseEndRealtimeMs)

    // Next moves to WORK#1 (step 1)
    val nextEvents = engine.nextInterval()
    assertEquals(1, engine.state.value.currentStepIndex)
    assertEquals(10_000L, engine.state.value.remainingInStepMs)
    assertEquals(30_000L, engine.state.value.totalRemainingMs)
    assertTrue(nextEvents.single() is TimerCueEvent.PhaseChanged)

    // Center tap PAUSE_RESUME pauses
    engine.handleCenterTap(CenterTapAction.PAUSE_RESUME)
    assertEquals(TimerStatus.PAUSED, engine.state.value.status)

    // Restart while PAUSED keeps PAUSED and restores full step duration
    engine.handleCenterTap(CenterTapAction.RESTART_INTERVAL)
    assertEquals(TimerStatus.PAUSED, engine.state.value.status)
    assertEquals(10_000L, engine.state.value.remainingInStepMs)

    // Center tap NONE does nothing
    engine.handleCenterTap(CenterTapAction.NONE)
    assertEquals(TimerStatus.PAUSED, engine.state.value.status)
    assertEquals(1, engine.state.value.currentStepIndex)

    // Center tap NEXT_INTERVAL advances while PAUSED
    engine.handleCenterTap(CenterTapAction.NEXT_INTERVAL)
    assertEquals(2, engine.state.value.currentStepIndex)
    assertEquals(TimerStatus.PAUSED, engine.state.value.status)

    // Previous goes back to step 1
    engine.previousInterval()
    assertEquals(1, engine.state.value.currentStepIndex)

    // Stop resets to IDLE
    engine.stop()
    assertEquals(TimerStatus.IDLE, engine.state.value.status)
    assertNull(engine.state.value.workout)
  }
}
