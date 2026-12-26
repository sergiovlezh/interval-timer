package com.sergiovlezh.intervaltimer.ui.components

import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.SavedItemsFilterState
import com.sergiovlezh.intervaltimer.domain.engine.filterLibraryItems
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_SEED_LIBRARY_BLOCKS
import com.sergiovlezh.intervaltimer.domain.model.SEED_BLOCK_HYDRATION_KEY
import com.sergiovlezh.intervaltimer.domain.model.SEED_BLOCK_TRANSITION_KEY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhaseUiHelpersTest {

  private val spanishStrings = mapOf(
    SEED_BLOCK_HYDRATION_KEY to "Hidratación y equipo",
    SEED_BLOCK_TRANSITION_KEY to "Preparar equipo",
  )

  private val englishStrings = mapOf(
    SEED_BLOCK_HYDRATION_KEY to "Hydration & Setup",
    SEED_BLOCK_TRANSITION_KEY to "Equipment Setup",
  )

  @Test
  fun defaultNameKeyToResMapsAllSeededTagsAndBlocks() {
    assertEquals(R.string.group_type_exercise, defaultNameKeyToRes("group_type_exercise"))
    assertEquals(R.string.group_type_warmup, defaultNameKeyToRes("group_type_warmup"))
    assertEquals(R.string.group_type_stretch, defaultNameKeyToRes("group_type_stretch"))
    assertEquals(R.string.group_type_superset, defaultNameKeyToRes("group_type_superset"))
    assertEquals(R.string.preset_hydration_name, defaultNameKeyToRes(SEED_BLOCK_HYDRATION_KEY))
    assertEquals(R.string.preset_transition_name, defaultNameKeyToRes(SEED_BLOCK_TRANSITION_KEY))
    assertNull(defaultNameKeyToRes(null))
    assertNull(defaultNameKeyToRes("unknown_key"))
  }

  @Test
  fun resolveLibraryItemDisplayNameSwitchesDynamicallyAndMatchesFilters() {
    val hydration = DEFAULT_SEED_LIBRARY_BLOCKS[0]
    val transition = DEFAULT_SEED_LIBRARY_BLOCKS[1]

    val resolveEs: (String) -> String = { spanishStrings[it].orEmpty() }
    val resolveEn: (String) -> String = { englishStrings[it].orEmpty() }

    assertEquals("Hidratación y equipo", resolveLibraryItemDisplayName(hydration, resolveEs))
    assertEquals("Preparar equipo", resolveLibraryItemDisplayName(transition, resolveEs))

    assertEquals("Hydration & Setup", resolveLibraryItemDisplayName(hydration, resolveEn))
    assertEquals("Equipment Setup", resolveLibraryItemDisplayName(transition, resolveEn))

    assertEquals(
      listOf(hydration),
      filterLibraryItems(DEFAULT_SEED_LIBRARY_BLOCKS, SavedItemsFilterState(), "Hidratación") {
        resolveLibraryItemDisplayName(it, resolveEs)
      },
    )
    assertEquals(
      listOf(hydration),
      filterLibraryItems(DEFAULT_SEED_LIBRARY_BLOCKS, SavedItemsFilterState(), "Hydration") {
        resolveLibraryItemDisplayName(it, resolveEn)
      },
    )
    assertEquals(
      emptyList<Any>(),
      filterLibraryItems(DEFAULT_SEED_LIBRARY_BLOCKS, SavedItemsFilterState(), "Hidratación") {
        resolveLibraryItemDisplayName(it, resolveEn)
      },
    )
  }

  @Test
  fun resolveLibraryItemDisplayNamePrefersManualNameOverDefaultKey() {
    val renamed = DEFAULT_SEED_LIBRARY_BLOCKS[0].copy(name = "  Mi bloque personalizado  ")

    assertEquals(
      "Mi bloque personalizado",
      resolveLibraryItemDisplayName(renamed) { englishStrings[it].orEmpty() },
    )
  }
}
