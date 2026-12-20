import { useEffect, useId, useMemo, useState } from 'react';
import { formatDurationSeconds, MAX_DURATION_SECONDS } from '../domain/formatters.ts';
import {
  VALID_BLOCK_ICONS,
  type ExerciseTimer,
  type TimeBlock,
  type TimeBlockIconKey,
} from '../domain/models.ts';
import { expandTimer } from '../domain/workoutExpander.ts';
import { useI18n } from '../i18n/index.tsx';
import { BuilderDurationRow } from '../screens/TimersScreen.tsx';
import { DurationPickerDialog } from './DurationPickerDialog.tsx';
import { AddIcon, RemoveIcon, TimeBlockIcon } from './Icons.tsx';
import { ModalDialog } from './ModalDialog.tsx';

const clamp = (v: number, min: number, max: number) => Math.min(max, Math.max(min, v));

interface EditExerciseModalProps {
  open: boolean;
  initialExercise: ExerciseTimer | null;
  isNew: boolean;
  savedTimers: ExerciseTimer[];
  skipFinalRestOnLastSet: boolean;
  onDismiss: () => void;
  onSave: (exercise: ExerciseTimer) => void;
}

export function EditExerciseModal({
  open,
  initialExercise,
  isNew,
  savedTimers,
  skipFinalRestOnLastSet,
  onDismiss,
  onSave,
}: EditExerciseModalProps) {
  const { t } = useI18n();
  const titleId = useId();
  const nameId = useId();

  const [name, setName] = useState('');
  const [sets, setSets] = useState(3);
  const [prepSeconds, setPrepSeconds] = useState(0);
  const [workSeconds, setWorkSeconds] = useState(60);
  const [restSeconds, setRestSeconds] = useState(60);
  const [coolDownSeconds, setCoolDownSeconds] = useState(0);
  const [editingField, setEditingField] = useState<'PREP' | 'WORK' | 'REST' | 'COOL_DOWN' | null>(
    null,
  );

  useEffect(() => {
    if (open && initialExercise) {
      setName(initialExercise.name);
      setSets(initialExercise.sets);
      setPrepSeconds(initialExercise.prepSeconds);
      setWorkSeconds(initialExercise.workSeconds);
      setRestSeconds(initialExercise.restSeconds);
      setCoolDownSeconds(initialExercise.coolDownSeconds);
      setEditingField(null);
    }
  }, [open, initialExercise]);

  const previewDuration = useMemo(
    () =>
      expandTimer(
        {
          kind: 'exercise',
          id: initialExercise?.id ?? 'preview',
          name: name.trim(),
          sets,
          workSeconds,
          restSeconds,
          prepSeconds,
          coolDownSeconds,
          pinnedToQuickAccess: false,
        },
        skipFinalRestOnLastSet,
      ).totalDurationSeconds,
    [initialExercise, name, sets, workSeconds, restSeconds, prepSeconds, coolDownSeconds, skipFinalRestOnLastSet],
  );

  const canSave = name.trim().length > 0;

  const pickerConfig = useMemo(() => {
    switch (editingField) {
      case 'PREP':
        return { title: t('preparation_title'), initial: prepSeconds, min: 0 };
      case 'WORK':
        return { title: t('work_title'), initial: workSeconds, min: 1 };
      case 'REST':
        return { title: t('rest_title'), initial: restSeconds, min: 0 };
      case 'COOL_DOWN':
        return { title: t('cool_down_title'), initial: coolDownSeconds, min: 0 };
      case null:
        return null;
    }
  }, [editingField, prepSeconds, workSeconds, restSeconds, coolDownSeconds, t]);

  return (
    <>
      <ModalDialog
        open={open && initialExercise !== null}
        onClose={onDismiss}
        ariaLabelledBy={titleId}
        className="max-h-[90dvh] overflow-y-auto"
      >
        <div className="flex flex-col gap-4 p-5">
          <div className="flex items-center justify-between gap-2">
            <h1 id={titleId} className="text-xl font-semibold text-on-surface">
              {isNew ? t('add_exercise_title') : t('edit_exercise_title')}
            </h1>
            <span className="font-mono-tnum rounded-full bg-surface-container px-3 py-1 text-xs font-semibold text-primary">
              {formatDurationSeconds(previewDuration)}
            </span>
          </div>

          {isNew && savedTimers.length > 0 ? (
            <div className="flex flex-col gap-1.5">
              <span className="text-xs font-medium text-on-surface-variant">
                {t('import_saved_timer')}
              </span>
              <div className="no-scrollbar flex gap-2 overflow-x-auto pb-1">
                {savedTimers.map((timer) => (
                  <button
                    key={timer.id}
                    type="button"
                    onClick={() => {
                      setName(timer.name);
                      setSets(timer.sets);
                      setPrepSeconds(timer.prepSeconds);
                      setWorkSeconds(timer.workSeconds);
                      setRestSeconds(timer.restSeconds);
                      setCoolDownSeconds(timer.coolDownSeconds);
                    }}
                    className="min-h-9 shrink-0 rounded-full border border-outline-variant bg-surface-container px-3.5 text-xs font-medium text-on-surface hover:bg-surface-container-highest"
                  >
                    {timer.name}
                  </button>
                ))}
              </div>
            </div>
          ) : null}

          <label htmlFor={nameId} className="flex flex-col gap-1.5">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('exercise_name_label')}
            </span>
            <input
              id={nameId}
              type="text"
              autoFocus
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={t('exercise_name_placeholder')}
              className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
            />
          </label>

          <div className="flex flex-col rounded-2xl bg-surface-container p-3.5">
            {/* Sets */}
            <div className="flex items-center justify-between gap-2 py-1">
              <span className="text-sm font-semibold text-on-surface">{t('sets_title')}</span>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  aria-label={t('decrease_cd', t('sets_title'))}
                  onClick={() => setSets((v) => clamp(v - 1, 1, 99))}
                  className="flex h-11 w-11 items-center justify-center rounded-full bg-surface-container-high text-on-surface"
                >
                  <RemoveIcon className="h-5 w-5" />
                </button>
                <span className="font-mono-tnum min-w-10 text-center text-xl font-bold text-on-surface">
                  {sets}
                </span>
                <button
                  type="button"
                  aria-label={t('increase_cd', t('sets_title'))}
                  onClick={() => setSets((v) => clamp(v + 1, 1, 99))}
                  className="flex h-11 w-11 items-center justify-center rounded-full bg-surface-container-high text-on-surface"
                >
                  <AddIcon className="h-5 w-5" />
                </button>
              </div>
            </div>

            <hr className="my-2.5 border-outline-variant/25" />

            <BuilderDurationRow
              dotColorClass="bg-phase-work"
              title={t('work_title')}
              subtitle={t('work_subtitle')}
              valueText={formatDurationSeconds(workSeconds)}
              valueColorClass="text-phase-work"
              onDecrease={() => setWorkSeconds((v) => clamp(v - 5, 1, MAX_DURATION_SECONDS))}
              onIncrease={() => setWorkSeconds((v) => clamp(v + 5, 1, MAX_DURATION_SECONDS))}
              onPick={() => setEditingField('WORK')}
              decreaseLabel={t('decrease_cd', t('work_title'))}
              increaseLabel={t('increase_cd', t('work_title'))}
            />

            <hr className="my-2.5 border-outline-variant/25" />

            <BuilderDurationRow
              dotColorClass="bg-phase-rest"
              title={t('rest_title')}
              subtitle={t('rest_subtitle')}
              valueText={formatDurationSeconds(restSeconds)}
              valueColorClass="text-phase-rest"
              onDecrease={() => setRestSeconds((v) => clamp(v - 5, 0, MAX_DURATION_SECONDS))}
              onIncrease={() => setRestSeconds((v) => clamp(v + 5, 0, MAX_DURATION_SECONDS))}
              onPick={() => setEditingField('REST')}
              decreaseLabel={t('decrease_cd', t('rest_title'))}
              increaseLabel={t('increase_cd', t('rest_title'))}
            />

            <hr className="my-2.5 border-outline-variant/25" />

            {prepSeconds > 0 ? (
              <BuilderDurationRow
                dotColorClass="bg-phase-prep"
                title={t('preparation_title')}
                subtitle={t('preparation_subtitle')}
                valueText={formatDurationSeconds(prepSeconds)}
                valueColorClass="text-phase-prep"
                onDecrease={() => setPrepSeconds((v) => clamp(v - 5, 0, MAX_DURATION_SECONDS))}
                onIncrease={() => setPrepSeconds((v) => clamp(v + 5, 0, MAX_DURATION_SECONDS))}
                onPick={() => setEditingField('PREP')}
                onRemove={() => setPrepSeconds(0)}
                decreaseLabel={t('decrease_cd', t('preparation_title'))}
                increaseLabel={t('increase_cd', t('preparation_title'))}
                removeLabel={t('remove_item_cd', t('preparation_title'))}
              />
            ) : (
              <button
                type="button"
                onClick={() => setPrepSeconds(5)}
                className="flex min-h-11 items-center gap-2 rounded-xl px-2 text-xs font-medium text-on-surface-variant hover:bg-surface-container-high"
              >
                <AddIcon className="h-4 w-4 text-phase-prep" />
                <span>{t('add_preparation_cta')}</span>
              </button>
            )}

            <hr className="my-2.5 border-outline-variant/25" />

            {coolDownSeconds > 0 ? (
              <BuilderDurationRow
                dotColorClass="bg-phase-cooldown"
                title={t('cool_down_title')}
                subtitle={t('cool_down_subtitle')}
                valueText={formatDurationSeconds(coolDownSeconds)}
                valueColorClass="text-phase-cooldown"
                onDecrease={() => setCoolDownSeconds((v) => clamp(v - 5, 0, MAX_DURATION_SECONDS))}
                onIncrease={() => setCoolDownSeconds((v) => clamp(v + 5, 0, MAX_DURATION_SECONDS))}
                onPick={() => setEditingField('COOL_DOWN')}
                onRemove={() => setCoolDownSeconds(0)}
                decreaseLabel={t('decrease_cd', t('cool_down_title'))}
                increaseLabel={t('increase_cd', t('cool_down_title'))}
                removeLabel={t('remove_item_cd', t('cool_down_title'))}
              />
            ) : (
              <button
                type="button"
                onClick={() => setCoolDownSeconds(30)}
                className="flex min-h-11 items-center gap-2 rounded-xl px-2 text-xs font-medium text-on-surface-variant hover:bg-surface-container-high"
              >
                <AddIcon className="h-4 w-4 text-phase-cooldown" />
                <span>{t('add_cool_down_cta')}</span>
              </button>
            )}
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
              disabled={!canSave || !initialExercise}
              onClick={() => {
                if (!initialExercise || !canSave) return;
                onSave({
                  ...initialExercise,
                  name: name.trim(),
                  sets,
                  prepSeconds,
                  workSeconds,
                  restSeconds,
                  coolDownSeconds,
                });
              }}
              className="min-h-12 rounded-full bg-primary-container px-6 text-sm font-semibold text-on-primary-container disabled:opacity-40"
            >
              {t('action_save')}
            </button>
          </div>
        </div>
      </ModalDialog>

      {pickerConfig ? (
        <DurationPickerDialog
          open={editingField !== null}
          title={pickerConfig.title}
          initialSeconds={pickerConfig.initial}
          minSeconds={pickerConfig.min}
          onDismiss={() => setEditingField(null)}
          onConfirm={(sec) => {
            if (editingField === 'PREP') setPrepSeconds(clamp(sec, 0, MAX_DURATION_SECONDS));
            if (editingField === 'WORK') setWorkSeconds(clamp(sec, 1, MAX_DURATION_SECONDS));
            if (editingField === 'REST') setRestSeconds(clamp(sec, 0, MAX_DURATION_SECONDS));
            if (editingField === 'COOL_DOWN')
              setCoolDownSeconds(clamp(sec, 0, MAX_DURATION_SECONDS));
            setEditingField(null);
          }}
        />
      ) : null}
    </>
  );
}

interface AddTimeBlockModalProps {
  open: boolean;
  initialBlock: TimeBlock | null;
  isNew: boolean;
  onDismiss: () => void;
  onSave: (block: TimeBlock) => void;
}

export function AddTimeBlockModal({
  open,
  initialBlock,
  isNew,
  onDismiss,
  onSave,
}: AddTimeBlockModalProps) {
  const { t } = useI18n();
  const titleId = useId();
  const nameId = useId();

  const [name, setName] = useState('');
  const [durationSeconds, setDurationSeconds] = useState(90);
  const [iconKey, setIconKey] = useState<TimeBlockIconKey>('timer');
  const [showPicker, setShowPicker] = useState(false);

  useEffect(() => {
    if (open && initialBlock) {
      setName(initialBlock.name);
      setDurationSeconds(initialBlock.durationSeconds);
      setIconKey(initialBlock.iconName);
      setShowPicker(false);
    }
  }, [open, initialBlock]);

  const presets: Array<{
    title: string;
    defaultName: string;
    durationSeconds: number;
    iconKey: TimeBlockIconKey;
  }> = [
    {
      title: t('preset_warmup_title'),
      defaultName: t('preset_warmup_name'),
      durationSeconds: 180,
      iconKey: 'timer',
    },
    {
      title: t('preset_hydration_title'),
      defaultName: t('preset_hydration_name'),
      durationSeconds: 90,
      iconKey: 'water_drop',
    },
    {
      title: t('preset_mobility_title'),
      defaultName: t('preset_mobility_name'),
      durationSeconds: 120,
      iconKey: 'self_improvement',
    },
    {
      title: t('preset_transition_title'),
      defaultName: t('preset_transition_name'),
      durationSeconds: 60,
      iconKey: 'fitness_center',
    },
  ];

  const canSave = name.trim().length > 0 && durationSeconds >= 1;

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

          <div className="flex flex-col gap-2">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('quick_presets')}
            </span>
            <div className="grid grid-cols-2 gap-2">
              {presets.map((preset) => {
                const selected =
                  name === preset.defaultName && durationSeconds === preset.durationSeconds;
                return (
                  <button
                    key={preset.title}
                    type="button"
                    onClick={() => {
                      setName(preset.defaultName);
                      setDurationSeconds(preset.durationSeconds);
                      setIconKey(preset.iconKey);
                    }}
                    className={`flex flex-col items-start gap-1 rounded-2xl border p-3 text-left transition-colors ${
                      selected
                        ? 'border-primary bg-surface-container'
                        : 'border-transparent bg-surface-container hover:bg-surface-container-highest'
                    }`}
                  >
                    <TimeBlockIcon
                      iconKey={preset.iconKey}
                      className={`h-5 w-5 ${selected ? 'text-primary' : 'text-phase-block'}`}
                    />
                    <span className="text-sm font-semibold text-on-surface">{preset.title}</span>
                    <span
                      className={`font-mono-tnum text-xs font-semibold ${selected ? 'text-primary' : 'text-phase-block'}`}
                    >
                      {formatDurationSeconds(preset.durationSeconds)}
                    </span>
                  </button>
                );
              })}
            </div>
          </div>

          <label htmlFor={nameId} className="flex flex-col gap-1.5">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('block_name_label')}
            </span>
            <input
              id={nameId}
              type="text"
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={t('block_name_placeholder')}
              className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
            />
          </label>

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

          <div className="flex flex-col rounded-2xl bg-surface-container p-3.5">
            <BuilderDurationRow
              dotColorClass="bg-phase-block"
              title={t('duration_label')}
              subtitle={t('single_block_subtitle')}
              valueText={formatDurationSeconds(durationSeconds)}
              valueColorClass="text-phase-block"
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
                  ...initialBlock,
                  name: name.trim(),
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
