package com.sergiovlezh.intervaltimer.service

import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerEngineV2
import com.sergiovlezh.intervaltimer.domain.engine.MonotonicClock
import com.sergiovlezh.intervaltimer.domain.engine.expandLibraryItem
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_REST
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerNotificationFormatterTest {

  private class FakeClock(var now: Long = 0L) : MonotonicClock {
    override fun elapsedRealtimeMs(): Long = now
  }

  @Test
  fun manualStepShowsCountUpRepsEstimatedTotalAndDoneAction() {
    val clock = FakeClock(0L)
    val engine = ActiveTimerEngineV2(clock)
    val workout = expandLibraryItem(
      WorkoutGroup(
        id = "g1",
        name = "Pull-ups",
        sets = 2,
        items = listOf(
          TimeBlockV2(
            id = "w1",
            name = "",
            typeId = BUILTIN_BLOCK_TYPE_WORK,
            durationSeconds = 30,
            targetReps = 10, // 60s estimated
            manualAdvance = true,
          ),
          TimeBlockV2(
            id = "r1",
            name = "",
            typeId = BUILTIN_BLOCK_TYPE_REST,
            durationSeconds = 30,
          ),
        ),
      ),
    )

    engine.start(workout)
    clock.now = 14_000L
    engine.tick()

    val content = formatTimerNotificationContent(
      state = engine.state.value,
      phaseLabel = "WORK",
      fallbackTitle = "Quick Timer",
      pausedLabel = "PAUSED",
      pauseLabel = "Pause",
      resumeLabel = "Resume",
      nextLabel = "Next",
      doneLabel = "Done",
      stopLabel = "Stop",
      formatTotalRemaining = { "Total $it" },
      formatRepsBadge = { "$it reps" },
    )

    assertEquals("WORK • Pull-ups", content.title)
    assertTrue(content.text.startsWith("00:14"))
    assertTrue(content.text.contains("10 reps"))
    assertTrue(content.text.contains("Total ~"))
    assertEquals("Done", content.advanceActionLabel)
    assertEquals("Pause", content.toggleActionLabel)
  }

  @Test
  fun timedNonFinalStepShowsNextActionWithoutTilde() {
    val clock = FakeClock(0L)
    val engine = ActiveTimerEngineV2(clock)
    val workout = expandLibraryItem(
      WorkoutGroup(
        id = "g2",
        name = "Plank",
        sets = 2,
        items = listOf(
          TimeBlockV2(id = "w2", name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 40),
          TimeBlockV2(id = "r2", name = "", typeId = BUILTIN_BLOCK_TYPE_REST, durationSeconds = 20),
        ),
      ),
    )

    engine.start(workout)
    val content = formatTimerNotificationContent(
      state = engine.state.value,
      phaseLabel = "WORK",
      fallbackTitle = "Quick Timer",
      pausedLabel = "PAUSED",
      pauseLabel = "Pause",
      resumeLabel = "Resume",
      nextLabel = "Next",
      doneLabel = "Done",
      stopLabel = "Stop",
      formatTotalRemaining = { "Total $it" },
      formatRepsBadge = { "$it reps" },
    )

    assertEquals("00:40 • Total 01:40", content.text)
    assertEquals("Next", content.advanceActionLabel)
  }
}
