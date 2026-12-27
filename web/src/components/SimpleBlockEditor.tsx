import { useId, useState } from 'react';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { MAX_DURATION_SECONDS } from '../domain/formatters.ts';
import {
  ESTIMATED_SECONDS_PER_REP,
  type BlockTypeDefinition,
  type GroupTypeDefinition,
  type TimeBlock,
} from '../domain/models.ts';
import { supportsRepsBlockType } from '../domain/treeUtils.ts';
import { useI18n } from '../i18n/index.tsx';
import { DurationCard, IconPicker, RepsConfigSection, type IconValue } from './BlockFormParts.tsx';
import { CompactTagSelector } from './CompactTagSelector.tsx';
import { DurationPickerDialog } from './DurationPickerDialog.tsx';
import { resolveBlockTypeLabel } from './GroupNodeEditor.tsx';
import { ArrowBackIcon } from './Icons.tsx';

const clamp = (v: number, min: number, max: number) => Math.min(max, Math.max(min, v));

interface SimpleBlockEditorProps {
  initialBlock: TimeBlock;
  isNew: boolean;
  blockTypes: readonly BlockTypeDefinition[];
  groupTypes: readonly GroupTypeDefinition[];
  onCreateTag: (newTag: GroupTypeDefinition) => void;
  onBack: () => void;
  onSave: (block: TimeBlock) => void;
}

/** Full-page editor for a standalone Simple Time Block (Saved tab). */
export function SimpleBlockEditor({
  initialBlock,
  isNew,
  blockTypes,
  groupTypes,
  onCreateTag,
  onBack,
  onSave,
}: SimpleBlockEditorProps) {
  const { t } = useI18n();
  const nameId = useId();
  const [name, setName] = useState(
    initialBlock.name || (initialBlock.defaultNameKey ? t(initialBlock.defaultNameKey) : ''),
  );
  const [tagIds, setTagIds] = useState<string[]>(() => initialBlock.tagIds ?? []);
  const [typeId, setTypeId] = useState(initialBlock.typeId);
  const [seconds, setSeconds] = useState(initialBlock.durationSeconds);
  const [targetReps, setTargetReps] = useState<number | undefined>(initialBlock.targetReps);
  const [manualAdvance, setManualAdvance] = useState(Boolean(initialBlock.manualAdvance));
  const [icon, setIcon] = useState<IconValue>({
    iconName: initialBlock.iconName,
    iconEmoji: initialBlock.iconEmoji,
  });
  const [picking, setPicking] = useState(false);

  const activeType = blockTypes.find((bt) => bt.id === typeId) ?? blockTypes[0];
  const accent = getSemanticColorVars(activeType?.colorKey ?? 'SLATE').accentVar;
  const repsAllowed = supportsRepsBlockType(typeId);
  const isManual = repsAllowed && manualAdvance;
  const canSave =
    name.trim().length > 0 &&
    (isManual ? Boolean(targetReps && targetReps >= 1) : seconds >= 1);

  const save = () => {
    if (!canSave) return;
    onSave({
      kind: 'block',
      id: initialBlock.id,
      name: name.trim(),
      ...(tagIds.length > 0 ? { tagIds } : {}),
      typeId,
      durationSeconds: Math.max(1, seconds),
      iconName: icon.iconName,
      ...(icon.iconEmoji ? { iconEmoji: icon.iconEmoji } : {}),
      ...(repsAllowed && targetReps && targetReps >= 1 ? { targetReps } : {}),
      ...(isManual && targetReps && targetReps >= 1 ? { manualAdvance: true } : {}),
      ...(initialBlock.lastUsedAt !== undefined ? { lastUsedAt: initialBlock.lastUsedAt } : {}),
    });
  };

  return (
    <div className="flex flex-1 flex-col">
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
          <h1 className="truncate text-lg font-medium text-on-surface">
            {isNew ? t('add_time_block_title') : t('edit_time_block_title')}
          </h1>
        </div>
        <button
          type="button"
          disabled={!canSave}
          onClick={save}
          className="mr-2 min-h-10 rounded-full bg-primary-container px-4 text-sm font-semibold text-on-primary-container disabled:opacity-40"
        >
          {t('action_save')}
        </button>
      </header>

      <div className="pb-safe flex flex-1 flex-col gap-4 px-4 pb-8 pt-1">
        <div className="flex flex-col gap-1.5">
          <span className="w-fit rounded-full bg-surface-container-high px-2.5 py-0.5 text-[11px] font-semibold text-on-surface-variant">
            {t('item_kind_block')}
          </span>
          <p className="text-xs text-on-surface-variant">{t('simple_block_editor_desc')}</p>
        </div>

        <label htmlFor={nameId} className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-on-surface-variant">{t('block_name_label')}</span>
          <input
            id={nameId}
            type="text"
            autoFocus={isNew}
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder={t('block_name_placeholder')}
            className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
          />
        </label>

        <CompactTagSelector
          allTags={groupTypes}
          selectedTagIds={tagIds}
          onChangeSelected={setTagIds}
          onCreateTag={onCreateTag}
        />

        <div className="flex flex-col gap-2">
          <span className="text-xs font-medium text-on-surface-variant">{t('block_type_label')}</span>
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

        <IconPicker value={icon} onChange={setIcon} />

        {repsAllowed ? (
          <RepsConfigSection
            targetReps={targetReps}
            manualAdvance={manualAdvance}
            onChangeReps={setTargetReps}
            onChangeManual={setManualAdvance}
          />
        ) : null}

        <DurationCard
          colorVar={accent}
          seconds={seconds}
          disabled={isManual}
          estimatedSeconds={isManual && targetReps ? targetReps * ESTIMATED_SECONDS_PER_REP : undefined}
          onDecrease={() => setSeconds((v) => clamp(v - 5, 1, MAX_DURATION_SECONDS))}
          onIncrease={() => setSeconds((v) => clamp(v + 5, 1, MAX_DURATION_SECONDS))}
          onPick={() => setPicking(true)}
        />
      </div>

      <DurationPickerDialog
        open={picking}
        title={t('duration_label')}
        initialSeconds={seconds}
        minSeconds={1}
        onDismiss={() => setPicking(false)}
        onConfirm={(sec) => {
          setSeconds(clamp(sec, 1, MAX_DURATION_SECONDS));
          setPicking(false);
        }}
      />
    </div>
  );
}
