package com.sergiovlezh.intervaltimer.ui.active

import com.sergiovlezh.intervaltimer.domain.engine.QueueSectionPosition
import com.sergiovlezh.intervaltimer.domain.engine.expandRoutine
import com.sergiovlezh.intervaltimer.domain.engine.findActiveQueueSectionPosition
import com.sergiovlezh.intervaltimer.domain.engine.isQueueRangeActive
import com.sergiovlezh.intervaltimer.domain.engine.isQueueRangeCompleted
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.Routine
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineQueueModelTest {

  @Test
  fun queuePositionsTrackThreeZonesAndRoundsAccurately() {
    val routine = Routine(
      id = "r1",
      name = "Full Body",
      rounds = 2,
      startItems = listOf(
        TimeBlockV2(id = "s1", name = "Warmup", typeId = BUILTIN_BLOCK_TYPE_TRANSITION, durationSeconds = 30),
      ),
      mainItems = listOf(
        WorkoutGroup(
          id = "m1",
          name = "Squat",
          sets = 2,
          items = listOf(
            TimeBlockV2(id = "w1", name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 40),
          ),
        ),
      ),
      endItems = listOf(
        TimeBlockV2(id = "e1", name = "Stretch", typeId = BUILTIN_BLOCK_TYPE_TRANSITION, durationSeconds = 60),
      ),
    )

    val expanded = expandRoutine(routine)
    assertEquals(4, expanded.queue.size) // START, MAIN R1, MAIN R2, END
    assertEquals(QueueSectionPosition(0, 0), findActiveQueueSectionPosition(expanded.queue, 0))
    assertEquals(QueueSectionPosition(1, 0), findActiveQueueSectionPosition(expanded.queue, 1))
    assertEquals(QueueSectionPosition(2, 0), findActiveQueueSectionPosition(expanded.queue, 3))
    assertEquals(QueueSectionPosition(3, 0), findActiveQueueSectionPosition(expanded.queue, 5))

    assertTrue(isQueueRangeCompleted(lastStepIndex = 0, currentStepIndex = 1))
    assertFalse(isQueueRangeCompleted(lastStepIndex = 1, currentStepIndex = 1))
    assertTrue(isQueueRangeActive(firstStepIndex = 1, lastStepIndex = 2, currentStepIndex = 2))
  }
}
