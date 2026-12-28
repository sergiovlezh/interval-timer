import { useEffect, useMemo, useState } from 'react';
import { RepsConfigSection } from '../components/BlockFormParts.tsx';
import { BuilderDurationRow, StepperButton } from '../components/BuilderDurationRow.tsx';
import { DurationPickerDialog } from '../components/DurationPickerDialog.tsx';
import {
  AddIcon,
  BookmarkAddIcon,
  CloseIcon,
  DeleteIcon,
  ExpandLessIcon,
  ExpandMoreIcon,
  PinIcon,
  PlayIcon,
  RemoveIcon,
  UnpinIcon,
} from '../components/Icons.tsx';
import { SaveTimerModal } from '../components/SaveTimerModal.tsx';
import { UndoToast, useUndoToast } from '../components/UndoToast.tsx';
import { useApp } from '../context/AppContext.tsx';
import {
  formatDurationSeconds,
  formatEstimatedDurationSeconds,
  MAX_DURATION_SECONDS,
} from '../domain/formatters.ts';
import {
  DEFAULT_BUILDER_VALUES,
  ESTIMATED_SECONDS_PER_REP,
  MAX_QUICK_ACCESS_TIMERS,
  type WorkoutGroup,
} from '../domain/models.ts';
import {
  groupToQuickBuilderValues,
  quickBuilderValuesToGroup,
  selectQuickAccessTimers,
} from '../domain/quickBuilderCompat.ts';
import { computeGroupDurationSeconds } from '../domain/treeUtils.ts';
import { expandLibraryItem } from '../domain/workoutExpander.ts';
import { useI18n } from '../i18n/index.tsx';
import { generateId } from '../services/storage.ts';

type DurationField = 'PREP' | 'WORK' | 'REST' | 'COOL_DOWN';

interface TimersScreenProps {
  onNavigateToActiveTimer: () => void;
  onNavigateToSaved: () => void;
}

const clamp = (value: number, min: number, max: number) => Math.min(max, Math.max(min, value));

export function TimersScreen({
  onNavigateToActiveTimer,
  onNavigateToSaved,
}: TimersScreenProps) {
  const { t } = useI18n();
  const {
    library,
    groupTypes,
    blockTypes,
    settings,
    storageWarning,
    saveLibraryItem,
    deleteLibraryItem,
    setLibraryItemPinned,
    touchLibraryItemUsed,
    sessionController,
  } = useApp();

  const [sets, setSets] = useState<number>(DEFAULT_BUILDER_VALUES.sets);
  const [prepSeconds, setPrepSeconds] = useState<number>(DEFAULT_BUILDER_VALUES.prepSeconds);
  const [workSeconds, setWorkSeconds] = useState<number>(DEFAULT_BUILDER_VALUES.workSeconds);
  const [workTargetReps, setWorkTargetReps] = useState<number | undefined>(undefined);
  const [workManualAdvance, setWorkManualAdvance] = useState<boolean>(false);
  const [restSeconds, setRestSeconds] = useState<number>(DEFAULT_BUILDER_VALUES.restSeconds);
  const [coolDownSeconds, setCoolDownSeconds] = useState<number>(
    DEFAULT_BUILDER_VALUES.coolDownSeconds,
  );
  const [selectedTimerId, setSelectedTimerId] = useState<string | null>(null);
  const [savedExpanded, setSavedExpanded] = useState(false);
  const [showSaveModal, setShowSaveModal] = useState(false);
  const [editingField, setEditingField] = useState<DurationField | null>(null);
  const { toast, showToast, dismissToast, pauseToast, resumeToast } = useUndoToast();

  const quickAccess = useMemo(
    () => selectQuickAccessTimers(library, MAX_QUICK_ACCESS_TIMERS),
    [library],
  );
  const quickAccessTimers = quickAccess.visible;

  const selectedTimer = useMemo(
    () => quickAccessTimers.find((item) => item.id === selectedTimerId) ?? null,
    [quickAccessTimers, selectedTimerId],
  );

  // Clear stale selection if the item was deleted, pushed out, or edited to compound in Saved.
  useEffect(() => {
    if (selectedTimerId && !selectedTimer) {
      setSelectedTimerId(null);
    }
  }, [selectedTimerId, selectedTimer]);

  const defaultExerciseTypeId = useMemo(
    () => (groupTypes.some((gt) => gt.id === 'gt-exercise') ? ['gt-exercise'] : []),
    [groupTypes],
  );

  const previewGroup = useMemo<WorkoutGroup>(
    () =>
      quickBuilderValuesToGroup(
        {
          sets,
          prepSeconds,
          workSeconds,
          restSeconds,
          coolDownSeconds,
          workTargetReps,
          workManualAdvance,
        },
        selectedTimer?.name ?? '',
        () => 'preview',
        null,
        defaultExerciseTypeId,
      ),
    [
      sets,
      prepSeconds,
      workSeconds,
      restSeconds,
      coolDownSeconds,
      workTargetReps,
      workManualAdvance,
      selectedTimer,
      defaultExerciseTypeId,
    ],
  );

  const isEstimated = workManualAdvance && Boolean(workTargetReps && workTargetReps >= 1);
  const missingRequiredReps = workManualAdvance && !(workTargetReps && workTargetReps >= 1);

  const totalDurationSeconds = useMemo(
    () =>
      computeGroupDurationSeconds(previewGroup, {
        skipFinalRestOnLastSet: settings.skipFinalRestOnLastSet,
        skipNestedPrepAndCooldown: settings.skipNestedPrepAndCooldown,
        blockTypes,
      }),
    [previewGroup, settings.skipFinalRestOnLastSet, settings.skipNestedPrepAndCooldown, blockTypes],
  );
  const displayTotalText = formatEstimatedDurationSeconds(totalDurationSeconds, isEstimated);

  const handleSelectTimer = (timer: WorkoutGroup) => {
    if (selectedTimerId === timer.id) {
      setSelectedTimerId(null);
      return;
    }
    const vals = groupToQuickBuilderValues(timer);
    setSets(vals.sets);
    setPrepSeconds(vals.prepSeconds);
    setWorkSeconds(vals.workSeconds);
    setWorkTargetReps(vals.workTargetReps);
    setWorkManualAdvance(Boolean(vals.workManualAdvance));
    setRestSeconds(vals.restSeconds);
    setCoolDownSeconds(vals.coolDownSeconds);
    setSelectedTimerId(timer.id);
  };

  const handleClear = () => {
    setSets(DEFAULT_BUILDER_VALUES.sets);
    setPrepSeconds(DEFAULT_BUILDER_VALUES.prepSeconds);
    setWorkSeconds(DEFAULT_BUILDER_VALUES.workSeconds);
    setWorkTargetReps(undefined);
    setWorkManualAdvance(false);
    setRestSeconds(DEFAULT_BUILDER_VALUES.restSeconds);
    setCoolDownSeconds(DEFAULT_BUILDER_VALUES.coolDownSeconds);
    setSelectedTimerId(null);
  };

  const handleSaveClick = () => {
    if (missingRequiredReps) return;
    if (selectedTimer) {
      const previous = structuredClone(selectedTimer);
      const updated = quickBuilderValuesToGroup(
        {
          sets,
          prepSeconds,
          workSeconds,
          restSeconds,
          coolDownSeconds,
          workTargetReps,
          workManualAdvance,
        },
        selectedTimer.name,
        generateId,
        selectedTimer,
        defaultExerciseTypeId,
      );
      saveLibraryItem(updated);
      showToast({
        message: t('timer_updated_snackbar', selectedTimer.name),
        onUndo: () => {
          saveLibraryItem(previous);
          const vals = groupToQuickBuilderValues(previous);
          setSets(vals.sets);
          setPrepSeconds(vals.prepSeconds);
          setWorkSeconds(vals.workSeconds);
          setWorkTargetReps(vals.workTargetReps);
          setWorkManualAdvance(Boolean(vals.workManualAdvance));
          setRestSeconds(vals.restSeconds);
          setCoolDownSeconds(vals.coolDownSeconds);
          setSelectedTimerId(previous.id);
        },
      });
    } else {
      setShowSaveModal(true);
    }
  };

  const handleSaveNew = (name: string) => {
    const newGroup = quickBuilderValuesToGroup(
      {
        sets,
        prepSeconds,
        workSeconds,
        restSeconds,
        coolDownSeconds,
        workTargetReps,
        workManualAdvance,
      },
      name,
      generateId,
      null,
      defaultExerciseTypeId,
    );
    saveLibraryItem(newGroup);
    setSelectedTimerId(newGroup.id);
    setShowSaveModal(false);
    showToast({
      message: t('timer_created_snackbar', newGroup.name),
      onUndo: () => {
        deleteLibraryItem(newGroup.id);
        setSelectedTimerId((cur) => (cur === newGroup.id ? null : cur));
      },
    });
  };

  const handleTogglePin = () => {
    if (!selectedTimer) return;
    const id = selectedTimer.id;
    const name = selectedTimer.name;
    const nextPinned = !selectedTimer.pinnedToQuickAccess;
    const res = setLibraryItemPinned(id, nextPinned);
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
        ? t('timer_pinned_snackbar', name)
        : t('timer_unpinned_snackbar', name),
      onUndo: () => {
        setLibraryItemPinned(id, !nextPinned);
      },
    });
  };

  const handleDelete = () => {
    if (!selectedTimer) return;
    const deleted = structuredClone(selectedTimer);
    deleteLibraryItem(deleted.id);
    setSelectedTimerId(null);
    showToast({
      message: t('timer_deleted_snackbar', deleted.name),
      onUndo: () => {
        saveLibraryItem(deleted);
        const vals = groupToQuickBuilderValues(deleted);
        setSets(vals.sets);
        setPrepSeconds(vals.prepSeconds);
        setWorkSeconds(vals.workSeconds);
        setWorkTargetReps(vals.workTargetReps);
        setWorkManualAdvance(Boolean(vals.workManualAdvance));
        setRestSeconds(vals.restSeconds);
        setCoolDownSeconds(vals.coolDownSeconds);
        setSelectedTimerId(deleted.id);
      },
    });
  };

  const handleStart = () => {
    if (missingRequiredReps) return;
    if (selectedTimer) {
      touchLibraryItemUsed(selectedTimer.id);
    }
    const group = quickBuilderValuesToGroup(
      {
        sets,
        prepSeconds,
        workSeconds,
        restSeconds,
        coolDownSeconds,
        workTargetReps,
        workManualAdvance,
      },
      selectedTimer?.name.trim() ?? '',
      generateId,
      selectedTimer,
      defaultExerciseTypeId,
    );
    const workout = expandLibraryItem(group, {
      skipFinalRestOnLastSet: settings.skipFinalRestOnLastSet,
      skipNestedPrepAndCooldown: settings.skipNestedPrepAndCooldown,
      blockTypes,
      resolveName: (k) => t(k as Parameters<typeof t>[0]),
    });
    const result = sessionController.startWorkout(workout, true);
    if (result.ok) {
      onNavigateToActiveTimer();
    }
  };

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

  const handleConfirmDuration = (seconds: number) => {
    switch (editingField) {
      case 'PREP':
        setPrepSeconds(clamp(seconds, 0, MAX_DURATION_SECONDS));
        break;
      case 'WORK':
        setWorkSeconds(clamp(seconds, 1, MAX_DURATION_SECONDS));
        break;
      case 'REST':
        setRestSeconds(clamp(seconds, 0, MAX_DURATION_SECONDS));
        break;
      case 'COOL_DOWN':
        setCoolDownSeconds(clamp(seconds, 0, MAX_DURATION_SECONDS));
        break;
      case null:
        break;
    }
    setEditingField(null);
  };

  return (
    <div className="relative flex flex-1 flex-col">
      {/* Top Bar */}
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center justify-between bg-background px-4">
        <h1 className="text-2xl font-normal text-on-surface">{t('tab_timers')}</h1>
      </header>

      <div className="flex flex-1 flex-col gap-4 px-4 pb-28 pt-2">
        {storageWarning ? (
          <div
            role="alert"
            className="rounded-2xl border border-error/40 bg-error-container px-4 py-2.5 text-xs font-medium text-on-error-container"
          >
            {t('storage_warning_banner')}
          </div>
        ) : null}

        {/* Quick Access Saved Timers */}
        {quickAccessTimers.length > 0 ? (
          <section className="flex flex-col gap-2">
            <div className="flex items-center justify-between">
              <h2 className="text-xs font-medium tracking-wider text-on-surface-variant uppercase">
                {t('quick_access')}
              </h2>
              <button
                type="button"
                aria-label={
                  savedExpanded ? t('collapse_saved_timers_cd') : t('expand_saved_timers_cd')
                }
                onClick={() => setSavedExpanded((prev) => !prev)}
                className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container"
              >
                {savedExpanded ? (
                  <ExpandLessIcon className="h-5 w-5" />
                ) : (
                  <ExpandMoreIcon className="h-5 w-5" />
                )}
              </button>
            </div>

            <div
              className={
                savedExpanded
                  ? 'flex flex-wrap gap-2'
                  : 'desktop-scrollbar -mx-4 flex gap-2 overflow-x-auto px-4 pb-1'
              }
            >
              {quickAccessTimers.map((timer) => {
                const selected = selectedTimerId === timer.id;
                return (
                  <button
                    key={timer.id}
                    type="button"
                    onClick={() => handleSelectTimer(timer)}
                    aria-pressed={selected}
                    className={`flex min-h-10 shrink-0 items-center gap-1.5 rounded-full border px-4 text-sm font-medium transition-colors ${
                      selected
                        ? 'border-transparent bg-primary-container text-on-primary-container'
                        : 'border-outline-variant bg-surface-container-low text-on-surface hover:bg-surface-container'
                    }`}
                  >
                    {timer.pinnedToQuickAccess ? (
                      <PinIcon className="h-3.5 w-3.5 shrink-0 opacity-75" />
                    ) : null}
                    <span className="max-w-[180px] truncate">{timer.name}</span>
                    {selected ? (
                      <CloseIcon
                        className="h-4 w-4 opacity-80"
                        aria-label={t('deselect_item_cd', timer.name)}
                      />
                    ) : null}
                  </button>
                );
              })}
              {quickAccess.hasMore ? (
                <button
                  type="button"
                  aria-label={t('quick_access_more_cd')}
                  onClick={onNavigateToSaved}
                  className="flex min-h-10 shrink-0 items-center justify-center rounded-full border border-dashed border-outline-variant bg-surface-container-low px-4 text-sm font-semibold text-on-surface-variant hover:bg-surface-container hover:text-on-surface"
                >
                  …
                </button>
              ) : null}
            </div>

            {savedExpanded ? (
              <p className="text-xs text-on-surface-variant">
                {quickAccess.hasMore
                  ? t(
                      'quick_access_caption_more',
                      quickAccess.visible.length,
                      quickAccess.totalCompatible,
                      MAX_QUICK_ACCESS_TIMERS,
                    )
                  : t(
                      'quick_access_caption_all',
                      quickAccess.visible.length,
                      MAX_QUICK_ACCESS_TIMERS,
                    )}
              </p>
            ) : null}
          </section>
        ) : null}

        {/* Builder Card Header */}
        <section className="flex flex-col gap-2">
          <div className="flex items-center justify-between gap-2">
            <div className="flex min-w-0 items-center gap-2">
              <h2 className="truncate text-base font-semibold text-on-surface">
                {selectedTimer ? selectedTimer.name : t('timer_section_title')}
              </h2>
              <span className="font-mono-tnum rounded-full bg-surface-container-high px-2.5 py-0.5 text-xs font-semibold text-primary">
                {displayTotalText}
              </span>
            </div>

            <div className="flex items-center gap-0.5">
              {selectedTimer ? (
                <>
                  <button
                    type="button"
                    aria-label={
                      selectedTimer.pinnedToQuickAccess
                        ? t('unpin_timer_cd')
                        : t('pin_timer_cd')
                    }
                    title={
                      !selectedTimer.pinnedToQuickAccess &&
                      quickAccess.pinnedCount >= MAX_QUICK_ACCESS_TIMERS
                        ? t('library_pin_limit_hint', MAX_QUICK_ACCESS_TIMERS)
                        : undefined
                    }
                    onClick={handleTogglePin}
                    className={`flex h-10 w-10 items-center justify-center rounded-full hover:bg-surface-container ${
                      selectedTimer.pinnedToQuickAccess
                        ? 'text-primary'
                        : 'text-on-surface-variant'
                    }`}
                  >
                    {selectedTimer.pinnedToQuickAccess ? (
                      <UnpinIcon className="h-5 w-5" />
                    ) : (
                      <PinIcon className="h-5 w-5" />
                    )}
                  </button>
                  <button
                    type="button"
                    aria-label={t('delete_timer_cd')}
                    onClick={handleDelete}
                    className="flex h-10 w-10 items-center justify-center rounded-full text-error hover:bg-error/10"
                  >
                    <DeleteIcon className="h-5 w-5" />
                  </button>
                </>
              ) : null}
              <button
                type="button"
                disabled={missingRequiredReps}
                aria-label={t('save_timer_cd')}
                onClick={handleSaveClick}
                className="flex h-10 w-10 items-center justify-center rounded-full text-primary hover:bg-primary/10 disabled:opacity-40"
              >
                <BookmarkAddIcon className="h-5 w-5" />
              </button>
              <button
                type="button"
                onClick={handleClear}
                className="min-h-10 rounded-full px-3 text-sm font-semibold text-on-surface-variant hover:bg-surface-container"
              >
                {t('action_clear')}
              </button>
            </div>
          </div>

          {/* 5-Part Quick Builder Card */}
          <div className="flex flex-col rounded-3xl bg-surface-container p-4">
            {/* Optional Preparation */}
            {prepSeconds > 0 ? (
              <BuilderDurationRow
                dotColorClass="bg-phase-prep"
                title={t('preparation_title')}
                subtitle={t('preparation_subtitle')}
                valueText={formatDurationSeconds(prepSeconds)}
                valueColorClass="text-phase-prep"
                compact={settings.compactTimerBuilder}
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
                onClick={() => setPrepSeconds(DEFAULT_BUILDER_VALUES.prepSeconds)}
                className="flex min-h-12 w-full items-center gap-2 rounded-2xl border border-dashed border-outline-variant/70 px-3 text-left text-xs font-medium text-on-surface-variant transition-colors hover:bg-surface-container-high"
              >
                <AddIcon className="h-4 w-4 text-phase-prep" />
                <span>{t('add_preparation_cta')}</span>
              </button>
            )}

            <hr className="my-3 border-outline-variant/25" />

            {/* Sets */}
            <div
              className={`flex items-center justify-between gap-3 ${
                settings.compactTimerBuilder ? 'py-0.5' : 'py-1'
              }`}
            >
              <div className="min-w-0">
                <p
                  className={`font-semibold text-on-surface ${
                    settings.compactTimerBuilder ? 'text-sm' : 'text-base'
                  }`}
                >
                  {t('sets_title')}
                </p>
                <p className="text-xs text-on-surface-variant">{t('sets_subtitle')}</p>
              </div>
              <div className="flex items-center gap-2">
                <StepperButton
                  label={t('decrease_cd', t('sets_title'))}
                  compact={settings.compactTimerBuilder}
                  onClick={() => setSets((v) => clamp(v - 1, 1, 99))}
                  disabled={sets <= 1}
                >
                  <RemoveIcon className={settings.compactTimerBuilder ? 'h-4 w-4' : 'h-5 w-5'} />
                </StepperButton>
                <span
                  className={`font-mono-tnum text-center font-bold text-on-surface ${
                    settings.compactTimerBuilder ? 'min-w-8 text-lg' : 'min-w-12 text-2xl'
                  }`}
                >
                  {sets}
                </span>
                <StepperButton
                  label={t('increase_cd', t('sets_title'))}
                  compact={settings.compactTimerBuilder}
                  onClick={() => setSets((v) => clamp(v + 1, 1, 99))}
                  disabled={sets >= 99}
                >
                  <AddIcon className={settings.compactTimerBuilder ? 'h-4 w-4' : 'h-5 w-5'} />
                </StepperButton>
              </div>
            </div>

            <hr className="my-3 border-outline-variant/25" />

            {/* Work */}
            <div className="flex flex-col gap-2">
              <div className={workManualAdvance ? 'pointer-events-none opacity-45' : ''}>
                <BuilderDurationRow
                  dotColorClass="bg-phase-work"
                  title={t('work_title')}
                  subtitle={t('work_subtitle')}
                  valueText={
                    workManualAdvance
                      ? workTargetReps
                        ? `~${formatDurationSeconds(workTargetReps * ESTIMATED_SECONDS_PER_REP)}`
                        : '--:--'
                      : formatDurationSeconds(workSeconds)
                  }
                  valueColorClass="text-phase-work"
                  compact={settings.compactTimerBuilder}
                  onDecrease={() => setWorkSeconds((v) => clamp(v - 5, 1, MAX_DURATION_SECONDS))}
                  onIncrease={() => setWorkSeconds((v) => clamp(v + 5, 1, MAX_DURATION_SECONDS))}
                  onPick={() => setEditingField('WORK')}
                  decreaseLabel={t('decrease_cd', t('work_title'))}
                  increaseLabel={t('increase_cd', t('work_title'))}
                />
              </div>
              <RepsConfigSection
                compact
                targetReps={workTargetReps}
                manualAdvance={workManualAdvance}
                onChangeReps={setWorkTargetReps}
                onChangeManual={setWorkManualAdvance}
              />
            </div>

            <hr className="my-3 border-outline-variant/25" />

            {/* Rest */}
            <BuilderDurationRow
              dotColorClass="bg-phase-rest"
              title={t('rest_title')}
              subtitle={t('rest_subtitle')}
              valueText={formatDurationSeconds(restSeconds)}
              valueColorClass="text-phase-rest"
              compact={settings.compactTimerBuilder}
              onDecrease={() => setRestSeconds((v) => clamp(v - 5, 0, MAX_DURATION_SECONDS))}
              onIncrease={() => setRestSeconds((v) => clamp(v + 5, 0, MAX_DURATION_SECONDS))}
              onPick={() => setEditingField('REST')}
              decreaseLabel={t('decrease_cd', t('rest_title'))}
              increaseLabel={t('increase_cd', t('rest_title'))}
            />

            <hr className="my-3 border-outline-variant/25" />

            {/* Optional Cool Down */}
            {coolDownSeconds > 0 ? (
              <BuilderDurationRow
                dotColorClass="bg-phase-cooldown"
                title={t('cool_down_title')}
                subtitle={t('cool_down_subtitle')}
                valueText={formatDurationSeconds(coolDownSeconds)}
                valueColorClass="text-phase-cooldown"
                compact={settings.compactTimerBuilder}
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
                className="flex min-h-12 w-full items-center gap-2 rounded-2xl border border-dashed border-outline-variant/70 px-3 text-left text-xs font-medium text-on-surface-variant transition-colors hover:bg-surface-container-high"
              >
                <AddIcon className="h-4 w-4 text-phase-cooldown" />
                <span>{t('add_cool_down_cta')}</span>
              </button>
            )}
          </div>
        </section>
      </div>

      {/* Undo Toast */}
      <UndoToast
        toast={toast}
        onDismiss={dismissToast}
        onPause={pauseToast}
        onResume={resumeToast}
        bottomClass="bottom-[calc(9.5rem+env(safe-area-inset-bottom,0px))]"
      />

      {/* Floating Start Extended FAB */}
      <div className="pointer-events-none fixed inset-x-0 bottom-[calc(5.25rem+env(safe-area-inset-bottom,0px))] z-20 mx-auto flex max-w-[520px] justify-center px-4">
        <button
          type="button"
          disabled={missingRequiredReps}
          onClick={handleStart}
          className="pointer-events-auto flex min-h-14 items-center gap-2 rounded-full bg-primary-container px-7 text-base font-semibold text-on-primary-container transition-transform active:scale-[0.98] disabled:opacity-40"
        >
          <PlayIcon className="h-6 w-6" />
          <span className="font-mono-tnum">{t('start_with_duration', displayTotalText)}</span>
        </button>
      </div>

      {/* Modals */}
      <SaveTimerModal
        open={showSaveModal}
        initialName=""
        sets={sets}
        workSeconds={workSeconds}
        restSeconds={restSeconds}
        workTargetReps={workTargetReps}
        workManualAdvance={workManualAdvance}
        onDismiss={() => setShowSaveModal(false)}
        onSave={handleSaveNew}
      />

      {pickerConfig ? (
        <DurationPickerDialog
          open={editingField !== null}
          title={pickerConfig.title}
          initialSeconds={pickerConfig.initial}
          minSeconds={pickerConfig.min}
          onDismiss={() => setEditingField(null)}
          onConfirm={handleConfirmDuration}
        />
      ) : null}
    </div>
  );
}
