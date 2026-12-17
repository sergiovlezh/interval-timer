package com.sergiovlezh.intervaltimer.domain.engine

import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkout
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import com.sergiovlezh.intervaltimer.domain.model.IntervalStep
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock

/** Expands ExerciseTimers and RoutineGroups into a flat [ExpandedWorkout] timeline per spec/rules.md. */
object WorkoutExpander {

  fun expand(
    timer: ExerciseTimer,
    skipFinalRestOnLastSet: Boolean = true,
  ): ExpandedWorkout {
    val steps = mutableListOf<IntervalStep>()
    appendExerciseSteps(
      destination = steps,
      timer = timer,
      skipFinalRestOnLastSet = skipFinalRestOnLastSet,
      roundIndex = null,
      totalRounds = null,
      itemIndex = null,
      totalItems = null,
    )
    return ExpandedWorkout(
      id = timer.id,
      title = timer.name,
      isGroup = false,
      totalRounds = 1,
      steps = reindex(steps),
    )
  }

  fun expand(
    group: RoutineGroup,
    skipFinalRestOnLastSet: Boolean = true,
  ): ExpandedWorkout {
    val steps = mutableListOf<IntervalStep>()
    val totalItems = group.items.size
    for (roundIndex in 1..group.rounds) {
      group.items.forEachIndexed { itemIndex, item ->
        when (item) {
          is TimeBlock -> {
            steps += IntervalStep(
              index = steps.size,
              phase = IntervalPhase.BLOCK,
              durationSeconds = item.durationSeconds,
              label = item.name,
              roundIndex = roundIndex,
              totalRounds = group.rounds,
              itemIndex = itemIndex,
              totalItems = totalItems,
              sourceItemId = item.id,
            )
          }
          is ExerciseTimer -> {
            appendExerciseSteps(
              destination = steps,
              timer = item,
              skipFinalRestOnLastSet = skipFinalRestOnLastSet,
              roundIndex = roundIndex,
              totalRounds = group.rounds,
              itemIndex = itemIndex,
              totalItems = totalItems,
            )
          }
        }
      }
    }
    return ExpandedWorkout(
      id = group.id,
      title = group.name,
      isGroup = true,
      totalRounds = group.rounds,
      steps = reindex(steps),
    )
  }

  private fun appendExerciseSteps(
    destination: MutableList<IntervalStep>,
    timer: ExerciseTimer,
    skipFinalRestOnLastSet: Boolean,
    roundIndex: Int?,
    totalRounds: Int?,
    itemIndex: Int?,
    totalItems: Int?,
  ) {
    if (timer.prepSeconds > 0) {
      destination += IntervalStep(
        index = destination.size,
        phase = IntervalPhase.PREP,
        durationSeconds = timer.prepSeconds,
        label = timer.name,
        roundIndex = roundIndex,
        totalRounds = totalRounds,
        itemIndex = itemIndex,
        totalItems = totalItems,
        sourceItemId = timer.id,
      )
    }

    for (setIndex in 1..timer.sets) {
      destination += IntervalStep(
        index = destination.size,
        phase = IntervalPhase.WORK,
        durationSeconds = timer.workSeconds,
        label = timer.name,
        setIndex = setIndex,
        totalSets = timer.sets,
        roundIndex = roundIndex,
        totalRounds = totalRounds,
        itemIndex = itemIndex,
        totalItems = totalItems,
        sourceItemId = timer.id,
      )

      val shouldEmitRest = timer.restSeconds > 0 && (setIndex < timer.sets || !skipFinalRestOnLastSet)
      if (shouldEmitRest) {
        destination += IntervalStep(
          index = destination.size,
          phase = IntervalPhase.REST,
          durationSeconds = timer.restSeconds,
          label = timer.name,
          setIndex = setIndex,
          totalSets = timer.sets,
          roundIndex = roundIndex,
          totalRounds = totalRounds,
          itemIndex = itemIndex,
          totalItems = totalItems,
          sourceItemId = timer.id,
        )
      }
    }

    if (timer.coolDownSeconds > 0) {
      destination += IntervalStep(
        index = destination.size,
        phase = IntervalPhase.COOL_DOWN,
        durationSeconds = timer.coolDownSeconds,
        label = timer.name,
        roundIndex = roundIndex,
        totalRounds = totalRounds,
        itemIndex = itemIndex,
        totalItems = totalItems,
        sourceItemId = timer.id,
      )
    }
  }

  private fun reindex(steps: List<IntervalStep>): List<IntervalStep> =
    steps.mapIndexed { index, step -> step.copy(index = index) }
}
