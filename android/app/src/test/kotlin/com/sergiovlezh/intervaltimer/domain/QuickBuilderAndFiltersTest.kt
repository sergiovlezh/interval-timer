package com.sergiovlezh.intervaltimer.domain

import com.sergiovlezh.intervaltimer.domain.engine.QuickBuilderValues
import com.sergiovlezh.intervaltimer.domain.engine.SavedItemKindFilter
import com.sergiovlezh.intervaltimer.domain.engine.SavedItemsFilterState
import com.sergiovlezh.intervaltimer.domain.engine.countActiveSavedFilters
import com.sergiovlezh.intervaltimer.domain.engine.countPinnedQuickAccess
import com.sergiovlezh.intervaltimer.domain.engine.filterLibraryItems
import com.sergiovlezh.intervaltimer.domain.engine.groupToQuickBuilderValues
import com.sergiovlezh.intervaltimer.domain.engine.isQuickBuilderCompatible
import com.sergiovlezh.intervaltimer.domain.engine.quickBuilderValuesToGroup
import com.sergiovlezh.intervaltimer.domain.engine.selectQuickAccessTimers
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.MAX_QUICK_ACCESS_TIMERS
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickBuilderAndFiltersTest {

  private var seq = 0
  private fun nextId(): String = "id-${++seq}"

  @Test
  fun selectQuickAccessCapsAt10PinnedFirstThenRecent() {
    val items = (1..14).map { i ->
      quickBuilderValuesToGroup(
        values = QuickBuilderValues(sets = 3, prepSeconds = 0, workSeconds = 30, restSeconds = 15, coolDownSeconds = 0),
        name = "Timer $i",
        genId = ::nextId,
        now = i * 100L,
      ).copy(pinnedToQuickAccess = i <= 4)
    }

    val sel = selectQuickAccessTimers(items, MAX_QUICK_ACCESS_TIMERS)
    assertEquals(10, sel.visible.size)
    assertEquals(14, sel.totalCompatible)
    assertEquals(4, sel.pinnedCount)
    assertTrue(sel.hasMore)
    // First 4 must be the pinned items sorted by lastUsedAt desc
    assertEquals(listOf("Timer 4", "Timer 3", "Timer 2", "Timer 1"), sel.visible.take(4).map { it.name })
    // Remaining 6 must be most recent unpinned items (14 down to 9)
    assertEquals(
      listOf("Timer 14", "Timer 13", "Timer 12", "Timer 11", "Timer 10", "Timer 9"),
      sel.visible.drop(4).map { it.name },
    )
    assertEquals(4, countPinnedQuickAccess(items))
  }

  @Test
  fun newQuickBuilderTimersDefaultToUnpinnedAndRoundTripReps() {
    val created = quickBuilderValuesToGroup(
      values = QuickBuilderValues(
        sets = 4,
        prepSeconds = 5,
        workSeconds = 40,
        restSeconds = 20,
        coolDownSeconds = 10,
        workTargetReps = 12,
        workManualAdvance = true,
      ),
      name = "Pull-ups",
      genId = ::nextId,
      now = 1000L,
    )
    assertFalse(created.pinnedToQuickAccess)
    assertTrue(isQuickBuilderCompatible(created))

    val vals = groupToQuickBuilderValues(created)
    assertEquals(12, vals.workTargetReps)
    assertTrue(vals.workManualAdvance)
    assertEquals(4, vals.sets)
  }

  @Test
  fun compoundGroupIsIncompatibleWithQuickBuilderAndFiltersCorrectly() {
    val block = TimeBlockV2(
      id = "b1",
      name = "Water",
      tagIds = listOf("gt-warmup"),
      typeId = BUILTIN_BLOCK_TYPE_TRANSITION,
      durationSeconds = 90,
    )
    val simple = quickBuilderValuesToGroup(
      values = QuickBuilderValues(),
      name = "Squat",
      genId = ::nextId,
    ).copy(tagIds = listOf("gt-exercise"), pinnedToQuickAccess = true)
    val compound = WorkoutGroup(
      id = "c1",
      name = "Superset A",
      tagIds = listOf("gt-superset"),
      isCompound = true,
      sets = 2,
      items = listOf(TimeBlockV2(id = "cw1", name = "Press", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 40)),
      pinnedToQuickAccess = true,
    )

    assertFalse(isQuickBuilderCompatible(compound))
    val library = listOf(block, simple, compound)

    assertEquals(listOf(block), filterLibraryItems(library, SavedItemsFilterState(itemTypes = listOf(SavedItemKindFilter.BLOCK)), "") { it.name })
    assertEquals(listOf(block), filterLibraryItems(library, SavedItemsFilterState(tagIds = listOf("gt-warmup")), "") { it.name })
    assertEquals(listOf(simple), filterLibraryItems(library, SavedItemsFilterState(pinnedOnly = true), "") { it.name })
    assertEquals(listOf(compound), filterLibraryItems(library, SavedItemsFilterState(tagIds = listOf("gt-superset")), "") { it.name })
    assertEquals(listOf(compound), filterLibraryItems(library, SavedItemsFilterState(), "press") { it.name })
    assertEquals(3, countActiveSavedFilters(SavedItemsFilterState(listOf(SavedItemKindFilter.GROUP), listOf("gt-exercise"), true)))
  }
}
