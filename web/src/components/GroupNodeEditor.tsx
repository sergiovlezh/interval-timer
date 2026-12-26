import { useId, useMemo, useState } from 'react';
import { BuilderDurationRow } from './BuilderDurationRow.tsx';
import { DurationPickerDialog } from './DurationPickerDialog.tsx';
import {
  AddIcon,
  ArrowBackIcon,
  BookmarkAddIcon,
  CloseIcon,
  DeleteIcon,
  DragIndicatorIcon,
  ExpandLessIcon,
  ExpandMoreIcon,
  RemoveIcon,
} from './Icons.tsx';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatDurationSeconds, MAX_DURATION_SECONDS } from '../domain/formatters.ts';
import type {
  BlockTypeDefinition,
  GroupTypeDefinition,
  TimeBlock,
  WorkoutGroup,
} from '../domain/models.ts';
import {
  computeGroupDurationSeconds,
  resolveBlockType,
  validateWorkoutGroup,
} from '../domain/treeUtils.ts';
import { useI18n } from '../i18n/index.tsx';

export function resolveBlockTypeLabel(
  bt: BlockTypeDefinition,
  t: ReturnType<typeof useI18n>['t'],
): string {
  if (!bt.isBuiltIn) return bt.name;
  switch (bt.id) {
    case 'builtin:work':
      return t('phase_work');
    case 'builtin:rest':
      return t('phase_rest');
    case 'builtin:prep':
      return t('phase_preparation');
    case 'builtin:cooldown':
      return t('phase_cool_down');
    case 'builtin:transition':
    default:
      return t('phase_transition');
  }
}

export function resolveGroupTypeLabel(
  gt: GroupTypeDefinition,
  t: ReturnType<typeof useI18n>['t'],
): string {
  if (gt.defaultNameKey) return t(gt.defaultNameKey);
  return gt.name;
}

const clamp = (v: number, min: number, max: number) => Math.min(max, Math.max(min, v));

export interface BreadcrumbSegment {
  label: string;
  onClick: () => void;
}

interface GroupNodeEditorProps {
  group: WorkoutGroup;
  depth: 1 | 2;
  breadcrumbs: BreadcrumbSegment[];
  groupTypes: readonly GroupTypeDefinition[];
  blockTypes: readonly BlockTypeDefinition[];
  skipFinalRestOnLastSet: boolean;
  skipNestedPrepAndCooldown: boolean;
  onChange: (next: WorkoutGroup) => void;
  onBack: () => void;
  onSave?: () => void;
  onSaveToLibrary?: (group: WorkoutGroup) => void;
  onOpenAddBlock: () => void;
  onEditBlock: (block: TimeBlock) => void;
  onOpenAddSubGroup?: () => void;
  onDrillIntoSubGroup?: (subGroupId: string) => void;
}

export function GroupNodeEditor({
  group,
  depth,
  breadcrumbs,
  groupTypes,
  blockTypes,
  skipFinalRestOnLastSet,
  skipNestedPrepAndCooldown,
  onChange,
  onBack,
  onSave,
  onSaveToLibrary,
  onOpenAddBlock,
  onEditBlock,
  onOpenAddSubGroup,
  onDrillIntoSubGroup,
}: GroupNodeEditorProps) {
  const { t } = useI18n();
  const nameId = useId();
  const [pickingDuration, setPickingDuration] = useState<{
    target: 'START' | 'END' | string;
    title: string;
    initial: number;
  } | null>(null);

  const hideStartEnd = depth === 2 && skipNestedPrepAndCooldown;

  const evalOpts = useMemo(
    () => ({ skipFinalRestOnLastSet, skipNestedPrepAndCooldown, blockTypes }),
    [skipFinalRestOnLastSet, skipNestedPrepAndCooldown, blockTypes],
  );

  const durationSeconds = useMemo(
    () => computeGroupDurationSeconds(group, evalOpts, depth),
    [group, evalOpts, depth],
  );

  const validationError = validateWorkoutGroup(group, depth);
  const canSave = validationError === null;

  const moveItem = (from: number, to: number) => {
    if (from === to || to < 0 || to >= group.items.length) return;
    const nextItems = [...group.items];
    const [moved] = nextItems.splice(from, 1);
    nextItems.splice(to, 0, moved);
    onChange({ ...group, items: nextItems });
  };

  const updateBlockDuration = (blockId: string, seconds: number) => {
    const clamped = clamp(seconds, 1, MAX_DURATION_SECONDS);
    onChange({
      ...group,
      items: group.items.map((it) =>
        it.kind === 'block' && it.id === blockId ? { ...it, durationSeconds: clamped } : it,
      ),
    });
  };

  const handleSelectGroupType = (gt: GroupTypeDefinition | null) => {
    const nextName =
      group.name.trim().length === 0 && gt ? resolveGroupTypeLabel(gt, t) : group.name;
    onChange({ ...group, groupTypeId: gt ? gt.id : null, name: nextName });
  };

  return (
    <div className="flex flex-1 flex-col">
      {/* Top Bar */}
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center justify-between gap-2 bg-background px-2">
        <div className="flex min-w-0 items-center gap-1">
          <button
            type="button"
            aria-label={t('action_back')}
            onClick={onBack}
            className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full text-on-surface hover:bg-surface-container"
          >
            <ArrowBackIcon className="h-6 w-6" />
          </button>
          <div className="min-w-0">
            <h1 className="truncate text-lg font-medium text-on-surface">
              {group.name.trim() || t('group_name_editor_placeholder')}
            </h1>
          </div>
        </div>

        <div className="mr-2 flex shrink-0 items-center gap-2">
          <span className="font-mono-tnum rounded-full bg-surface-container-high px-2.5 py-1 text-xs font-semibold text-primary">
            {formatDurationSeconds(durationSeconds)}
          </span>
          {onSave ? (
            <button
              type="button"
              disabled={!canSave}
              onClick={onSave}
              className="min-h-10 rounded-full bg-primary-container px-4 text-sm font-semibold text-on-primary-container disabled:opacity-40"
            >
              {t('action_save')}
            </button>
          ) : null}
        </div>
      </header>

      {/* Breadcrumbs */}
      {breadcrumbs.length > 0 ? (
        <nav
          aria-label={t('breadcrumb_nav_label')}
          className="no-scrollbar flex items-center gap-1 overflow-x-auto px-4 pb-2 text-xs text-on-surface-variant"
        >
          {breadcrumbs.map((crumb, idx) => (
            <span key={idx} className="flex shrink-0 items-center gap-1">
              <button
                type="button"
                onClick={crumb.onClick}
                className="rounded px-1 py-0.5 font-medium text-primary hover:bg-primary/10"
              >
                {crumb.label}
              </button>
              <span aria-hidden="true">›</span>
            </span>
          ))}
          <span className="truncate font-semibold text-on-surface">
            {group.name.trim() || t('group_name_editor_placeholder')}
          </span>
        </nav>
      ) : null}

      <div className="pb-safe flex flex-1 flex-col gap-4 px-4 pb-8 pt-1">
        {/* Group Type Chips */}
        {groupTypes.length > 0 ? (
          <div className="flex flex-col gap-1.5">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('group_type_label')}
            </span>
            <div className="no-scrollbar flex gap-2 overflow-x-auto pb-1">
              <button
                type="button"
                aria-pressed={group.groupTypeId === null}
                onClick={() => handleSelectGroupType(null)}
                className={`min-h-9 shrink-0 rounded-full border px-3 text-xs font-medium ${
                  group.groupTypeId === null
                    ? 'border-transparent bg-primary-container text-on-primary-container'
                    : 'border-outline-variant bg-surface-container text-on-surface'
                }`}
              >
                {t('group_type_none')}
              </button>
              {groupTypes.map((gt) => {
                const selected = group.groupTypeId === gt.id;
                const colors = getSemanticColorVars(gt.colorKey);
                return (
                  <button
                    key={gt.id}
                    type="button"
                    aria-pressed={selected}
                    onClick={() => handleSelectGroupType(gt)}
                    className={`flex min-h-9 shrink-0 items-center gap-1.5 rounded-full border px-3 text-xs font-medium ${
                      selected
                        ? 'border-transparent bg-primary-container text-on-primary-container'
                        : 'border-outline-variant bg-surface-container text-on-surface'
                    }`}
                  >
                    <span
                      className="h-2 w-2 rounded-full"
                      style={{ backgroundColor: selected ? 'currentColor' : colors.accentVar }}
                      aria-hidden="true"
                    />
                    <span>{resolveGroupTypeLabel(gt, t)}</span>
                  </button>
                );
              })}
            </div>
          </div>
        ) : null}

        {/* Name + Optional Save to Library */}
        <div className="flex items-end gap-2">
          <label htmlFor={nameId} className="flex min-w-0 flex-1 flex-col gap-1.5">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('group_name_editor_label')}
            </span>
            <input
              id={nameId}
              type="text"
              value={group.name}
              onChange={(e) => onChange({ ...group, name: e.target.value })}
              placeholder={t('group_name_editor_placeholder')}
              className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
            />
          </label>
          {onSaveToLibrary ? (
            <button
              type="button"
              disabled={!canSave}
              onClick={() => onSaveToLibrary(group)}
              className="flex min-h-12 shrink-0 items-center gap-1.5 rounded-xl bg-surface-container-high px-3 text-xs font-semibold text-primary hover:bg-surface-container-highest disabled:opacity-40"
              aria-label={t('save_to_library_cta')}
            >
              <BookmarkAddIcon className="h-4 w-4" />
              <span className="hidden sm:inline">{t('save_to_library_cta')}</span>
            </button>
          ) : null}
        </div>

        {/* Sets Stepper */}
        <div className="flex items-center justify-between rounded-3xl bg-surface-container p-4">
          <div>
            <p className="text-base font-semibold text-on-surface">{t('sets_title')}</p>
            <p className="text-xs text-on-surface-variant">{t('sets_subtitle')}</p>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              aria-label={t('decrease_cd', t('sets_title'))}
              disabled={group.sets <= 1}
              onClick={() => onChange({ ...group, sets: Math.max(1, group.sets - 1) })}
              className="flex h-11 w-11 items-center justify-center rounded-full bg-surface-container-high text-on-surface disabled:opacity-35"
            >
              <RemoveIcon className="h-5 w-5" />
            </button>
            <span className="font-mono-tnum min-w-10 text-center text-2xl font-bold text-on-surface">
              {group.sets}
            </span>
            <button
              type="button"
              aria-label={t('increase_cd', t('sets_title'))}
              disabled={group.sets >= 99}
              onClick={() => onChange({ ...group, sets: Math.min(99, group.sets + 1) })}
              className="flex h-11 w-11 items-center justify-center rounded-full bg-surface-container-high text-on-surface disabled:opacity-35"
            >
              <AddIcon className="h-5 w-5" />
            </button>
          </div>
        </div>

        {/* Top: Optional Preparation (hidden at Level 2 when skipNestedPrepAndCooldown is true) */}
        {!hideStartEnd ? (
          group.startBlock ? (
            <div className="rounded-2xl bg-surface-container p-3">
              <div className="mb-1 flex items-center justify-between">
                <span className="text-xs font-medium text-on-surface-variant">
                  {t('group_prep_title')}
                </span>
                <button
                  type="button"
                  aria-label={t('remove_item_cd', t('preparation_title'))}
                  onClick={() => onChange({ ...group, startBlock: null })}
                  className="flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high"
                >
                  <CloseIcon className="h-4 w-4" />
                </button>
              </div>
              <BuilderDurationRow
                compact
                dotColorVar={
                  getSemanticColorVars(resolveBlockType(group.startBlock.typeId, blockTypes).colorKey)
                    .accentVar
                }
                valueColorVar={
                  getSemanticColorVars(resolveBlockType(group.startBlock.typeId, blockTypes).colorKey)
                    .accentVar
                }
                title={
                  group.startBlock.name.trim() ||
                  resolveBlockTypeLabel(resolveBlockType(group.startBlock.typeId, blockTypes), t)
                }
                subtitle=""
                valueText={formatDurationSeconds(group.startBlock.durationSeconds)}
                onDecrease={() =>
                  onChange({
                    ...group,
                    startBlock: {
                      ...group.startBlock!,
                      durationSeconds: clamp(
                        group.startBlock!.durationSeconds - 5,
                        1,
                        MAX_DURATION_SECONDS,
                      ),
                    },
                  })
                }
                onIncrease={() =>
                  onChange({
                    ...group,
                    startBlock: {
                      ...group.startBlock!,
                      durationSeconds: clamp(
                        group.startBlock!.durationSeconds + 5,
                        1,
                        MAX_DURATION_SECONDS,
                      ),
                    },
                  })
                }
                onPick={() =>
                  setPickingDuration({
                    target: 'START',
                    title: t('preparation_title'),
                    initial: group.startBlock!.durationSeconds,
                  })
                }
                decreaseLabel={t('decrease_cd', t('preparation_title'))}
                increaseLabel={t('increase_cd', t('preparation_title'))}
              />
            </div>
          ) : (
            <button
              type="button"
              onClick={() =>
                onChange({
                  ...group,
                  startBlock: {
                    kind: 'block',
                    id: `${group.id}-prep`,
                    name: '',
                    typeId: 'builtin:prep',
                    durationSeconds: 5,
                    iconName: 'timer',
                  },
                })
              }
              className="flex min-h-11 w-full items-center gap-2 rounded-2xl border border-dashed border-outline-variant/70 px-3 text-left text-xs font-medium text-on-surface-variant hover:bg-surface-container"
            >
              <AddIcon className="h-4 w-4 text-phase-prep" />
              <span>{t('add_group_prep_cta')}</span>
            </button>
          )
        ) : null}

        {/* Items List */}
        <section className="flex flex-col gap-2">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold text-on-surface">
              {t('sequence_header', group.items.length)}
            </h2>
          </div>

          {group.items.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-error/50 bg-surface-container-low p-4 text-center text-xs text-error">
              {t('group_validation_empty')}
            </div>
          ) : (
            <div className="flex flex-col gap-2">
              {group.items.map((child, idx) => {
                if (child.kind === 'block') {
                  const bt = resolveBlockType(child.typeId, blockTypes);
                  const colors = getSemanticColorVars(bt.colorKey);
                  const label = resolveBlockTypeLabel(bt, t);
                  const title = child.name.trim() || label;
                  return (
                    <div
                      key={child.id}
                      className="flex flex-col gap-1.5 rounded-2xl bg-surface-container p-3"
                    >
                      <div className="flex items-center gap-2">
                        <span className="text-on-surface-variant">
                          <DragIndicatorIcon className="h-4 w-4" />
                        </span>
                        <button
                          type="button"
                          onClick={() => onEditBlock(child)}
                          className="flex min-w-0 flex-1 items-center gap-2 text-left"
                        >
                          <span
                            className="h-2.5 w-2.5 shrink-0 rounded-full"
                            style={{ backgroundColor: colors.accentVar }}
                            aria-hidden="true"
                          />
                          <span className="truncate text-sm font-semibold text-on-surface">
                            {title}
                          </span>
                          {child.name.trim() ? (
                            <span
                              className="shrink-0 rounded-full px-2 py-0.5 text-[10px] font-semibold uppercase"
                              style={{
                                backgroundColor: colors.containerVar,
                                color: colors.onContainerVar,
                              }}
                            >
                              {label}
                            </span>
                          ) : null}
                        </button>
                        <div className="flex shrink-0 items-center">
                          <button
                            type="button"
                            aria-label={t('move_up_cd')}
                            disabled={idx === 0}
                            onClick={() => moveItem(idx, idx - 1)}
                            className="flex h-7 w-7 items-center justify-center rounded-full text-on-surface-variant disabled:opacity-25"
                          >
                            <ExpandLessIcon className="h-4 w-4" />
                          </button>
                          <button
                            type="button"
                            aria-label={t('move_down_cd')}
                            disabled={idx === group.items.length - 1}
                            onClick={() => moveItem(idx, idx + 1)}
                            className="flex h-7 w-7 items-center justify-center rounded-full text-on-surface-variant disabled:opacity-25"
                          >
                            <ExpandMoreIcon className="h-4 w-4" />
                          </button>
                          <button
                            type="button"
                            aria-label={t('remove_item_cd', title)}
                            onClick={() =>
                              onChange({
                                ...group,
                                items: group.items.filter((it) => it.id !== child.id),
                              })
                            }
                            className="flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:text-error"
                          >
                            <DeleteIcon className="h-4 w-4" />
                          </button>
                        </div>
                      </div>

                      <div className="flex items-center justify-end gap-1.5">
                        <button
                          type="button"
                          aria-label={t('decrease_cd', title)}
                          onClick={() => updateBlockDuration(child.id, child.durationSeconds - 5)}
                          className="flex h-9 w-9 items-center justify-center rounded-full bg-surface-container-high text-on-surface"
                        >
                          <RemoveIcon className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            setPickingDuration({
                              target: child.id,
                              title,
                              initial: child.durationSeconds,
                            })
                          }
                          style={{ color: colors.accentVar }}
                          className="font-mono-tnum min-h-9 min-w-[70px] rounded-full bg-surface-container-high px-2.5 text-sm font-bold"
                        >
                          {formatDurationSeconds(child.durationSeconds)}
                        </button>
                        <button
                          type="button"
                          aria-label={t('increase_cd', title)}
                          onClick={() => updateBlockDuration(child.id, child.durationSeconds + 5)}
                          className="flex h-9 w-9 items-center justify-center rounded-full bg-surface-container-high text-on-surface"
                        >
                          <AddIcon className="h-4 w-4" />
                        </button>
                      </div>
                    </div>
                  );
                }

                // Level-2 subgroup card
                const subDur = computeGroupDurationSeconds(child, evalOpts, 2);
                const subErr = validateWorkoutGroup(child, 2);
                return (
                  <div
                    key={child.id}
                    className={`flex items-center gap-2 rounded-2xl bg-surface-container p-3 ${
                      subErr ? 'ring-1 ring-error' : ''
                    }`}
                  >
                    <button
                      type="button"
                      onClick={() => onDrillIntoSubGroup?.(child.id)}
                      className="flex min-w-0 flex-1 flex-col gap-1 text-left"
                    >
                      <span className="truncate text-sm font-semibold text-on-surface">
                        {child.name.trim() || t('group_name_editor_placeholder')}
                      </span>
                      <span className="text-xs text-on-surface-variant">
                        {subErr
                          ? t(
                              subErr === 'EMPTY_NAME'
                                ? 'group_validation_name'
                                : 'group_validation_empty',
                            )
                          : `${t('chip_sets_count', child.sets)} • ${t('groups_zone_meta_items', child.items.length)} • ${formatDurationSeconds(subDur)}`}
                      </span>
                    </button>
                    <div className="flex shrink-0 items-center">
                      <button
                        type="button"
                        aria-label={t('move_up_cd')}
                        disabled={idx === 0}
                        onClick={() => moveItem(idx, idx - 1)}
                        className="flex h-7 w-7 items-center justify-center rounded-full text-on-surface-variant disabled:opacity-25"
                      >
                        <ExpandLessIcon className="h-4 w-4" />
                      </button>
                      <button
                        type="button"
                        aria-label={t('move_down_cd')}
                        disabled={idx === group.items.length - 1}
                        onClick={() => moveItem(idx, idx + 1)}
                        className="flex h-7 w-7 items-center justify-center rounded-full text-on-surface-variant disabled:opacity-25"
                      >
                        <ExpandMoreIcon className="h-4 w-4" />
                      </button>
                      <button
                        type="button"
                        aria-label={t('remove_item_cd', child.name)}
                        onClick={() =>
                          onChange({
                            ...group,
                            items: group.items.filter((it) => it.id !== child.id),
                          })
                        }
                        className="flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:text-error"
                      >
                        <DeleteIcon className="h-4 w-4" />
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )}

          {/* Add Block / Add Subgroup Buttons */}
          <div className={`grid gap-2 pt-1 ${depth === 1 && onOpenAddSubGroup ? 'grid-cols-2' : 'grid-cols-1'}`}>
            <button
              type="button"
              onClick={onOpenAddBlock}
              className="flex min-h-12 items-center justify-center gap-2 rounded-full bg-primary-container px-4 text-sm font-semibold text-on-primary-container"
            >
              <AddIcon className="h-5 w-5" />
              <span>{t('add_block_cta')}</span>
            </button>
            {depth === 1 && onOpenAddSubGroup ? (
              <button
                type="button"
                onClick={onOpenAddSubGroup}
                className="flex min-h-12 items-center justify-center gap-2 rounded-full bg-surface-container-high px-4 text-sm font-semibold text-on-surface hover:bg-surface-container-highest"
              >
                <AddIcon className="h-5 w-5" />
                <span>{t('add_subgroup_cta')}</span>
              </button>
            ) : null}
          </div>
        </section>

        {/* Bottom: Optional Cool Down / Transition (hidden at Level 2 when skipNestedPrepAndCooldown is true) */}
        {!hideStartEnd ? (
          group.endBlock ? (
            <div className="rounded-2xl bg-surface-container p-3">
              <div className="mb-1 flex items-center justify-between">
                <span className="text-xs font-medium text-on-surface-variant">
                  {t('group_end_title')}
                </span>
                <button
                  type="button"
                  aria-label={t('remove_item_cd', t('cool_down_title'))}
                  onClick={() => onChange({ ...group, endBlock: null })}
                  className="flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high"
                >
                  <CloseIcon className="h-4 w-4" />
                </button>
              </div>
              <BuilderDurationRow
                compact
                dotColorVar={
                  getSemanticColorVars(resolveBlockType(group.endBlock.typeId, blockTypes).colorKey)
                    .accentVar
                }
                valueColorVar={
                  getSemanticColorVars(resolveBlockType(group.endBlock.typeId, blockTypes).colorKey)
                    .accentVar
                }
                title={
                  group.endBlock.name.trim() ||
                  resolveBlockTypeLabel(resolveBlockType(group.endBlock.typeId, blockTypes), t)
                }
                subtitle=""
                valueText={formatDurationSeconds(group.endBlock.durationSeconds)}
                onDecrease={() =>
                  onChange({
                    ...group,
                    endBlock: {
                      ...group.endBlock!,
                      durationSeconds: clamp(
                        group.endBlock!.durationSeconds - 5,
                        1,
                        MAX_DURATION_SECONDS,
                      ),
                    },
                  })
                }
                onIncrease={() =>
                  onChange({
                    ...group,
                    endBlock: {
                      ...group.endBlock!,
                      durationSeconds: clamp(
                        group.endBlock!.durationSeconds + 5,
                        1,
                        MAX_DURATION_SECONDS,
                      ),
                    },
                  })
                }
                onPick={() =>
                  setPickingDuration({
                    target: 'END',
                    title: t('cool_down_title'),
                    initial: group.endBlock!.durationSeconds,
                  })
                }
                decreaseLabel={t('decrease_cd', t('cool_down_title'))}
                increaseLabel={t('increase_cd', t('cool_down_title'))}
              />
            </div>
          ) : (
            <button
              type="button"
              onClick={() =>
                onChange({
                  ...group,
                  endBlock: {
                    kind: 'block',
                    id: `${group.id}-end`,
                    name: '',
                    typeId: 'builtin:cooldown',
                    durationSeconds: 30,
                    iconName: 'timer',
                  },
                })
              }
              className="flex min-h-11 w-full items-center gap-2 rounded-2xl border border-dashed border-outline-variant/70 px-3 text-left text-xs font-medium text-on-surface-variant hover:bg-surface-container"
            >
              <AddIcon className="h-4 w-4 text-phase-cooldown" />
              <span>{t('add_group_end_cta')}</span>
            </button>
          )
        ) : null}
      </div>

      {pickingDuration ? (
        <DurationPickerDialog
          open={true}
          title={pickingDuration.title}
          initialSeconds={pickingDuration.initial}
          minSeconds={1}
          onDismiss={() => setPickingDuration(null)}
          onConfirm={(sec) => {
            if (pickingDuration.target === 'START' && group.startBlock) {
              onChange({
                ...group,
                startBlock: { ...group.startBlock, durationSeconds: clamp(sec, 1, MAX_DURATION_SECONDS) },
              });
            } else if (pickingDuration.target === 'END' && group.endBlock) {
              onChange({
                ...group,
                endBlock: { ...group.endBlock, durationSeconds: clamp(sec, 1, MAX_DURATION_SECONDS) },
              });
            } else {
              updateBlockDuration(pickingDuration.target, sec);
            }
            setPickingDuration(null);
          }}
        />
      ) : null}
    </div>
  );
}
