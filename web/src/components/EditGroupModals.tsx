import { useEffect, useId, useMemo, useState } from 'react';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatDurationSeconds, MAX_DURATION_SECONDS } from '../domain/formatters.ts';
import {
  VALID_BLOCK_ICONS,
  type BlockTypeDefinition,
  type GroupTypeDefinition,
  type LibraryItem,
  type TimeBlock,
  type TimeBlockIconKey,
} from '../domain/models.ts';
import { useI18n } from '../i18n/index.tsx';
import { BuilderDurationRow } from './BuilderDurationRow.tsx';
import { DurationPickerDialog } from './DurationPickerDialog.tsx';
import { resolveBlockTypeLabel, resolveGroupTypeLabel } from './GroupNodeEditor.tsx';
import { FitnessCenterIcon, QueueIcon, TimeBlockIcon, TimerIcon } from './Icons.tsx';
import { ModalDialog } from './ModalDialog.tsx';

const clamp = (v: number, min: number, max: number) => Math.min(max, Math.max(min, v));

interface QuickAddSheetProps {
  open: boolean;
  library: readonly LibraryItem[];
  groupTypes: readonly GroupTypeDefinition[];
  initialFilter?: string; // 'ALL' | 'BLOCKS' | groupTypeId
  onDismiss: () => void;
  onPickLibraryItem: (item: LibraryItem) => void;
  onChooseTemplate: (template: 'EXERCISE' | 'COMPOUND' | 'BLOCK') => void;
}

export function QuickAddSheet({
  open,
  library,
  groupTypes,
  initialFilter = 'ALL',
  onDismiss,
  onPickLibraryItem,
  onChooseTemplate,
}: QuickAddSheetProps) {
  const { t } = useI18n();
  const titleId = useId();
  const [filter, setFilter] = useState(initialFilter);

  useEffect(() => {
    if (open) {
      const validFilter =
        initialFilter === 'ALL' ||
        initialFilter === 'BLOCKS' ||
        groupTypes.some((gt) => gt.id === initialFilter)
          ? initialFilter
          : 'ALL';
      setFilter(validFilter);
    }
  }, [open, initialFilter, groupTypes]);

  const filteredLibrary = useMemo(() => {
    if (filter === 'ALL') return library;
    if (filter === 'BLOCKS') return library.filter((it) => it.kind === 'block');
    return library.filter((it) => it.kind === 'group' && it.groupTypeId === filter);
  }, [library, filter]);

  return (
    <ModalDialog
      open={open}
      onClose={onDismiss}
      ariaLabelledBy={titleId}
      className="max-h-[88dvh] overflow-y-auto"
    >
      <div className="flex flex-col gap-4 p-5">
        <h1 id={titleId} className="text-xl font-semibold text-on-surface">
          {t('quick_add_title')}
        </h1>

        {library.length > 0 ? (
          <div className="flex flex-col gap-2">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('quick_add_library_section')}
            </span>
            <div className="no-scrollbar flex gap-1.5 overflow-x-auto pb-1">
              <button
                type="button"
                aria-pressed={filter === 'ALL'}
                onClick={() => setFilter('ALL')}
                className={`min-h-8 shrink-0 rounded-full border px-3 text-xs font-medium ${
                  filter === 'ALL'
                    ? 'border-transparent bg-primary-container text-on-primary-container'
                    : 'border-outline-variant bg-surface-container text-on-surface'
                }`}
              >
                {t('library_filter_all')}
              </button>
              <button
                type="button"
                aria-pressed={filter === 'BLOCKS'}
                onClick={() => setFilter('BLOCKS')}
                className={`min-h-8 shrink-0 rounded-full border px-3 text-xs font-medium ${
                  filter === 'BLOCKS'
                    ? 'border-transparent bg-primary-container text-on-primary-container'
                    : 'border-outline-variant bg-surface-container text-on-surface'
                }`}
              >
                {t('library_filter_blocks')}
              </button>
              {groupTypes.map((gt) => (
                <button
                  key={gt.id}
                  type="button"
                  aria-pressed={filter === gt.id}
                  onClick={() => setFilter(gt.id)}
                  className={`min-h-8 shrink-0 rounded-full border px-3 text-xs font-medium ${
                    filter === gt.id
                      ? 'border-transparent bg-primary-container text-on-primary-container'
                      : 'border-outline-variant bg-surface-container text-on-surface'
                  }`}
                >
                  {resolveGroupTypeLabel(gt, t)}
                </button>
              ))}
            </div>

            {filteredLibrary.length > 0 ? (
              <div className="flex flex-wrap gap-2">
                {filteredLibrary.map((item) => {
                  const label =
                    item.name.trim() ||
                    (item.kind === 'block' && item.defaultNameKey
                      ? t(item.defaultNameKey)
                      : '');
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => onPickLibraryItem(item)}
                      className="min-h-9 rounded-full border border-outline-variant bg-surface-container px-3.5 text-xs font-medium text-on-surface hover:bg-surface-container-highest"
                    >
                      {label}
                    </button>
                  );
                })}
              </div>
            ) : null}
          </div>
        ) : null}

        <div className="flex flex-col gap-2">
          <span className="text-xs font-medium text-on-surface-variant">
            {t('quick_add_templates_section')}
          </span>

          <button
            type="button"
            onClick={() => onChooseTemplate('EXERCISE')}
            className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5 text-left hover:bg-surface-container-highest"
          >
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-phase-work-container text-phase-on-work-container">
              <FitnessCenterIcon className="h-5 w-5" />
            </span>
            <div>
              <p className="text-sm font-semibold text-on-surface">
                {t('template_exercise_title')}
              </p>
              <p className="text-xs text-on-surface-variant">{t('template_exercise_desc')}</p>
            </div>
          </button>

          <button
            type="button"
            onClick={() => onChooseTemplate('COMPOUND')}
            className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5 text-left hover:bg-surface-container-highest"
          >
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-phase-prep-container text-phase-on-prep-container">
              <QueueIcon className="h-5 w-5" />
            </span>
            <div>
              <p className="text-sm font-semibold text-on-surface">
                {t('template_compound_title')}
              </p>
              <p className="text-xs text-on-surface-variant">{t('template_compound_desc')}</p>
            </div>
          </button>

          <button
            type="button"
            onClick={() => onChooseTemplate('BLOCK')}
            className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5 text-left hover:bg-surface-container-highest"
          >
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-phase-block-container text-phase-on-block-container">
              <TimerIcon className="h-5 w-5" />
            </span>
            <div>
              <p className="text-sm font-semibold text-on-surface">{t('template_block_title')}</p>
              <p className="text-xs text-on-surface-variant">{t('template_block_desc')}</p>
            </div>
          </button>
        </div>

        <div className="flex justify-end">
          <button
            type="button"
            onClick={onDismiss}
            className="min-h-11 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
          >
            {t('action_cancel')}
          </button>
        </div>
      </div>
    </ModalDialog>
  );
}

interface BlockEditorModalProps {
  open: boolean;
  initialBlock: TimeBlock | null;
  isNew: boolean;
  requireName: boolean;
  blockTypes: readonly BlockTypeDefinition[];
  onDismiss: () => void;
  onSave: (block: TimeBlock) => void;
}

export function BlockEditorModal({
  open,
  initialBlock,
  isNew,
  requireName,
  blockTypes,
  onDismiss,
  onSave,
}: BlockEditorModalProps) {
  const { t } = useI18n();
  const titleId = useId();
  const nameId = useId();

  const [name, setName] = useState('');
  const [typeId, setTypeId] = useState('builtin:work');
  const [durationSeconds, setDurationSeconds] = useState(45);
  const [iconKey, setIconKey] = useState<TimeBlockIconKey>('timer');
  const [showPicker, setShowPicker] = useState(false);

  useEffect(() => {
    if (open && initialBlock) {
      setName(
        initialBlock.name ||
          (initialBlock.defaultNameKey ? t(initialBlock.defaultNameKey) : ''),
      );
      setTypeId(initialBlock.typeId);
      setDurationSeconds(initialBlock.durationSeconds);
      setIconKey(initialBlock.iconName);
      setShowPicker(false);
    }
  }, [open, initialBlock, t]);

  const activeType = blockTypes.find((bt) => bt.id === typeId) ?? blockTypes[0];
  const activeColors = getSemanticColorVars(activeType?.colorKey ?? 'SLATE');
  const canSave = durationSeconds >= 1 && (!requireName || name.trim().length > 0);

  return (
    <>
      <ModalDialog
        open={open && initialBlock !== null}
        onClose={onDismiss}
        ariaLabelledBy={titleId}
        className="max-h-[90dvh] overflow-y-auto"
      >
        <div className="flex flex-col gap-4 p-5">
          <div>
            <h1 id={titleId} className="text-xl font-semibold text-on-surface">
              {isNew ? t('add_time_block_title') : t('edit_time_block_title')}
            </h1>
            <p className="text-xs text-on-surface-variant">{t('time_block_subtitle')}</p>
          </div>

          <label htmlFor={nameId} className="flex flex-col gap-1.5">
            <span className="text-xs font-medium text-on-surface-variant">
              {requireName ? t('block_name_label') : t('block_name_optional_label')}
            </span>
            <input
              id={nameId}
              type="text"
              autoFocus
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={
                requireName ? t('block_name_placeholder') : t('block_name_optional_placeholder')
              }
              className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
            />
          </label>

          {/* Block Type Selector */}
          <div className="flex flex-col gap-2">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('block_type_label')}
            </span>
            <div className="flex flex-wrap gap-1.5">
              {blockTypes.map((bt) => {
                const selected = bt.id === typeId;
                const colors = getSemanticColorVars(bt.colorKey);
                return (
                  <button
                    key={bt.id}
                    type="button"
                    aria-pressed={selected}
                    onClick={() => setTypeId(bt.id)}
                    className={`flex min-h-9 items-center gap-1.5 rounded-full border px-3 text-xs font-semibold ${
                      selected
                        ? 'border-transparent'
                        : 'border-outline-variant bg-surface-container text-on-surface'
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
                    <span>{resolveBlockTypeLabel(bt, t)}</span>
                  </button>
                );
              })}
            </div>
          </div>

          {requireName ? (
            <div className="flex flex-col gap-2">
              <span className="text-xs font-medium text-on-surface-variant">{t('icon_label')}</span>
              <div className="flex items-center justify-between gap-2">
                {VALID_BLOCK_ICONS.map((key) => {
                  const active = iconKey === key;
                  return (
                    <button
                      key={key}
                      type="button"
                      aria-label={key}
                      aria-pressed={active}
                      onClick={() => setIconKey(key)}
                      className={`flex h-11 w-11 items-center justify-center rounded-full transition-colors ${
                        active
                          ? 'bg-primary-container text-on-primary-container'
                          : 'bg-surface-container text-on-surface hover:bg-surface-container-highest'
                      }`}
                    >
                      <TimeBlockIcon iconKey={key} className="h-5 w-5" />
                    </button>
                  );
                })}
              </div>
            </div>
          ) : null}

          <div className="flex flex-col rounded-2xl bg-surface-container p-3.5">
            <BuilderDurationRow
              dotColorVar={activeColors.accentVar}
              valueColorVar={activeColors.accentVar}
              title={t('duration_label')}
              subtitle={t('single_block_subtitle')}
              valueText={formatDurationSeconds(durationSeconds)}
              onDecrease={() => setDurationSeconds((v) => clamp(v - 5, 1, MAX_DURATION_SECONDS))}
              onIncrease={() => setDurationSeconds((v) => clamp(v + 5, 1, MAX_DURATION_SECONDS))}
              onPick={() => setShowPicker(true)}
              decreaseLabel={t('decrease_cd', t('duration_label'))}
              increaseLabel={t('increase_cd', t('duration_label'))}
            />
          </div>

          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              onClick={onDismiss}
              className="min-h-12 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
            <button
              type="button"
              disabled={!canSave || !initialBlock}
              onClick={() => {
                if (!initialBlock || !canSave) return;
                onSave({
                  kind: 'block',
                  id: initialBlock.id,
                  name: name.trim(),
                  typeId,
                  durationSeconds,
                  iconName: iconKey,
                });
              }}
              className="min-h-12 rounded-full bg-primary-container px-6 text-sm font-semibold text-on-primary-container disabled:opacity-40"
            >
              {t('action_save')}
            </button>
          </div>
        </div>
      </ModalDialog>

      <DurationPickerDialog
        open={showPicker}
        title={t('duration_label')}
        initialSeconds={durationSeconds}
        minSeconds={1}
        onDismiss={() => setShowPicker(false)}
        onConfirm={(sec) => {
          setDurationSeconds(clamp(sec, 1, MAX_DURATION_SECONDS));
          setShowPicker(false);
        }}
      />
    </>
  );
}
