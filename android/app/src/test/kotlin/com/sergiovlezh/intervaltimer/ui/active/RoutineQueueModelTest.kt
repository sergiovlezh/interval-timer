package com.sergiovlezh.intervaltimer.ui.active

import com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutineQueueModelTest {

  private fun sampleGroup(rounds: Int) = RoutineGroup(
    id = "g-1",
    name = "Full Body",
    rounds = rounds,
    items = listOf(
      TimeBlock(id = "b-1", name = "Warm-up", durationSeconds = 60),
      ExerciseTimer(
        id = "e-1",
        name = "Push-ups",
        sets = 2,
        prepSeconds = 5,
        workSeconds = 30,
        restSeconds = 15,
      ),
      ExerciseTimer(
        id = "e-2",
        name = "Plank",
        sets = 1,
        workSeconds = 45,
        restSeconds = 20,
      ),
    ),
  )

  @Test
  fun buildQueueRoundsSingleRoundMapsFirstStepIndicesAndPreservesMetadata() {
    val group = sampleGroup(rounds = 1)
    val workout = WorkoutExpander.expand(group, skipFinalRestOnLastSet = true)
    // Steps:
    //   0: BLOCK Warm-up (60s)
    //   1: PREP Push-ups (5s)
    //   2: WORK Push-ups #1 (30s)
    //   3: REST Push-ups #1 (15s)
    //   4: WORK Push-ups #2 (30s)
    //   5: WORK Plank #1 (45s)  -- final rest skipped despite restSeconds = 20

    val rounds = buildQueueRounds(workout, group)
    assertEquals(1, rounds.size)
    assertEquals(1, rounds[0].roundIndex)
    assertEquals(3, rounds[0].items.size)

    val warmup = rounds[0].items[0]
    assertEquals(0, warmup.firstStepIndex)
    assertEquals("Warm-up", warmup.name)
    assertEquals(QueueItemMetadata.Block(durationSeconds = 60), warmup.metadata)

    val pushUps = rounds[0].items[1]
    assertEquals(1, pushUps.firstStepIndex) // lands on PREP
    assertEquals("Push-ups", pushUps.name)
    assertEquals(
      QueueItemMetadata.Exercise(sets = 2, workSeconds = 30, restSeconds = 15),
      pushUps.metadata,
    )

    val plank = rounds[0].items[2]
    assertEquals(5, plank.firstStepIndex) // no PREP, lands on WORK set 1
    assertEquals("Plank", plank.name)
    // Preserves restSeconds from group even though skipFinalRestOnLastSet omitted the REST step
    assertEquals(
      QueueItemMetadata.Exercise(sets = 1, workSeconds = 45, restSeconds = 20),
      plank.metadata,
    )
  }

  @Test
  fun buildQueueRoundsMultiRoundGroupsItemsByRoundWithCorrectStepOffsets() {
    val group = sampleGroup(rounds = 2)
    val workout = WorkoutExpander.expand(group, skipFinalRestOnLastSet = true)

    val rounds = buildQueueRounds(workout, group)
    assertEquals(2, rounds.size)
    assertEquals(listOf(1, 2), rounds.map { it.roundIndex })

    assertEquals(listOf(0, 1, 5), rounds[0].items.map { it.firstStepIndex })
    assertEquals(listOf(6, 7, 11), rounds[1].items.map { it.firstStepIndex })
  }

  @Test
  fun buildQueueRoundsFallsBackToExpandedStepsWhenGroupIsNull() {
    val group = sampleGroup(rounds = 2)
    val workout = WorkoutExpander.expand(group, skipFinalRestOnLastSet = true)

    val rounds = buildQueueRounds(workout, group = null)
    assertEquals(2, rounds.size)
    assertEquals(QueueItemMetadata.Block(durationSeconds = 60), rounds[0].items[0].metadata)
    assertEquals(
      QueueItemMetadata.Exercise(sets = 2, workSeconds = 30, restSeconds = 15),
      rounds[0].items[1].metadata,
    )
    assertEquals(
      QueueItemMetadata.Exercise(sets = 1, workSeconds = 45, restSeconds = 0),
      rounds[0].items[2].metadata,
    )
    assertEquals(listOf(6, 7, 11), rounds[1].items.map { it.firstStepIndex })
  }

  @Test
  fun buildQueueRoundsReturnsEmptyForSingleExerciseTimer() {
    val workout = WorkoutExpander.expand(
      ExerciseTimer(id = "t-1", name = "Quick", sets = 2, workSeconds = 20, restSeconds = 10)
    )
    assertTrue(buildQueueRounds(workout, group = null).isEmpty())
  }

  @Test
  fun computeInitialQueueScrollIndexAccountsForRoundHeadersAndContext() {
    val singleRoundGroup = sampleGroup(rounds = 1)
    val singleRounds = buildQueueRounds(WorkoutExpander.expand(singleRoundGroup), singleRoundGroup)
    // No headers: items are flat [0, 1, 2]
    assertEquals(0, computeInitialQueueScrollIndex(singleRounds, currentRound = 1, currentItemIndex = 0))
    assertEquals(0, computeInitialQueueScrollIndex(singleRounds, currentRound = 1, currentItemIndex = 1))
    assertEquals(1, computeInitialQueueScrollIndex(singleRounds, currentRound = 1, currentItemIndex = 2))

    val multiRoundGroup = sampleGroup(rounds = 3)
    val multiRounds = buildQueueRounds(WorkoutExpander.expand(multiRoundGroup), multiRoundGroup)
    // Flat indices with headers:
    //   0: R1 header, 1: R1/i0, 2: R1/i1, 3: R1/i2
    //   4: R2 header, 5: R2/i0, 6: R2/i1, 7: R2/i2
    //   8: R3 header, 9: R3/i0, 10: R3/i1, 11: R3/i2
    assertEquals(0, computeInitialQueueScrollIndex(multiRounds, currentRound = 1, currentItemIndex = 0))
    assertEquals(1, computeInitialQueueScrollIndex(multiRounds, currentRound = 1, currentItemIndex = 1))
    assertEquals(4, computeInitialQueueScrollIndex(multiRounds, currentRound = 2, currentItemIndex = 0)) // R2 header
    assertEquals(5, computeInitialQueueScrollIndex(multiRounds, currentRound = 2, currentItemIndex = 1))
    assertEquals(8, computeInitialQueueScrollIndex(multiRounds, currentRound = 3, currentItemIndex = 0)) // R3 header
    assertEquals(10, computeInitialQueueScrollIndex(multiRounds, currentRound = 3, currentItemIndex = 2))
    assertEquals(0, computeInitialQueueScrollIndex(multiRounds, currentRound = 9, currentItemIndex = 9))
  }
}
