import { useEffect, useId, useState } from 'react';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { MAX_DURATION_SECONDS } from '../domain/formatters.ts';
import {
  ESTIMATED_SECONDS_PER_REP,
  type BlockTypeDefinition,
  type TimeBlock,
} from '../domain/models.ts';
import { supportsRepsBlockType } from '../domain/treeUtils.ts';
import { useI18n } from '../i18n/index.tsx';
import { DurationCard, IconPicker, RepsConfigSection, type IconValue } from './BlockFormParts.tsx';
import { DurationPickerDialog } from './DurationPickerDialog.tsx';
import { resolveBlockTypeLabel } from './GroupNodeEditor.tsx';
import { FitnessCenterIcon, LibraryIcon, QueueIcon, TimerIcon } from './Icons.tsx';
import { ModalDialog } from './ModalDialog.tsx';

const clamp = (v: number, min: number, max: number) => Math.min(max, Math.max(min, v));

interface QuickAddSheetProps {
  open: boolean;
  onDismiss: () => void;
  onChooseTemplate: (template: 'EXERCISE' | 'COMPOUND' | 'BLOCK') => void;
  onOpenPickFromSaved: () => void;
}

export function QuickAddSheet({
  open,
  onDismiss,
  onChooseTemplate,
  onOpenPickFromSaved,
}: QuickAddSheetProps) {
  const { t } = useI18n();
  const titleId = useId();

  const options = [
    {
      id: 'BLOCK' as const,
      title: t('template_block_title'),
      desc: t('template_block_desc'),
      icon: <TimerIcon className="h-5 w-5" />,
      onClick: () => onChooseTemplate('BLOCK'),
    },
    {
      id: 'EXERCISE' as const,
      title: t('template_exercise_title'),
      desc: t('template_exercise_desc'),
      icon: <FitnessCenterIcon className="h-5 w-5" />,
      onClick: () => onChooseTemplate('EXERCISE'),
    },
    {
      id: 'COMPOUND' as const,
      title: t('template_compound_title'),
      desc: t('template_compound_desc'),
      icon: <QueueIcon className="h-5 w-5" />,
      onClick: () => onChooseTemplate('COMPOUND'),
    },
    {
      id: 'SAVED' as const,
      title: t('template_from_saved_title'),
      desc: t('template_from_saved_desc'),
      icon: <LibraryIcon className="h-5 w-5" />,
      onClick: onOpenPickFromSaved,
    },
  ];

  return (
    <ModalDialog
      open={open}
      onClose={onDismiss}
      ariaLabelledBy={titleId}
      className="max-h-[88dvh] overflow-y-auto"
    >
      <div className="flex flex-col gap-3 p-5">
        <h1 id={titleId} className="text-xl font-semibold text-on-surface">
          {t('quick_add_title')}
        </h1>

        {options.map((opt) => (
          <button
            key={opt.id}
            type="button"
            onClick={opt.onClick}
            className="flex items-center gap-3 rounded-2xl bg-surface-container p-3.5 text-left hover:bg-surface-container-highest"
          >
            <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-primary-container text-on-primary-container">
              {opt.icon}
            </span>
            <div className="min-w-0">
              <p className="text-sm font-semibold text-on-surface">{opt.title}</p>
              <p className="text-xs text-on-surface-variant">{opt.desc}</p>
            </div>
          </button>
        ))}

        <div className="flex justify-end pt-1">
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
  const [targetReps, setTargetReps] = useState<number | undefined>(undefined);
  const [manualAdvance, setManualAdvance] = useState(false);
  const [icon, setIcon] = useState<IconValue>({ iconName: 'timer' });
  const [showPicker, setShowPicker] = useState(false);

  useEffect(() => {
    if (open && initialBlock) {
      setName(
        initialBlock.name ||
          (initialBlock.defaultNameKey ? t(initialBlock.defaultNameKey) : ''),
      );
      setTypeId(initialBlock.typeId);
      setDurationSeconds(initialBlock.durationSeconds);
      setTargetReps(initialBlock.targetReps);
      setManualAdvance(Boolean(initialBlock.manualAdvance));
      setIcon({ iconName: initialBlock.iconName, iconEmoji: initialBlock.iconEmoji });
      setShowPicker(false);
    }
  }, [open, initialBlock, t]);

  const activeType = blockTypes.find((bt) => bt.id === typeId) ?? blockTypes[0];
  const activeColors = getSemanticColorVars(activeType?.colorKey ?? 'SLATE');
  const repsAllowed = supportsRepsBlockType(typeId);
  const isManual = repsAllowed && manualAdvance;
  const canSave =
    (isManual ? Boolean(targetReps && targetReps >= 1) : durationSeconds >= 1) &&
    (!requireName || name.trim().length > 0);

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
            <p className="text-xs text-on-surface-variant">{t('simple_block_editor_desc')}</p>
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

          {requireName ? <IconPicker value={icon} onChange={setIcon} /> : null}

          {repsAllowed ? (
            <RepsConfigSection
              compact
              targetReps={targetReps}
              manualAdvance={manualAdvance}
              onChangeReps={setTargetReps}
              onChangeManual={setManualAdvance}
            />
          ) : null}

          <DurationCard
            colorVar={activeColors.accentVar}
            seconds={durationSeconds}
            disabled={isManual}
            estimatedSeconds={
              isManual && targetReps ? targetReps * ESTIMATED_SECONDS_PER_REP : undefined
            }
            onDecrease={() => setDurationSeconds((v) => clamp(v - 5, 1, MAX_DURATION_SECONDS))}
            onIncrease={() => setDurationSeconds((v) => clamp(v + 5, 1, MAX_DURATION_SECONDS))}
            onPick={() => setShowPicker(true)}
          />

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
                  durationSeconds: Math.max(1, durationSeconds),
                  iconName: icon.iconName,
                  ...(icon.iconEmoji ? { iconEmoji: icon.iconEmoji } : {}),
                  ...(repsAllowed && targetReps && targetReps >= 1 ? { targetReps } : {}),
                  ...(isManual && targetReps && targetReps >= 1 ? { manualAdvance: true } : {}),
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
