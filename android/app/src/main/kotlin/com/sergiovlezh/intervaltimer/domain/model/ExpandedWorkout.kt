package com.sergiovlezh.intervaltimer.domain.model

/** Semantic interval phase matching spec/rules.md. */
enum class IntervalPhase {
  PREP,
  WORK,
  REST,
  COOL_DOWN,
  BLOCK,
}

/** Single flattened step emitted by [com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander]. */
data class IntervalStep(
  val index: Int,
  val phase: IntervalPhase,
  val durationSeconds: Int,
  val label: String,
  val setIndex: Int? = null,
  val totalSets: Int? = null,
  val roundIndex: Int? = null,
  val totalRounds: Int? = null,
  val itemIndex: Int? = null,
  val totalItems: Int? = null,
  val sourceItemId: String,
) {
  val durationMs: Long
    get() = durationSeconds * 1000L
}

/** Fully expanded workout timeline ready for playback by the timer engine. */
data class ExpandedWorkout(
  val id: String,
  val title: String,
  val isGroup: Boolean,
  val totalRounds: Int,
  val steps: List<IntervalStep>,
) {
  init {
    require(steps.isNotEmpty()) { "ExpandedWorkout steps must not be empty" }
  }

  val totalDurationSeconds: Int = steps.sumOf { it.durationSeconds }
  val totalDurationMs: Long = totalDurationSeconds * 1000L
}
