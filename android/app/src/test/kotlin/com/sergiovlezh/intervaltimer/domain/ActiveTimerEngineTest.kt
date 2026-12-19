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
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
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

  private fun sampleMultiRoundWorkout() = WorkoutExpander.expand(
    RoutineGroup(
      id = "g-test",
      name = "Test Circuit",
      rounds = 2,
      items = listOf(
        TimeBlock(id = "b-1", name = "Warm-up", durationSeconds = 15),
        ExerciseTimer(
          id = "e-1",
          name = "Push-ups",
          sets = 2,
          prepSeconds = 5,
          workSeconds = 10,
          restSeconds = 5,
        ),
        ExerciseTimer(
          id = "e-2",
          name = "Plank",
          sets = 1,
          workSeconds = 20,
          restSeconds = 10,
        ),
      ),
    ),
    skipFinalRestOnLastSet = true,
  )
  // Per round (65s):
  //   0: BLOCK Warm-up (15s)
  //   1: PREP Push-ups (5s)
  //   2: WORK Push-ups #1 (10s)
  //   3: REST Push-ups #1 (5s)
  //   4: WORK Push-ups #2 (10s)
  //   5: WORK Plank #1 (20s)  -- final rest skipped
  // Round 2 shifts indices by +6 (6..11), total 130s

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

  @Test
  fun jumpToStepForwardAndBackwardAcrossRoundsWhileRunning() {
    val clock = FakeMonotonicClock(nowMs = 1_000L)
    val engine = ActiveTimerEngine(clock)
    val workout = sampleMultiRoundWorkout()
    engine.start(workout)

    // Advance into countdown window of Warm-up (15s) to ensure lastAnnouncedCountdownSecond is set
    clock.nowMs = 14_000L // 2s left
    val preJumpEvents = engine.tick()
    assertEquals(listOf(TimerCueEvent.CountdownBeep(2)), preJumpEvents)
    assertEquals(2, engine.state.value.lastAnnouncedCountdownSecond)

    // Jump forward to Round 2 Push-ups PREP (step index 7, duration 5s)
    val forwardEvents = engine.jumpToStep(7)
    assertEquals(listOf(TimerCueEvent.PhaseChanged(workout.steps[7])), forwardEvents)

    val afterForward = engine.state.value
    assertEquals(TimerStatus.RUNNING, afterForward.status)
    assertEquals(7, afterForward.currentStepIndex)
    assertEquals(IntervalPhase.PREP, afterForward.currentStep?.phase)
    assertEquals(2, afterForward.currentStep?.roundIndex)
    assertEquals(19_000L, afterForward.phaseEndRealtimeMs)
    assertEquals(5_000L, afterForward.remainingInStepMs)
    // Remaining in Round 2 from step 7: 5 + 10 + 5 + 10 + 20 = 50s
    assertEquals(50_000L, afterForward.totalRemainingMs)
    assertNull(afterForward.lastAnnouncedCountdownSecond)

    // Verify countdown beeps fire cleanly again after jump
    clock.nowMs = 16_500L // 2.5s left -> displaySec 3
    val beepAfterJump = engine.tick()
    assertEquals(listOf(TimerCueEvent.CountdownBeep(3)), beepAfterJump)

    // Jump backward to Round 1 Warm-up block (step index 0, duration 15s)
    val backEvents = engine.jumpToStep(0)
    assertEquals(listOf(TimerCueEvent.PhaseChanged(workout.steps[0])), backEvents)

    val afterBack = engine.state.value
    assertEquals(TimerStatus.RUNNING, afterBack.status)
    assertEquals(0, afterBack.currentStepIndex)
    assertEquals(31_500L, afterBack.phaseEndRealtimeMs)
    assertEquals(15_000L, afterBack.remainingInStepMs)
    assertEquals(130_000L, afterBack.totalRemainingMs)
    assertNull(afterBack.lastAnnouncedCountdownSecond)
  }

  @Test
  fun jumpToStepPreservesPausedStatusAndEmitsPhaseChanged() {
    val clock = FakeMonotonicClock(nowMs = 5_000L)
    val engine = ActiveTimerEngine(clock)
    val workout = sampleMultiRoundWorkout()
    engine.start(workout)

    clock.nowMs = 7_500L
    engine.pause()
    assertEquals(TimerStatus.PAUSED, engine.state.value.status)

    // Jump to Round 1 Plank (step index 5, duration 20s) while PAUSED
    val events = engine.jumpToStep(5)
    assertEquals(listOf(TimerCueEvent.PhaseChanged(workout.steps[5])), events)

    val state = engine.state.value
    assertEquals(TimerStatus.PAUSED, state.status)
    assertEquals(5, state.currentStepIndex)
    assertNull(state.phaseEndRealtimeMs)
    assertEquals(20_000L, state.remainingInStepMs)
    // Round 1 Plank (20s) + all of Round 2 (65s) = 85s
    assertEquals(85_000L, state.totalRemainingMs)
    assertNull(state.lastAnnouncedCountdownSecond)
  }

  @Test
  fun jumpToStepIgnoresInvalidSameStepAndInactiveStates() {
    val clock = FakeMonotonicClock(nowMs = 0L)
    val engine = ActiveTimerEngine(clock)
    val workout = sampleMultiRoundWorkout()

    // IDLE state
    assertTrue(engine.jumpToStep(0).isEmpty())
    assertEquals(TimerStatus.IDLE, engine.state.value.status)

    // Active state: out-of-bounds and same step are no-ops
    engine.start(workout)
    clock.nowMs = 2_000L
    engine.tick()
    val before = engine.state.value

    assertTrue(engine.jumpToStep(-1).isEmpty())
    assertTrue(engine.jumpToStep(workout.steps.size).isEmpty())
    assertTrue(engine.jumpToStep(before.currentStepIndex).isEmpty())
    assertEquals(before, engine.state.value)

    // COMPLETED state
    clock.nowMs = workout.totalDurationMs
    engine.tick()
    assertEquals(TimerStatus.COMPLETED, engine.state.value.status)
    assertTrue(engine.jumpToStep(0).isEmpty())
    assertEquals(TimerStatus.COMPLETED, engine.state.value.status)
  }
}
