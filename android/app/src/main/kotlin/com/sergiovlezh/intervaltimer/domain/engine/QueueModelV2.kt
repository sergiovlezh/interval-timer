package com.sergiovlezh.intervaltimer.domain.engine

import com.sergiovlezh.intervaltimer.domain.model.QueueZoneSection

data class QueueSectionPosition(
  val zoneIndex: Int,
  val itemIndex: Int,
)

/** Finds the 0-based queue section position containing the given step index. */
fun findActiveQueueSectionPosition(
  queue: List<QueueZoneSection>,
  currentStepIndex: Int,
): QueueSectionPosition? {
  queue.forEachIndexed { zoneIndex, section ->
    section.items.forEachIndexed { itemIndex, item ->
      if (currentStepIndex in item.firstStepIndex..item.lastStepIndex) {
        return QueueSectionPosition(zoneIndex = zoneIndex, itemIndex = itemIndex)
      }
    }
  }
  return null
}

fun isQueueRangeCompleted(lastStepIndex: Int, currentStepIndex: Int): Boolean =
  currentStepIndex > lastStepIndex

fun isQueueRangeActive(firstStepIndex: Int, lastStepIndex: Int, currentStepIndex: Int): Boolean =
  currentStepIndex in firstStepIndex..lastStepIndex
