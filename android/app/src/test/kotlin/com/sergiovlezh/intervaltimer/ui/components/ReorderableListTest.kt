package com.sergiovlezh.intervaltimer.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReorderableListTest {

  @Test
  fun equalHeightSwapDownAndUpAccountsForSpacingWithoutOscillation() {
    val heights = listOf(100f, 100f, 100f)
    val spacing = 16f
    val step = 116f

    // Below threshold: no swap
    val below = computeReorderStep(currentIndex = 0, itemHeights = heights, spacingPx = spacing, dragOffsetY = step * 0.50f)
    assertNull(below.targetIndex)
    assertEquals(step * 0.50f, below.adjustedOffsetY, 0.01f)

    // Crosses threshold downward: swaps to 1 and shifts offset by -step
    val down = computeReorderStep(currentIndex = 0, itemHeights = heights, spacingPx = spacing, dragOffsetY = step * 0.60f)
    assertEquals(1, down.targetIndex)
    assertEquals(step * 0.60f - step, down.adjustedOffsetY, 0.01f)

    // Immediately after swap at the adjusted offset: must NOT bounce back up
    val settle = computeReorderStep(currentIndex = 1, itemHeights = heights, spacingPx = spacing, dragOffsetY = down.adjustedOffsetY)
    assertNull(settle.targetIndex)
    assertEquals(down.adjustedOffsetY, settle.adjustedOffsetY, 0.01f)

    // Crosses threshold upward from 1 back to 0
    val up = computeReorderStep(currentIndex = 1, itemHeights = heights, spacingPx = spacing, dragOffsetY = -step * 0.60f)
    assertEquals(0, up.targetIndex)
    assertEquals(-step * 0.60f + step, up.adjustedOffsetY, 0.01f)
  }

  @Test
  fun unequalHeightSwapUsesNeighborHeight() {
    // Short item (80px) above tall item (200px) with 20px spacing -> neighbor step is 220px
    val heights = listOf(80f, 200f)
    val spacing = 20f

    // Dragging 100px is past own height (80) but below neighbor threshold (220 * 0.55 = 121)
    val notYet = computeReorderStep(currentIndex = 0, itemHeights = heights, spacingPx = spacing, dragOffsetY = 100f)
    assertNull(notYet.targetIndex)
    assertEquals(100f, notYet.adjustedOffsetY, 0.01f)

    // Dragging 130px crosses neighbor threshold -> swaps to index 1, offset becomes 130 - 220 = -90
    val swapped = computeReorderStep(currentIndex = 0, itemHeights = heights, spacingPx = spacing, dragOffsetY = 130f)
    assertEquals(1, swapped.targetIndex)
    assertEquals(-90f, swapped.adjustedOffsetY, 0.01f)

    // Reverse swap: tall item (200px) dragging up past short neighbor (80 + 20 = 100px)
    val swappedBack = computeReorderStep(currentIndex = 1, itemHeights = heights, spacingPx = spacing, dragOffsetY = -60f)
    assertEquals(0, swappedBack.targetIndex)
    assertEquals(40f, swappedBack.adjustedOffsetY, 0.01f)
  }

  @Test
  fun clampsDragOffsetToListBounds() {
    val heights = listOf(100f, 120f, 80f)
    val spacing = 10f

    // Top item cannot drag upward beyond 0
    val topClamped = computeReorderStep(currentIndex = 0, itemHeights = heights, spacingPx = spacing, dragOffsetY = -200f)
    assertNull(topClamped.targetIndex)
    assertEquals(0f, topClamped.adjustedOffsetY, 0.01f)

    // Bottom item cannot drag downward beyond 0
    val bottomClamped = computeReorderStep(currentIndex = 2, itemHeights = heights, spacingPx = spacing, dragOffsetY = 200f)
    assertNull(bottomClamped.targetIndex)
    assertEquals(0f, bottomClamped.adjustedOffsetY, 0.01f)

    // Middle item clamps to neighbor distances
    val maxDown = 80f + spacing
    val middleDown = computeReorderStep(currentIndex = 1, itemHeights = heights, spacingPx = spacing, dragOffsetY = 500f)
    assertEquals(2, middleDown.targetIndex)
    assertEquals(0f, middleDown.adjustedOffsetY, 0.01f)

    // Verify single-item list never moves
    val single = computeReorderStep(currentIndex = 0, itemHeights = listOf(100f), spacingPx = spacing, dragOffsetY = 50f)
    assertNull(single.targetIndex)
    assertEquals(0f, single.adjustedOffsetY, 0.01f)

    assertEquals(90f, maxDown, 0.01f)
  }
}
