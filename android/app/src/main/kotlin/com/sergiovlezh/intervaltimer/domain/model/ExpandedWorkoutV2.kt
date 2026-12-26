package com.sergiovlezh.intervaltimer.domain.model

/** Structural origin of an expanded timeline step. */
enum class StepOrigin {
  STANDALONE_BLOCK,
  GROUP_START,
  GROUP_STEP,
  GROUP_END,
}

/** Expandable sub-item inside a Queue section (Level-2 subgroup or activity block). */
data class QueueSubItem(
  val key: String,
  val name: String,
  val firstStepIndex: Int,
  val lastStepIndex: Int,
  val colorKey: SemanticColorKey,
  val durationSeconds: Int,
  val stepIndices: List<Int>,
  val isSubGroup: Boolean,
  val sets: Int? = null,
  val isEstimated: Boolean = false,
  val targetReps: Int? = null,
)

/** Queue entry representing a top-level Routine item (block or Level-1 group). */
data class QueueSectionItem(
  val zone: RoutineZone?,
  val roundIndex: Int?,
  val itemIndex: Int,
  val firstStepIndex: Int,
  val lastStepIndex: Int,
  val name: String,
  val isGroup: Boolean,
  val colorKey: SemanticColorKey,
  val durationSeconds: Int,
  val sets: Int? = null,
  val stepCount: Int,
  val isExpandable: Boolean,
  val subItems: List<QueueSubItem>,
  val isEstimated: Boolean = false,
  val targetReps: Int? = null,
)

/** Grouping of queue items for a zone (START, MAIN round N, END, or standalone null). */
data class QueueZoneSection(
  val zone: RoutineZone?,
  val roundIndex: Int?,
  val items: List<QueueSectionItem>,
)

/** Single flattened interval step matching `spec/rules.v2.md` §4.4. */
data class IntervalStepV2(
  val index: Int,
  val durationSeconds: Int,
  val durationMs: Long,
  val origin: StepOrigin,
  val blockTypeId: String,
  val customBadgeLabel: String?,
  val role: BlockRole,
  val soundProfile: SoundCueProfile,
  val colorKey: SemanticColorKey,
  val groupName: String,
  val subGroupName: String?,
  val blockName: String,
  val setIndex: Int?,
  val totalSets: Int?,
  val outerSetIndex: Int?,
  val outerTotalSets: Int?,
  val stepUnitIndex: Int?,
  val totalStepUnits: Int?,
  val outerStepUnitIndex: Int?,
  val outerTotalStepUnits: Int?,
  val zone: RoutineZone?,
  val roundIndex: Int?,
  val totalRounds: Int?,
  val activityItemId: String,
  val queueSectionIndex: Int?,
  val queueSubItemIndex: Int?,
  val targetReps: Int? = null,
  val manualAdvance: Boolean = false,
)

/** Complete expanded v2.0 workout timeline and precomputed queue. */
data class ExpandedWorkoutV2(
  val id: String,
  val title: String,
  val hasQueue: Boolean,
  val hasMainZone: Boolean,
  val hasEstimatedDuration: Boolean,
  val totalRounds: Int,
  val queue: List<QueueZoneSection>,
  val steps: List<IntervalStepV2>,
  val totalDurationSeconds: Int,
  val totalDurationMs: Long,
)
