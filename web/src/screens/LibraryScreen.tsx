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
  CloseIcon,
  CopyIcon,
  DeleteIcon,
  EditIcon,
  FitnessCenterIcon,
  LockIcon,
  PinIcon,
  PlayIcon,
  QueueIcon,
  SearchIcon,
  TimeBlockIcon,
  TimerIcon,
  UnpinIcon,
} from '../components/Icons.tsx';
import { ModalDialog } from '../components/ModalDialog.tsx';
import { useApp } from '../context/AppContext.tsx';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatDurationSeconds } from '../domain/formatters.ts';
import {
  MAX_EXPANDED_STEPS,
  VALID_SEMANTIC_COLORS,
  type BlockRole,
  type BlockTypeDefinition,
  type GroupTypeDefinition,
  type LibraryItem,
  type SemanticColorKey,
  type SoundCueProfile,
  type TimeBlock,
  type WorkoutGroup,
} from '../domain/models.ts';
import { isQuickBuilderCompatible } from '../domain/quickBuilderCompat.ts';
import {
  cloneTreeWithFreshIds,
  computeLibraryItemDurationSeconds,
  getBuiltInForRole,
  resolveBlockType,
} from '../domain/treeUtils.ts';
import { expandLibraryItem } from '../domain/workoutExpander.ts';
import { useI18n } from '../i18n/index.tsx';
import { generateId } from '../services/storage.ts';

interface LibraryScreenProps {
  registerBackInterceptor: (handler: BackInterceptor | null) => void;
  onNavigateToActiveTimer: () => void;
  onSubViewActiveChange?: (active: boolean) => void;
}

type LibraryTab = 'items' | 'types';
type ItemsFilter = 'ALL' | 'QUICK' | 'BLOCKS' | string;

const COLOR_LABEL_KEYS: Record<SemanticColorKey, Parameters<ReturnType<typeof useI18n>['t']>[0]> = {
  MINT_TEAL: 'color_mint_teal',
  SKY_BLUE: 'color_sky_blue',
  AMBER: 'color_amber',
  LAVENDER: 'color_lavender',
  SLATE: 'color_slate',
  CORAL: 'color_coral',
  CYAN: 'color_cyan',
  MONO: 'color_mono',
};

function soundProfileForRole(role: BlockRole): SoundCueProfile {
  if (role === 'WORK') return 'WORK';
  if (role === 'REST') return 'REST';
  return 'NEUTRAL';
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

function itemMatchesQuery(
  item: LibraryItem,
  q: string,
  t: ReturnType<typeof useI18n>['t'],
): boolean {
  if (getItemDisplayName(item, t).toLowerCase().includes(q)) return true;
  if (item.kind === 'group') {
    if (item.startBlock && itemMatchesQuery(item.startBlock, q, t)) return true;
    if (item.endBlock && itemMatchesQuery(item.endBlock, q, t)) return true;
    return item.items.some((child) => itemMatchesQuery(child, q, t));
  }
  return false;
}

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
    saveGroupType,
    deleteGroupType,
    saveCustomBlockType,
    countBlockTypeRefs,
    deleteCustomBlockType,
  } = useApp();

  const [tab, setTab] = useState<LibraryTab>('items');
  const [searchQuery, setSearchQuery] = useState('');
  const [filter, setFilter] = useState<ItemsFilter>('ALL');

  // Transient feedback banner
  const [snackbar, setSnackbar] = useState<string | null>(null);
  const snackbarTimerRef = useRef<number | null>(null);

  const showSnackbar = useCallback((message: string) => {
    setSnackbar(message);
    if (snackbarTimerRef.current !== null) {
      window.clearTimeout(snackbarTimerRef.current);
    }
    snackbarTimerRef.current = window.setTimeout(() => {
      setSnackbar(null);
      snackbarTimerRef.current = null;
    }, 3200);
  }, []);

  useEffect(() => {
    return () => {
      if (snackbarTimerRef.current !== null) {
        window.clearTimeout(snackbarTimerRef.current);
      }
    };
  }, []);

  // Group drill-down editor state (Level 1 / Level 2)
  const [editingGroup, setEditingGroup] = useState<WorkoutGroup | null>(null);
  const [drillSubGroupId, setDrillSubGroupId] = useState<string | null>(null);

  // Nested block modal (for both Library root blocks and blocks inside GroupNodeEditor)
  const [blockModalState, setBlockModalState] = useState<{
    block: TimeBlock;
    isNew: boolean;
    target: 'root-library' | 'l1' | 'l2';
  } | null>(null);

  // New item template picker modal
  const [showNewPicker, setShowNewPicker] = useState(false);

  // Delete item confirmation
  const [pendingDeleteItem, setPendingDeleteItem] = useState<LibraryItem | null>(null);

  // Group Type CRUD modals
  const [editingGroupType, setEditingGroupType] = useState<GroupTypeDefinition | null>(null);
  const [groupTypeModalOpen, setGroupTypeModalOpen] = useState(false);
  const [pendingDeleteGroupType, setPendingDeleteGroupType] = useState<GroupTypeDefinition | null>(
    null,
  );

  // Block Type CRUD modals
  const [editingBlockType, setEditingBlockType] = useState<BlockTypeDefinition | null>(null);
  const [blockTypeModalOpen, setBlockTypeModalOpen] = useState(false);
  const [pendingDeleteBlockType, setPendingDeleteBlockType] = useState<BlockTypeDefinition | null>(
    null,
  );

  // Modal label IDs
  const newPickerTitleId = useId();
  const deleteItemTitleId = useId();
  const deleteGtTitleId = useId();
  const deleteBtTitleId = useId();
  const gtModalTitleId = useId();
  const gtNameInputId = useId();
  const btModalTitleId = useId();
  const btNameInputId = useId();

  // Group type form fields
  const [gtName, setGtName] = useState('');
  const [gtColor, setGtColor] = useState<SemanticColorKey>('CORAL');

  // Block type form fields
  const [btName, setBtName] = useState('');
  const [btRole, setBtRole] = useState<BlockRole>('WORK');
  const [btColor, setBtColor] = useState<SemanticColorKey>('MINT_TEAL');

  // Notify parent shell when a full-screen drill-down editor is open so it hides the bottom bar
  useEffect(() => {
    onSubViewActiveChange?.(editingGroup !== null);
  }, [editingGroup, onSubViewActiveChange]);

  useEffect(() => {
    return () => {
      onSubViewActiveChange?.(false);
    };
  }, [onSubViewActiveChange]);

  // Intercept browser Back while editing a group drill-down
  useEffect(() => {
    if (!editingGroup) {
      registerBackInterceptor(null);
      return;
    }
    registerBackInterceptor(() => {
      if (drillSubGroupId !== null) {
        setDrillSubGroupId(null);
        return true;
      }
      setEditingGroup(null);
      return true;
    });
    return () => registerBackInterceptor(null);
  }, [editingGroup, drillSubGroupId, registerBackInterceptor]);

  const expanderOptions = useMemo(
    () => ({
      skipFinalRestOnLastSet: settings.skipFinalRestOnLastSet,
      skipNestedPrepAndCooldown: settings.skipNestedPrepAndCooldown,
      blockTypes,
      resolveName: (key: string) => t(key as Parameters<typeof t>[0]),
    }),
    [settings.skipFinalRestOnLastSet, settings.skipNestedPrepAndCooldown, blockTypes, t],
  );

  const filteredItems = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return library.filter((item) => {
      if (filter === 'QUICK') {
        if (!(item.kind === 'group' && item.pinnedToQuickAccess && isQuickBuilderCompatible(item))) {
          return false;
        }
      } else if (filter === 'BLOCKS') {
        if (item.kind !== 'block') return false;
      } else if (filter !== 'ALL') {
        if (item.kind !== 'group' || item.groupTypeId !== filter) return false;
      }
      if (q.length > 0 && !itemMatchesQuery(item, q, t)) return false;
      return true;
    });
  }, [library, filter, searchQuery, t]);

  const handlePlayItem = (item: LibraryItem) => {
    try {
      const workout = expandLibraryItem(item, expanderOptions);
      sessionController.startWorkout(workout, true);
      onNavigateToActiveTimer();
    } catch {
      showSnackbar(t('routine_max_steps_error', MAX_EXPANDED_STEPS));
    }
  };

  const handleDuplicateItem = (item: LibraryItem) => {
    const cloned = cloneTreeWithFreshIds(item, generateId);
    const baseName = getItemDisplayName(item, t);
    const nextItem: LibraryItem =
      cloned.kind === 'group'
        ? {
            ...cloned,
            name: baseName ? `${baseName} (2)` : '',
            pinnedToQuickAccess: false,
          }
        : {
            ...cloned,
            name: baseName ? `${baseName} (2)` : '',
            defaultNameKey: undefined,
          };
    saveLibraryItem(nextItem);
  };

  const handleStartNewTemplate = (template: 'EXERCISE' | 'COMPOUND' | 'BLOCK') => {
    setShowNewPicker(false);
    if (template === 'BLOCK') {
      setBlockModalState({
        block: {
          kind: 'block',
          id: generateId(),
          name: '',
          typeId: 'builtin:transition',
          durationSeconds: 60,
          iconName: 'timer',
        },
        isNew: true,
        target: 'root-library',
      });
      return;
    }

    if (template === 'EXERCISE') {
      setEditingGroup({
        kind: 'group',
        id: generateId(),
        name: '',
        groupTypeId: groupTypes.some((g) => g.id === 'gt-exercise') ? 'gt-exercise' : null,
        sets: 3,
        startBlock: null,
        items: [
          {
            kind: 'block',
            id: generateId(),
            name: '',
            typeId: 'builtin:work',
            durationSeconds: 60,
            iconName: 'timer',
          },
          {
            kind: 'block',
            id: generateId(),
            name: '',
            typeId: 'builtin:rest',
            durationSeconds: 60,
            iconName: 'timer',
          },
        ],
        endBlock: null,
        pinnedToQuickAccess: false,
      });
      setDrillSubGroupId(null);
      return;
    }

    // Compound group
    setEditingGroup({
      kind: 'group',
      id: generateId(),
      name: '',
      groupTypeId: groupTypes.some((g) => g.id === 'gt-warmup') ? 'gt-warmup' : null,
      sets: 1,
      startBlock: null,
      items: [],
      endBlock: null,
      pinnedToQuickAccess: false,
    });
    setDrillSubGroupId(null);
  };

  const handleSaveRootGroup = () => {
    if (!editingGroup) return;
    if (!editingGroup.name.trim()) {
      showSnackbar(t('group_validation_name'));
      return;
    }
    if (editingGroup.items.length === 0) {
      showSnackbar(t('group_validation_empty'));
      return;
    }
    const clean: WorkoutGroup = {
      ...editingGroup,
      name: editingGroup.name.trim(),
    };
    const result = saveLibraryItem(clean);
    setEditingGroup(null);
    setDrillSubGroupId(null);
    if (result.unpinnedForCompat) {
      showSnackbar(t('library_unpinned_compat_snackbar', clean.name));
    }
  };

  const handleSaveBlockFromModal = (saved: TimeBlock) => {
    if (!blockModalState) return;
    const { target, isNew } = blockModalState;
    setBlockModalState(null);

    if (target === 'root-library') {
      saveLibraryItem({
        ...saved,
        defaultNameKey: undefined,
      });
      return;
    }

    if (!editingGroup) return;
    if (target === 'l1') {
      const nextItems = isNew
        ? [...editingGroup.items, saved]
        : editingGroup.items.map((child) => (child.id === saved.id ? saved : child));
      setEditingGroup({ ...editingGroup, items: nextItems });
      return;
    }

    if (target === 'l2' && drillSubGroupId) {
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

  // Group Type modal helpers
  const openCreateGroupType = () => {
    setEditingGroupType(null);
    setGtName('');
    setGtColor('CORAL');
    setGroupTypeModalOpen(true);
  };

  const openEditGroupType = (gt: GroupTypeDefinition) => {
    setEditingGroupType(gt);
    setGtName(resolveGroupTypeLabel(gt, t));
    setGtColor(gt.colorKey);
    setGroupTypeModalOpen(true);
  };

  const handleSaveGroupType = () => {
    const trimmed = gtName.trim();
    if (!trimmed) return;
    saveGroupType({
      id: editingGroupType?.id ?? `gt-${generateId()}`,
      name: trimmed.slice(0, 32),
      colorKey: gtColor,
      defaultNameKey: undefined,
    });
    setGroupTypeModalOpen(false);
    setEditingGroupType(null);
  };

  // Block Type modal helpers
  const openCreateBlockType = () => {
    setEditingBlockType(null);
    setBtName('');
    setBtRole('WORK');
    setBtColor('CORAL');
    setBlockTypeModalOpen(true);
  };

  const openEditBlockType = (bt: BlockTypeDefinition) => {
    if (bt.isBuiltIn) return;
    setEditingBlockType(bt);
    setBtName(bt.name);
    setBtRole(bt.role);
    setBtColor(bt.colorKey);
    setBlockTypeModalOpen(true);
  };

  const handleSaveBlockType = () => {
    const trimmed = btName.trim();
    if (!trimmed) return;
    const role = editingBlockType ? editingBlockType.role : btRole;
    const id = editingBlockType
      ? editingBlockType.id
      : `bt:${role.toLowerCase()}:${generateId()}`;
    saveCustomBlockType({
      id,
      name: trimmed.slice(0, 32),
      role,
      soundProfile: soundProfileForRole(role),
      colorKey: btColor,
      isBuiltIn: false,
    });
    setBlockTypeModalOpen(false);
    setEditingBlockType(null);
  };

  // Active drill-down GroupNodeEditor view
  if (editingGroup) {
    const activeSubGroup = drillSubGroupId
      ? editingGroup.items.find(
          (c): c is WorkoutGroup => c.kind === 'group' && c.id === drillSubGroupId,
        ) ?? null
      : null;

    if (activeSubGroup) {
      return (
        <>
          <GroupNodeEditor
            group={activeSubGroup}
            depth={2}
            breadcrumbs={[
              {
                label: t('tab_saved'),
                onClick: () => {
                  setDrillSubGroupId(null);
                  setEditingGroup(null);
                },
              },
              {
                label: editingGroup.name.trim() || t('group_name_editor_placeholder'),
                onClick: () => setDrillSubGroupId(null),
              },
              {
                label: activeSubGroup.name.trim() || t('group_name_editor_placeholder'),
                onClick: () => {},
              },
            ]}
            groupTypes={groupTypes}
            blockTypes={blockTypes}
            skipFinalRestOnLastSet={settings.skipFinalRestOnLastSet}
            skipNestedPrepAndCooldown={settings.skipNestedPrepAndCooldown}
            onChange={(nextSub) => {
              setEditingGroup({
                ...editingGroup,
                items: editingGroup.items.map((c) => (c.id === nextSub.id ? nextSub : c)),
              });
            }}
            onBack={() => setDrillSubGroupId(null)}
            onOpenAddBlock={() =>
              setBlockModalState({
                block: {
                  kind: 'block',
                  id: generateId(),
                  name: '',
                  typeId: 'builtin:work',
                  durationSeconds: 30,
                  iconName: 'timer',
                },
                isNew: true,
                target: 'l2',
              })
            }
            onEditBlock={(block) =>
              setBlockModalState({
                block,
                isNew: false,
                target: 'l2',
              })
            }
          />
          <BlockEditorModal
            open={blockModalState !== null}
            initialBlock={blockModalState?.block ?? null}
            isNew={blockModalState?.isNew ?? false}
            requireName={false}
            blockTypes={blockTypes}
            onDismiss={() => setBlockModalState(null)}
            onSave={handleSaveBlockFromModal}
          />
        </>
      );
    }

    return (
      <>
        <GroupNodeEditor
          group={editingGroup}
          depth={1}
          breadcrumbs={[
            {
              label: t('tab_saved'),
              onClick: () => setEditingGroup(null),
            },
            {
              label: editingGroup.name.trim() || t('group_name_editor_placeholder'),
              onClick: () => {},
            },
          ]}
          groupTypes={groupTypes}
          blockTypes={blockTypes}
          skipFinalRestOnLastSet={settings.skipFinalRestOnLastSet}
          skipNestedPrepAndCooldown={settings.skipNestedPrepAndCooldown}
          onChange={setEditingGroup}
          onBack={() => setEditingGroup(null)}
          onSave={handleSaveRootGroup}
          onOpenAddBlock={() =>
            setBlockModalState({
              block: {
                kind: 'block',
                id: generateId(),
                name: '',
                typeId: 'builtin:work',
                durationSeconds: 45,
                iconName: 'timer',
              },
              isNew: true,
              target: 'l1',
            })
          }
          onEditBlock={(block) =>
            setBlockModalState({
              block,
              isNew: false,
              target: 'l1',
            })
          }
          onOpenAddSubGroup={() => {
            const newSub: WorkoutGroup = {
              kind: 'group',
              id: generateId(),
              name: '',
              groupTypeId: null,
              sets: 1,
              startBlock: null,
              items: [
                {
                  kind: 'block',
                  id: generateId(),
                  name: '',
                  typeId: 'builtin:work',
                  durationSeconds: 30,
                  iconName: 'timer',
                },
              ],
              endBlock: null,
              pinnedToQuickAccess: false,
            };
            setEditingGroup({
              ...editingGroup,
              items: [...editingGroup.items, newSub],
            });
            setDrillSubGroupId(newSub.id);
          }}
          onDrillIntoSubGroup={(subGroupId) => setDrillSubGroupId(subGroupId)}
        />
        <BlockEditorModal
          open={blockModalState !== null}
          initialBlock={blockModalState?.block ?? null}
          isNew={blockModalState?.isNew ?? false}
          requireName={false}
          blockTypes={blockTypes}
          onDismiss={() => setBlockModalState(null)}
          onSave={handleSaveBlockFromModal}
        />
        {snackbar ? (
          <div
            role="status"
            aria-live="polite"
            className="fixed inset-x-4 bottom-6 z-50 mx-auto max-w-[480px] rounded-2xl bg-surface-container-highest px-4 py-3 text-sm font-medium text-on-surface shadow-lg"
          >
            {snackbar}
          </div>
        ) : null}
      </>
    );
  }

  const deleteBtRefCount = pendingDeleteBlockType
    ? countBlockTypeRefs(pendingDeleteBlockType.id)
    : 0;
  const deleteBtTargetLabel = pendingDeleteBlockType
    ? resolveBlockTypeLabel(getBuiltInForRole(pendingDeleteBlockType.role), t)
    : '';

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

      {/* Accessible 2-Tab Bar */}
      <div
        role="tablist"
        aria-label={t('tab_saved')}
        className="mx-4 mb-3 flex rounded-full bg-surface-container p-1"
      >
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'items'}
          onClick={() => setTab('items')}
          className={`min-h-10 flex-1 rounded-full text-sm font-semibold transition-colors ${
            tab === 'items'
              ? 'bg-primary-container text-on-primary-container'
              : 'text-on-surface-variant hover:text-on-surface'
          }`}
        >
          {t('library_tab_items')}
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'types'}
          onClick={() => setTab('types')}
          className={`min-h-10 flex-1 rounded-full text-sm font-semibold transition-colors ${
            tab === 'types'
              ? 'bg-primary-container text-on-primary-container'
              : 'text-on-surface-variant hover:text-on-surface'
          }`}
        >
          {t('library_tab_types')}
        </button>
      </div>

      {tab === 'items' ? (
        <div className="flex flex-1 flex-col gap-3 px-4 pb-36">
          {/* Search Input */}
          <div className="relative flex items-center">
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

          {/* Dynamic Filter Chips */}
          <div className="flex gap-2 overflow-x-auto pb-1">
            {(
              [
                { id: 'ALL', label: t('library_filter_all') },
                { id: 'QUICK', label: t('library_filter_quick') },
                { id: 'BLOCKS', label: t('library_filter_blocks') },
              ] as const
            ).map((chip) => {
              const selected = filter === chip.id;
              return (
                <button
                  key={chip.id}
                  type="button"
                  aria-pressed={selected}
                  onClick={() => setFilter(chip.id)}
                  className={`min-h-9 shrink-0 rounded-full border px-3.5 text-xs font-semibold transition-colors ${
                    selected
                      ? 'border-transparent bg-primary-container text-on-primary-container'
                      : 'border-outline-variant bg-surface-container text-on-surface-variant hover:text-on-surface'
                  }`}
                >
                  {chip.label}
                </button>
              );
            })}
            {groupTypes.map((gt) => {
              const selected = filter === gt.id;
              const colors = getSemanticColorVars(gt.colorKey);
              return (
                <button
                  key={gt.id}
                  type="button"
                  aria-pressed={selected}
                  onClick={() => setFilter(gt.id)}
                  className={`flex min-h-9 shrink-0 items-center gap-1.5 rounded-full border px-3.5 text-xs font-semibold transition-colors ${
                    selected
                      ? 'border-transparent'
                      : 'border-outline-variant bg-surface-container text-on-surface-variant hover:text-on-surface'
                  }`}
                  style={
                    selected
                      ? { backgroundColor: colors.containerVar, color: colors.onContainerVar }
                      : undefined
                  }
                >
                  <span
                    className="h-2 w-2 rounded-full"
                    style={{ backgroundColor: colors.accentVar }}
                    aria-hidden="true"
                  />
                  <span>{resolveGroupTypeLabel(gt, t)}</span>
                </button>
              );
            })}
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

                if (item.kind === 'block') {
                  const bt = resolveBlockType(item.typeId, blockTypes);
                  const colors = getSemanticColorVars(bt.colorKey);
                  return (
                    <article
                      key={item.id}
                      className="flex flex-col gap-3 rounded-3xl bg-surface-container p-4"
                    >
                      <div className="flex items-start justify-between gap-3">
                        <div className="flex min-w-0 items-start gap-3">
                          <span
                            className="mt-0.5 flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl"
                            style={{
                              backgroundColor: colors.containerVar,
                              color: colors.onContainerVar,
                            }}
                          >
                            <TimeBlockIcon iconKey={item.iconName} className="h-5 w-5" />
                          </span>
                          <div className="min-w-0">
                            <p className="truncate text-base font-semibold text-on-surface">
                              {displayName}
                            </p>
                            <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-on-surface-variant">
                              <span
                                className="rounded-full px-2 py-0.5 text-[11px] font-semibold"
                                style={{
                                  backgroundColor: colors.containerVar,
                                  color: colors.onContainerVar,
                                }}
                              >
                                {resolveBlockTypeLabel(bt, t)}
                              </span>
                              <span className="font-mono-tnum">
                                {formatDurationSeconds(duration)}
                              </span>
                              <span>{t('single_block_subtitle')}</span>
                            </div>
                          </div>
                        </div>

                        <button
                          type="button"
                          aria-label={`${t('action_start')} ${displayName}`}
                          onClick={() => handlePlayItem(item)}
                          className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container"
                        >
                          <PlayIcon className="h-5 w-5" />
                        </button>
                      </div>

                      <div className="flex items-center justify-end gap-1">
                        <button
                          type="button"
                          aria-label={`${t('action_edit')} ${displayName}`}
                          onClick={() =>
                            setBlockModalState({
                              block: item,
                              isNew: false,
                              target: 'root-library',
                            })
                          }
                          className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface"
                        >
                          <EditIcon className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          aria-label={`${t('action_duplicate')} ${displayName}`}
                          onClick={() => handleDuplicateItem(item)}
                          className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface"
                        >
                          <CopyIcon className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          aria-label={`${t('action_delete')} ${displayName}`}
                          onClick={() => setPendingDeleteItem(item)}
                          className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-error/15 hover:text-error"
                        >
                          <DeleteIcon className="h-4 w-4" />
                        </button>
                      </div>
                    </article>
                  );
                }

                // Group item
                const gt = item.groupTypeId
                  ? groupTypes.find((g) => g.id === item.groupTypeId) ?? null
                  : null;
                const gtColors = gt ? getSemanticColorVars(gt.colorKey) : null;
                const compatible = isQuickBuilderCompatible(item);
                const canTogglePin = compatible || item.pinnedToQuickAccess;
                const hasNested = item.items.some((c) => c.kind === 'group');

                return (
                  <article
                    key={item.id}
                    className="flex flex-col gap-3 rounded-3xl bg-surface-container p-4"
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div className="flex min-w-0 items-start gap-3">
                        <span
                          className="mt-0.5 flex h-10 w-10 shrink-0 items-center justify-center rounded-2xl bg-surface-container-high text-on-surface"
                          style={
                            gtColors
                              ? {
                                  backgroundColor: gtColors.containerVar,
                                  color: gtColors.onContainerVar,
                                }
                              : undefined
                          }
                        >
                          {hasNested ? (
                            <QueueIcon className="h-5 w-5" />
                          ) : (
                            <FitnessCenterIcon className="h-5 w-5" />
                          )}
                        </span>
                        <div className="min-w-0">
                          <p className="truncate text-base font-semibold text-on-surface">
                            {displayName}
                          </p>
                          <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-on-surface-variant">
                            {gt && gtColors ? (
                              <span
                                className="rounded-full px-2 py-0.5 text-[11px] font-semibold"
                                style={{
                                  backgroundColor: gtColors.containerVar,
                                  color: gtColors.onContainerVar,
                                }}
                              >
                                {resolveGroupTypeLabel(gt, t)}
                              </span>
                            ) : null}
                            <span className="font-mono-tnum">
                              {formatDurationSeconds(duration)}
                            </span>
                            <span>
                              {item.sets}× · {t('groups_zone_meta_items', item.items.length)}
                            </span>
                          </div>
                        </div>
                      </div>

                      <button
                        type="button"
                        aria-label={`${t('action_start')} ${displayName}`}
                        onClick={() => handlePlayItem(item)}
                        className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container"
                      >
                        <PlayIcon className="h-5 w-5" />
                      </button>
                    </div>

                    <div className="flex items-center justify-end gap-1">
                      <button
                        type="button"
                        disabled={!canTogglePin}
                        title={canTogglePin ? undefined : t('library_pin_disabled_hint')}
                        aria-label={
                          item.pinnedToQuickAccess
                            ? t('library_unpin_cd', displayName)
                            : t('library_pin_cd', displayName)
                        }
                        aria-pressed={item.pinnedToQuickAccess}
                        onClick={() => setLibraryItemPinned(item.id, !item.pinnedToQuickAccess)}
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
                      <button
                        type="button"
                        aria-label={`${t('action_edit')} ${displayName}`}
                        onClick={() => {
                          setEditingGroup(structuredClone(item));
                          setDrillSubGroupId(null);
                        }}
                        className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface"
                      >
                        <EditIcon className="h-4 w-4" />
                      </button>
                      <button
                        type="button"
                        aria-label={`${t('action_duplicate')} ${displayName}`}
                        onClick={() => handleDuplicateItem(item)}
                        className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface"
                      >
                        <CopyIcon className="h-4 w-4" />
                      </button>
                      <button
                        type="button"
                        aria-label={`${t('action_delete')} ${displayName}`}
                        onClick={() => setPendingDeleteItem(item)}
                        className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-error/15 hover:text-error"
                      >
                        <DeleteIcon className="h-4 w-4" />
                      </button>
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
      ) : (
        <div className="pb-safe flex flex-1 flex-col gap-6 px-4 pb-24">
          {/* Group Types Section */}
          <section className="flex flex-col gap-3">
            <div className="flex items-center justify-between gap-2">
              <h2 className="text-sm font-semibold uppercase tracking-wide text-on-surface-variant">
                {t('group_types_section')}
              </h2>
              <button
                type="button"
                onClick={openCreateGroupType}
                className="flex min-h-9 items-center gap-1 rounded-full bg-primary-container px-3.5 text-xs font-semibold text-on-primary-container"
              >
                <AddIcon className="h-4 w-4" />
                <span>{t('add_group_type_cta')}</span>
              </button>
            </div>

            <div className="flex flex-col gap-2">
              {groupTypes.map((gt) => {
                const label = resolveGroupTypeLabel(gt, t);
                const colors = getSemanticColorVars(gt.colorKey);
                return (
                  <div
                    key={gt.id}
                    className="flex items-center justify-between gap-3 rounded-2xl bg-surface-container px-4 py-3"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <span
                        className="h-4 w-4 shrink-0 rounded-full"
                        style={{ backgroundColor: colors.accentVar }}
                        aria-hidden="true"
                      />
                      <span className="truncate text-sm font-semibold text-on-surface">
                        {label}
                      </span>
                    </div>
                    <div className="flex shrink-0 items-center gap-1">
                      <button
                        type="button"
                        aria-label={`${t('action_edit')} ${label}`}
                        onClick={() => openEditGroupType(gt)}
                        className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface"
                      >
                        <EditIcon className="h-4 w-4" />
                      </button>
                      <button
                        type="button"
                        aria-label={`${t('action_delete')} ${label}`}
                        onClick={() => setPendingDeleteGroupType(gt)}
                        className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-error/15 hover:text-error"
                      >
                        <DeleteIcon className="h-4 w-4" />
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          </section>

          {/* Block Types Section */}
          <section className="flex flex-col gap-3">
            <div className="flex items-center justify-between gap-2">
              <div>
                <h2 className="text-sm font-semibold uppercase tracking-wide text-on-surface-variant">
                  {t('block_types_section')}
                </h2>
                <p className="text-xs text-on-surface-variant/80">
                  {t('block_types_builtin_hint')}
                </p>
              </div>
              <button
                type="button"
                onClick={openCreateBlockType}
                className="flex min-h-9 shrink-0 items-center gap-1 rounded-full bg-primary-container px-3.5 text-xs font-semibold text-on-primary-container"
              >
                <AddIcon className="h-4 w-4" />
                <span>{t('add_block_type_cta')}</span>
              </button>
            </div>

            <div className="flex flex-col gap-2">
              {blockTypes.map((bt) => {
                const label = resolveBlockTypeLabel(bt, t);
                const colors = getSemanticColorVars(bt.colorKey);
                const roleLabel =
                  bt.role === 'WORK'
                    ? t('block_role_work')
                    : bt.role === 'REST'
                      ? t('block_role_rest')
                      : t('block_role_transition');

                return (
                  <div
                    key={bt.id}
                    className="flex items-center justify-between gap-3 rounded-2xl bg-surface-container px-4 py-3"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <span
                        className="h-4 w-4 shrink-0 rounded-full"
                        style={{ backgroundColor: colors.accentVar }}
                        aria-hidden="true"
                      />
                      <div className="min-w-0">
                        <p className="truncate text-sm font-semibold text-on-surface">{label}</p>
                        <p className="text-xs text-on-surface-variant">{roleLabel}</p>
                      </div>
                    </div>

                    {bt.isBuiltIn ? (
                      <span
                        className="flex h-9 w-9 shrink-0 items-center justify-center text-on-surface-variant/70"
                        title={t('block_types_builtin_hint')}
                      >
                        <LockIcon className="h-4 w-4" />
                      </span>
                    ) : (
                      <div className="flex shrink-0 items-center gap-1">
                        <button
                          type="button"
                          aria-label={`${t('action_edit')} ${label}`}
                          onClick={() => openEditBlockType(bt)}
                          className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface"
                        >
                          <EditIcon className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          aria-label={`${t('action_delete')} ${label}`}
                          onClick={() => setPendingDeleteBlockType(bt)}
                          className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-error/15 hover:text-error"
                        >
                          <DeleteIcon className="h-4 w-4" />
                        </button>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          </section>
        </div>
      )}

      {/* Root Block Editor Modal */}
      <BlockEditorModal
        open={blockModalState !== null}
        initialBlock={blockModalState?.block ?? null}
        isNew={blockModalState?.isNew ?? false}
        requireName={blockModalState?.target === 'root-library'}
        blockTypes={blockTypes}
        onDismiss={() => setBlockModalState(null)}
        onSave={handleSaveBlockFromModal}
      />

      {/* New Library Item Template Picker */}
      <ModalDialog
        open={showNewPicker}
        onClose={() => setShowNewPicker(false)}
        ariaLabelledBy={newPickerTitleId}
      >
        <div className="flex flex-col gap-3 p-5">
          <h1 id={newPickerTitleId} className="text-xl font-semibold text-on-surface">
            {t('library_new_cta')}
          </h1>

          <button
            type="button"
            onClick={() => handleStartNewTemplate('EXERCISE')}
            className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5 text-left hover:bg-surface-container-high"
          >
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container">
              <FitnessCenterIcon className="h-5 w-5" />
            </span>
            <div className="min-w-0">
              <p className="text-sm font-semibold text-on-surface">{t('template_exercise_title')}</p>
              <p className="text-xs text-on-surface-variant">{t('template_exercise_desc')}</p>
            </div>
          </button>

          <button
            type="button"
            onClick={() => handleStartNewTemplate('COMPOUND')}
            className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5 text-left hover:bg-surface-container-high"
          >
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container">
              <QueueIcon className="h-5 w-5" />
            </span>
            <div className="min-w-0">
              <p className="text-sm font-semibold text-on-surface">{t('template_compound_title')}</p>
              <p className="text-xs text-on-surface-variant">{t('template_compound_desc')}</p>
            </div>
          </button>

          <button
            type="button"
            onClick={() => handleStartNewTemplate('BLOCK')}
            className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5 text-left hover:bg-surface-container-high"
          >
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-surface-container-high text-on-surface">
              <TimerIcon className="h-5 w-5" />
            </span>
            <div className="min-w-0">
              <p className="text-sm font-semibold text-on-surface">{t('template_block_title')}</p>
              <p className="text-xs text-on-surface-variant">{t('template_block_desc')}</p>
            </div>
          </button>

          <div className="flex justify-end pt-1">
            <button
              type="button"
              onClick={() => setShowNewPicker(false)}
              className="min-h-11 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
          </div>
        </div>
      </ModalDialog>

      {/* Delete Library Item Modal */}
      <ModalDialog
        open={pendingDeleteItem !== null}
        onClose={() => setPendingDeleteItem(null)}
        ariaLabelledBy={deleteItemTitleId}
      >
        <div className="flex flex-col gap-4 p-6">
          <div className="flex flex-col gap-1.5">
            <h1 id={deleteItemTitleId} className="text-xl font-semibold text-on-surface">
              {t('library_delete_title')}
            </h1>
            <p className="text-sm text-on-surface-variant">
              {t(
                'library_delete_message',
                pendingDeleteItem ? getItemDisplayName(pendingDeleteItem, t) : '',
              )}
            </p>
          </div>
          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              autoFocus
              onClick={() => setPendingDeleteItem(null)}
              className="min-h-12 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
            <button
              type="button"
              onClick={() => {
                if (pendingDeleteItem) deleteLibraryItem(pendingDeleteItem.id);
                setPendingDeleteItem(null);
              }}
              className="min-h-12 rounded-full bg-error px-6 text-sm font-semibold text-on-error"
            >
              {t('action_delete')}
            </button>
          </div>
        </div>
      </ModalDialog>

      {/* Group Type Add/Edit Modal */}
      <ModalDialog
        open={groupTypeModalOpen}
        onClose={() => setGroupTypeModalOpen(false)}
        ariaLabelledBy={gtModalTitleId}
      >
        <div className="flex flex-col gap-4 p-5">
          <h1 id={gtModalTitleId} className="text-xl font-semibold text-on-surface">
            {editingGroupType ? t('edit_group_type_title') : t('new_group_type_title')}
          </h1>

          <label htmlFor={gtNameInputId} className="flex flex-col gap-1.5">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('group_type_name_label')}
            </span>
            <input
              id={gtNameInputId}
              type="text"
              autoFocus
              maxLength={32}
              value={gtName}
              onChange={(e) => setGtName(e.target.value)}
              placeholder={t('group_type_name_placeholder')}
              className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
            />
          </label>

          <ColorSwatchPicker value={gtColor} onChange={setGtColor} />

          <div className="flex items-center justify-end gap-2 pt-1">
            <button
              type="button"
              onClick={() => setGroupTypeModalOpen(false)}
              className="min-h-11 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
            <button
              type="button"
              disabled={gtName.trim().length === 0}
              onClick={handleSaveGroupType}
              className="min-h-11 rounded-full bg-primary px-6 text-sm font-semibold text-on-primary disabled:opacity-40"
            >
              {t('action_save')}
            </button>
          </div>
        </div>
      </ModalDialog>

      {/* Delete Group Type Modal */}
      <ModalDialog
        open={pendingDeleteGroupType !== null}
        onClose={() => setPendingDeleteGroupType(null)}
        ariaLabelledBy={deleteGtTitleId}
      >
        <div className="flex flex-col gap-4 p-6">
          <div className="flex flex-col gap-1.5">
            <h1 id={deleteGtTitleId} className="text-xl font-semibold text-on-surface">
              {t('delete_group_type_title')}
            </h1>
            <p className="text-sm text-on-surface-variant">
              {t(
                'delete_group_type_message',
                pendingDeleteGroupType ? resolveGroupTypeLabel(pendingDeleteGroupType, t) : '',
              )}
            </p>
          </div>
          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              autoFocus
              onClick={() => setPendingDeleteGroupType(null)}
              className="min-h-12 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
            <button
              type="button"
              onClick={() => {
                if (pendingDeleteGroupType) deleteGroupType(pendingDeleteGroupType.id);
                setPendingDeleteGroupType(null);
              }}
              className="min-h-12 rounded-full bg-error px-6 text-sm font-semibold text-on-error"
            >
              {t('action_delete')}
            </button>
          </div>
        </div>
      </ModalDialog>

      {/* Block Type Add/Edit Modal */}
      <ModalDialog
        open={blockTypeModalOpen}
        onClose={() => setBlockTypeModalOpen(false)}
        ariaLabelledBy={btModalTitleId}
      >
        <div className="flex flex-col gap-4 p-5">
          <h1 id={btModalTitleId} className="text-xl font-semibold text-on-surface">
            {editingBlockType ? t('edit_block_type_title') : t('new_block_type_title')}
          </h1>

          <label htmlFor={btNameInputId} className="flex flex-col gap-1.5">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('block_type_name_label')}
            </span>
            <input
              id={btNameInputId}
              type="text"
              autoFocus
              maxLength={32}
              value={btName}
              onChange={(e) => setBtName(e.target.value)}
              placeholder={t('block_type_name_placeholder')}
              className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
            />
          </label>

          {/* Base Role Selector (read-only when editing so ID prefix stays immutable) */}
          <div className="flex flex-col gap-2">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('block_role_label')}
            </span>
            <div className="flex flex-col gap-1.5">
              {(
                [
                  { role: 'WORK', label: t('block_role_work') },
                  { role: 'REST', label: t('block_role_rest') },
                  { role: 'TRANSITION', label: t('block_role_transition') },
                ] as const
              ).map(({ role, label }) => {
                const selected = (editingBlockType?.role ?? btRole) === role;
                return (
                  <button
                    key={role}
                    type="button"
                    disabled={editingBlockType !== null}
                    aria-pressed={selected}
                    onClick={() => setBtRole(role)}
                    className={`min-h-10 rounded-xl border px-3.5 text-left text-xs font-semibold transition-colors ${
                      selected
                        ? 'border-primary bg-primary-container text-on-primary-container'
                        : 'border-outline-variant bg-surface-container text-on-surface'
                    } disabled:cursor-not-allowed disabled:opacity-60`}
                  >
                    {label}
                  </button>
                );
              })}
            </div>
          </div>

          <ColorSwatchPicker value={btColor} onChange={setBtColor} />

          <div className="flex items-center justify-end gap-2 pt-1">
            <button
              type="button"
              onClick={() => setBlockTypeModalOpen(false)}
              className="min-h-11 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
            <button
              type="button"
              disabled={btName.trim().length === 0}
              onClick={handleSaveBlockType}
              className="min-h-11 rounded-full bg-primary px-6 text-sm font-semibold text-on-primary disabled:opacity-40"
            >
              {t('action_save')}
            </button>
          </div>
        </div>
      </ModalDialog>

      {/* Delete Block Type Modal */}
      <ModalDialog
        open={pendingDeleteBlockType !== null}
        onClose={() => setPendingDeleteBlockType(null)}
        ariaLabelledBy={deleteBtTitleId}
      >
        <div className="flex flex-col gap-4 p-6">
          <div className="flex flex-col gap-1.5">
            <h1 id={deleteBtTitleId} className="text-xl font-semibold text-on-surface">
              {t('delete_block_type_title')}
            </h1>
            <p className="text-sm text-on-surface-variant">
              {t(
                'delete_block_type_message',
                pendingDeleteBlockType?.name ?? '',
                deleteBtRefCount,
                deleteBtTargetLabel,
              )}
            </p>
          </div>
          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              autoFocus
              onClick={() => setPendingDeleteBlockType(null)}
              className="min-h-12 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
            <button
              type="button"
              onClick={() => {
                if (pendingDeleteBlockType) deleteCustomBlockType(pendingDeleteBlockType.id);
                setPendingDeleteBlockType(null);
              }}
              className="min-h-12 rounded-full bg-error px-6 text-sm font-semibold text-on-error"
            >
              {t('action_delete')}
            </button>
          </div>
        </div>
      </ModalDialog>

      {/* Snackbar */}
      {snackbar ? (
        <div
          role="status"
          aria-live="polite"
          className="fixed inset-x-4 bottom-[calc(5.5rem+env(safe-area-inset-bottom,0px))] z-50 mx-auto max-w-[480px] rounded-2xl bg-surface-container-highest px-4 py-3 text-sm font-medium text-on-surface shadow-lg"
        >
          {snackbar}
        </div>
      ) : null}
    </div>
  );
}

function ColorSwatchPicker({
  value,
  onChange,
}: {
  value: SemanticColorKey;
  onChange: (next: SemanticColorKey) => void;
}) {
  const { t } = useI18n();
  return (
    <div className="flex flex-col gap-2">
      <span className="text-xs font-medium text-on-surface-variant">{t('color_label')}</span>
      <div className="grid grid-cols-4 gap-2">
        {VALID_SEMANTIC_COLORS.map((key) => {
          const colors = getSemanticColorVars(key);
          const selected = key === value;
          return (
            <button
              key={key}
              type="button"
              aria-pressed={selected}
              onClick={() => onChange(key)}
              className={`flex min-h-10 items-center justify-center gap-1.5 rounded-xl border px-2 text-[11px] font-semibold transition-colors ${
                selected
                  ? 'border-primary bg-surface-container-high text-on-surface'
                  : 'border-outline-variant bg-surface-container text-on-surface-variant'
              }`}
            >
              <span
                className="h-3.5 w-3.5 shrink-0 rounded-full"
                style={{ backgroundColor: colors.accentVar }}
                aria-hidden="true"
              />
              <span className="truncate">{t(COLOR_LABEL_KEYS[key])}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
