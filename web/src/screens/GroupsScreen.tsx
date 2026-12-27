import { useEffect, useMemo, useState } from 'react';
import { resolveGroupTypeLabel } from '../components/GroupNodeEditor.tsx';
import {
  AddIcon,
  BlockVisual,
  CloseIcon,
  CopyIcon,
  DeleteIcon,
  EditIcon,
  ExpandLessIcon,
  ExpandMoreIcon,
  FilterListIcon,
  PlayIcon,
  SearchIcon,
} from '../components/Icons.tsx';
import { SavedFilterDrawer } from '../components/SavedFilterDrawer.tsx';
import { UndoToast, useUndoToast } from '../components/UndoToast.tsx';
import { useIsDesktopPointer } from '../components/useIsDesktopPointer.ts';
import { useApp } from '../context/AppContext.tsx';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatEstimatedDurationSeconds } from '../domain/formatters.ts';
import {
  EMPTY_SAVED_FILTERS,
  type SavedItemsFilterState,
} from '../domain/libraryFilters.ts';
import type { LibraryItem, Routine, RoutineEntry } from '../domain/models.ts';
import {
  cloneRoutineWithFreshIds,
  computeLibraryItemDurationSeconds,
  computeRoutineDurationSeconds,
  hasEstimatedLibraryItemDuration,
  hasEstimatedRoutineDuration,
  resolveBlockType,
  resolveGroupIcon,
  resolveRoutineIcon,
} from '../domain/treeUtils.ts';
import { expandRoutine } from '../domain/workoutExpander.ts';
import { useI18n } from '../i18n/index.tsx';
import { generateId } from '../services/storage.ts';

interface GroupsScreenProps {
  onNavigateToActiveTimer: () => void;
  onCreateGroup: () => void;
  onEditGroup: (groupId: string) => void;
}

function itemMatchesQuery(item: LibraryItem, q: string): boolean {
  if (item.name.toLowerCase().includes(q)) return true;
  if (item.kind === 'group') {
    if (item.startBlock?.name.toLowerCase().includes(q)) return true;
    if (item.endBlock?.name.toLowerCase().includes(q)) return true;
    return item.items.some((child) => itemMatchesQuery(child, q));
  }
  return false;
}

export function GroupsScreen({
  onNavigateToActiveTimer,
  onCreateGroup,
  onEditGroup,
}: GroupsScreenProps) {
  const { t } = useI18n();
  const {
    routines,
    groupTypes,
    blockTypes,
    settings,
    storageWarning,
    saveRoutine,
    deleteRoutine,
    sessionController,
  } = useApp();
  const isDesktop = useIsDesktopPointer();
  const { toast, showToast, dismissToast, pauseToast, resumeToast } = useUndoToast();

  const [query, setQuery] = useState('');
  const [filters, setFilters] = useState<SavedItemsFilterState>(EMPTY_SAVED_FILTERS);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [expandedRoutineId, setExpandedRoutineId] = useState<string | null>(null);

  const evalOpts = useMemo(
    () => ({
      skipFinalRestOnLastSet: settings.skipFinalRestOnLastSet,
      skipNestedPrepAndCooldown: settings.skipNestedPrepAndCooldown,
      blockTypes,
    }),
    [settings.skipFinalRestOnLastSet, settings.skipNestedPrepAndCooldown, blockTypes],
  );

  const filteredRoutines = useMemo(() => {
    const q = query.trim().toLowerCase();
    return routines.filter((r) => {
      if (filters.tagIds.length > 0) {
        const rTags = r.tagIds ?? [];
        if (!rTags.some((id) => filters.tagIds.includes(id))) return false;
      }
      if (!q) return true;
      return (
        r.name.toLowerCase().includes(q) ||
        [...r.startItems, ...r.mainItems, ...r.endItems].some((it) => itemMatchesQuery(it, q))
      );
    });
  }, [routines, query, filters.tagIds]);

  const activeFilterCount = filters.tagIds.length;

  useEffect(() => {
    if (expandedRoutineId && !filteredRoutines.some((r) => r.id === expandedRoutineId)) {
      setExpandedRoutineId(null);
    }
  }, [expandedRoutineId, filteredRoutines]);

  const expandedRoutine = useMemo(
    () => filteredRoutines.find((r) => r.id === expandedRoutineId) ?? null,
    [filteredRoutines, expandedRoutineId],
  );

  const handlePlayRoutine = (routine: Routine) => {
    const workout = expandRoutine(routine, {
      ...evalOpts,
      resolveName: (k) => t(k as Parameters<typeof t>[0]),
    });
    const result = sessionController.startWorkout(workout, true);
    if (result.ok) {
      onNavigateToActiveTimer();
    }
  };

  const handleDuplicate = (routine: Routine) => {
    const copy: Routine = {
      ...cloneRoutineWithFreshIds(routine, generateId),
      name: `${routine.name} (${t('groups_copy_suffix')})`,
    };
    saveRoutine(copy);
    showToast({
      message: t('item_duplicated_snackbar', routine.name),
      onUndo: () => {
        deleteRoutine(copy.id);
        setExpandedRoutineId((cur) => (cur === copy.id ? null : cur));
      },
    });
  };

  const handleDeleteRoutine = (routine: Routine) => {
    const deleted = structuredClone(routine);
    deleteRoutine(deleted.id);
    if (expandedRoutineId === deleted.id) setExpandedRoutineId(null);
    showToast({
      message: t('routine_deleted_snackbar', deleted.name),
      onUndo: () => saveRoutine(deleted),
    });
  };

  const renderZoneSummary = (label: string, items: RoutineEntry[]) => {
    if (items.length === 0) return null;
    return (
      <div className="flex flex-col gap-1.5">
        <p className="text-[11px] font-semibold tracking-wider text-on-surface-variant uppercase">
          {label}
        </p>
        <ul className="flex flex-col gap-1.5">
          {items.map((item) => {
            const dur = computeLibraryItemDurationSeconds(item, evalOpts);
            const itemEst = hasEstimatedLibraryItemDuration(item, evalOpts);
            const colorKey =
              item.kind === 'block'
                ? resolveBlockType(item.typeId, blockTypes).colorKey
                : item.items[0]?.kind === 'block'
                  ? resolveBlockType(item.items[0].typeId, blockTypes).colorKey
                  : 'MINT_TEAL';
            const colors = getSemanticColorVars(colorKey);
            const displayName =
              item.name.trim() ||
              (item.kind === 'block' && item.defaultNameKey ? t(item.defaultNameKey) : '');
            const itemIcon =
              item.kind === 'block'
                ? { iconName: item.iconName, iconEmoji: item.iconEmoji }
                : resolveGroupIcon(item);
            const hasVisual = Boolean(itemIcon.iconEmoji) || itemIcon.iconName !== 'none';

            return (
              <li key={item.id} className="flex items-center justify-between gap-2 text-xs">
                <span className="flex min-w-0 items-center gap-2 text-on-surface">
                  {hasVisual ? (
                    <BlockVisual
                      block={itemIcon}
                      className="h-3.5 w-3.5 shrink-0 text-sm"
                      style={{ color: colors.accentVar }}
                    />
                  ) : null}
                  <span className="truncate">{displayName}</span>
                  {item.kind === 'block' && item.targetReps && item.targetReps >= 1 ? (
                    <span className="shrink-0 text-primary">
                      ({t('reps_badge', item.targetReps)})
                    </span>
                  ) : null}
                  {item.kind === 'group' && item.sets > 1 ? (
                    <span className="shrink-0 text-on-surface-variant">({item.sets}×)</span>
                  ) : null}
                </span>
                <span className="font-mono-tnum shrink-0 text-on-surface-variant">
                  {formatEstimatedDurationSeconds(dur, itemEst)}
                </span>
              </li>
            );
          })}
        </ul>
      </div>
    );
  };

  const stop = (e: React.SyntheticEvent) => e.stopPropagation();

  return (
    <div className="relative flex flex-1 flex-col">
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center bg-background px-4">
        <h1 className="text-2xl font-normal text-on-surface">{t('tab_groups')}</h1>
      </header>

      <div className="flex flex-1 flex-col gap-3 px-4 pb-36 pt-1">
        {storageWarning ? (
          <div
            role="alert"
            className="rounded-2xl border border-error/40 bg-error-container px-4 py-2.5 text-xs font-medium text-on-error-container"
          >
            {t('storage_warning_banner')}
          </div>
        ) : null}

        {/* Always-visible Search + Tag Filter Button */}
        <div className="flex items-center gap-2">
          <div className="relative flex flex-1 items-center">
            <SearchIcon className="pointer-events-none absolute left-3.5 h-5 w-5 text-on-surface-variant" />
            <input
              type="search"
              aria-label={t('groups_search_cd')}
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder={t('groups_search_placeholder')}
              className="min-h-12 w-full rounded-full bg-surface-container pl-11 pr-10 text-sm text-on-surface placeholder:text-on-surface-variant/70 focus:outline-none focus:ring-2 focus:ring-primary"
            />
            {query ? (
              <button
                type="button"
                aria-label={t('action_clear')}
                onClick={() => setQuery('')}
                className="absolute right-2 flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high"
              >
                <CloseIcon className="h-4 w-4" />
              </button>
            ) : null}
          </div>
          <button
            type="button"
            aria-label={t('routines_filter_cd')}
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

        {routines.length === 0 ? (
          <div className="flex flex-1 flex-col items-center justify-center gap-3 py-20 text-center">
            <h2 className="text-lg font-semibold text-on-surface">{t('groups_empty_title')}</h2>
            <p className="max-w-xs text-sm text-on-surface-variant">
              {t('groups_empty_subtitle')}
            </p>
          </div>
        ) : filteredRoutines.length === 0 ? (
          <p className="py-12 text-center text-sm text-on-surface-variant">
            {query.trim() ? t('groups_no_matches', query.trim()) : t('library_empty_title')}
          </p>
        ) : (
          filteredRoutines.map((routine) => {
            const totalDuration = computeRoutineDurationSeconds(routine, evalOpts);
            const routineEst = hasEstimatedRoutineDuration(routine, evalOpts);
            const metaParts: string[] = [];
            if (routine.startItems.length > 0) metaParts.push(t('groups_zone_meta_start'));
            if (routine.mainItems.length > 0) {
              metaParts.push(t('groups_zone_meta_rounds', routine.rounds));
            }
            if (routine.endItems.length > 0) metaParts.push(t('groups_zone_meta_end'));
            const totalItems =
              routine.startItems.length + routine.mainItems.length + routine.endItems.length;
            metaParts.push(t('groups_zone_meta_items', totalItems));

            const tags = (routine.tagIds ?? [])
              .map((id) => groupTypes.find((g) => g.id === id))
              .filter((g): g is NonNullable<typeof g> => g !== undefined);
            const firstTagColors = tags[0] ? getSemanticColorVars(tags[0].colorKey) : null;
            const routineIcon = resolveRoutineIcon(routine);
            const hasRoutineVisual =
              Boolean(routineIcon.iconEmoji) || routineIcon.iconName !== 'none';

            const isExpanded = expandedRoutineId === routine.id;
            const cardProps = !isDesktop
              ? {
                  role: 'button' as const,
                  tabIndex: 0,
                  onClick: () => onEditGroup(routine.id),
                  onKeyDown: (e: React.KeyboardEvent) => {
                    if (e.target === e.currentTarget && (e.key === 'Enter' || e.key === ' ')) {
                      e.preventDefault();
                      onEditGroup(routine.id);
                    }
                  },
                }
              : {};

            return (
              <article
                key={routine.id}
                {...cardProps}
                className={`flex flex-col gap-3 rounded-3xl bg-surface-container p-4 ${
                  !isDesktop ? 'cursor-pointer active:bg-surface-container-high' : ''
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="flex min-w-0 flex-1 items-start gap-3">
                    {hasRoutineVisual ? (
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
                        <BlockVisual block={routineIcon} className="h-5 w-5" />
                      </span>
                    ) : null}
                    <div className="min-w-0 flex-1">
                      <h2 className="truncate text-lg font-semibold text-on-surface">
                        {routine.name}
                      </h2>
                      <div className="mt-1 flex flex-wrap items-center gap-2">
                        <span className="font-mono-tnum rounded-full bg-surface-container-high px-2.5 py-0.5 text-xs font-semibold text-primary">
                          {formatEstimatedDurationSeconds(totalDuration, routineEst)}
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
                        <span className="text-xs text-on-surface-variant">
                          {metaParts.join(' • ')}
                        </span>
                      </div>
                    </div>
                  </div>

                  <div className="flex shrink-0 items-center gap-1">
                    <button
                      type="button"
                      aria-label={t('groups_play_cd', routine.name)}
                      onClick={(e) => {
                        stop(e);
                        handlePlayRoutine(routine);
                      }}
                      className="flex h-11 w-11 items-center justify-center rounded-full bg-primary-container text-on-primary-container transition-transform active:scale-95"
                    >
                      <PlayIcon className="h-5 w-5" />
                    </button>
                    <button
                      type="button"
                      aria-label={
                        isExpanded
                          ? t('routine_collapse_cd', routine.name)
                          : t('routine_expand_cd', routine.name)
                      }
                      aria-expanded={isExpanded}
                      onClick={(e) => {
                        stop(e);
                        setExpandedRoutineId(isExpanded ? null : routine.id);
                      }}
                      className="flex h-11 w-11 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface"
                    >
                      {isExpanded ? (
                        <ExpandLessIcon className="h-6 w-6" />
                      ) : (
                        <ExpandMoreIcon className="h-6 w-6" />
                      )}
                    </button>
                  </div>
                </div>

                {/* Accordion summary */}
                {isExpanded ? (
                  <div className="flex flex-col gap-3 rounded-2xl bg-surface-container-low p-3">
                    {renderZoneSummary(t('zone_start_title'), routine.startItems)}
                    {renderZoneSummary(
                      routine.rounds > 1
                        ? t('zone_main_title', routine.rounds)
                        : t('zone_main_title_single'),
                      routine.mainItems,
                    )}
                    {renderZoneSummary(t('zone_end_title'), routine.endItems)}
                  </div>
                ) : null}

                {/* Bottom-right actions (matching Saved cards) */}
                <div className="flex items-center justify-end gap-1">
                  {isDesktop ? (
                    <button
                      type="button"
                      aria-label={`${t('action_edit')} ${routine.name}`}
                      onClick={() => onEditGroup(routine.id)}
                      className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface"
                    >
                      <EditIcon className="h-4 w-4" />
                    </button>
                  ) : null}
                  <button
                    type="button"
                    aria-label={`${t('action_duplicate')} ${routine.name}`}
                    onClick={(e) => {
                      stop(e);
                      handleDuplicate(routine);
                    }}
                    className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface"
                  >
                    <CopyIcon className="h-4 w-4" />
                  </button>
                  <button
                    type="button"
                    aria-label={`${t('action_delete')} ${routine.name}`}
                    onClick={(e) => {
                      stop(e);
                      handleDeleteRoutine(routine);
                    }}
                    className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-error/15 hover:text-error"
                  >
                    <DeleteIcon className="h-4 w-4" />
                  </button>
                </div>
              </article>
            );
          })
        )}
      </div>

      {/* Dynamic FAB: Start routine when one is expanded, otherwise New routine */}
      <div className="pointer-events-none fixed inset-x-0 bottom-[calc(5.25rem+env(safe-area-inset-bottom,0px))] z-20 mx-auto flex max-w-[520px] justify-end px-4">
        {expandedRoutine ? (
          <button
            type="button"
            onClick={() => handlePlayRoutine(expandedRoutine)}
            className="pointer-events-auto flex min-h-14 items-center gap-2 rounded-full bg-primary-container px-5 text-sm font-semibold text-on-primary-container transition-transform active:scale-[0.98]"
          >
            <PlayIcon className="h-5 w-5" />
            <span>{t('start_routine_cta')}</span>
          </button>
        ) : (
          <button
            type="button"
            onClick={onCreateGroup}
            className="pointer-events-auto flex min-h-14 items-center gap-2 rounded-full bg-primary-container px-5 text-sm font-semibold text-on-primary-container transition-transform active:scale-[0.98]"
          >
            <AddIcon className="h-5 w-5" />
            <span>{t('action_new_group')}</span>
          </button>
        )}
      </div>

      <SavedFilterDrawer
        open={drawerOpen}
        title={t('routines_filter_title')}
        showItemTypes={false}
        showQuickAccess={false}
        filters={filters}
        tags={groupTypes}
        resultCount={filteredRoutines.length}
        onChange={setFilters}
        onDismiss={() => setDrawerOpen(false)}
      />

      {/* Undo Toast */}
      <UndoToast
        toast={toast}
        onDismiss={dismissToast}
        onPause={pauseToast}
        onResume={resumeToast}
      />
    </div>
  );
}
