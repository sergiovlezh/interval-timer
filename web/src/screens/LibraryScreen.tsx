import { useCallback, useEffect, useId, useMemo, useRef, useState } from 'react';
import type { BackInterceptor } from '../App.tsx';
import { BlockEditorModal } from '../components/EditGroupModals.tsx';
import {
  GroupNodeEditor,
  resolveBlockTypeLabel,
  resolveGroupTypeLabel,
} from '../components/GroupNodeEditor.tsx';
import {
  AddIcon,
  BlockVisual,
  CloseIcon,
  CopyIcon,
  DeleteIcon,
  EditIcon,
  FilterListIcon,
  FitnessCenterIcon,
  LayersIcon,
  PinIcon,
  PlayIcon,
  SearchIcon,
  TimerIcon,
  UnpinIcon,
} from '../components/Icons.tsx';
import { ModalDialog } from '../components/ModalDialog.tsx';
import { SavedFilterDrawer } from '../components/SavedFilterDrawer.tsx';
import { SimpleBlockEditor } from '../components/SimpleBlockEditor.tsx';
import { UndoToast, useUndoToast } from '../components/UndoToast.tsx';
import { useIsDesktopPointer } from '../components/useIsDesktopPointer.ts';
import { useApp } from '../context/AppContext.tsx';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatEstimatedDurationSeconds } from '../domain/formatters.ts';
import {
  countActiveSavedFilters,
  EMPTY_SAVED_FILTERS,
  filterLibraryItems,
  type SavedItemsFilterState,
} from '../domain/libraryFilters.ts';
import {
  MAX_EXPANDED_STEPS,
  MAX_QUICK_ACCESS_TIMERS,
  type LibraryItem,
  type TimeBlock,
  type WorkoutGroup,
} from '../domain/models.ts';
import {
  countPinnedQuickAccess,
  isQuickBuilderCompatible,
} from '../domain/quickBuilderCompat.ts';
import {
  cloneTreeWithFreshIds,
  computeLibraryItemDurationSeconds,
  hasEstimatedLibraryItemDuration,
  isCompoundGroup,
  resolveBlockType,
  resolveGroupIcon,
} from '../domain/treeUtils.ts';
import { expandLibraryItem } from '../domain/workoutExpander.ts';
import { useI18n } from '../i18n/index.tsx';
import { generateId } from '../services/storage.ts';

interface LibraryScreenProps {
  registerBackInterceptor: (handler: BackInterceptor | null) => void;
  onNavigateToActiveTimer: () => void;
  onSubViewActiveChange?: (active: boolean) => void;
}

function getItemDisplayName(
  item: LibraryItem,
  t: ReturnType<typeof useI18n>['t'],
): string {
  const trimmed = item.name.trim();
  if (trimmed.length > 0) return trimmed;
  if (item.kind === 'block' && item.defaultNameKey) return t(item.defaultNameKey);
  return '';
}

const DESKTOP_VIEWPORT_QUERY = '(min-width: 768px)';

function useIsDesktopViewport(): boolean {
  const [matches, setMatches] = useState(() =>
    typeof window !== 'undefined' && typeof window.matchMedia === 'function'
      ? window.matchMedia(DESKTOP_VIEWPORT_QUERY).matches
      : false,
  );
  useEffect(() => {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return;
    const mq = window.matchMedia(DESKTOP_VIEWPORT_QUERY);
    const onChange = () => setMatches(mq.matches);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, []);
  return matches;
}

const iconBtn =
  'flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface';

export function LibraryScreen({
  registerBackInterceptor,
  onNavigateToActiveTimer,
  onSubViewActiveChange,
}: LibraryScreenProps) {
  const { t } = useI18n();
  const {
    library,
    groupTypes,
    blockTypes,
    storageWarning,
    settings,
    sessionController,
    saveLibraryItem,
    deleteLibraryItem,
    setLibraryItemPinned,
    touchLibraryItemUsed,
    saveGroupType,
  } = useApp();
  const isDesktop = useIsDesktopPointer();
  const isDesktopViewport = useIsDesktopViewport();
  const newSheetTitleId = useId();
  const newSheetDialogRef = useRef<HTMLDialogElement>(null);
  const newSheetRef = useRef<HTMLDivElement>(null);
  const newSheetDismissingRef = useRef(false);
  const newSheetDragRef = useRef<{
    active: boolean;
    pointerId: number | null;
    startY: number;
    startTime: number;
    lastDy: number;
  }>({ active: false, pointerId: null, startY: 0, startTime: 0, lastDy: 0 });
  const { toast, showToast, dismissToast, pauseToast, resumeToast } = useUndoToast();

  const [searchQuery, setSearchQuery] = useState('');
  const [filters, setFilters] = useState<SavedItemsFilterState>(EMPTY_SAVED_FILTERS);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [showNewPicker, setShowNewPicker] = useState(false);

  const closeNewPicker = useCallback(() => setShowNewPicker(false), []);

  useEffect(() => {
    const dialog = newSheetDialogRef.current;
    if (!dialog) return;
    if (showNewPicker && !isDesktopViewport) {
      if (!dialog.open) dialog.showModal();
    } else if (dialog.open) {
      dialog.close();
    }
  }, [showNewPicker, isDesktopViewport]);

  useEffect(() => {
    newSheetDismissingRef.current = false;
    newSheetDragRef.current = {
      active: false,
      pointerId: null,
      startY: 0,
      startTime: 0,
      lastDy: 0,
    };
    const sheet = newSheetRef.current;
    if (sheet) {
      sheet.style.transform = '';
      sheet.style.transition = '';
    }
  }, [showNewPicker, isDesktopViewport]);

  // Light-dismiss outside sheet on mobile <dialog> (requires press + release outside).
  useEffect(() => {
    const dialog = newSheetDialogRef.current;
    if (!dialog) return;
    let pressedOutside = false;
    const isOutside = (target: EventTarget | null) =>
      newSheetRef.current !== null && !newSheetRef.current.contains(target as Node);
    const onPointerDown = (e: PointerEvent) => {
      pressedOutside = isOutside(e.target);
    };
    const onPointerUp = (e: PointerEvent) => {
      if (pressedOutside && isOutside(e.target)) closeNewPicker();
      pressedOutside = false;
    };
    const onClick = (e: MouseEvent) => {
      if (e.detail === 0 && isOutside(e.target)) closeNewPicker();
    };
    dialog.addEventListener('pointerdown', onPointerDown);
    dialog.addEventListener('pointerup', onPointerUp);
    dialog.addEventListener('click', onClick);
    return () => {
      dialog.removeEventListener('pointerdown', onPointerDown);
      dialog.removeEventListener('pointerup', onPointerUp);
      dialog.removeEventListener('click', onClick);
    };
  }, [closeNewPicker]);

  const finishNewSheetDrag = useCallback(
    (dy: number, startTime: number) => {
      const sheet = newSheetRef.current;
      if (!sheet || newSheetDismissingRef.current) return;
      const elapsed = Math.max(1, performance.now() - startTime);
      const velocity = dy / elapsed;
      const threshold = Math.min(100, sheet.offsetHeight * 0.28);
      if (dy >= threshold || (dy >= 36 && velocity > 0.45)) {
        newSheetDismissingRef.current = true;
        sheet.style.transition = 'transform 180ms cubic-bezier(0.2, 0, 0, 1)';
        sheet.style.transform = 'translateY(100%)';
        let done = false;
        const complete = () => {
          if (done) return;
          done = true;
          sheet.removeEventListener('transitionend', complete);
          closeNewPicker();
        };
        sheet.addEventListener('transitionend', complete, { once: true });
        window.setTimeout(complete, 220);
      } else {
        sheet.style.transition = 'transform 200ms cubic-bezier(0.2, 0, 0, 1)';
        sheet.style.transform = 'translateY(0px)';
        const cleanup = () => {
          if (newSheetRef.current && !newSheetDragRef.current.active && !newSheetDismissingRef.current) {
            newSheetRef.current.style.transform = '';
            newSheetRef.current.style.transition = '';
          }
        };
        sheet.addEventListener('transitionend', cleanup, { once: true });
        window.setTimeout(cleanup, 240);
      }
    },
    [closeNewPicker],
  );

  const handleNewSheetPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (isDesktopViewport || newSheetDismissingRef.current || e.button !== 0 || !newSheetRef.current) return;
    newSheetDragRef.current = {
      active: true,
      pointerId: e.pointerId,
      startY: e.clientY,
      startTime: performance.now(),
      lastDy: 0,
    };
    e.currentTarget.setPointerCapture(e.pointerId);
    newSheetRef.current.style.transition = 'none';
  };

  const handleNewSheetPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const state = newSheetDragRef.current;
    if (!state.active || state.pointerId !== e.pointerId || !newSheetRef.current) return;
    const dy = Math.max(0, e.clientY - state.startY);
    state.lastDy = dy;
    newSheetRef.current.style.transform = `translateY(${dy}px)`;
  };

  const handleNewSheetPointerEnd = (e: React.PointerEvent<HTMLDivElement>) => {
    const state = newSheetDragRef.current;
    if (!state.active || state.pointerId !== e.pointerId) return;
    state.active = false;
    state.pointerId = null;
    if (e.currentTarget.hasPointerCapture(e.pointerId)) {
      e.currentTarget.releasePointerCapture(e.pointerId);
    }
    finishNewSheetDrag(state.lastDy, state.startTime);
  };

  // Full-page editors
  const [editingGroup, setEditingGroup] = useState<WorkoutGroup | null>(null);
  const [drillSubGroupId, setDrillSubGroupId] = useState<string | null>(null);
  const [editingRootBlock, setEditingRootBlock] = useState<{
    block: TimeBlock;
    isNew: boolean;
  } | null>(null);
  // Modal for child steps inside a group
  const [blockModalState, setBlockModalState] = useState<{
    block: TimeBlock;
    isNew: boolean;
    target: 'l1' | 'l2';
  } | null>(null);

  const pinnedCount = useMemo(() => countPinnedQuickAccess(library), [library]);
  const subViewOpen = editingGroup !== null || editingRootBlock !== null;

  useEffect(() => {
    onSubViewActiveChange?.(subViewOpen);
  }, [subViewOpen, onSubViewActiveChange]);

  useEffect(() => {
    return () => onSubViewActiveChange?.(false);
  }, [onSubViewActiveChange]);

  useEffect(() => {
    if (!subViewOpen) {
      registerBackInterceptor(null);
      return;
    }
    registerBackInterceptor(() => {
      if (drillSubGroupId !== null) {
        setDrillSubGroupId(null);
        return true;
      }
      setEditingGroup(null);
      setEditingRootBlock(null);
      return true;
    });
    return () => registerBackInterceptor(null);
  }, [subViewOpen, drillSubGroupId, registerBackInterceptor]);

  const expanderOptions = useMemo(
    () => ({
      skipFinalRestOnLastSet: settings.skipFinalRestOnLastSet,
      skipNestedPrepAndCooldown: settings.skipNestedPrepAndCooldown,
      blockTypes,
      resolveName: (key: string) => t(key as Parameters<typeof t>[0]),
    }),
    [settings.skipFinalRestOnLastSet, settings.skipNestedPrepAndCooldown, blockTypes, t],
  );

  const filteredItems = useMemo(
    () => filterLibraryItems(library, filters, searchQuery, (i) => getItemDisplayName(i, t)),
    [library, filters, searchQuery, t],
  );
  const activeFilterCount = countActiveSavedFilters(filters);

  const handlePlayItem = (item: LibraryItem) => {
    try {
      const workout = expandLibraryItem(item, expanderOptions);
      touchLibraryItemUsed(item.id);
      sessionController.startWorkout(workout, true);
      onNavigateToActiveTimer();
    } catch {
      showToast({
        message: t('routine_max_steps_error', MAX_EXPANDED_STEPS),
        variant: 'error',
      });
    }
  };

  const handleDeleteItem = (item: LibraryItem) => {
    const deleted = structuredClone(item);
    const displayName = getItemDisplayName(deleted, t) || t('phase_time_block');
    deleteLibraryItem(deleted.id);
    showToast({
      message: t('timer_deleted_snackbar', displayName),
      onUndo: () => {
        saveLibraryItem(deleted);
      },
    });
  };

  const handleTogglePin = (item: WorkoutGroup, displayName: string) => {
    const nextPinned = !item.pinnedToQuickAccess;
    const res = setLibraryItemPinned(item.id, nextPinned);
    if (!res.ok) {
      if (res.reason === 'limit') {
        showToast({
          message: t('timer_pin_limit_snackbar', MAX_QUICK_ACCESS_TIMERS),
          variant: 'error',
        });
      }
      return;
    }
    showToast({
      message: nextPinned
        ? t('timer_pinned_snackbar', displayName)
        : t('timer_unpinned_snackbar', displayName),
      onUndo: () => {
        setLibraryItemPinned(item.id, !nextPinned);
      },
    });
  };

  const handleDuplicateItem = (item: LibraryItem) => {
    const cloned = cloneTreeWithFreshIds(item, generateId);
    const baseName = getItemDisplayName(item, t);
    const copySuffix = t('groups_copy_suffix');
    const displayName = baseName || t('phase_time_block');
    const copyName = baseName ? `${baseName} (${copySuffix})` : '';
    const nextItem: LibraryItem =
      cloned.kind === 'group'
        ? { ...cloned, name: copyName, pinnedToQuickAccess: false }
        : { ...cloned, name: copyName, defaultNameKey: undefined };
    saveLibraryItem(nextItem);
    showToast({
      message: t('item_duplicated_snackbar', displayName),
      onUndo: () => {
        deleteLibraryItem(nextItem.id);
      },
    });
  };

  const openItem = (item: LibraryItem) => {
    if (item.kind === 'block') {
      setEditingRootBlock({ block: item, isNew: false });
    } else {
      setEditingGroup(structuredClone(item));
      setDrillSubGroupId(null);
    }
  };

  const newWorkBlock = (durationSeconds: number): TimeBlock => ({
    kind: 'block',
    id: generateId(),
    name: '',
    typeId: 'builtin:work',
    durationSeconds,
    iconName: 'none',
  });

  const handleStartNewTemplate = (template: 'EXERCISE' | 'COMPOUND' | 'BLOCK') => {
    setShowNewPicker(false);
    if (template === 'BLOCK') {
      setEditingRootBlock({
        block: {
          kind: 'block',
          id: generateId(),
          name: '',
          typeId: 'builtin:transition',
          durationSeconds: 60,
          iconName: 'timer',
        },
        isNew: true,
      });
      return;
    }
    if (template === 'EXERCISE') {
      setEditingGroup({
        kind: 'group',
        id: generateId(),
        name: '',
        tagIds: [],
        sets: 3,
        startBlock: null,
        items: [
          newWorkBlock(60),
          {
            kind: 'block',
            id: generateId(),
            name: '',
            typeId: 'builtin:rest',
            durationSeconds: 60,
            iconName: 'none',
          },
        ],
        endBlock: null,
        pinnedToQuickAccess: false,
      });
    } else {
      setEditingGroup({
        kind: 'group',
        id: generateId(),
        name: '',
        tagIds: [],
        isCompound: true,
        sets: 1,
        startBlock: null,
        items: [],
        endBlock: null,
        pinnedToQuickAccess: false,
      });
    }
    setDrillSubGroupId(null);
  };

  const handleSaveRootGroup = () => {
    if (!editingGroup) return;
    if (!editingGroup.name.trim()) {
      showToast({ message: t('group_validation_name') });
      return;
    }
    if (editingGroup.items.length === 0) {
      showToast({ message: t('group_validation_empty') });
      return;
    }
    const clean: WorkoutGroup = {
      ...editingGroup,
      name: editingGroup.name.trim(),
      lastUsedAt: Date.now(),
    };
    const result = saveLibraryItem(clean);
    setEditingGroup(null);
    setDrillSubGroupId(null);
    if (result.unpinnedForCompat) {
      showToast({ message: t('library_unpinned_compat_snackbar', clean.name) });
    }
  };

  const handleSaveRootBlock = (saved: TimeBlock) => {
    saveLibraryItem({ ...saved, defaultNameKey: undefined, lastUsedAt: Date.now() });
    setEditingRootBlock(null);
  };

  const handleSaveBlockFromModal = (saved: TimeBlock) => {
    if (!blockModalState || !editingGroup) return;
    const { target, isNew } = blockModalState;
    setBlockModalState(null);
    if (target === 'l1') {
      const nextItems = isNew
        ? [...editingGroup.items, saved]
        : editingGroup.items.map((child) => (child.id === saved.id ? saved : child));
      setEditingGroup({ ...editingGroup, items: nextItems });
      return;
    }
    if (drillSubGroupId) {
      setEditingGroup({
        ...editingGroup,
        items: editingGroup.items.map((child) => {
          if (child.kind !== 'group' || child.id !== drillSubGroupId) return child;
          const nextSubItems = isNew
            ? [...child.items, saved]
            : child.items.map((b) => (b.id === saved.id ? saved : b));
          return { ...child, items: nextSubItems };
        }),
      });
    }
  };

  const blockModal = (
    <BlockEditorModal
      open={blockModalState !== null}
      initialBlock={blockModalState?.block ?? null}
      isNew={blockModalState?.isNew ?? false}
      requireName={false}
      blockTypes={blockTypes}
      onDismiss={() => setBlockModalState(null)}
      onSave={handleSaveBlockFromModal}
    />
  );

  const toastEl = (
    <UndoToast
      toast={toast}
      onDismiss={dismissToast}
      onPause={pauseToast}
      onResume={resumeToast}
      bottomClass={subViewOpen ? 'bottom-6' : undefined}
    />
  );

  // --- Full-page Simple Block editor ---
  if (editingRootBlock) {
    return (
      <>
        <SimpleBlockEditor
          key={editingRootBlock.block.id}
          initialBlock={editingRootBlock.block}
          isNew={editingRootBlock.isNew}
          blockTypes={blockTypes}
          groupTypes={groupTypes}
          onCreateTag={saveGroupType}
          onBack={() => setEditingRootBlock(null)}
          onSave={handleSaveRootBlock}
        />
        {toastEl}
      </>
    );
  }

  // --- Full-page Group / Compound Group editors ---
  if (editingGroup) {
    const activeSubGroup = drillSubGroupId
      ? (editingGroup.items.find(
          (c): c is WorkoutGroup => c.kind === 'group' && c.id === drillSubGroupId,
        ) ?? null)
      : null;

    if (activeSubGroup) {
      return (
        <>
          <GroupNodeEditor
            group={activeSubGroup}
            depth={2}
            parentLabel={editingGroup.name.trim() || t('group_name_editor_placeholder')}
            groupTypes={groupTypes}
            blockTypes={blockTypes}
            skipFinalRestOnLastSet={settings.skipFinalRestOnLastSet}
            skipNestedPrepAndCooldown={settings.skipNestedPrepAndCooldown}
            onChange={(nextSub) =>
              setEditingGroup({
                ...editingGroup,
                items: editingGroup.items.map((c) => (c.id === nextSub.id ? nextSub : c)),
              })
            }
            onBack={() => setDrillSubGroupId(null)}
            onOpenAddBlock={() =>
              setBlockModalState({ block: newWorkBlock(30), isNew: true, target: 'l2' })
            }
            onEditBlock={(block) => setBlockModalState({ block, isNew: false, target: 'l2' })}
          />
          {blockModal}
          {toastEl}
        </>
      );
    }

    return (
      <>
        <GroupNodeEditor
          group={editingGroup}
          depth={1}
          groupTypes={groupTypes}
          blockTypes={blockTypes}
          skipFinalRestOnLastSet={settings.skipFinalRestOnLastSet}
          skipNestedPrepAndCooldown={settings.skipNestedPrepAndCooldown}
          onChange={setEditingGroup}
          onBack={() => setEditingGroup(null)}
          onSave={handleSaveRootGroup}
          onCreateTag={saveGroupType}
          onOpenAddBlock={() =>
            setBlockModalState({ block: newWorkBlock(45), isNew: true, target: 'l1' })
          }
          onEditBlock={(block) => setBlockModalState({ block, isNew: false, target: 'l1' })}
          onOpenAddSubGroup={() => {
            const newSub: WorkoutGroup = {
              kind: 'group',
              id: generateId(),
              name: '',
              tagIds: [],
              sets: 1,
              startBlock: null,
              items: [newWorkBlock(30)],
              endBlock: null,
              pinnedToQuickAccess: false,
            };
            setEditingGroup({ ...editingGroup, items: [...editingGroup.items, newSub] });
            setDrillSubGroupId(newSub.id);
          }}
          onDrillIntoSubGroup={(subGroupId) => setDrillSubGroupId(subGroupId)}
        />
        {blockModal}
        {toastEl}
      </>
    );
  }

  const templates: Array<{
    id: 'BLOCK' | 'EXERCISE' | 'COMPOUND';
    title: string;
    desc: string;
    icon: React.ReactNode;
  }> = [
    {
      id: 'BLOCK',
      title: t('template_block_title'),
      desc: t('template_block_desc'),
      icon: <TimerIcon className="h-5 w-5" />,
    },
    {
      id: 'EXERCISE',
      title: t('template_exercise_title'),
      desc: t('template_exercise_desc'),
      icon: <FitnessCenterIcon className="h-5 w-5" />,
    },
    {
      id: 'COMPOUND',
      title: t('template_compound_title'),
      desc: t('template_compound_desc'),
      icon: <LayersIcon className="h-5 w-5" />,
    },
  ];

  return (
    <div className="flex flex-1 flex-col">
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center bg-background px-4">
        <h1 className="text-2xl font-normal text-on-surface">{t('tab_saved')}</h1>
      </header>

      {storageWarning ? (
        <div
          role="alert"
          className="mx-4 mb-2 rounded-2xl border border-error/40 bg-error/10 px-4 py-2.5 text-xs font-medium text-error"
        >
          {t('storage_warning_banner')}
        </div>
      ) : null}

      <div className="flex flex-1 flex-col gap-3 px-4 pb-36">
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

        {/* Items List */}
        {filteredItems.length === 0 ? (
          <div className="flex flex-1 flex-col items-center justify-center rounded-3xl bg-surface-container px-6 py-12 text-center">
            <p className="text-base font-semibold text-on-surface">{t('library_empty_title')}</p>
            <p className="mt-1 text-sm text-on-surface-variant">{t('library_empty_subtitle')}</p>
          </div>
        ) : (
          <div className="flex flex-col gap-3">
            {filteredItems.map((item) => {
              const displayName = getItemDisplayName(item, t) || t('phase_time_block');
              const duration = computeLibraryItemDurationSeconds(item, expanderOptions);
              const isEstimated = hasEstimatedLibraryItemDuration(item, expanderOptions);
              const cardProps = !isDesktop
                ? {
                    role: 'button' as const,
                    tabIndex: 0,
                    onClick: () => openItem(item),
                    onKeyDown: (e: React.KeyboardEvent) => {
                      if (e.target === e.currentTarget && (e.key === 'Enter' || e.key === ' ')) {
                        e.preventDefault();
                        openItem(item);
                      }
                    },
                  }
                : {};
              const cardClass = `flex flex-col gap-3 rounded-3xl bg-surface-container p-4 ${
                !isDesktop ? 'cursor-pointer active:bg-surface-container-high' : ''
              }`;
              const stop = (e: React.SyntheticEvent) => e.stopPropagation();
              const kindChip = (label: string) => (
                <span className="rounded-full bg-surface-container-high px-2 py-0.5 text-[11px] font-semibold text-on-surface">
                  {label}
                </span>
              );

              const playButton = (
                <button
                  type="button"
                  aria-label={`${t('action_start')} ${displayName}`}
                  onClick={(e) => {
                    stop(e);
                    handlePlayItem(item);
                  }}
                  className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container"
                >
                  <PlayIcon className="h-5 w-5" />
                </button>
              );

              const commonActions = (
                <>
                  {isDesktop ? (
                    <button
                      type="button"
                      aria-label={`${t('action_edit')} ${displayName}`}
                      onClick={() => openItem(item)}
                      className={iconBtn}
                    >
                      <EditIcon className="h-4 w-4" />
                    </button>
                  ) : null}
                  <button
                    type="button"
                    aria-label={`${t('action_duplicate')} ${displayName}`}
                    onClick={(e) => {
                      stop(e);
                      handleDuplicateItem(item);
                    }}
                    className={iconBtn}
                  >
                    <CopyIcon className="h-4 w-4" />
                  </button>
                  <button
                    type="button"
                    aria-label={`${t('action_delete')} ${displayName}`}
                    onClick={(e) => {
                      stop(e);
                      handleDeleteItem(item);
                    }}
                    className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-error/15 hover:text-error"
                  >
                    <DeleteIcon className="h-4 w-4" />
                  </button>
                </>
              );

              if (item.kind === 'block') {
                const bt = resolveBlockType(item.typeId, blockTypes);
                const colors = getSemanticColorVars(bt.colorKey);
                const hasVisual = Boolean(item.iconEmoji) || item.iconName !== 'none';
                const blockTags = (item.tagIds ?? [])
                  .map((id) => groupTypes.find((g) => g.id === id))
                  .filter((g): g is NonNullable<typeof g> => g !== undefined);
                return (
                  <article key={item.id} className={cardClass} {...cardProps}>
                    <div className="flex items-start justify-between gap-3">
                      <div className="flex min-w-0 items-start gap-3">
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
                        <div className="min-w-0">
                          <p className="truncate text-base font-semibold text-on-surface">
                            {displayName}
                          </p>
                          <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-on-surface-variant">
                            {kindChip(t('item_kind_block'))}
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
                      </div>
                      {playButton}
                    </div>
                    <div className="flex items-center justify-end gap-1">
                      {commonActions}
                    </div>
                  </article>
                );
              }

              const compound = isCompoundGroup(item);
              const groupIcon = resolveGroupIcon(item);
              const hasGroupVisual = Boolean(groupIcon.iconEmoji) || groupIcon.iconName !== 'none';
              const compatible = isQuickBuilderCompatible(item);
              const canTogglePin = compatible || item.pinnedToQuickAccess;
              const tags = item.tagIds
                .map((id) => groupTypes.find((g) => g.id === id))
                .filter((g): g is NonNullable<typeof g> => g !== undefined);
              const firstTagColors = tags[0] ? getSemanticColorVars(tags[0].colorKey) : null;

              return (
                <article key={item.id} className={cardClass} {...cardProps}>
                  <div className="flex items-start justify-between gap-3">
                    <div className="flex min-w-0 items-start gap-3">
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
                      <div className="min-w-0">
                        <p className="truncate text-base font-semibold text-on-surface">
                          {displayName}
                        </p>
                        <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-on-surface-variant">
                          {kindChip(compound ? t('item_kind_compound') : t('item_kind_group'))}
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
                    </div>
                    {playButton}
                  </div>
                  <div className="flex items-center justify-end gap-1">
                    <button
                      type="button"
                      disabled={!canTogglePin}
                      title={
                        !canTogglePin
                          ? t('library_pin_disabled_hint')
                          : !item.pinnedToQuickAccess && pinnedCount >= MAX_QUICK_ACCESS_TIMERS
                            ? t('library_pin_limit_hint', MAX_QUICK_ACCESS_TIMERS)
                            : undefined
                      }
                      aria-label={
                        item.pinnedToQuickAccess
                          ? t('library_unpin_cd', displayName)
                          : t('library_pin_cd', displayName)
                      }
                      aria-pressed={item.pinnedToQuickAccess}
                      onClick={(e) => {
                        stop(e);
                        handleTogglePin(item, displayName);
                      }}
                      className={`flex h-9 w-9 items-center justify-center rounded-full transition-colors ${
                        item.pinnedToQuickAccess
                          ? 'bg-primary-container/60 text-primary'
                          : 'text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface'
                      } disabled:cursor-not-allowed disabled:opacity-35`}
                    >
                      {item.pinnedToQuickAccess ? (
                        <UnpinIcon className="h-4 w-4" />
                      ) : (
                        <PinIcon className="h-4 w-4" />
                      )}
                    </button>
                    {commonActions}
                  </div>
                </article>
              );
            })}
          </div>
        )}

        {/* Floating + New CTA */}
        <div className="pointer-events-none fixed inset-x-0 bottom-[calc(5.25rem+env(safe-area-inset-bottom,0px))] z-20 mx-auto flex max-w-[520px] justify-end px-4">
          <button
            type="button"
            onClick={() => setShowNewPicker(true)}
            className="pointer-events-auto flex min-h-14 items-center gap-2 rounded-full bg-primary-container px-5 text-sm font-semibold text-on-primary-container transition-transform active:scale-[0.98]"
          >
            <AddIcon className="h-5 w-5" />
            <span>{t('library_new_cta')}</span>
          </button>
        </div>
      </div>

      <SavedFilterDrawer
        open={drawerOpen}
        filters={filters}
        tags={groupTypes}
        resultCount={filteredItems.length}
        onChange={setFilters}
        onDismiss={() => setDrawerOpen(false)}
      />

      {/* New Library Item Template Picker (Desktop modal) */}
      <ModalDialog
        open={showNewPicker && isDesktopViewport}
        onClose={closeNewPicker}
        ariaLabel={t('library_new_cta')}
      >
        <div className="flex flex-col gap-3 p-5">
          <h1 className="text-xl font-semibold text-on-surface">{t('library_new_cta')}</h1>
          {templates.map((tpl) => (
            <button
              key={tpl.id}
              type="button"
              onClick={() => handleStartNewTemplate(tpl.id)}
              className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5 text-left hover:bg-surface-container-highest"
            >
              <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container">
                {tpl.icon}
              </span>
              <div className="min-w-0">
                <p className="text-sm font-semibold text-on-surface">{tpl.title}</p>
                <p className="text-xs text-on-surface-variant">{tpl.desc}</p>
              </div>
            </button>
          ))}
          <div className="flex justify-end pt-1">
            <button
              type="button"
              onClick={closeNewPicker}
              className="min-h-11 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
          </div>
        </div>
      </ModalDialog>

      {/* New Library Item Template Picker (Mobile bottom sheet matching Android) */}
      <dialog
        ref={newSheetDialogRef}
        aria-labelledby={newSheetTitleId}
        onClose={closeNewPicker}
        className="fixed inset-0 m-0 h-dvh max-h-none w-screen max-w-none bg-transparent p-0"
      >
        {showNewPicker && !isDesktopViewport ? (
          <div className="flex h-full w-full items-end justify-center">
            <div
              ref={newSheetRef}
              className="animate-sheet-up flex max-h-[85dvh] w-full flex-col gap-3 rounded-t-[28px] border-x border-t border-outline-variant bg-surface-container-high px-5 pt-2 pb-[calc(1.75rem+env(safe-area-inset-bottom,0px))] text-on-surface"
            >
              <div
                onPointerDown={handleNewSheetPointerDown}
                onPointerMove={handleNewSheetPointerMove}
                onPointerUp={handleNewSheetPointerEnd}
                onPointerCancel={handleNewSheetPointerEnd}
                className="flex cursor-grab touch-none flex-col gap-1 active:cursor-grabbing"
              >
                <div className="flex w-full justify-center py-2.5">
                  <span
                    className="h-1 w-9 rounded-full bg-on-surface-variant/40"
                    aria-hidden="true"
                  />
                </div>
                <h1
                  id={newSheetTitleId}
                  tabIndex={-1}
                  autoFocus
                  className="text-xl font-semibold text-on-surface focus:outline-none"
                >
                  {t('library_new_cta')}
                </h1>
              </div>

              <div className="flex flex-col gap-2.5 overflow-y-auto overscroll-contain">
                {templates.map((tpl) => (
                  <button
                    key={tpl.id}
                    type="button"
                    onClick={() => handleStartNewTemplate(tpl.id)}
                    className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5 text-left transition-colors active:bg-surface-container-highest"
                  >
                    <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container">
                      {tpl.icon}
                    </span>
                    <div className="min-w-0">
                      <p className="text-sm font-semibold text-on-surface">{tpl.title}</p>
                      <p className="text-xs text-on-surface-variant">{tpl.desc}</p>
                    </div>
                  </button>
                ))}
              </div>
            </div>
          </div>
        ) : null}
      </dialog>

      {toastEl}
    </div>
  );
}
