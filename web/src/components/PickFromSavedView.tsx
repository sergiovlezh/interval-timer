import { useMemo, useState } from 'react';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatEstimatedDurationSeconds } from '../domain/formatters.ts';
import {
  countActiveSavedFilters,
  EMPTY_SAVED_FILTERS,
  filterLibraryItems,
  type SavedItemsFilterState,
} from '../domain/libraryFilters.ts';
import type {
  BlockTypeDefinition,
  GroupTypeDefinition,
  LibraryItem,
} from '../domain/models.ts';
import {
  computeLibraryItemDurationSeconds,
  hasEstimatedLibraryItemDuration,
  isCompoundGroup,
  resolveBlockType,
  resolveGroupIcon,
  type TreeEvalOptions,
} from '../domain/treeUtils.ts';
import { useI18n } from '../i18n/index.tsx';
import { resolveBlockTypeLabel, resolveGroupTypeLabel } from './GroupNodeEditor.tsx';
import {
  ArrowBackIcon,
  BlockVisual,
  CloseIcon,
  FilterListIcon,
  SearchIcon,
} from './Icons.tsx';
import { SavedFilterDrawer } from './SavedFilterDrawer.tsx';

interface PickFromSavedViewProps {
  library: readonly LibraryItem[];
  groupTypes: readonly GroupTypeDefinition[];
  blockTypes: readonly BlockTypeDefinition[];
  evalOptions: TreeEvalOptions;
  onPick: (item: LibraryItem) => void;
  onBack: () => void;
}

/** Full-page picker allowing 1-tap cloning of any Saved item into a Routine zone. */
export function PickFromSavedView({
  library,
  groupTypes,
  blockTypes,
  evalOptions,
  onPick,
  onBack,
}: PickFromSavedViewProps) {
  const { t } = useI18n();
  const [searchQuery, setSearchQuery] = useState('');
  const [filters, setFilters] = useState<SavedItemsFilterState>(EMPTY_SAVED_FILTERS);
  const [drawerOpen, setDrawerOpen] = useState(false);

  const getDisplayName = (item: LibraryItem) => {
    const trimmed = item.name.trim();
    if (trimmed.length > 0) return trimmed;
    if (item.kind === 'block' && item.defaultNameKey) return t(item.defaultNameKey);
    return '';
  };

  const filteredItems = useMemo(
    () => filterLibraryItems(library, filters, searchQuery, getDisplayName),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [library, filters, searchQuery, t],
  );
  const activeFilterCount = countActiveSavedFilters(filters);

  return (
    <div className="flex flex-1 flex-col">
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center gap-1 bg-background px-2">
        <button
          type="button"
          aria-label={t('action_back')}
          onClick={onBack}
          className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full text-on-surface hover:bg-surface-container"
        >
          <ArrowBackIcon className="h-6 w-6" />
        </button>
        <h1 className="truncate text-lg font-medium text-on-surface">
          {t('pick_from_saved_title')}
        </h1>
      </header>

      <div className="pb-safe flex flex-1 flex-col gap-3 px-4 pb-8 pt-1">
        <p className="text-xs leading-relaxed text-on-surface-variant">
          {t('pick_from_saved_desc')}
        </p>

        {/* Search + Filter */}
        <div className="flex items-center gap-2">
          <div className="relative flex flex-1 items-center">
            <SearchIcon className="pointer-events-none absolute left-3.5 h-5 w-5 text-on-surface-variant" />
            <input
              type="search"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder={t('library_search_placeholder')}
              aria-label={t('library_search_placeholder')}
              className="min-h-12 w-full rounded-full bg-surface-container pl-11 pr-10 text-sm text-on-surface placeholder:text-on-surface-variant/70 focus:outline-none focus:ring-2 focus:ring-primary"
            />
            {searchQuery ? (
              <button
                type="button"
                aria-label={t('action_clear')}
                onClick={() => setSearchQuery('')}
                className="absolute right-2 flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high"
              >
                <CloseIcon className="h-4 w-4" />
              </button>
            ) : null}
          </div>
          <button
            type="button"
            aria-label={t('library_filter_cd')}
            aria-haspopup="dialog"
            onClick={() => setDrawerOpen(true)}
            className={`relative flex h-12 w-12 shrink-0 items-center justify-center rounded-full ${
              activeFilterCount > 0
                ? 'bg-primary-container text-on-primary-container'
                : 'bg-surface-container text-on-surface-variant hover:text-on-surface'
            }`}
          >
            <FilterListIcon className="h-5 w-5" />
            {activeFilterCount > 0 ? (
              <span className="absolute -right-0.5 -top-0.5 flex h-5 min-w-5 items-center justify-center rounded-full bg-primary px-1 text-[10px] font-bold text-on-primary">
                {activeFilterCount}
              </span>
            ) : null}
          </button>
        </div>

        {filteredItems.length === 0 ? (
          <div className="flex flex-1 flex-col items-center justify-center rounded-3xl bg-surface-container px-6 py-12 text-center">
            <p className="text-base font-semibold text-on-surface">{t('library_empty_title')}</p>
            <p className="mt-1 text-sm text-on-surface-variant">{t('library_empty_subtitle')}</p>
          </div>
        ) : (
          <div className="flex flex-col gap-2.5">
            {filteredItems.map((item) => {
              const displayName = getDisplayName(item) || t('phase_time_block');
              const duration = computeLibraryItemDurationSeconds(item, evalOptions);
              const isEstimated = hasEstimatedLibraryItemDuration(item, evalOptions);

              if (item.kind === 'block') {
                const bt = resolveBlockType(item.typeId, blockTypes);
                const colors = getSemanticColorVars(bt.colorKey);
                const hasVisual = Boolean(item.iconEmoji) || item.iconName !== 'none';
                const blockTags = (item.tagIds ?? [])
                  .map((id) => groupTypes.find((g) => g.id === id))
                  .filter((g): g is NonNullable<typeof g> => g !== undefined);
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => onPick(item)}
                    className="flex w-full items-start gap-3 rounded-3xl bg-surface-container p-4 text-left transition-colors hover:bg-surface-container-high active:scale-[0.99]"
                  >
                    {hasVisual ? (
                      <span
                        className="mt-0.5 flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl text-lg"
                        style={{
                          backgroundColor: colors.containerVar,
                          color: colors.onContainerVar,
                        }}
                      >
                        <BlockVisual block={item} className="h-5 w-5" />
                      </span>
                    ) : null}
                    <div className="min-w-0 flex-1">
                      <p className="truncate text-base font-semibold text-on-surface">
                        {displayName}
                      </p>
                      <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-on-surface-variant">
                        <span className="rounded-full bg-surface-container-high px-2 py-0.5 text-[11px] font-semibold text-on-surface">
                          {t('item_kind_block')}
                        </span>
                        <span
                          className="rounded-full px-2 py-0.5 text-[11px] font-semibold"
                          style={{
                            backgroundColor: colors.containerVar,
                            color: colors.onContainerVar,
                          }}
                        >
                          {resolveBlockTypeLabel(bt, t)}
                        </span>
                        {blockTags.map((tag) => {
                          const c = getSemanticColorVars(tag.colorKey);
                          return (
                            <span
                              key={tag.id}
                              className="rounded-full px-2 py-0.5 text-[11px] font-semibold"
                              style={{ backgroundColor: c.containerVar, color: c.onContainerVar }}
                            >
                              {resolveGroupTypeLabel(tag, t)}
                            </span>
                          );
                        })}
                        <span className="font-mono-tnum">
                          {formatEstimatedDurationSeconds(duration, isEstimated)}
                        </span>
                        {item.targetReps && item.targetReps >= 1 ? (
                          <span className="rounded-full bg-surface-container-high px-2 py-0.5 text-[11px] font-semibold text-primary">
                            {t('reps_badge', item.targetReps)}
                          </span>
                        ) : null}
                      </div>
                    </div>
                  </button>
                );
              }

              const compound = isCompoundGroup(item);
              const groupIcon = resolveGroupIcon(item);
              const hasGroupVisual = Boolean(groupIcon.iconEmoji) || groupIcon.iconName !== 'none';
              const tags = item.tagIds
                .map((id) => groupTypes.find((g) => g.id === id))
                .filter((g): g is NonNullable<typeof g> => g !== undefined);
              const firstTagColors = tags[0] ? getSemanticColorVars(tags[0].colorKey) : null;

              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => onPick(item)}
                  className="flex w-full items-start gap-3 rounded-3xl bg-surface-container p-4 text-left transition-colors hover:bg-surface-container-high active:scale-[0.99]"
                >
                  {hasGroupVisual ? (
                    <span
                      className="mt-0.5 flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-surface-container-high text-on-surface text-lg"
                      style={
                        firstTagColors
                          ? {
                              backgroundColor: firstTagColors.containerVar,
                              color: firstTagColors.onContainerVar,
                            }
                          : undefined
                      }
                    >
                      <BlockVisual block={groupIcon} className="h-5 w-5" />
                    </span>
                  ) : null}
                  <div className="min-w-0 flex-1">
                    <p className="truncate text-base font-semibold text-on-surface">
                      {displayName}
                    </p>
                    <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-on-surface-variant">
                      <span className="rounded-full bg-surface-container-high px-2 py-0.5 text-[11px] font-semibold text-on-surface">
                        {compound ? t('item_kind_compound') : t('item_kind_group')}
                      </span>
                      {tags.map((tag) => {
                        const c = getSemanticColorVars(tag.colorKey);
                        return (
                          <span
                            key={tag.id}
                            className="rounded-full px-2 py-0.5 text-[11px] font-semibold"
                            style={{ backgroundColor: c.containerVar, color: c.onContainerVar }}
                          >
                            {resolveGroupTypeLabel(tag, t)}
                          </span>
                        );
                      })}
                      <span className="font-mono-tnum">
                        {formatEstimatedDurationSeconds(duration, isEstimated)}
                      </span>
                      <span>
                        {item.sets}× · {t('groups_zone_meta_items', item.items.length)}
                      </span>
                    </div>
                  </div>
                </button>
              );
            })}
          </div>
        )}
      </div>

      <SavedFilterDrawer
        open={drawerOpen}
        filters={filters}
        tags={groupTypes}
        resultCount={filteredItems.length}
        onChange={setFilters}
        onDismiss={() => setDrawerOpen(false)}
      />
    </div>
  );
}
