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
import { formatDurationSeconds } from '../domain/formatters.ts';
import type { RoutineGroup } from '../domain/models.ts';
import { expandGroup } from '../domain/workoutExpander.ts';
import { useI18n } from '../i18n/index.tsx';
import { generateId } from '../services/storage.ts';

interface GroupsScreenProps {
  onNavigateToActiveTimer: () => void;
  onCreateGroup: () => void;
  onEditGroup: (groupId: string) => void;
}

export function GroupsScreen({
  onNavigateToActiveTimer,
  onCreateGroup,
  onEditGroup,
}: GroupsScreenProps) {
  const { t } = useI18n();
  const { groups, settings, saveGroup, deleteGroup, sessionController } = useApp();
  const deleteTitleId = useId();

  const [searchOpen, setSearchOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [menuGroupId, setMenuGroupId] = useState<string | null>(null);
  const [pendingDelete, setPendingDelete] = useState<RoutineGroup | null>(null);

  const filteredGroups = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return groups;
    return groups.filter(
      (g) =>
        g.name.toLowerCase().includes(q) ||
        g.items.some((item) => item.name.toLowerCase().includes(q)),
    );
  }, [groups, query]);

  const handlePlayGroup = (group: RoutineGroup) => {
    const workout = expandGroup(group, settings.skipFinalRestOnLastSet);
    const result = sessionController.startWorkout(workout, true);
    if (result.ok) {
      onNavigateToActiveTimer();
    }
  };

  const handleDuplicate = (group: RoutineGroup) => {
    setMenuGroupId(null);
    saveGroup({
      ...group,
      id: generateId(),
      name: `${group.name} (${t('groups_copy_suffix')})`,
      items: group.items.map((item) => ({ ...item, id: generateId() })),
    });
  };

  const handleConfirmDelete = () => {
    if (pendingDelete) {
      deleteGroup(pendingDelete.id);
    }
    setPendingDelete(null);
  };

  return (
    <div className="relative flex flex-1 flex-col">
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center justify-between bg-background px-4">
        <h1 className="text-2xl font-normal text-on-surface">{t('tab_groups')}</h1>
        {groups.length > 0 ? (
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
        {searchOpen ? (
          <div className="relative">
            <SearchIcon className="pointer-events-none absolute left-3.5 top-1/2 h-5 w-5 -translate-y-1/2 text-on-surface-variant" />
            <input
              type="search"
              autoFocus
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder={t('groups_search_placeholder')}
              className="min-h-12 w-full rounded-full border border-outline-variant bg-surface-container pl-11 pr-4 text-sm text-on-surface placeholder:text-on-surface-variant/70 focus:border-primary focus:outline-none"
            />
          </div>
        ) : null}

        {groups.length === 0 ? (
          <div className="flex flex-1 flex-col items-center justify-center gap-3 py-20 text-center">
            <h2 className="text-lg font-semibold text-on-surface">{t('groups_empty_title')}</h2>
            <p className="max-w-xs text-sm text-on-surface-variant">
              {t('groups_empty_subtitle')}
            </p>
          </div>
        ) : filteredGroups.length === 0 ? (
          <p className="py-12 text-center text-sm text-on-surface-variant">
            {t('groups_no_matches', query.trim())}
          </p>
        ) : (
          filteredGroups.map((group) => {
            const totalDuration = expandGroup(
              group,
              settings.skipFinalRestOnLastSet,
            ).totalDurationSeconds;
            const exerciseCount = group.items.filter((i) => i.kind === 'exercise').length;
            const blockCount = group.items.filter((i) => i.kind === 'block').length;
            const metaText =
              blockCount > 0
                ? t('groups_card_meta_mixed', group.rounds, exerciseCount, blockCount)
                : t('groups_card_meta_exercises', group.rounds, exerciseCount);
            const previewItems = group.items.slice(0, 3);
            const overflowCount = group.items.length - previewItems.length;
            const isMenuOpen = menuGroupId === group.id;

            return (
              <article
                key={group.id}
                className="relative flex flex-col gap-3 rounded-3xl bg-surface-container p-4"
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="min-w-0 flex-1">
                    <h2 className="truncate text-lg font-semibold text-on-surface">{group.name}</h2>
                    <div className="mt-1 flex flex-wrap items-center gap-2">
                      <span className="font-mono-tnum rounded-full bg-surface-container-high px-2.5 py-0.5 text-xs font-semibold text-primary">
                        {formatDurationSeconds(totalDuration)}
                      </span>
                      <span className="text-xs text-on-surface-variant">{metaText}</span>
                    </div>
                  </div>

                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      aria-label={t('groups_play_cd', group.name)}
                      onClick={() => handlePlayGroup(group)}
                      className="flex h-11 w-11 items-center justify-center rounded-full bg-primary-container text-on-primary-container transition-transform active:scale-95"
                    >
                      <PlayIcon className="h-5 w-5" />
                    </button>
                    <button
                      type="button"
                      aria-label={t('groups_more_cd')}
                      aria-expanded={isMenuOpen}
                      onClick={() => setMenuGroupId(isMenuOpen ? null : group.id)}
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
                      onClick={() => setMenuGroupId(null)}
                    />
                    <div className="absolute right-4 top-16 z-30 flex min-w-44 flex-col rounded-2xl border border-outline-variant bg-surface-container-high py-1.5">
                      <button
                        type="button"
                        onClick={() => {
                          setMenuGroupId(null);
                          onEditGroup(group.id);
                        }}
                        className="flex min-h-11 items-center gap-3 px-4 text-left text-sm text-on-surface hover:bg-surface-container-highest"
                      >
                        <EditIcon className="h-4 w-4 text-on-surface-variant" />
                        <span>{t('action_edit')}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => handleDuplicate(group)}
                        className="flex min-h-11 items-center gap-3 px-4 text-left text-sm text-on-surface hover:bg-surface-container-highest"
                      >
                        <CopyIcon className="h-4 w-4 text-on-surface-variant" />
                        <span>{t('action_duplicate')}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => {
                          setMenuGroupId(null);
                          setPendingDelete(group);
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
                  {previewItems.map((item) => (
                    <li key={item.id} className="flex items-center justify-between gap-2 text-xs">
                      <span className="flex min-w-0 items-center gap-2 text-on-surface">
                        {item.kind === 'block' ? (
                          <TimeBlockIcon
                            iconKey={item.iconName}
                            className="h-3.5 w-3.5 shrink-0 text-phase-block"
                          />
                        ) : (
                          <span className="h-2 w-2 shrink-0 rounded-full bg-phase-work" />
                        )}
                        <span className="truncate">{item.name}</span>
                      </span>
                      <span className="font-mono-tnum shrink-0 text-on-surface-variant">
                        {item.kind === 'block'
                          ? formatDurationSeconds(item.durationSeconds)
                          : `${item.sets}× ${formatDurationSeconds(item.workSeconds)}/${formatDurationSeconds(item.restSeconds)}`}
                      </span>
                    </li>
                  ))}
                  {overflowCount > 0 ? (
                    <li className="pt-0.5 text-xs text-on-surface-variant">
                      {t('group_more_items', overflowCount)}
                    </li>
                  ) : null}
                </ul>

                <button
                  type="button"
                  onClick={() => onEditGroup(group.id)}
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
