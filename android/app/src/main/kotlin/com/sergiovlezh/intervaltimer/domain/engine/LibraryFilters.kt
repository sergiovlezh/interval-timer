package com.sergiovlezh.intervaltimer.domain.engine

import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup

enum class SavedItemKindFilter {
  BLOCK,
  GROUP,
  COMPOUND,
}

data class SavedItemsFilterState(
  val itemTypes: List<SavedItemKindFilter> = emptyList(),
  val tagIds: List<String> = emptyList(),
  val pinnedOnly: Boolean = false,
)

fun getLibraryItemKind(item: LibraryItem): SavedItemKindFilter = when (item) {
  is TimeBlockV2 -> SavedItemKindFilter.BLOCK
  is WorkoutGroup -> if (isCompoundGroup(item)) SavedItemKindFilter.COMPOUND else SavedItemKindFilter.GROUP
}

fun countActiveSavedFilters(state: SavedItemsFilterState): Int =
  state.itemTypes.size + state.tagIds.size + (if (state.pinnedOnly) 1 else 0)

private fun matchesQuery(
  item: LibraryItem,
  q: String,
  getDisplayName: (LibraryItem) -> String,
): Boolean {
  if (getDisplayName(item).lowercase().contains(q)) return true
  if (item is WorkoutGroup) {
    if (item.startBlock != null && matchesQuery(item.startBlock, q, getDisplayName)) return true
    if (item.endBlock != null && matchesQuery(item.endBlock, q, getDisplayName)) return true
    return item.items.any { matchesQuery(it, q, getDisplayName) }
  }
  return false
}

fun filterLibraryItems(
  items: List<LibraryItem>,
  state: SavedItemsFilterState,
  query: String,
  getDisplayName: (LibraryItem) -> String,
): List<LibraryItem> {
  val q = query.trim().lowercase()
  return items.filter { item ->
    if (state.itemTypes.isNotEmpty() && getLibraryItemKind(item) !in state.itemTypes) {
      return@filter false
    }
    if (state.tagIds.isNotEmpty()) {
      val itemTagIds = when (item) {
        is WorkoutGroup -> item.tagIds
        is TimeBlockV2 -> item.tagIds
      }
      if (itemTagIds.none { it in state.tagIds }) return@filter false
    }
    if (state.pinnedOnly && !isQuickAccessCompatible(item)) {
      return@filter false
    }
    if (q.isNotEmpty() && !matchesQuery(item, q, getDisplayName)) {
      return@filter false
    }
    true
  }
}
