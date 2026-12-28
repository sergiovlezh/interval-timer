package com.sergiovlezh.intervaltimer.domain

import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerEngineV2
import com.sergiovlezh.intervaltimer.domain.engine.ExpanderOptions
import com.sergiovlezh.intervaltimer.domain.engine.MonotonicClock
import com.sergiovlezh.intervaltimer.domain.engine.StartResultV2
import com.sergiovlezh.intervaltimer.domain.engine.TimerCueEventV2
import com.sergiovlezh.intervaltimer.domain.engine.TimerStatus
import com.sergiovlezh.intervaltimer.domain.engine.expandLibraryItem
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_PREP
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_REST
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeMonotonicClock(var nowMs: Long = 1_000L) : MonotonicClock {
  override fun elapsedRealtimeMs(): Long = nowMs
}

class ActiveTimerEngineV2Test {

  private fun manualWorkout() = expandLibraryItem(
    WorkoutGroup(
      id = "g-manual",
      name = "Manual Test",
      sets = 1,
      startBlock = TimeBlockV2(id = "p", name = "", typeId = BUILTIN_BLOCK_TYPE_PREP, durationSeconds = 5),
      items = listOf(
        TimeBlockV2(
          id = "w",
          name = "",
          typeId = BUILTIN_BLOCK_TYPE_WORK,
          durationSeconds = 60,
          targetReps = 10, // 60s estimated internally
          manualAdvance = true,
        ),
        TimeBlockV2(id = "r", name = "", typeId = BUILTIN_BLOCK_TYPE_REST, durationSeconds = 30),
      ),
      endBlock = null,
    ),
    options = ExpanderOptions(skipFinalRestOnLastSet = false),
  )

  @Test
  fun manualStepCountsUpWithFullRingAndNeverAutoAdvancesOrBeeps() {
    val clock = FakeMonotonicClock(0L)
    val engine = ActiveTimerEngineV2(clock)
    val workout = expandLibraryItem(
      TimeBlockV2(
        id = "m-only",
        name = "Push-ups",
        typeId = BUILTIN_BLOCK_TYPE_WORK,
        durationSeconds = 10,
        targetReps = 5, // 30s estimate
        manualAdvance = true,
      ),
    )

    val result = engine.start(workout)
    assertTrue(result is StartResultV2.Started)
    assertEquals(0, engine.state.value.displayStepSeconds)
    assertEquals(1f, engine.state.value.stepRemainingFraction, 0.0001f)
    assertTrue(engine.state.value.hasRemainingEstimatedSteps)

    // Advance well past the estimated 30s (e.g. 95s) — must NOT complete or beep 3-2-1.
    clock.nowMs = 28_000L
    assertTrue(engine.tick().isEmpty())
    assertEquals(28, engine.state.value.displayStepSeconds)
    assertEquals(1f, engine.state.value.stepRemainingFraction, 0.0001f)

    clock.nowMs = 95_000L
    assertTrue(engine.tick().isEmpty())
    assertEquals(TimerStatus.RUNNING, engine.state.value.status)
    assertEquals(95, engine.state.value.displayStepSeconds)
    assertEquals(0, engine.state.value.displayTotalRemainingSeconds)
    assertEquals(1f, engine.state.value.stepRemainingFraction, 0.0001f)

    // Pause and resume must preserve elapsed count-up time.
    engine.pause()
    clock.nowMs = 120_000L
    engine.resume()
    clock.nowMs = 125_000L
    engine.tick()
    assertEquals(100, engine.state.value.displayStepSeconds)

    // Manual advance completes the single-step workout.
    val completionEvents = engine.nextInterval()
    assertEquals(TimerStatus.COMPLETED, engine.state.value.status)
    assertEquals(1, completionEvents.size)
    assertTrue(completionEvents[0] is TimerCueEventV2.WorkoutCompleted)
  }

  @Test
  fun rolloverStopsImmediatelyWhenEnteringManualStep() {
    val clock = FakeMonotonicClock(0L)
    val engine = ActiveTimerEngineV2(clock)
    val workout = manualWorkout() // 5s prep -> manual work (60s est) -> 30s rest
    engine.start(workout)

    // Jump 12s forward: 5s prep finishes at t=5000ms, manual step must stop rollover with 7s elapsed.
    clock.nowMs = 12_000L
    val events = engine.tick()
    assertEquals(1, events.size)
    assertTrue(events[0] is TimerCueEventV2.PhaseChanged)
    assertEquals(1, engine.state.value.currentStepIndex)
    assertEquals(7, engine.state.value.displayStepSeconds)
    assertEquals(1f, engine.state.value.stepRemainingFraction, 0.0001f)
    assertTrue(engine.state.value.hasRemainingEstimatedSteps)

    // Manual advance moves to timed rest step; remaining is no longer estimated.
    engine.nextInterval()
    assertEquals(2, engine.state.value.currentStepIndex)
    assertFalse(engine.state.value.hasRemainingEstimatedSteps)
    assertEquals(30, engine.state.value.displayStepSeconds)
  }

  @Test
  fun tracksActualElapsedSecondsForManualStepExcludingPause() {
    val clock = FakeMonotonicClock(0L)
    val engine = ActiveTimerEngineV2(clock)
    engine.start(manualWorkout()) // 5s prep -> manual work (60s est) -> 30s rest

    // Prep completes naturally at 5s; manual work runs 15s (t=5s..20s)
    clock.nowMs = 20_000L
    engine.tick()
    assertEquals(5, engine.state.value.actualStepSeconds(0))

    // Pause for 10s (t=20s..30s) — must NOT count toward actual time
    engine.pause()
    clock.nowMs = 30_000L
    engine.resume()

    // Run manual work for another 8s (t=30s..38s) -> 23s total actual work
    clock.nowMs = 38_000L
    engine.nextInterval()
    assertEquals(23, engine.state.value.actualStepSeconds(1))

    // Rest completes naturally after 30s (t=38s..68s)
    clock.nowMs = 68_000L
    engine.tick()
    assertEquals(TimerStatus.COMPLETED, engine.state.value.status)
    assertEquals(5, engine.state.value.actualStepSeconds(0))
    assertEquals(23, engine.state.value.actualStepSeconds(1))
    assertEquals(30, engine.state.value.actualStepSeconds(2))
    assertEquals(58, engine.state.value.actualTotalDurationSeconds)
  }

  @Test
  fun naturalTimedRolloverMatchesPlannedTotalAndEarlySkipRecordsPartialTime() {
    val clock = FakeMonotonicClock(0L)
    val engine = ActiveTimerEngineV2(clock)
    val timed = expandLibraryItem(
      WorkoutGroup(
        id = "g-timed",
        name = "Timed",
        sets = 1,
        items = listOf(
          TimeBlockV2(id = "w1", name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 10),
          TimeBlockV2(id = "r1", name = "", typeId = BUILTIN_BLOCK_TYPE_REST, durationSeconds = 5),
        ),
      ),
      options = ExpanderOptions(skipFinalRestOnLastSet = false),
    )

    engine.start(timed)
    clock.nowMs = 15_000L
    engine.tick()
    assertEquals(TimerStatus.COMPLETED, engine.state.value.status)
    assertEquals(timed.totalDurationSeconds, engine.state.value.actualTotalDurationSeconds)

    // Early skip records only active elapsed time spent before skipping
    clock.nowMs = 20_000L
    engine.start(timed, forceReplace = true)
    clock.nowMs = 24_000L // 4s into 10s work
    engine.nextInterval()
    assertEquals(4, engine.state.value.actualStepSeconds(0))
    clock.nowMs = 26_000L // 2s into 5s rest
    engine.nextInterval()
    assertEquals(TimerStatus.COMPLETED, engine.state.value.status)
    assertEquals(2, engine.state.value.actualStepSeconds(1))
    assertEquals(6, engine.state.value.actualTotalDurationSeconds)
  }
}
