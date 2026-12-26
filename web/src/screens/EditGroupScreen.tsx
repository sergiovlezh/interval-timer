import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { BackInterceptor } from '../App.tsx';
import { BlockEditorModal, QuickAddSheet } from '../components/EditGroupModals.tsx';
import { GroupNodeEditor } from '../components/GroupNodeEditor.tsx';
import {
  AddIcon,
  ArrowBackIcon,
  CheckIcon,
  DeleteIcon,
  ExpandLessIcon,
  ExpandMoreIcon,
  RemoveIcon,
  TimeBlockIcon,
} from '../components/Icons.tsx';
import { useApp } from '../context/AppContext.tsx';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatDurationSeconds } from '../domain/formatters.ts';
import {
  MAX_EXPANDED_STEPS,
  type LibraryItem,
  type Routine,
  type RoutineEntry,
  type RoutineZone,
  type TimeBlock,
  type WorkoutGroup,
} from '../domain/models.ts';
import {
  cloneTreeWithFreshIds,
  computeLibraryItemDurationSeconds,
  computeRoutineDurationSeconds,
  computeRoutineExpandedStepCount,
  resolveBlockType,
  validateRoutine,
  validateWorkoutGroup,
} from '../domain/treeUtils.ts';
import { useI18n } from '../i18n/index.tsx';
import { generateId } from '../services/storage.ts';

interface EditGroupScreenProps {
  routineId: string | null;
  registerBackInterceptor: (handler: BackInterceptor | null) => void;
  onBack: () => void;
}

type DrillPath =
  | { kind: 'ROOT' }
  | { kind: 'L1'; zone: RoutineZone; groupId: string; isNewDraft?: boolean }
  | {
      kind: 'L2';
      zone: RoutineZone;
      l1GroupId: string;
      l2GroupId: string;
      isNewDraft?: boolean;
    };

function zoneKey(zone: RoutineZone): 'startItems' | 'mainItems' | 'endItems' {
  if (zone === 'START') return 'startItems';
  if (zone === 'END') return 'endItems';
  return 'mainItems';
}

export function EditGroupScreen({
  routineId,
  registerBackInterceptor,
  onBack,
}: EditGroupScreenProps) {
  const { t } = useI18n();
  const {
    routines,
    library,
    groupTypes,
    blockTypes,
    settings,
    saveRoutine,
    saveLibraryItem,
  } = useApp();

  const existing = useMemo(
    () => (routineId ? routines.find((r) => r.id === routineId) ?? null : null),
    [routineId, routines],
  );

  const [resolvedId] = useState(() => existing?.id ?? generateId());
  const [name, setName] = useState(() => existing?.name ?? '');
  const [rounds, setRounds] = useState(() => existing?.rounds ?? 1);
  const [startItems, setStartItems] = useState<RoutineEntry[]>(() => existing?.startItems ?? []);
  const [mainItems, setMainItems] = useState<RoutineEntry[]>(() => existing?.mainItems ?? []);
  const [endItems, setEndItems] = useState<RoutineEntry[]>(() => existing?.endItems ?? []);

  const [drillPath, setDrillPath] = useState<DrillPath>({ kind: 'ROOT' });
  const [quickAddZone, setQuickAddZone] = useState<RoutineZone | null>(null);
  const [blockEditor, setBlockEditor] = useState<{
    block: TimeBlock;
    isNew: boolean;
    requireName: boolean;
    target: { mode: 'ZONE'; zone: RoutineZone } | { mode: 'GROUP' };
  } | null>(null);
  const lastBlockDurationRef = useRef(45);
  const [snackbar, setSnackbar] = useState<string | null>(null);

  useEffect(() => {
    if (!snackbar) return;
    const timer = setTimeout(() => setSnackbar(null), 2600);
    return () => clearTimeout(timer);
  }, [snackbar]);

  // Auto-lock rounds at 1 when Main sequence is empty.
  useEffect(() => {
    if (mainItems.length === 0 && rounds !== 1) {
      setRounds(1);
    }
  }, [mainItems.length, rounds]);

  const evalOpts = useMemo(
    () => ({
      skipFinalRestOnLastSet: settings.skipFinalRestOnLastSet,
      skipNestedPrepAndCooldown: settings.skipNestedPrepAndCooldown,
      blockTypes,
    }),
    [settings.skipFinalRestOnLastSet, settings.skipNestedPrepAndCooldown, blockTypes],
  );

  const draftRoutine = useMemo<Routine>(
    () => ({
      id: resolvedId,
      name,
      rounds: mainItems.length === 0 ? 1 : rounds,
      startItems,
      mainItems,
      endItems,
    }),
    [resolvedId, name, rounds, startItems, mainItems, endItems],
  );

  const totalDurationSeconds = useMemo(
    () => computeRoutineDurationSeconds(draftRoutine, evalOpts),
    [draftRoutine, evalOpts],
  );

  const expandedStepCount = useMemo(
    () => computeRoutineExpandedStepCount(draftRoutine, evalOpts),
    [draftRoutine, evalOpts],
  );

  const validationError = useMemo(
    () => validateRoutine(draftRoutine, evalOpts),
    [draftRoutine, evalOpts],
  );

  const getZoneList = useCallback(
    (zone: RoutineZone): RoutineEntry[] => {
      if (zone === 'START') return startItems;
      if (zone === 'END') return endItems;
      return mainItems;
    },
    [startItems, mainItems, endItems],
  );

  const setZoneList = useCallback((zone: RoutineZone, updater: (prev: RoutineEntry[]) => RoutineEntry[]) => {
    if (zone === 'START') setStartItems(updater);
    else if (zone === 'END') setEndItems(updater);
    else setMainItems(updater);
  }, []);

  const findL1Group = useCallback(
    (zone: RoutineZone, id: string): WorkoutGroup | null => {
      const found = getZoneList(zone).find((it) => it.kind === 'group' && it.id === id);
      return found && found.kind === 'group' ? found : null;
    },
    [getZoneList],
  );

  const updateL1Group = useCallback(
    (zone: RoutineZone, nextGroup: WorkoutGroup) => {
      setZoneList(zone, (prev) => prev.map((it) => (it.id === nextGroup.id ? nextGroup : it)));
    },
    [setZoneList],
  );

  const stepBackDrill = useCallback((): boolean => {
    if (drillPath.kind === 'ROOT') return false;
    if (drillPath.kind === 'L2') {
      const l1 = findL1Group(drillPath.zone, drillPath.l1GroupId);
      const l2 = l1?.items.find((c) => c.kind === 'group' && c.id === drillPath.l2GroupId);
      // Discard empty unmodified new draft subgroup on back.
      if (
        drillPath.isNewDraft &&
        l1 &&
        l2 &&
        l2.kind === 'group' &&
        l2.items.length === 0 &&
        l2.name.trim().length === 0
      ) {
        updateL1Group(drillPath.zone, {
          ...l1,
          items: l1.items.filter((c) => c.id !== l2.id),
        });
      }
      setDrillPath({ kind: 'L1', zone: drillPath.zone, groupId: drillPath.l1GroupId });
      return true;
    }
    const l1 = findL1Group(drillPath.zone, drillPath.groupId);
    if (
      drillPath.isNewDraft &&
      l1 &&
      l1.items.length === 0 &&
      l1.name.trim().length === 0
    ) {
      setZoneList(drillPath.zone, (prev) => prev.filter((it) => it.id !== l1.id));
    }
    setDrillPath({ kind: 'ROOT' });
    return true;
  }, [drillPath, findL1Group, updateL1Group, setZoneList]);

  useEffect(() => {
    registerBackInterceptor(() => {
      if (drillPath.kind !== 'ROOT') {
        return stepBackDrill();
      }
      return false;
    });
    return () => registerBackInterceptor(null);
  }, [registerBackInterceptor, drillPath.kind, stepBackDrill]);

  const handleSaveRoutine = () => {
    if (validationError !== null) return;
    saveRoutine({
      ...draftRoutine,
      name: draftRoutine.name.trim(),
    });
    onBack();
  };

  const handleSaveGroupToLibrary = (group: WorkoutGroup) => {
    const cloned = cloneTreeWithFreshIds(group, generateId);
    saveLibraryItem({ ...cloned, pinnedToQuickAccess: false });
    setSnackbar(t('saved_to_library_snackbar', group.name.trim()));
  };

  const handlePickLibraryItem = (item: LibraryItem) => {
    if (!quickAddZone) return;
    const cloned = cloneTreeWithFreshIds(item, generateId);
    setZoneList(quickAddZone, (prev) => [...prev, cloned]);
    setQuickAddZone(null);
  };

  const handleChooseTemplate = (template: 'EXERCISE' | 'COMPOUND' | 'BLOCK') => {
    const zone = quickAddZone;
    setQuickAddZone(null);
    if (!zone) return;

    if (template === 'BLOCK') {
      setBlockEditor({
        block: {
          kind: 'block',
          id: generateId(),
          name: '',
          typeId: 'builtin:transition',
          durationSeconds: 90,
          iconName: 'timer',
        },
        isNew: true,
        requireName: true,
        target: { mode: 'ZONE', zone },
      });
      return;
    }

    const pickType = (preferredId: string) =>
      groupTypes.some((gt) => gt.id === preferredId) ? preferredId : null;

    if (template === 'EXERCISE') {
      const newGroup: WorkoutGroup = {
        kind: 'group',
        id: generateId(),
        name: '',
        groupTypeId: pickType('gt-exercise'),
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
      };
      setZoneList(zone, (prev) => [...prev, newGroup]);
      setDrillPath({ kind: 'L1', zone, groupId: newGroup.id, isNewDraft: true });
      return;
    }

    // Compound group preselects matching seeded type if still present.
    const preferredType =
      zone === 'START' ? 'gt-warmup' : zone === 'END' ? 'gt-stretch' : 'gt-superset';
    const newCompound: WorkoutGroup = {
      kind: 'group',
      id: generateId(),
      name: '',
      groupTypeId: pickType(preferredType),
      sets: 1,
      startBlock: null,
      items: [],
      endBlock: null,
      pinnedToQuickAccess: false,
    };
    setZoneList(zone, (prev) => [...prev, newCompound]);
    setDrillPath({ kind: 'L1', zone, groupId: newCompound.id, isNewDraft: true });
  };

  // --- Render Drill-Down Level 1 or Level 2 ---
  if (drillPath.kind === 'L1') {
    const l1 = findL1Group(drillPath.zone, drillPath.groupId);
    if (l1) {
      return (
        <>
          <GroupNodeEditor
            group={l1}
            depth={1}
            breadcrumbs={[
              {
                label: name.trim() || t('new_group_title'),
                onClick: () => stepBackDrill(),
              },
            ]}
            groupTypes={groupTypes}
            blockTypes={blockTypes}
            skipFinalRestOnLastSet={settings.skipFinalRestOnLastSet}
            skipNestedPrepAndCooldown={settings.skipNestedPrepAndCooldown}
            onChange={(next) => updateL1Group(drillPath.zone, next)}
            onBack={stepBackDrill}
            onSaveToLibrary={handleSaveGroupToLibrary}
            onOpenAddBlock={() =>
              setBlockEditor({
                block: {
                  kind: 'block',
                  id: generateId(),
                  name: '',
                  typeId: 'builtin:work',
                  durationSeconds: lastBlockDurationRef.current,
                  iconName: 'timer',
                },
                isNew: true,
                requireName: false,
                target: { mode: 'GROUP' },
              })
            }
            onEditBlock={(block) =>
              setBlockEditor({
                block,
                isNew: false,
                requireName: false,
                target: { mode: 'GROUP' },
              })
            }
            onOpenAddSubGroup={() => {
              const sub: WorkoutGroup = {
                kind: 'group',
                id: generateId(),
                name: '',
                groupTypeId: l1.groupTypeId,
                sets: 1,
                startBlock: null,
                items: [],
                endBlock: null,
                pinnedToQuickAccess: false,
              };
              updateL1Group(drillPath.zone, { ...l1, items: [...l1.items, sub] });
              setDrillPath({
                kind: 'L2',
                zone: drillPath.zone,
                l1GroupId: l1.id,
                l2GroupId: sub.id,
                isNewDraft: true,
              });
            }}
            onDrillIntoSubGroup={(subGroupId) =>
              setDrillPath({
                kind: 'L2',
                zone: drillPath.zone,
                l1GroupId: l1.id,
                l2GroupId: subGroupId,
              })
            }
          />

          <BlockEditorModal
            open={blockEditor !== null && blockEditor.target.mode === 'GROUP'}
            initialBlock={blockEditor?.block ?? null}
            isNew={blockEditor?.isNew ?? true}
            requireName={false}
            blockTypes={blockTypes}
            onDismiss={() => setBlockEditor(null)}
            onSave={(saved) => {
              lastBlockDurationRef.current = saved.durationSeconds;
              updateL1Group(drillPath.zone, {
                ...l1,
                items: blockEditor?.isNew
                  ? [...l1.items, saved]
                  : l1.items.map((it) => (it.id === saved.id ? saved : it)),
              });
              setBlockEditor(null);
            }}
          />

          {snackbar ? (
            <div
              role="status"
              aria-live="polite"
              className="fixed bottom-6 left-1/2 z-30 -translate-x-1/2 rounded-full bg-inverse-surface px-5 py-2.5 text-sm font-medium text-inverse-on-surface"
            >
              {snackbar}
            </div>
          ) : null}
        </>
      );
    }
  }

  if (drillPath.kind === 'L2') {
    const l1 = findL1Group(drillPath.zone, drillPath.l1GroupId);
    const l2 = l1?.items.find((c): c is WorkoutGroup => c.kind === 'group' && c.id === drillPath.l2GroupId);
    if (l1 && l2) {
      const updateL2 = (nextL2: WorkoutGroup) => {
        updateL1Group(drillPath.zone, {
          ...l1,
          items: l1.items.map((c) => (c.id === nextL2.id ? nextL2 : c)),
        });
      };

      return (
        <>
          <GroupNodeEditor
            group={l2}
            depth={2}
            breadcrumbs={[
              {
                label: name.trim() || t('new_group_title'),
                onClick: () => setDrillPath({ kind: 'ROOT' }),
              },
              {
                label: l1.name.trim() || t('group_name_editor_placeholder'),
                onClick: () => stepBackDrill(),
              },
            ]}
            groupTypes={groupTypes}
            blockTypes={blockTypes}
            skipFinalRestOnLastSet={settings.skipFinalRestOnLastSet}
            skipNestedPrepAndCooldown={settings.skipNestedPrepAndCooldown}
            onChange={updateL2}
            onBack={stepBackDrill}
            onSaveToLibrary={handleSaveGroupToLibrary}
            onOpenAddBlock={() =>
              setBlockEditor({
                block: {
                  kind: 'block',
                  id: generateId(),
                  name: '',
                  typeId: 'builtin:work',
                  durationSeconds: lastBlockDurationRef.current,
                  iconName: 'timer',
                },
                isNew: true,
                requireName: false,
                target: { mode: 'GROUP' },
              })
            }
            onEditBlock={(block) =>
              setBlockEditor({
                block,
                isNew: false,
                requireName: false,
                target: { mode: 'GROUP' },
              })
            }
          />

          <BlockEditorModal
            open={blockEditor !== null && blockEditor.target.mode === 'GROUP'}
            initialBlock={blockEditor?.block ?? null}
            isNew={blockEditor?.isNew ?? true}
            requireName={false}
            blockTypes={blockTypes}
            onDismiss={() => setBlockEditor(null)}
            onSave={(saved) => {
              lastBlockDurationRef.current = saved.durationSeconds;
              updateL2({
                ...l2,
                items: blockEditor?.isNew
                  ? [...l2.items, saved]
                  : l2.items.map((it) => (it.id === saved.id ? saved : it)),
              });
              setBlockEditor(null);
            }}
          />

          {snackbar ? (
            <div
              role="status"
              aria-live="polite"
              className="fixed bottom-6 left-1/2 z-30 -translate-x-1/2 rounded-full bg-inverse-surface px-5 py-2.5 text-sm font-medium text-inverse-on-surface"
            >
              {snackbar}
            </div>
          ) : null}
        </>
      );
    }
  }

  // --- Render Level 0: 3-Zone Routine Editor ---
  const moveEntry = (zone: RoutineZone, from: number, to: number) => {
    setZoneList(zone, (prev) => {
      if (from === to || to < 0 || to >= prev.length) return prev;
      const next = [...prev];
      const [moved] = next.splice(from, 1);
      next.splice(to, 0, moved);
      return next;
    });
  };

  const renderZoneSection = (zone: RoutineZone, title: string) => {
    const list = draftRoutine[zoneKey(zone)];
    const zoneDuration = list.reduce(
      (sum, it) => sum + computeLibraryItemDurationSeconds(it, evalOpts),
      0,
    );

    if (list.length === 0 && (zone === 'START' || zone === 'END')) {
      return (
        <button
          key={zone}
          type="button"
          onClick={() => setQuickAddZone(zone)}
          className="flex min-h-12 w-full items-center gap-2 rounded-2xl border border-dashed border-outline-variant/80 px-4 text-left text-xs font-medium text-on-surface-variant transition-colors hover:bg-surface-container"
        >
          <AddIcon className="h-4 w-4 text-primary" />
          <span>{zone === 'START' ? t('add_zone_start_cta') : t('add_zone_end_cta')}</span>
        </button>
      );
    }

    return (
      <section key={zone} className="flex flex-col gap-2">
        <div className="flex items-center justify-between gap-2">
          <h2 className="text-xs font-semibold tracking-wider text-on-surface-variant uppercase">
            {title}
          </h2>
          {list.length > 0 ? (
            <span className="font-mono-tnum rounded-full bg-surface-container-high px-2.5 py-0.5 text-xs font-semibold text-primary">
              {formatDurationSeconds(zoneDuration * (zone === 'MAIN' ? draftRoutine.rounds : 1))}
            </span>
          ) : null}
        </div>

        {list.length === 0 ? (
          <div className="rounded-2xl border border-dashed border-outline-variant p-5 text-center text-sm text-on-surface-variant">
            {t('sequence_empty_hint')}
          </div>
        ) : (
          <div className="flex flex-col gap-2">
            {list.map((entry, idx) => {
              const entryDur = computeLibraryItemDurationSeconds(entry, evalOpts);
              const entryErr =
                entry.kind === 'group' ? validateWorkoutGroup(entry, 1) : null;
              const colorKey =
                entry.kind === 'block'
                  ? resolveBlockType(entry.typeId, blockTypes).colorKey
                  : entry.items[0]?.kind === 'block'
                    ? resolveBlockType(entry.items[0].typeId, blockTypes).colorKey
                    : 'MINT_TEAL';
              const colors = getSemanticColorVars(colorKey);
              const displayName =
                entry.name.trim() ||
                (entry.kind === 'block' && entry.defaultNameKey
                  ? t(entry.defaultNameKey)
                  : t('group_name_editor_placeholder'));

              return (
                <div
                  key={entry.id}
                  className={`flex items-center gap-2 rounded-2xl bg-surface-container p-3 ${
                    entryErr ? 'ring-1 ring-error' : ''
                  }`}
                >
                  <button
                    type="button"
                    onClick={() => {
                      if (entry.kind === 'block') {
                        setBlockEditor({
                          block: entry,
                          isNew: false,
                          requireName: true,
                          target: { mode: 'ZONE', zone },
                        });
                      } else {
                        setDrillPath({ kind: 'L1', zone, groupId: entry.id });
                      }
                    }}
                    className="flex min-w-0 flex-1 flex-col gap-1 text-left"
                  >
                    <div className="flex items-center gap-2">
                      {entry.kind === 'block' ? (
                        <TimeBlockIcon
                          iconKey={entry.iconName}
                          className="h-4 w-4 shrink-0"
                          style={{ color: colors.accentVar }}
                        />
                      ) : (
                        <span
                          className="h-2.5 w-2.5 shrink-0 rounded-full"
                          style={{ backgroundColor: colors.accentVar }}
                          aria-hidden="true"
                        />
                      )}
                      <span className="truncate text-sm font-semibold text-on-surface">
                        {displayName}
                      </span>
                    </div>
                    <span className={`text-xs ${entryErr ? 'text-error' : 'text-on-surface-variant'}`}>
                      {entryErr
                        ? t(
                            entryErr === 'EMPTY_NAME'
                              ? 'group_validation_name'
                              : 'group_validation_empty',
                          )
                        : entry.kind === 'block'
                          ? formatDurationSeconds(entry.durationSeconds)
                          : `${t('chip_sets_count', entry.sets)} • ${t('groups_zone_meta_items', entry.items.length)} • ${formatDurationSeconds(entryDur)}`}
                    </span>
                  </button>

                  <div className="flex shrink-0 flex-col">
                    <button
                      type="button"
                      aria-label={t('move_up_cd')}
                      disabled={idx === 0}
                      onClick={() => moveEntry(zone, idx, idx - 1)}
                      className="flex h-7 w-7 items-center justify-center rounded-full text-on-surface-variant disabled:opacity-25"
                    >
                      <ExpandLessIcon className="h-4 w-4" />
                    </button>
                    <button
                      type="button"
                      aria-label={t('move_down_cd')}
                      disabled={idx === list.length - 1}
                      onClick={() => moveEntry(zone, idx, idx + 1)}
                      className="flex h-7 w-7 items-center justify-center rounded-full text-on-surface-variant disabled:opacity-25"
                    >
                      <ExpandMoreIcon className="h-4 w-4" />
                    </button>
                  </div>

                  <button
                    type="button"
                    aria-label={t('remove_item_cd', displayName)}
                    onClick={() =>
                      setZoneList(zone, (prev) => prev.filter((it) => it.id !== entry.id))
                    }
                    className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-on-surface-variant hover:bg-error/10 hover:text-error"
                  >
                    <DeleteIcon className="h-4 w-4" />
                  </button>
                </div>
              );
            })}
          </div>
        )}

        <button
          type="button"
          onClick={() => setQuickAddZone(zone)}
          className="flex min-h-11 w-full items-center justify-center gap-1.5 rounded-full bg-surface-container-high px-4 text-xs font-semibold text-on-surface hover:bg-surface-container-highest"
        >
          <AddIcon className="h-4 w-4" />
          <span>{t('add_item_cta')}</span>
        </button>
      </section>
    );
  };

  return (
    <div className="flex flex-1 flex-col">
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center justify-between gap-2 bg-background px-2">
        <div className="flex min-w-0 items-center gap-1">
          <button
            type="button"
            aria-label={t('action_back')}
            onClick={onBack}
            className="flex h-12 w-12 items-center justify-center rounded-full text-on-surface hover:bg-surface-container"
          >
            <ArrowBackIcon className="h-6 w-6" />
          </button>
          <h1 className="truncate text-xl font-normal text-on-surface">
            {existing ? t('edit_group_title') : t('new_group_title')}
          </h1>
        </div>

        <div className="mr-2 flex shrink-0 items-center gap-2">
          <span className="font-mono-tnum rounded-full bg-surface-container-high px-2.5 py-1 text-xs font-semibold text-primary">
            {formatDurationSeconds(totalDurationSeconds)}
          </span>
          <button
            type="button"
            disabled={validationError !== null}
            onClick={handleSaveRoutine}
            className="flex min-h-10 items-center gap-1.5 rounded-full bg-primary-container px-4 text-sm font-semibold text-on-primary-container disabled:opacity-40"
          >
            <CheckIcon className="h-4 w-4" />
            <span>{t('action_save')}</span>
          </button>
        </div>
      </header>

      <div className="pb-safe flex flex-1 flex-col gap-4 px-4 pb-8 pt-2">
        {expandedStepCount > MAX_EXPANDED_STEPS ? (
          <div
            role="alert"
            className="rounded-2xl border border-error/40 bg-error-container px-4 py-2.5 text-xs font-medium text-on-error-container"
          >
            {t('routine_max_steps_error', MAX_EXPANDED_STEPS)}
          </div>
        ) : null}

        {/* Name Input */}
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-on-surface-variant">
            {t('group_name_label')}
          </span>
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder={t('group_name_placeholder')}
            className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
          />
        </label>

        {/* Rounds Card */}
        <div className="flex items-center justify-between rounded-3xl bg-surface-container p-4">
          <div className="min-w-0 pr-2">
            <p className="text-base font-semibold text-on-surface">{t('rounds_title')}</p>
            <p className="text-xs text-on-surface-variant">
              {mainItems.length === 0 ? t('rounds_disabled_hint') : t('rounds_subtitle')}
            </p>
          </div>
          <div className="flex shrink-0 items-center gap-2">
            <button
              type="button"
              aria-label={t('decrease_cd', t('rounds_title'))}
              disabled={mainItems.length === 0 || rounds <= 1}
              onClick={() => setRounds((r) => Math.max(1, r - 1))}
              className="flex h-11 w-11 items-center justify-center rounded-full bg-surface-container-high text-on-surface disabled:opacity-35"
            >
              <RemoveIcon className="h-5 w-5" />
            </button>
            <span className="font-mono-tnum min-w-10 text-center text-2xl font-bold text-on-surface">
              {mainItems.length === 0 ? 1 : rounds}
            </span>
            <button
              type="button"
              aria-label={t('increase_cd', t('rounds_title'))}
              disabled={mainItems.length === 0 || rounds >= 99}
              onClick={() => setRounds((r) => Math.min(99, r + 1))}
              className="flex h-11 w-11 items-center justify-center rounded-full bg-surface-container-high text-on-surface disabled:opacity-35"
            >
              <AddIcon className="h-5 w-5" />
            </button>
          </div>
        </div>

        {/* 3 Zones */}
        {renderZoneSection('START', t('zone_start_title'))}
        {renderZoneSection(
          'MAIN',
          draftRoutine.rounds > 1
            ? t('zone_main_title', draftRoutine.rounds)
            : t('zone_main_title_single'),
        )}
        {renderZoneSection('END', t('zone_end_title'))}
      </div>

      <QuickAddSheet
        open={quickAddZone !== null}
        library={library}
        groupTypes={groupTypes}
        initialFilter={
          quickAddZone === 'START'
            ? 'gt-warmup'
            : quickAddZone === 'END'
              ? 'gt-stretch'
              : 'ALL'
        }
        onDismiss={() => setQuickAddZone(null)}
        onPickLibraryItem={handlePickLibraryItem}
        onChooseTemplate={handleChooseTemplate}
      />

      <BlockEditorModal
        open={blockEditor !== null && blockEditor.target.mode === 'ZONE'}
        initialBlock={blockEditor?.block ?? null}
        isNew={blockEditor?.isNew ?? true}
        requireName={true}
        blockTypes={blockTypes}
        onDismiss={() => setBlockEditor(null)}
        onSave={(saved) => {
          if (blockEditor?.target.mode === 'ZONE') {
            const z = blockEditor.target.zone;
            setZoneList(z, (prev) =>
              blockEditor.isNew ? [...prev, saved] : prev.map((it) => (it.id === saved.id ? saved : it)),
            );
          }
          setBlockEditor(null);
        }}
      />
    </div>
  );
}
