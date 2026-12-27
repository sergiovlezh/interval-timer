import { describe, expect, it } from 'vitest';
import type { LibraryItem, WorkoutGroup } from '../domain/models.ts';
import {
  countActiveSavedFilters,
  filterLibraryItems,
  getLibraryItemKind,
  EMPTY_SAVED_FILTERS,
} from '../domain/libraryFilters.ts';

const work = (id: string, name = '') => ({
  kind: 'block' as const,
  id,
  name,
  typeId: 'builtin:work',
  durationSeconds: 30,
  iconName: 'timer' as const,
});

const group = (id: string, extra: Partial<WorkoutGroup> = {}): WorkoutGroup => ({
  kind: 'group',
  id,
  name: id,
  tagIds: [],
  sets: 1,
  startBlock: null,
  items: [work(`${id}-w`)],
  endBlock: null,
  pinnedToQuickAccess: false,
  ...extra,
});

const name = (i: LibraryItem) => i.name;

describe('libraryFilters', () => {
  const simple = group('simple', { tagIds: ['t1'], pinnedToQuickAccess: true });
  const compound = group('compound', { isCompound: true, tagIds: ['t1', 't2'] });
  const nested = group('nested', {
    items: [group('inner')],
  });
  const block = { ...work('blk', 'Water'), tagIds: ['t2'] };
  const items: LibraryItem[] = [simple, compound, nested, block];

  it('classifies kinds', () => {
    expect(getLibraryItemKind(block)).toBe('block');
    expect(getLibraryItemKind(simple)).toBe('group');
    expect(getLibraryItemKind(compound)).toBe('compound');
    expect(getLibraryItemKind(nested)).toBe('compound');
  });

  it('filters by type, tag, pinned, and query', () => {
    const f = (patch: Partial<typeof EMPTY_SAVED_FILTERS>, q = '') =>
      filterLibraryItems(items, { ...EMPTY_SAVED_FILTERS, ...patch }, q, name).map((i) => i.id);
    expect(f({})).toHaveLength(4);
    expect(f({ itemTypes: ['block'] })).toEqual(['blk']);
    expect(f({ itemTypes: ['group', 'compound'] })).toEqual(['simple', 'compound', 'nested']);
    expect(f({ tagIds: ['t2'] })).toEqual(['compound', 'blk']);
    expect(f({ itemTypes: ['block'], tagIds: ['t2'] })).toEqual(['blk']);
    expect(f({ tagIds: ['t1'] })).toEqual(['simple', 'compound']);
    expect(f({ pinnedOnly: true })).toEqual(['simple']);
    expect(f({}, 'inner')).toEqual(['nested']);
    expect(countActiveSavedFilters({ itemTypes: ['block'], tagIds: ['a', 'b'], pinnedOnly: true })).toBe(4);
  });
});
