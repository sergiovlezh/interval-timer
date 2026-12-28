package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.sergiovlezh.intervaltimer.R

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
  val currentItems by rememberUpdatedState(items)
  val currentOnMove by rememberUpdatedState(onMove)
  var draggedIndex by remember { mutableIntStateOf(-1) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  val itemHeights = remember { mutableStateMapOf<Any, Int>() }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(spacing),
  ) {
    items.forEachIndexed { index, item ->
      val itemKey = key(item)
      val isDragging = draggedIndex == index
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .zIndex(if (isDragging) 1f else 0f)
          .onSizeChanged { size -> itemHeights[itemKey] = size.height }
          .graphicsLayer {
            translationY = if (isDragging) dragOffsetY else 0f
            scaleX = if (isDragging) 1.02f else 1f
            scaleY = if (isDragging) 1.02f else 1f
          },
      ) {
        val handle: @Composable () -> Unit = {
          Box(
            modifier = Modifier
              .size(40.dp)
              .pointerInput(itemKey) {
                detectDragGestures(
                  onDragStart = {
                    val liveIdx = currentItems.indexOfFirst { key(it) == itemKey }
                    if (liveIdx >= 0) {
                      draggedIndex = liveIdx
                      dragOffsetY = 0f
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                  },
                  onDragEnd = {
                    draggedIndex = -1
                    dragOffsetY = 0f
                  },
                  onDragCancel = {
                    draggedIndex = -1
                    dragOffsetY = 0f
                  },
                  onDrag = { change, dragAmount ->
                    change.consume()
                    if (draggedIndex < 0) return@detectDragGestures
                    dragOffsetY += dragAmount.y
                    val rowHeight = (itemHeights[itemKey] ?: 120).coerceAtLeast(60).toFloat()
                    val threshold = rowHeight * 0.65f
                    if (dragOffsetY > threshold && draggedIndex < currentItems.lastIndex) {
                      val from = draggedIndex
                      val to = from + 1
                      currentOnMove(from, to)
                      draggedIndex = to
                      dragOffsetY -= rowHeight
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } else if (dragOffsetY < -threshold && draggedIndex > 0) {
                      val from = draggedIndex
                      val to = from - 1
                      currentOnMove(from, to)
                      draggedIndex = to
                      dragOffsetY += rowHeight
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                  },
                )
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
