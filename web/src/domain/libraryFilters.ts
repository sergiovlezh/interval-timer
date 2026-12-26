import type { LibraryItem } from './models.ts';
import { isQuickBuilderCompatible } from './quickBuilderCompat.ts';
import { isCompoundGroup } from './treeUtils.ts';

export type SavedItemKindFilter = 'block' | 'group' | 'compound';

export interface SavedItemsFilterState {
  itemTypes: SavedItemKindFilter[];
  tagIds: string[];
  pinnedOnly: boolean;
}

export const EMPTY_SAVED_FILTERS: SavedItemsFilterState = {
  itemTypes: [],
  tagIds: [],
  pinnedOnly: false,
};

export function getLibraryItemKind(item: LibraryItem): SavedItemKindFilter {
  if (item.kind === 'block') return 'block';
  return isCompoundGroup(item) ? 'compound' : 'group';
}

export function countActiveSavedFilters(state: SavedItemsFilterState): number {
  return state.itemTypes.length + state.tagIds.length + (state.pinnedOnly ? 1 : 0);
}

function matchesQuery(
  item: LibraryItem,
  q: string,
  getDisplayName: (item: LibraryItem) => string,
): boolean {
  if (getDisplayName(item).toLowerCase().includes(q)) return true;
  if (item.kind === 'group') {
    if (item.startBlock && matchesQuery(item.startBlock, q, getDisplayName)) return true;
    if (item.endBlock && matchesQuery(item.endBlock, q, getDisplayName)) return true;
    return item.items.some((child) => matchesQuery(child, q, getDisplayName));
  }
  return false;
}

export function filterLibraryItems(
  items: readonly LibraryItem[],
  state: SavedItemsFilterState,
  query: string,
  getDisplayName: (item: LibraryItem) => string,
): LibraryItem[] {
  const q = query.trim().toLowerCase();
  return items.filter((item) => {
    if (state.itemTypes.length > 0 && !state.itemTypes.includes(getLibraryItemKind(item))) {
      return false;
    }
    if (state.tagIds.length > 0) {
      if (item.kind !== 'group') return false;
      if (!item.tagIds.some((id) => state.tagIds.includes(id))) return false;
    }
    if (state.pinnedOnly) {
      if (!(item.kind === 'group' && item.pinnedToQuickAccess && isQuickBuilderCompatible(item))) {
        return false;
      }
    }
    if (q.length > 0 && !matchesQuery(item, q, getDisplayName)) return false;
    return true;
  });
}
