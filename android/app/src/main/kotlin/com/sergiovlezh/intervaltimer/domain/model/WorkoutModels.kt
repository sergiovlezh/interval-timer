package com.sergiovlezh.intervaltimer.domain.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonClassDiscriminator

/** Ordered entry inside a workout routine. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("kind")
sealed interface RoutineItem {
  val id: String
  val name: String
}

/** Fixed 5-part interval structure representing one exercise or single timer. */
@Serializable
@SerialName("exercise")
data class ExerciseTimer(
  override val id: String,
  override val name: String = "",
  val sets: Int,
  val workSeconds: Int,
  val restSeconds: Int,
  val prepSeconds: Int = 0,
  val coolDownSeconds: Int = 0,
  val pinnedToQuickAccess: Boolean = false,
) : RoutineItem {
  init {
    require(id.isNotBlank()) { "ExerciseTimer id must not be blank" }
    require(sets >= 1) { "sets must be >= 1, was $sets" }
    require(workSeconds >= 1) { "workSeconds must be >= 1, was $workSeconds" }
    require(restSeconds >= 0) { "restSeconds must be >= 0, was $restSeconds" }
    require(prepSeconds >= 0) { "prepSeconds must be >= 0, was $prepSeconds" }
    require(coolDownSeconds >= 0) { "coolDownSeconds must be >= 0, was $coolDownSeconds" }
  }
}

/** Standalone single-duration block placed anywhere inside a routine. */
@Serializable
@SerialName("block")
data class TimeBlock(
  override val id: String,
  override val name: String,
  val durationSeconds: Int,
  @Transient val iconName: String = DEFAULT_BLOCK_ICON,
) : RoutineItem {
  init {
    require(id.isNotBlank()) { "TimeBlock id must not be blank" }
    require(name.isNotBlank()) { "TimeBlock name must not be blank" }
    require(durationSeconds >= 1) { "durationSeconds must be >= 1, was $durationSeconds" }
  }

  companion object {
    const val DEFAULT_BLOCK_ICON = "timer"
  }
}

/** Named, ordered sequence combining ExerciseTimers and TimeBlocks. */
@Serializable
data class RoutineGroup(
  val id: String,
  val name: String,
  val rounds: Int = 1,
  val pinnedToQuickAccess: Boolean = false,
  val items: List<RoutineItem>,
) {
  init {
    require(id.isNotBlank()) { "RoutineGroup id must not be blank" }
    require(name.isNotBlank()) { "RoutineGroup name must not be blank" }
    require(rounds >= 1) { "rounds must be >= 1, was $rounds" }
    require(items.isNotEmpty()) { "RoutineGroup items must not be empty" }
  }
}

/** Cross-platform export bundle matching spec/routine.schema.json. */
@Serializable
data class IntervalTimerExportBundle(
  val schemaVersion: Int = 1,
  val timers: List<ExerciseTimer> = emptyList(),
  val groups: List<RoutineGroup> = emptyList(),
)
