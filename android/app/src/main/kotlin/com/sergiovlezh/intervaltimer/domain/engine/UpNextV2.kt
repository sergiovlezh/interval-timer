package com.sergiovlezh.intervaltimer.domain.engine

import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_PREP
import com.sergiovlezh.intervaltimer.domain.model.BlockRole
import com.sergiovlezh.intervaltimer.domain.model.IntervalStepV2
import com.sergiovlezh.intervaltimer.domain.model.StepOrigin

data class StepSubtitleFormatters(
  val standaloneBlock: String,
  val setOf: (index: Int, total: Int) -> String,
  val stepOf: (index: Int, total: Int) -> String,
)

/** Formats the active step primary title deterministically from structural names. */
fun formatStepTitle(step: IntervalStepV2, fallbackTitle: String): String {
  val parts = listOfNotNull(
    step.groupName.takeIf { it.isNotBlank() },
    step.subGroupName?.takeIf { it.isNotBlank() },
  )
  val blockName = step.blockName.trim()

  return when (parts.size) {
    0 -> blockName.ifEmpty { fallbackTitle }
    1 -> if (blockName.isNotEmpty()) "${parts[0]} - $blockName" else parts[0]
    else -> if (blockName.isNotEmpty()) {
      "${parts[0]} - ${parts[1]} ($blockName)"
    } else {
      "${parts[0]} - ${parts[1]}"
    }
  }
}

/** Formats the adaptive progress subtitle beneath the active step title. */
fun formatStepSubtitle(
  step: IntervalStepV2,
  badgeLabel: String,
  formatters: StepSubtitleFormatters,
): String {
  if (step.origin == StepOrigin.STANDALONE_BLOCK) return formatters.standaloneBlock
  if (step.origin == StepOrigin.GROUP_START || step.origin == StepOrigin.GROUP_END) {
    return badgeLabel
  }

  val segments = mutableListOf<String>()
  if (step.outerSetIndex != null && step.outerTotalSets != null && step.outerTotalSets > 1) {
    segments.add(formatters.setOf(step.outerSetIndex, step.outerTotalSets))
  }
  if (
    step.outerStepUnitIndex != null &&
    step.outerTotalStepUnits != null &&
    step.outerTotalStepUnits > 1
  ) {
    segments.add(formatters.stepOf(step.outerStepUnitIndex, step.outerTotalStepUnits))
  }

  val hideRedundantInnerSingleSet =
    step.outerTotalSets != null && step.outerTotalSets > 1 && step.totalSets == 1
  if (
    step.setIndex != null &&
    step.totalSets != null &&
    !hideRedundantInnerSingleSet &&
    (step.totalSets > 1 || (step.totalStepUnits ?: 0) <= 1)
  ) {
    segments.add(formatters.setOf(step.setIndex, step.totalSets))
  }

  if (step.stepUnitIndex != null && step.totalStepUnits != null && step.totalStepUnits > 1) {
    segments.add(formatters.stepOf(step.stepUnitIndex, step.totalStepUnits))
  }

  return if (segments.isNotEmpty()) segments.joinToString(" • ") else badgeLabel
}

/** Formats the "Up Next" pill title for a v2 IntervalStepV2. */
fun resolveUpNextTitle(
  nextStep: IntervalStepV2,
  nextBadgeLabel: String,
  prepNamedFormatter: (name: String) -> String,
): String {
  if (nextStep.origin == StepOrigin.GROUP_START && nextStep.blockTypeId == BUILTIN_BLOCK_TYPE_PREP) {
    val target = formatStepTitle(nextStep, "").trim()
    return if (target.isNotEmpty()) prepNamedFormatter(target) else nextBadgeLabel
  }
  if (nextStep.role == BlockRole.REST && nextStep.blockName.trim().isEmpty()) {
    return nextBadgeLabel
  }
  return formatStepTitle(nextStep, nextBadgeLabel)
}
