import { useId, useMemo, useState } from 'react';
import {
  AddIcon,
  CloseIcon,
  CopyIcon,
  DeleteIcon,
  EditIcon,
  MoreVertIcon,
  PlayIcon,
  SearchIcon,
  TimeBlockIcon,
} from '../components/Icons.tsx';
import { ModalDialog } from '../components/ModalDialog.tsx';
import { useApp } from '../context/AppContext.tsx';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatDurationSeconds } from '../domain/formatters.ts';
import type { LibraryItem, Routine } from '../domain/models.ts';
import {
  cloneRoutineWithFreshIds,
  computeLibraryItemDurationSeconds,
  computeRoutineDurationSeconds,
  resolveBlockType,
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
    blockTypes,
    settings,
    storageWarning,
    saveRoutine,
    deleteRoutine,
    sessionController,
  } = useApp();
  const deleteTitleId = useId();

  const [searchOpen, setSearchOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [menuRoutineId, setMenuRoutineId] = useState<string | null>(null);
  const [pendingDelete, setPendingDelete] = useState<Routine | null>(null);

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
    if (!q) return routines;
    return routines.filter(
      (r) =>
        r.name.toLowerCase().includes(q) ||
        [...r.startItems, ...r.mainItems, ...r.endItems].some((it) => itemMatchesQuery(it, q)),
    );
  }, [routines, query]);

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
    setMenuRoutineId(null);
    const copy = cloneRoutineWithFreshIds(routine, generateId);
    saveRoutine({
      ...copy,
      name: `${routine.name} (${t('groups_copy_suffix')})`,
    });
  };

  const handleConfirmDelete = () => {
    if (pendingDelete) {
      deleteRoutine(pendingDelete.id);
    }
    setPendingDelete(null);
  };

  return (
    <div className="relative flex flex-1 flex-col">
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center justify-between bg-background px-4">
        <h1 className="text-2xl font-normal text-on-surface">{t('tab_groups')}</h1>
        {routines.length > 0 ? (
          <button
            type="button"
            aria-label={t('groups_search_cd')}
            onClick={() => {
              setSearchOpen((prev) => !prev);
              if (searchOpen) setQuery('');
            }}
            className="flex h-11 w-11 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container"
          >
            {searchOpen ? <CloseIcon className="h-5 w-5" /> : <SearchIcon className="h-5 w-5" />}
          </button>
        ) : null}
      </header>

      <div className="flex flex-1 flex-col gap-3 px-4 pb-28 pt-1">
        {storageWarning ? (
          <div
            role="alert"
            className="rounded-2xl border border-error/40 bg-error-container px-4 py-2.5 text-xs font-medium text-on-error-container"
          >
            {t('storage_warning_banner')}
          </div>
        ) : null}

        {searchOpen ? (
          <div className="relative">
            <SearchIcon className="pointer-events-none absolute left-3.5 top-1/2 h-5 w-5 -translate-y-1/2 text-on-surface-variant" />
            <input
              type="search"
              autoFocus
              aria-label={t('groups_search_cd')}
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder={t('groups_search_placeholder')}
              className="min-h-12 w-full rounded-full border border-outline-variant bg-surface-container pl-11 pr-4 text-sm text-on-surface placeholder:text-on-surface-variant/70 focus:border-primary focus:outline-none"
            />
          </div>
        ) : null}

        {routines.length === 0 ? (
          <div className="flex flex-1 flex-col items-center justify-center gap-3 py-20 text-center">
            <h2 className="text-lg font-semibold text-on-surface">{t('groups_empty_title')}</h2>
            <p className="max-w-xs text-sm text-on-surface-variant">
              {t('groups_empty_subtitle')}
            </p>
          </div>
        ) : filteredRoutines.length === 0 ? (
          <p className="py-12 text-center text-sm text-on-surface-variant">
            {t('groups_no_matches', query.trim())}
          </p>
        ) : (
          filteredRoutines.map((routine) => {
            const totalDuration = computeRoutineDurationSeconds(routine, evalOpts);
            const metaParts: string[] = [];
            if (routine.startItems.length > 0) metaParts.push(t('groups_zone_meta_start'));
            if (routine.mainItems.length > 0) {
              metaParts.push(t('groups_zone_meta_rounds', routine.rounds));
            }
            if (routine.endItems.length > 0) metaParts.push(t('groups_zone_meta_end'));
            const allItems = [...routine.startItems, ...routine.mainItems, ...routine.endItems];
            metaParts.push(t('groups_zone_meta_items', allItems.length));

            const previewItems = allItems.slice(0, 4);
            const overflowCount = allItems.length - previewItems.length;
            const isMenuOpen = menuRoutineId === routine.id;

            return (
              <article
                key={routine.id}
                className="relative flex flex-col gap-3 rounded-3xl bg-surface-container p-4"
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0 flex-1">
                    <h2 className="truncate text-lg font-semibold text-on-surface">
                      {routine.name}
                    </h2>
                    <div className="mt-1 flex flex-wrap items-center gap-2">
                      <span className="font-mono-tnum rounded-full bg-surface-container-high px-2.5 py-0.5 text-xs font-semibold text-primary">
                        {formatDurationSeconds(totalDuration)}
                      </span>
                      <span className="text-xs text-on-surface-variant">
                        {metaParts.join(' • ')}
                      </span>
                    </div>
                  </div>

                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      aria-label={t('groups_play_cd', routine.name)}
                      onClick={() => handlePlayRoutine(routine)}
                      className="flex h-11 w-11 items-center justify-center rounded-full bg-primary-container text-on-primary-container transition-transform active:scale-95"
                    >
                      <PlayIcon className="h-5 w-5" />
                    </button>
                    <button
                      type="button"
                      aria-label={t('groups_more_cd')}
                      aria-expanded={isMenuOpen}
                      onClick={() => setMenuRoutineId(isMenuOpen ? null : routine.id)}
                      className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high"
                    >
                      <MoreVertIcon className="h-5 w-5" />
                    </button>
                  </div>
                </div>

                {isMenuOpen ? (
                  <>
                    <div
                      className="fixed inset-0 z-20"
                      aria-hidden="true"
                      onClick={() => setMenuRoutineId(null)}
                    />
                    <div className="absolute right-4 top-16 z-30 flex min-w-44 flex-col rounded-2xl border border-outline-variant bg-surface-container-high py-1.5">
                      <button
                        type="button"
                        onClick={() => {
                          setMenuRoutineId(null);
                          onEditGroup(routine.id);
                        }}
                        className="flex min-h-11 items-center gap-3 px-4 text-left text-sm text-on-surface hover:bg-surface-container-highest"
                      >
                        <EditIcon className="h-4 w-4 text-on-surface-variant" />
                        <span>{t('action_edit')}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => handleDuplicate(routine)}
                        className="flex min-h-11 items-center gap-3 px-4 text-left text-sm text-on-surface hover:bg-surface-container-highest"
                      >
                        <CopyIcon className="h-4 w-4 text-on-surface-variant" />
                        <span>{t('action_duplicate')}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setMenuRoutineId(null);
                          setPendingDelete(routine);
                        }}
                        className="flex min-h-11 items-center gap-3 px-4 text-left text-sm text-error hover:bg-error/10"
                      >
                        <DeleteIcon className="h-4 w-4" />
                        <span>{t('action_delete')}</span>
                      </button>
                    </div>
                  </>
                ) : null}

                {/* Item preview */}
                <ul className="flex flex-col gap-1.5 rounded-2xl bg-surface-container-low p-3">
                  {previewItems.map((item) => {
                    const dur = computeLibraryItemDurationSeconds(item, evalOpts);
                    const colorKey =
                      item.kind === 'block'
                        ? resolveBlockType(item.typeId, blockTypes).colorKey
                        : item.items[0]?.kind === 'block'
                          ? resolveBlockType(item.items[0].typeId, blockTypes).colorKey
                          : 'MINT_TEAL';
                    const colors = getSemanticColorVars(colorKey);
                    const displayName =
                      item.name.trim() ||
                      (item.kind === 'block' && item.defaultNameKey
                        ? t(item.defaultNameKey)
                        : '');

                    return (
                      <li key={item.id} className="flex items-center justify-between gap-2 text-xs">
                        <span className="flex min-w-0 items-center gap-2 text-on-surface">
                          {item.kind === 'block' ? (
                            <TimeBlockIcon
                              iconKey={item.iconName}
                              className="h-3.5 w-3.5 shrink-0"
                              style={{ color: colors.accentVar }}
                            />
                          ) : (
                            <span
                              className="h-2 w-2 shrink-0 rounded-full"
                              style={{ backgroundColor: colors.accentVar }}
                              aria-hidden="true"
                            />
                          )}
                          <span className="truncate">{displayName}</span>
                        </span>
                        <span className="font-mono-tnum shrink-0 text-on-surface-variant">
                          {formatDurationSeconds(dur)}
                        </span>
                      </li>
                    );
                  })}
                  {overflowCount > 0 ? (
                    <li className="pt-0.5 text-xs text-on-surface-variant">
                      {t('group_more_items', overflowCount)}
                    </li>
                  ) : null}
                </ul>

                <button
                  type="button"
                  onClick={() => onEditGroup(routine.id)}
                  className="flex min-h-10 w-full items-center justify-center gap-2 rounded-full bg-surface-container-high text-xs font-semibold text-on-surface hover:bg-surface-container-highest"
                >
                  <EditIcon className="h-4 w-4" />
                  <span>{t('groups_edit_cta')}</span>
                </button>
              </article>
            );
          })
        )}
      </div>

      {/* New Routine FAB */}
      <div className="pointer-events-none fixed inset-x-0 bottom-[calc(5.25rem+env(safe-area-inset-bottom,0px))] z-20 mx-auto flex max-w-[520px] justify-end px-4">
        <button
          type="button"
          onClick={onCreateGroup}
          className="pointer-events-auto flex min-h-14 items-center gap-2 rounded-full bg-primary-container px-5 text-sm font-semibold text-on-primary-container transition-transform active:scale-[0.98]"
        >
          <AddIcon className="h-5 w-5" />
          <span>{t('action_new_group')}</span>
        </button>
      </div>

      {/* Delete Confirm Modal */}
      <ModalDialog
        open={pendingDelete !== null}
        onClose={() => setPendingDelete(null)}
        ariaLabelledBy={deleteTitleId}
      >
        <div className="flex flex-col gap-4 p-6">
          <div className="flex flex-col gap-1.5">
            <h1 id={deleteTitleId} className="text-xl font-semibold text-on-surface">
              {t('groups_delete_title')}
            </h1>
            <p className="text-sm text-on-surface-variant">
              {t('groups_delete_message', pendingDelete?.name ?? '')}
            </p>
          </div>
          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              autoFocus
              onClick={() => setPendingDelete(null)}
              className="min-h-12 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
            <button
              type="button"
              onClick={handleConfirmDelete}
              className="min-h-12 rounded-full bg-error px-6 text-sm font-semibold text-on-error"
            >
              {t('action_delete')}
            </button>
          </div>
        </div>
      </ModalDialog>
    </div>
  );
}
