import { useEffect, useId, useMemo, useState } from 'react';
import { BuilderDurationRow, StepperButton } from '../components/BuilderDurationRow.tsx';
import { DurationPickerDialog } from '../components/DurationPickerDialog.tsx';
import {
  AddIcon,
  BookmarkAddIcon,
  CloseIcon,
  DeleteIcon,
  ExpandLessIcon,
  ExpandMoreIcon,
  PlayIcon,
  RemoveIcon,
  UnpinIcon,
} from '../components/Icons.tsx';
import { ModalDialog } from '../components/ModalDialog.tsx';
import { SaveTimerModal } from '../components/SaveTimerModal.tsx';
import { useApp } from '../context/AppContext.tsx';
import { formatDurationSeconds, MAX_DURATION_SECONDS } from '../domain/formatters.ts';
import { DEFAULT_BUILDER_VALUES, type WorkoutGroup } from '../domain/models.ts';
import {
  groupToQuickBuilderValues,
  isQuickAccessCompatible,
  quickBuilderValuesToGroup,
} from '../domain/quickBuilderCompat.ts';
import { computeGroupDurationSeconds } from '../domain/treeUtils.ts';
import { expandLibraryItem } from '../domain/workoutExpander.ts';
import { useI18n } from '../i18n/index.tsx';
import { generateId } from '../services/storage.ts';

type DurationField = 'PREP' | 'WORK' | 'REST' | 'COOL_DOWN';

interface TimersScreenProps {
  onNavigateToActiveTimer: () => void;
}

const clamp = (value: number, min: number, max: number) => Math.min(max, Math.max(min, value));

export function TimersScreen({ onNavigateToActiveTimer }: TimersScreenProps) {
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
    sessionController,
  } = useApp();
  const deleteTitleId = useId();

  const [sets, setSets] = useState<number>(DEFAULT_BUILDER_VALUES.sets);
  const [prepSeconds, setPrepSeconds] = useState<number>(DEFAULT_BUILDER_VALUES.prepSeconds);
  const [workSeconds, setWorkSeconds] = useState<number>(DEFAULT_BUILDER_VALUES.workSeconds);
  const [restSeconds, setRestSeconds] = useState<number>(DEFAULT_BUILDER_VALUES.restSeconds);
  const [coolDownSeconds, setCoolDownSeconds] = useState<number>(
    DEFAULT_BUILDER_VALUES.coolDownSeconds,
  );
  const [selectedTimerId, setSelectedTimerId] = useState<string | null>(null);
  const [savedExpanded, setSavedExpanded] = useState(false);
  const [showSaveModal, setShowSaveModal] = useState(false);
  const [showDeleteModal, setShowDeleteModal] = useState(false);
  const [editingField, setEditingField] = useState<DurationField | null>(null);
  const [snackbarMessage, setSnackbarMessage] = useState<string | null>(null);

  const quickAccessTimers = useMemo(
    () => library.filter(isQuickAccessCompatible),
    [library],
  );

  const selectedTimer = useMemo(
    () => quickAccessTimers.find((item) => item.id === selectedTimerId) ?? null,
    [quickAccessTimers, selectedTimerId],
  );

  // Clear stale selection if the pinned item was unpinned or edited to compound in Library.
  useEffect(() => {
    if (selectedTimerId && !selectedTimer) {
      setSelectedTimerId(null);
    }
  }, [selectedTimerId, selectedTimer]);

  useEffect(() => {
    if (!snackbarMessage) return;
    const timer = setTimeout(() => setSnackbarMessage(null), 2600);
    return () => clearTimeout(timer);
  }, [snackbarMessage]);

  const defaultExerciseTypeId = useMemo(
    () => (groupTypes.some((gt) => gt.id === 'gt-exercise') ? 'gt-exercise' : null),
    [groupTypes],
  );

  const previewGroup = useMemo<WorkoutGroup>(
    () =>
      quickBuilderValuesToGroup(
        { sets, prepSeconds, workSeconds, restSeconds, coolDownSeconds },
        selectedTimer?.name ?? '',
        () => 'preview',
        null,
        defaultExerciseTypeId,
      ),
    [sets, prepSeconds, workSeconds, restSeconds, coolDownSeconds, selectedTimer, defaultExerciseTypeId],
  );

  const totalDurationSeconds = useMemo(
    () =>
      computeGroupDurationSeconds(previewGroup, {
        skipFinalRestOnLastSet: settings.skipFinalRestOnLastSet,
        skipNestedPrepAndCooldown: settings.skipNestedPrepAndCooldown,
        blockTypes,
      }),
    [previewGroup, settings.skipFinalRestOnLastSet, settings.skipNestedPrepAndCooldown, blockTypes],
  );

  const handleSelectTimer = (timer: WorkoutGroup) => {
    if (selectedTimerId === timer.id) {
      setSelectedTimerId(null);
      return;
    }
    const vals = groupToQuickBuilderValues(timer);
    setSets(vals.sets);
    setPrepSeconds(vals.prepSeconds);
    setWorkSeconds(vals.workSeconds);
    setRestSeconds(vals.restSeconds);
    setCoolDownSeconds(vals.coolDownSeconds);
    setSelectedTimerId(timer.id);
  };

  const handleClear = () => {
    setSets(DEFAULT_BUILDER_VALUES.sets);
    setPrepSeconds(DEFAULT_BUILDER_VALUES.prepSeconds);
    setWorkSeconds(DEFAULT_BUILDER_VALUES.workSeconds);
    setRestSeconds(DEFAULT_BUILDER_VALUES.restSeconds);
    setCoolDownSeconds(DEFAULT_BUILDER_VALUES.coolDownSeconds);
    setSelectedTimerId(null);
  };

  const handleSaveClick = () => {
    if (selectedTimer) {
      const updated = quickBuilderValuesToGroup(
        { sets, prepSeconds, workSeconds, restSeconds, coolDownSeconds },
        selectedTimer.name,
        generateId,
        selectedTimer,
        defaultExerciseTypeId,
      );
      saveLibraryItem(updated);
      setSnackbarMessage(t('timer_updated_snackbar', selectedTimer.name));
    } else {
      setShowSaveModal(true);
    }
  };

  const handleSaveNew = (name: string) => {
    const newGroup = quickBuilderValuesToGroup(
      { sets, prepSeconds, workSeconds, restSeconds, coolDownSeconds },
      name,
      generateId,
      null,
      defaultExerciseTypeId,
    );
    saveLibraryItem(newGroup);
    setSelectedTimerId(newGroup.id);
    setShowSaveModal(false);
  };

  const handleUnpin = () => {
    if (!selectedTimer) return;
    const name = selectedTimer.name;
    setLibraryItemPinned(selectedTimer.id, false);
    setSelectedTimerId(null);
    setSnackbarMessage(t('timer_unpinned_snackbar', name));
  };

  const handleConfirmDelete = () => {
    if (selectedTimer) {
      deleteLibraryItem(selectedTimer.id);
      setSelectedTimerId(null);
    }
    setShowDeleteModal(false);
  };

  const handleStart = () => {
    const group = quickBuilderValuesToGroup(
      { sets, prepSeconds, workSeconds, restSeconds, coolDownSeconds },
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
        <h1 className="text-2xl font-normal text-on-surface">{t('app_name')}</h1>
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
                  : 'no-scrollbar -mx-4 flex gap-2 overflow-x-auto px-4 pb-1'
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
            </div>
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
                {formatDurationSeconds(totalDurationSeconds)}
              </span>
            </div>

            <div className="flex items-center gap-0.5">
              {selectedTimer ? (
                <>
                  <button
                    type="button"
                    aria-label={t('unpin_timer_cd')}
                    onClick={handleUnpin}
                    className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container"
                  >
                    <UnpinIcon className="h-5 w-5" />
                  </button>
                  <button
                    type="button"
                    aria-label={t('delete_timer_cd')}
                    onClick={() => setShowDeleteModal(true)}
                    className="flex h-10 w-10 items-center justify-center rounded-full text-error hover:bg-error/10"
                  >
                    <DeleteIcon className="h-5 w-5" />
                  </button>
                </>
              ) : null}
              <button
                type="button"
                aria-label={t('save_timer_cd')}
                onClick={handleSaveClick}
                className="flex h-10 w-10 items-center justify-center rounded-full text-primary hover:bg-primary/10"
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
            <div className="flex items-center justify-between gap-3 py-1">
              <div className="min-w-0">
                <p className="text-base font-semibold text-on-surface">{t('sets_title')}</p>
                <p className="text-xs text-on-surface-variant">{t('sets_subtitle')}</p>
              </div>
              <div className="flex items-center gap-2">
                <StepperButton
                  label={t('decrease_cd', t('sets_title'))}
                  onClick={() => setSets((v) => clamp(v - 1, 1, 99))}
                  disabled={sets <= 1}
                >
                  <RemoveIcon className="h-5 w-5" />
                </StepperButton>
                <span className="font-mono-tnum min-w-12 text-center text-2xl font-bold text-on-surface">
                  {sets}
                </span>
                <StepperButton
                  label={t('increase_cd', t('sets_title'))}
                  onClick={() => setSets((v) => clamp(v + 1, 1, 99))}
                  disabled={sets >= 99}
                >
                  <AddIcon className="h-5 w-5" />
                </StepperButton>
              </div>
            </div>

            <hr className="my-3 border-outline-variant/25" />

            {/* Work */}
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

            <hr className="my-3 border-outline-variant/25" />

            {/* Rest */}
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

            <hr className="my-3 border-outline-variant/25" />

            {/* Optional Cool Down */}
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
                className="flex min-h-12 w-full items-center gap-2 rounded-2xl border border-dashed border-outline-variant/70 px-3 text-left text-xs font-medium text-on-surface-variant transition-colors hover:bg-surface-container-high"
              >
                <AddIcon className="h-4 w-4 text-phase-cooldown" />
                <span>{t('add_cool_down_cta')}</span>
              </button>
            )}
          </div>
        </section>
      </div>

      {/* Snackbar */}
      {snackbarMessage ? (
        <div
          role="status"
          aria-live="polite"
          className="fixed bottom-40 left-1/2 z-30 -translate-x-1/2 rounded-full bg-inverse-surface px-5 py-2.5 text-sm font-medium text-inverse-on-surface"
        >
          {snackbarMessage}
        </div>
      ) : null}

      {/* Floating Start Extended FAB */}
      <div className="pointer-events-none fixed inset-x-0 bottom-[calc(5.25rem+env(safe-area-inset-bottom,0px))] z-20 mx-auto flex max-w-[520px] justify-center px-4">
        <button
          type="button"
          onClick={handleStart}
          className="pointer-events-auto flex min-h-14 items-center gap-2 rounded-full bg-primary-container px-7 text-base font-semibold text-on-primary-container transition-transform active:scale-[0.98]"
        >
          <PlayIcon className="h-6 w-6" />
          <span className="font-mono-tnum">
            {t('start_with_duration', formatDurationSeconds(totalDurationSeconds))}
          </span>
        </button>
      </div>

      {/* Modals */}
      <SaveTimerModal
        open={showSaveModal}
        initialName=""
        sets={sets}
        workSeconds={workSeconds}
        restSeconds={restSeconds}
        onDismiss={() => setShowSaveModal(false)}
        onSave={handleSaveNew}
      />

      <ModalDialog
        open={showDeleteModal && selectedTimer !== null}
        onClose={() => setShowDeleteModal(false)}
        ariaLabelledBy={deleteTitleId}
      >
        <div className="flex flex-col gap-4 p-6">
          <div className="flex flex-col gap-1.5">
            <h1 id={deleteTitleId} className="text-xl font-semibold text-on-surface">
              {t('delete_timer_title')}
            </h1>
            <p className="text-sm text-on-surface-variant">
              {t('delete_timer_message', selectedTimer?.name ?? '')}
            </p>
          </div>
          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              autoFocus
              onClick={() => setShowDeleteModal(false)}
              className="min-h-12 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
            <button
              type="button"
              onClick={handleConfirmDelete}
              className="min-h-12 rounded-full bg-error px-6 text-sm font-semibold text-on-error"
            >
              {t('action_delete')}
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
          onConfirm={handleConfirmDuration}
        />
      ) : null}
    </div>
  );
}
