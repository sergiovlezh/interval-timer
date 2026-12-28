package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sergiovlezh.intervaltimer.R

internal data class ReorderStepResult(
  val targetIndex: Int?,
  val adjustedOffsetY: Float,
)

/**
 * Computes clamped drag offset and whether the dragged item should swap with its neighbor.
 * Uses the neighbor item's height + list spacing so unequal-height rows swap accurately
 * without oscillation.
 */
internal fun computeReorderStep(
  currentIndex: Int,
  itemHeights: List<Float>,
  spacingPx: Float,
  dragOffsetY: Float,
  thresholdFraction: Float = 0.55f,
): ReorderStepResult {
  if (itemHeights.size <= 1 || currentIndex !in itemHeights.indices) {
    return ReorderStepResult(targetIndex = null, adjustedOffsetY = 0f)
  }
  val maxUp = itemHeights.take(currentIndex).sumOf { (it + spacingPx).toDouble() }.toFloat()
  val maxDown = itemHeights.drop(currentIndex + 1).sumOf { (it + spacingPx).toDouble() }.toFloat()
  val clamped = dragOffsetY.coerceIn(-maxUp, maxDown)

  if (clamped > 0f && currentIndex < itemHeights.lastIndex) {
    val step = itemHeights[currentIndex + 1] + spacingPx
    if (clamped >= step * thresholdFraction) {
      val nextMaxUp = maxUp + step
      val nextMaxDown = (maxDown - step).coerceAtLeast(0f)
      return ReorderStepResult(
        targetIndex = currentIndex + 1,
        adjustedOffsetY = (clamped - step).coerceIn(-nextMaxUp, nextMaxDown),
      )
    }
  } else if (clamped < 0f && currentIndex > 0) {
    val step = itemHeights[currentIndex - 1] + spacingPx
    if (-clamped >= step * thresholdFraction) {
      val nextMaxUp = (maxUp - step).coerceAtLeast(0f)
      val nextMaxDown = maxDown + step
      return ReorderStepResult(
        targetIndex = currentIndex - 1,
        adjustedOffsetY = (clamped + step).coerceIn(-nextMaxUp, nextMaxDown),
      )
    }
  }
  return ReorderStepResult(targetIndex = null, adjustedOffsetY = clamped)
}

/**
 * Lightweight, pure-Compose vertical drag-and-drop reorder list triggered strictly
 * from each item's left drag handle (no external dependencies, works inside scroll containers).
 */
@Composable
fun <T> ReorderableColumn(
  items: List<T>,
  key: (T) -> Any,
  onMove: (fromIndex: Int, toIndex: Int) -> Unit,
  modifier: Modifier = Modifier,
  spacing: Dp = 8.dp,
  itemContent: @Composable (item: T, index: Int, dragHandle: @Composable () -> Unit) -> Unit,
) {
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val spacingPx = with(density) { spacing.toPx() }
  val dragElevationPx = with(density) { 8.dp.toPx() }
  val currentItems by rememberUpdatedState(items)
  val currentKey by rememberUpdatedState(key)
  val currentOnMove by rememberUpdatedState(onMove)
  var draggedKey by remember { mutableStateOf<Any?>(null) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  var pendingTargetIndex by remember { mutableIntStateOf(-1) }
  val itemHeights = remember { mutableStateMapOf<Any, Int>() }

  fun resetDrag() {
    draggedKey = null
    dragOffsetY = 0f
    pendingTargetIndex = -1
  }

  LaunchedEffect(items) {
    val activeKeys = items.mapTo(HashSet()) { key(it) }
    itemHeights.keys.retainAll(activeKeys)
    if (draggedKey != null && draggedKey !in activeKeys) {
      resetDrag()
    }
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(spacing),
  ) {
    items.forEachIndexed { index, item ->
      val itemKey = key(item)
      key(itemKey) {
        val isDragging = draggedKey == itemKey
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 1f else 0f)
            .onSizeChanged { size -> itemHeights[itemKey] = size.height }
            .graphicsLayer {
              translationY = if (isDragging) dragOffsetY else 0f
              shadowElevation = if (isDragging) dragElevationPx else 0f
              shape = RoundedCornerShape(18.dp)
              clip = false
            },
        ) {
          val handle: @Composable () -> Unit = {
            Box(
              modifier = Modifier
                .size(40.dp)
                .pointerInput(itemKey) {
                  try {
                    detectDragGestures(
                      onDragStart = {
                        if (currentItems.size <= 1) return@detectDragGestures
                        val liveIdx = currentItems.indexOfFirst { currentKey(it) == itemKey }
                        if (liveIdx >= 0) {
                          draggedKey = itemKey
                          dragOffsetY = 0f
                          pendingTargetIndex = -1
                          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                      },
                      onDragEnd = {
                        if (draggedKey == itemKey) resetDrag()
                      },
                      onDragCancel = {
                        if (draggedKey == itemKey) resetDrag()
                      },
                      onDrag = { change, dragAmount ->
                        change.consume()
                        if (draggedKey != itemKey) return@detectDragGestures
                        val currentIdx = currentItems.indexOfFirst { currentKey(it) == itemKey }
                        if (currentIdx < 0) {
                          resetDrag()
                          return@detectDragGestures
                        }
                        val nextOffset = dragOffsetY + dragAmount.y
                        if (pendingTargetIndex >= 0) {
                          if (currentIdx == pendingTargetIndex) {
                            pendingTargetIndex = -1
                          } else {
                            dragOffsetY = nextOffset
                            return@detectDragGestures
                          }
                        }
                        val heights = currentItems.map {
                          (itemHeights[currentKey(it)] ?: 120).coerceAtLeast(60).toFloat()
                        }
                        val step = computeReorderStep(currentIdx, heights, spacingPx, nextOffset)
                        dragOffsetY = step.adjustedOffsetY
                        if (step.targetIndex != null) {
                          pendingTargetIndex = step.targetIndex
                          currentOnMove(currentIdx, step.targetIndex)
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                      },
                    )
                  } finally {
                    if (draggedKey == itemKey) resetDrag()
                  }
                }
                .padding(4.dp),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.DragIndicator,
                contentDescription = stringResource(R.string.drag_handle_cd),
                tint = if (isDragging) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                },
              )
            }
          }
          itemContent(item, index, handle)
        }
      }
    }
  }
}
