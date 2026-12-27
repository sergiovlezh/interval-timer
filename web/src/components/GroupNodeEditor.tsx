import { useId, useMemo, useState } from 'react';
import { IconPicker } from './BlockFormParts.tsx';
import { BuilderDurationRow } from './BuilderDurationRow.tsx';
import { CompactTagSelector } from './CompactTagSelector.tsx';
import { DurationPickerDialog } from './DurationPickerDialog.tsx';
import {
  AddIcon,
  ArrowBackIcon,
  BlockVisual,
  BookmarkAddIcon,
  CloseIcon,
  DeleteIcon,
  DragIndicatorIcon,
  RemoveIcon,
} from './Icons.tsx';
import { usePointerReorder } from './usePointerReorder.ts';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import {
  formatDurationSeconds,
  formatEstimatedDurationSeconds,
  MAX_DURATION_SECONDS,
} from '../domain/formatters.ts';
import {
  DEFAULT_COMPOUND_ICON,
  DEFAULT_GROUP_ICON,
  type BlockTypeDefinition,
  type GroupChildItem,
  type GroupTypeDefinition,
  type TimeBlock,
  type WorkoutGroup,
} from '../domain/models.ts';
import {
  computeGroupDurationSeconds,
  getEffectiveBlockDurationSeconds,
  hasEstimatedGroupDuration,
  isCompoundGroup,
  isManualBlock,
  resolveBlockType,
  resolveGroupIcon,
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

interface GroupNodeEditorProps {
  group: WorkoutGroup;
  depth: 1 | 2;
  /** Name of the parent group, shown as a subtle subtitle at depth 2. */
  parentLabel?: string;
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
  showTags?: boolean;
  onCreateTag?: (newTag: GroupTypeDefinition) => void;
}

export function GroupNodeEditor({
  group,
  depth,
  parentLabel,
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
  showTags = true,
  onCreateTag,
}: GroupNodeEditorProps) {
  const { t } = useI18n();
  const nameId = useId();
  const [pickingDuration, setPickingDuration] = useState<{
    target: 'START' | 'END' | string;
    title: string;
    initial: number;
  } | null>(null);

  const hideStartEnd = depth === 2 && skipNestedPrepAndCooldown;
  const compound = depth === 1 && isCompoundGroup(group);
  const kindLabel =
    depth === 2
      ? t('item_kind_subgroup')
      : compound
        ? t('item_kind_compound')
        : t('item_kind_group');

  const evalOpts = useMemo(
    () => ({ skipFinalRestOnLastSet, skipNestedPrepAndCooldown, blockTypes }),
    [skipFinalRestOnLastSet, skipNestedPrepAndCooldown, blockTypes],
  );

  const durationSeconds = useMemo(
    () => computeGroupDurationSeconds(group, evalOpts, depth),
    [group, evalOpts, depth],
  );
  const durationEstimated = useMemo(
    () => hasEstimatedGroupDuration(group, evalOpts, depth),
    [group, evalOpts, depth],
  );

  const validationError = validateWorkoutGroup(group, depth);
  const canSave = validationError === null;

  const itemLabel = (child: GroupChildItem | undefined): string => {
    if (!child) return '';
    if (child.kind === 'group') return child.name.trim() || t('group_name_editor_placeholder');
    return (
      child.name.trim() || resolveBlockTypeLabel(resolveBlockType(child.typeId, blockTypes), t)
    );
  };

  const moveItem = (from: number, to: number) => {
    if (from === to || to < 0 || to >= group.items.length) return;
    const nextItems = [...group.items];
    const [moved] = nextItems.splice(from, 1);
    nextItems.splice(to, 0, moved);
    onChange({ ...group, items: nextItems });
  };

  const reorder = usePointerReorder({
    count: group.items.length,
    onReorder: moveItem,
    announce: {
      grabbed: (i) => t('drag_grabbed_announcement', itemLabel(group.items[i])),
      moved: (i) =>
        t('drag_reordered_announcement', itemLabel(group.items[i]), i + 1, group.items.length),
      cancelled: () => t('drag_cancelled_announcement'),
    },
  });

  const updateBlockDuration = (blockId: string, seconds: number) => {
    const clamped = clamp(seconds, 1, MAX_DURATION_SECONDS);
    onChange({
      ...group,
      items: group.items.map((it) =>
        it.kind === 'block' && it.id === blockId ? { ...it, durationSeconds: clamped } : it,
      ),
    });
  };

  const renderStartEnd = (which: 'START' | 'END') => {
    if (hideStartEnd) return null;
    const block = which === 'START' ? group.startBlock : group.endBlock;
    const key = which === 'START' ? 'startBlock' : 'endBlock';
    const title = which === 'START' ? t('preparation_title') : t('cool_down_title');

    if (!block) {
      return (
        <button
          type="button"
          onClick={() =>
            onChange({
              ...group,
              [key]: {
                kind: 'block',
                id: `${group.id}-${which === 'START' ? 'prep' : 'end'}`,
                name: '',
                typeId: which === 'START' ? 'builtin:prep' : 'builtin:cooldown',
                durationSeconds: which === 'START' ? 5 : 30,
                iconName: 'timer',
              },
            })
          }
          className="flex min-h-11 w-full items-center gap-2 rounded-2xl border border-dashed border-outline-variant/70 px-3 text-left text-xs font-medium text-on-surface-variant hover:bg-surface-container"
        >
          <AddIcon
            className={`h-4 w-4 ${which === 'START' ? 'text-phase-prep' : 'text-phase-cooldown'}`}
          />
          <span>{which === 'START' ? t('add_group_prep_cta') : t('add_group_end_cta')}</span>
        </button>
      );
    }

    const accent = getSemanticColorVars(resolveBlockType(block.typeId, blockTypes).colorKey)
      .accentVar;
    const setDuration = (sec: number) =>
      onChange({
        ...group,
        [key]: { ...block, durationSeconds: clamp(sec, 1, MAX_DURATION_SECONDS) },
      });

    return (
      <div className="rounded-2xl bg-surface-container p-3">
        <div className="mb-1 flex items-center justify-between">
          <span className="text-xs font-medium text-on-surface-variant">
            {which === 'START' ? t('group_prep_title') : t('group_end_title')}
          </span>
          <button
            type="button"
            aria-label={t('remove_item_cd', title)}
            onClick={() => onChange({ ...group, [key]: null })}
            className="flex h-8 w-8 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high"
          >
            <CloseIcon className="h-4 w-4" />
          </button>
        </div>
        <BuilderDurationRow
          compact
          dotColorVar={accent}
          valueColorVar={accent}
          title={
            block.name.trim() ||
            resolveBlockTypeLabel(resolveBlockType(block.typeId, blockTypes), t)
          }
          subtitle=""
          valueText={formatDurationSeconds(block.durationSeconds)}
          onDecrease={() => setDuration(block.durationSeconds - 5)}
          onIncrease={() => setDuration(block.durationSeconds + 5)}
          onPick={() =>
            setPickingDuration({ target: which, title, initial: block.durationSeconds })
          }
          decreaseLabel={t('decrease_cd', title)}
          increaseLabel={t('increase_cd', title)}
        />
      </div>
    );
  };

  const dropLine = (
    <div className="pointer-events-none h-0.5 rounded-full bg-primary" aria-hidden="true" />
  );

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
              {group.name.trim() || kindLabel}
            </h1>
            {depth === 2 && parentLabel ? (
              <p className="truncate text-xs text-on-surface-variant">{parentLabel}</p>
            ) : null}
          </div>
        </div>

        <div className="mr-2 flex shrink-0 items-center gap-2">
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

      <div className="pb-safe flex flex-1 flex-col gap-4 px-4 pb-8 pt-1">
        {/* Summary row + brief description */}
        <div className="flex flex-col gap-1.5">
          <div className="flex items-center justify-between gap-2">
            <span className="rounded-full bg-surface-container-high px-2.5 py-0.5 text-[11px] font-semibold text-on-surface-variant">
              {kindLabel}
            </span>
            <span className="font-mono-tnum rounded-full bg-surface-container-high px-2.5 py-0.5 text-xs font-semibold text-primary">
              {formatEstimatedDurationSeconds(durationSeconds, durationEstimated)}
            </span>
          </div>
          <p className="text-xs text-on-surface-variant">
            {depth === 2
              ? t('subgroup_editor_desc')
              : compound
                ? t('compound_editor_desc')
                : t('group_editor_desc')}
          </p>
        </div>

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

        {/* Compact Multi-select Tags (standalone root groups only, hidden at depth 2 or inside routines) */}
        {depth === 1 && showTags && onCreateTag ? (
          <CompactTagSelector
            allTags={groupTypes}
            selectedTagIds={group.tagIds}
            onChangeSelected={(nextTagIds) => onChange({ ...group, tagIds: nextTagIds })}
            onCreateTag={onCreateTag}
          />
        ) : null}

        {/* Collapsible Icon Picker (Group, Compound Group, and Subgroup) */}
        <IconPicker
          value={resolveGroupIcon(group)}
          defaultIconName={compound ? DEFAULT_COMPOUND_ICON : DEFAULT_GROUP_ICON}
          onChange={(next) =>
            onChange({
              ...group,
              iconName: next.iconName,
              ...(next.iconEmoji ? { iconEmoji: next.iconEmoji } : { iconEmoji: undefined }),
            })
          }
        />

        {/* Preparation (above Sets, same order as the Timer tab) */}
        {renderStartEnd('START')}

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

        {/* Items List */}
        <section className="flex flex-col gap-2">
          <h2 className="text-sm font-semibold text-on-surface">
            {t('sequence_header', group.items.length)}
          </h2>

          {group.items.length === 0 ? (
            <div className="rounded-2xl border border-dashed border-error/50 bg-surface-container-low p-4 text-center text-xs text-error">
              {t('group_validation_empty')}
            </div>
          ) : (
            <div className="flex flex-col gap-2">
              {group.items.map((child, idx) => {
                const marker = reorder.dropMarker(idx);
                const handle = (label: string) => (
                  <button
                    type="button"
                    {...reorder.handleProps(idx)}
                    aria-label={`${t('drag_handle_cd')}: ${label}`}
                    className="drag-handle flex h-8 w-6 shrink-0 items-center justify-center rounded text-on-surface-variant hover:text-on-surface focus-visible:outline-2 focus-visible:outline-primary aria-pressed:bg-primary-container aria-pressed:text-on-primary-container"
                  >
                    <DragIndicatorIcon className="h-4 w-4" />
                  </button>
                );

                if (child.kind === 'block') {
                  const bt = resolveBlockType(child.typeId, blockTypes);
                  const colors = getSemanticColorVars(bt.colorKey);
                  const label = resolveBlockTypeLabel(bt, t);
                  const title = child.name.trim() || label;
                  return (
                    <div key={child.id} className="flex flex-col gap-2">
                      {marker === 'before' ? dropLine : null}
                      <div
                        ref={reorder.itemRef(idx)}
                        style={reorder.itemStyle(idx)}
                        className="flex flex-col gap-1.5 rounded-2xl bg-surface-container p-3"
                      >
                        <div className="flex items-center gap-2">
                          {handle(title)}
                          <button
                            type="button"
                            onClick={() => onEditBlock(child)}
                            className="flex min-w-0 flex-1 items-center gap-2 text-left"
                          >
                            {child.iconEmoji || child.iconName !== 'none' ? (
                              <BlockVisual
                                block={child}
                                className="h-4 w-4 shrink-0 text-sm"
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
                              {title}
                            </span>
                            {child.name.trim() ? (
                              <span
                                className="shrink-0 rounded-full px-2 py-0.5 text-[10px] font-semibold"
                                style={{
                                  backgroundColor: colors.containerVar,
                                  color: colors.onContainerVar,
                                }}
                              >
                                {label}
                              </span>
                            ) : null}
                            {child.targetReps && child.targetReps >= 1 ? (
                              <span className="shrink-0 rounded-full bg-surface-container-high px-2 py-0.5 text-[10px] font-semibold text-primary">
                                {t('reps_badge', child.targetReps)}
                              </span>
                            ) : null}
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
                            className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-on-surface-variant hover:text-error"
                          >
                            <DeleteIcon className="h-4 w-4" />
                          </button>
                        </div>

                        {isManualBlock(child) ? (
                          <div className="flex items-center justify-end">
                            <button
                              type="button"
                              onClick={() => onEditBlock(child)}
                              style={{ color: colors.accentVar }}
                              className="font-mono-tnum min-h-9 rounded-full bg-surface-container-high px-3 text-sm font-bold"
                            >
                              {formatEstimatedDurationSeconds(
                                getEffectiveBlockDurationSeconds(child),
                                true,
                              )}
                            </button>
                          </div>
                        ) : (
                          <div className="flex items-center justify-end gap-1.5">
                            <button
                              type="button"
                              aria-label={t('decrease_cd', title)}
                              onClick={() =>
                                updateBlockDuration(child.id, child.durationSeconds - 5)
                              }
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
                              onClick={() =>
                                updateBlockDuration(child.id, child.durationSeconds + 5)
                              }
                              className="flex h-9 w-9 items-center justify-center rounded-full bg-surface-container-high text-on-surface"
                            >
                              <AddIcon className="h-4 w-4" />
                            </button>
                          </div>
                        )}
                      </div>
                      {marker === 'after' ? dropLine : null}
                    </div>
                  );
                }

                // Level-2 subgroup card
                const subDur = computeGroupDurationSeconds(child, evalOpts, 2);
                const subEst = hasEstimatedGroupDuration(child, evalOpts, 2);
                const subErr = validateWorkoutGroup(child, 2);
                const subTitle = child.name.trim() || t('group_name_editor_placeholder');
                const subIcon = resolveGroupIcon(child);
                const subHasVisual = Boolean(subIcon.iconEmoji) || subIcon.iconName !== 'none';
                return (
                  <div key={child.id} className="flex flex-col gap-2">
                    {marker === 'before' ? dropLine : null}
                    <div
                      ref={reorder.itemRef(idx)}
                      style={reorder.itemStyle(idx)}
                      className={`flex items-center gap-2 rounded-2xl bg-surface-container p-3 ${
                        subErr ? 'ring-1 ring-error' : ''
                      }`}
                    >
                      {handle(subTitle)}
                      <button
                        type="button"
                        onClick={() => onDrillIntoSubGroup?.(child.id)}
                        className="flex min-w-0 flex-1 items-center gap-2.5 text-left"
                      >
                        {subHasVisual ? (
                          <BlockVisual
                            block={subIcon}
                            className="h-4 w-4 shrink-0 text-sm text-on-surface-variant"
                          />
                        ) : null}
                        <div className="flex min-w-0 flex-1 flex-col gap-1">
                          <span className="truncate text-sm font-semibold text-on-surface">
                            {subTitle}
                          </span>
                          <span className="text-xs text-on-surface-variant">
                          {subErr
                            ? t(
                                subErr === 'EMPTY_NAME'
                                  ? 'group_validation_name'
                                  : 'group_validation_empty',
                              )
                            : `${t('chip_sets_count', child.sets)} • ${t('groups_zone_meta_items', child.items.length)} • ${formatEstimatedDurationSeconds(subDur, subEst)}`}
                        </span>
                        </div>
                      </button>
                      <button
                        type="button"
                        aria-label={t('remove_item_cd', subTitle)}
                        onClick={() =>
                          onChange({
                            ...group,
                            items: group.items.filter((it) => it.id !== child.id),
                          })
                        }
                        className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-on-surface-variant hover:text-error"
                      >
                        <DeleteIcon className="h-4 w-4" />
                      </button>
                    </div>
                    {marker === 'after' ? dropLine : null}
                  </div>
                );
              })}
            </div>
          )}

          <div aria-live="polite" className="sr-only">
            {reorder.announcement}
          </div>

          {/* Add Block / Add Subgroup (subgroups only for compound groups) */}
          <div
            className={`grid gap-2 pt-1 ${compound && onOpenAddSubGroup ? 'grid-cols-2' : 'grid-cols-1'}`}
          >
            <button
              type="button"
              onClick={onOpenAddBlock}
              className="flex min-h-12 items-center justify-center gap-2 rounded-full bg-primary-container px-4 text-sm font-semibold text-on-primary-container"
            >
              <AddIcon className="h-5 w-5" />
              <span>{t('add_block_cta')}</span>
            </button>
            {compound && onOpenAddSubGroup ? (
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

        {renderStartEnd('END')}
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
