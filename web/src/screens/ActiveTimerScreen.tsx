import { useEffect, useId, useMemo, useState } from 'react';
import type { BackInterceptor } from '../App.tsx';
import {
  CheckCircleIcon,
  CheckIcon,
  CloseIcon,
  PauseIcon,
  PlayIcon,
  QueueIcon,
  ReplayIcon,
  SkipNextIcon,
  SkipPrevIcon,
  StopIcon,
} from '../components/Icons.tsx';
import { ModalDialog } from '../components/ModalDialog.tsx';
import { RoutineQueueDrawer } from '../components/RoutineQueueDrawer.tsx';
import { useApp } from '../context/AppContext.tsx';
import {
  getActualStepSeconds,
  getActualTotalDurationSeconds,
  getCurrentStep,
  getDisplayStepSeconds,
  getDisplayTotalRemainingSeconds,
  getNextStep,
  getStepRemainingFraction,
  hasRemainingEstimatedSteps,
  isTimerActive,
  type ActiveTimerState,
} from '../domain/activeTimerEngine.ts';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatDurationSeconds, formatEstimatedDurationSeconds } from '../domain/formatters.ts';
import { BUILTIN_BLOCK_TYPES, type ExpandedWorkout, type IntervalStep } from '../domain/models.ts';
import {
  formatStepSubtitle,
  formatStepTitle,
  resolveUpNextTitle,
} from '../domain/upNext.ts';
import { computeWorkoutSummaryCounts } from '../domain/workoutExpander.ts';
import { useI18n } from '../i18n/index.tsx';

interface ActiveTimerScreenProps {
  onExitedOrDone: () => void;
  registerBackInterceptor: (handler: BackInterceptor | null) => void;
}

const RING_SIZE = 272;
const STROKE_WIDTH = 14;
const RADIUS = (RING_SIZE - STROKE_WIDTH) / 2;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

function builtInLabelKey(blockTypeId: string) {
  switch (blockTypeId) {
    case 'builtin:work':
      return 'phase_work' as const;
    case 'builtin:rest':
      return 'phase_rest' as const;
    case 'builtin:prep':
      return 'phase_preparation' as const;
    case 'builtin:cooldown':
      return 'phase_cool_down' as const;
    case 'builtin:transition':
    default:
      return 'phase_transition' as const;
  }
}

function resolveBadgeLabel(step: IntervalStep, t: ReturnType<typeof useI18n>['t']): string {
  if (step.customBadgeLabel && step.customBadgeLabel.trim().length > 0) {
    return step.customBadgeLabel.toUpperCase();
  }
  return t(builtInLabelKey(step.blockTypeId)).toUpperCase();
}

export function ActiveTimerScreen({
  onExitedOrDone,
  registerBackInterceptor,
}: ActiveTimerScreenProps) {
  const { t } = useI18n();
  const { activeState, settings, sessionController } = useApp();
  const exitTitleId = useId();

  const [showExitModal, setShowExitModal] = useState(false);
  const [showQueueDrawer, setShowQueueDrawer] = useState(false);
  const [smoothFraction, setSmoothFraction] = useState<number>(() =>
    getStepRemainingFraction(activeState),
  );

  const workout = activeState.workout;
  const currentStep = getCurrentStep(activeState);
  const nextStep = getNextStep(activeState);
  const active = isTimerActive(activeState);

  useEffect(() => {
    if (activeState.status === 'IDLE') {
      onExitedOrDone();
    }
  }, [activeState.status, onExitedOrDone]);

  useEffect(() => {
    registerBackInterceptor(() => {
      if (showQueueDrawer) {
        setShowQueueDrawer(false);
        return true;
      }
      if (active) {
        setShowExitModal(true);
        return true;
      }
      return false;
    });
    return () => registerBackInterceptor(null);
  }, [registerBackInterceptor, showQueueDrawer, active]);

  // Smooth 60fps ring interpolation while running (respects prefers-reduced-motion).
  useEffect(() => {
    const step = getCurrentStep(activeState);
    if (!step) {
      setSmoothFraction(0);
      return;
    }
    if (step.manualAdvance) {
      setSmoothFraction(1);
      return;
    }
    if (step.durationMs <= 0) {
      setSmoothFraction(0);
      return;
    }

    if (activeState.status !== 'RUNNING' || activeState.phaseEndRealtimeMs === null) {
      setSmoothFraction(getStepRemainingFraction(activeState));
      return;
    }

    const reducedMotion = window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
    if (reducedMotion) {
      setSmoothFraction(getStepRemainingFraction(activeState));
      return;
    }

    let rafId = 0;
    const endMs = activeState.phaseEndRealtimeMs;
    const durationMs = step.durationMs;

    const frame = () => {
      const remaining = Math.max(0, endMs - Date.now());
      setSmoothFraction(Math.min(1, Math.max(0, remaining / durationMs)));
      rafId = requestAnimationFrame(frame);
    };

    rafId = requestAnimationFrame(frame);
    return () => cancelAnimationFrame(rafId);
  }, [activeState]);

  // Desktop keyboard shortcuts (disabled when modals/drawers are open).
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (showExitModal || showQueueDrawer || !active) return;
      if (e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement) return;

      switch (e.code) {
        case 'Space':
          e.preventDefault();
          sessionController.togglePauseResume();
          break;
        case 'ArrowLeft':
          e.preventDefault();
          sessionController.previousInterval();
          break;
        case 'ArrowRight':
          e.preventDefault();
          sessionController.nextInterval();
          break;
        case 'KeyR':
          e.preventDefault();
          sessionController.restartInterval();
          break;
        case 'KeyQ':
          if (workout?.hasQueue) {
            e.preventDefault();
            setShowQueueDrawer(true);
          }
          break;
        case 'Escape':
          e.preventDefault();
          setShowExitModal(true);
          break;
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [showExitModal, showQueueDrawer, active, workout, sessionController]);

  const subtitleFormatters = useMemo(
    () => ({
      standaloneBlock: t('active_standalone_block'),
      setOf: (i: number, n: number) => t('active_set_subtitle', i, n),
      stepOf: (i: number, n: number) => t('active_step_subtitle', i, n),
    }),
    [t],
  );

  if (activeState.status === 'COMPLETED' && workout) {
    return (
      <WorkoutCompleteView
        workout={workout}
        activeState={activeState}
        onDone={() => {
          sessionController.stop();
          onExitedOrDone();
        }}
        onRepeat={() => sessionController.repeatLastWorkout()}
      />
    );
  }

  if (!workout || !currentStep) {
    return null;
  }

  const colors = getSemanticColorVars(currentStep.colorKey);
  const badgeLabel = resolveBadgeLabel(currentStep, t);

  const topSubtitle = (() => {
    if (currentStep.zone === 'START') {
      return t('active_zone_start_subtitle', workout.title);
    }
    if (currentStep.zone === 'END') {
      return t('active_zone_end_subtitle', workout.title);
    }
    if (
      currentStep.zone === 'MAIN' &&
      currentStep.roundIndex !== null &&
      currentStep.totalRounds !== null
    ) {
      return t('active_round_subtitle', workout.title, currentStep.roundIndex, currentStep.totalRounds);
    }
    return workout.title.trim() || t('quick_timer_default_name');
  })();

  const exerciseTitle = formatStepTitle(
    currentStep,
    workout.title.trim() || t('quick_timer_default_name'),
  );
  const stepSubtitle = formatStepSubtitle(currentStep, badgeLabel, subtitleFormatters);

  let nextText: string;
  if (nextStep) {
    const nextBadge = resolveBadgeLabel(nextStep, t);
    const nextTitle = resolveUpNextTitle(nextStep, nextBadge, (name) =>
      t('active_up_next_prep_named', name),
    );
    const nextDur = formatEstimatedDurationSeconds(
      nextStep.durationSeconds,
      Boolean(nextStep.manualAdvance),
    );
    nextText = nextStep.targetReps
      ? t('active_up_next_reps', nextTitle, nextStep.targetReps, nextDur)
      : t('active_up_next', nextTitle, nextDur);
  } else {
    nextText = t('active_final_interval');
  }

  const dashOffset = CIRCUMFERENCE * (1 - smoothFraction);
  const isPaused = activeState.status === 'PAUSED';
  const centerTapEnabled = settings.centerTapAction !== 'NONE';
  const remainingEstimated = hasRemainingEstimatedSteps(activeState);
  const needsManualDoneButton =
    Boolean(currentStep.manualAdvance) &&
    !settings.showPrevNextButtons &&
    settings.centerTapAction !== 'NEXT_INTERVAL';

  return (
    <div className="pt-safe pb-safe flex min-h-dvh flex-1 flex-col justify-between bg-background px-4 py-3">
      {/* 1. Minimal Top Bar */}
      <header className="flex min-h-12 items-center justify-between gap-2">
        <button
          type="button"
          aria-label={t('exit_timer_confirm')}
          onClick={() => setShowExitModal(true)}
          className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full text-on-surface hover:bg-surface-container"
        >
          <CloseIcon className="h-6 w-6" />
        </button>

        <p className="min-w-0 flex-1 truncate px-2 text-center text-xs font-medium text-on-surface-variant">
          {topSubtitle}
        </p>

        {workout.hasQueue ? (
          <button
            type="button"
            aria-label={t('active_queue_cd')}
            onClick={() => setShowQueueDrawer(true)}
            className="flex min-h-10 shrink-0 items-center gap-1.5 rounded-full bg-surface-container-high px-3 text-on-surface hover:bg-surface-container-highest"
          >
            <QueueIcon className="h-[18px] w-[18px]" />
            <span className="font-mono-tnum text-xs font-semibold">
              {currentStep.index + 1}/{workout.steps.length}
            </span>
          </button>
        ) : (
          <div className="h-12 w-12 shrink-0" aria-hidden="true" />
        )}
      </header>

      {/* 2. Phase Badge + Exercise Header + Circular Ring + Up Next Pill */}
      <section className="flex flex-1 flex-col items-center justify-center gap-5 py-4">
        <div className="flex flex-col items-center gap-1.5 text-center">
          <div className="flex items-center gap-2">
            <span
              className="inline-flex items-center gap-1.5 rounded-full px-3.5 py-1.5 text-xs font-semibold tracking-wider transition-colors duration-200"
              style={{
                backgroundColor: colors.containerVar,
                color: colors.onContainerVar,
              }}
            >
              <span
                className="h-2 w-2 rounded-full transition-colors duration-200"
                style={{ backgroundColor: colors.accentVar }}
                aria-hidden="true"
              />
              {badgeLabel}
            </span>

            {isPaused ? (
              <span className="rounded-full bg-surface-container-highest px-2.5 py-1 text-[11px] font-semibold tracking-wider text-on-surface">
                {t('status_paused')}
              </span>
            ) : null}
          </div>

          <h1 className="max-w-sm text-[28px] leading-9 font-normal text-on-surface">
            {exerciseTitle}
          </h1>
          <p className="text-sm font-semibold text-on-surface-variant">{stepSubtitle}</p>
          {currentStep.targetReps && currentStep.targetReps >= 1 ? (
            <span className="mt-0.5 inline-flex items-center rounded-full bg-surface-container-high px-4 py-1 text-base font-bold text-primary">
              {t('reps_badge', currentStep.targetReps)}
            </span>
          ) : null}
        </div>

        {/* Interactive Circular Countdown Ring */}
        <button
          type="button"
          disabled={!centerTapEnabled}
          onClick={() => sessionController.handleCenterTap()}
          aria-label={isPaused ? t('action_resume') : t('action_pause')}
          className={`relative flex h-[272px] w-[272px] items-center justify-center rounded-full focus:outline-none focus-visible:ring-2 focus-visible:ring-primary ${
            centerTapEnabled ? 'cursor-pointer active:scale-[0.99]' : 'cursor-default'
          }`}
        >
          <svg
            width={RING_SIZE}
            height={RING_SIZE}
            viewBox={`0 0 ${RING_SIZE} ${RING_SIZE}`}
            className="-rotate-90"
            aria-hidden="true"
          >
            <circle
              cx={RING_SIZE / 2}
              cy={RING_SIZE / 2}
              r={RADIUS}
              fill="none"
              stroke="var(--color-surface-container)"
              strokeWidth={STROKE_WIDTH}
            />
            <circle
              cx={RING_SIZE / 2}
              cy={RING_SIZE / 2}
              r={RADIUS}
              fill="none"
              stroke={colors.accentVar}
              strokeWidth={STROKE_WIDTH}
              strokeLinecap="round"
              strokeDasharray={CIRCUMFERENCE}
              strokeDashoffset={dashOffset}
              style={{ transition: 'stroke 220ms cubic-bezier(0.2, 0, 0, 1)' }}
            />
          </svg>

          <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center gap-1 px-6">
            <span className="font-mono-tnum text-[56px] leading-[64px] font-bold tracking-tight text-on-surface">
              {formatDurationSeconds(getDisplayStepSeconds(activeState))}
            </span>
            <span className="font-mono-tnum text-base font-semibold text-on-surface-variant">
              {formatEstimatedDurationSeconds(
                getDisplayTotalRemainingSeconds(activeState),
                remainingEstimated,
              )}
            </span>
          </div>
        </button>

        {/* Up Next Pill */}
        <div className="max-w-sm rounded-[20px] bg-surface-container-low px-4 py-2 text-center text-xs font-medium text-on-surface-variant">
          {nextText}
        </div>
      </section>

      {/* 3. Customizable Transport Controls + Subtle Desktop Shortcut Hint */}
      <footer className="flex flex-col items-center gap-3 pb-2">
        {needsManualDoneButton ? (
          <button
            type="button"
            onClick={() => sessionController.nextInterval()}
            className="flex min-h-12 items-center gap-2 rounded-full bg-primary-container px-7 text-sm font-semibold text-on-primary-container transition-transform active:scale-95"
          >
            <CheckIcon className="h-5 w-5" />
            <span>{t('active_manual_done_cta')}</span>
          </button>
        ) : null}
        <div className="flex w-full items-center justify-center gap-3">
          {settings.showStopButton ? (
            <button
              type="button"
              aria-label={t('action_stop')}
              onClick={() => setShowExitModal(true)}
              className="flex h-12 w-12 items-center justify-center rounded-full bg-surface-container-high text-on-surface transition-transform hover:bg-surface-container-highest active:scale-95"
            >
              <StopIcon className="h-6 w-6" />
            </button>
          ) : null}

          {settings.showPrevNextButtons ? (
            <button
              type="button"
              aria-label={t('active_prev_cd')}
              onClick={() => sessionController.previousInterval()}
              className="flex h-12 w-12 items-center justify-center rounded-full bg-surface-container-high text-on-surface transition-transform hover:bg-surface-container-highest active:scale-95"
            >
              <SkipPrevIcon className="h-6 w-6" />
            </button>
          ) : null}

          <button
            type="button"
            aria-label={isPaused ? t('action_resume') : t('action_pause')}
            onClick={() => sessionController.togglePauseResume()}
            className="flex h-[72px] w-[72px] items-center justify-center rounded-full bg-primary-container text-on-primary-container transition-transform active:scale-95"
          >
            {isPaused ? <PlayIcon className="h-9 w-9" /> : <PauseIcon className="h-9 w-9" />}
          </button>

          {settings.showPrevNextButtons ? (
            <button
              type="button"
              aria-label={t('active_next_cd')}
              onClick={() => sessionController.nextInterval()}
              className="flex h-12 w-12 items-center justify-center rounded-full bg-surface-container-high text-on-surface transition-transform hover:bg-surface-container-highest active:scale-95"
            >
              <SkipNextIcon className="h-6 w-6" />
            </button>
          ) : null}

          {settings.showRestartButton ? (
            <button
              type="button"
              aria-label={t('active_restart_cd')}
              onClick={() => sessionController.restartInterval()}
              className="flex h-12 w-12 items-center justify-center rounded-full bg-surface-container-high text-on-surface transition-transform hover:bg-surface-container-highest active:scale-95"
            >
              <ReplayIcon className="h-6 w-6" />
            </button>
          ) : null}
        </div>

        <p className="hidden text-[11px] text-on-surface-variant/65 sm:block">
          {t('keyboard_hint')}
        </p>
      </footer>

      {/* Routine Queue Drawer */}
      {workout.hasQueue ? (
        <RoutineQueueDrawer
          open={showQueueDrawer}
          state={activeState}
          workout={workout}
          onJumpToStep={(idx) => sessionController.jumpToStep(idx)}
          onDismiss={() => setShowQueueDrawer(false)}
        />
      ) : null}

      {/* Exit Confirmation Modal */}
      <ModalDialog
        open={showExitModal}
        onClose={() => setShowExitModal(false)}
        ariaLabelledBy={exitTitleId}
      >
        <div className="flex flex-col gap-4 p-6">
          <div className="flex flex-col gap-1.5">
            <h1 id={exitTitleId} className="text-xl font-semibold text-on-surface">
              {t('exit_timer_title')}
            </h1>
            <p className="text-sm text-on-surface-variant">{t('exit_timer_message')}</p>
          </div>
          <div className="flex items-center justify-end gap-2">
            <button
              type="button"
              autoFocus
              onClick={() => setShowExitModal(false)}
              className="min-h-12 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('exit_timer_keep_going')}
            </button>
            <button
              type="button"
              onClick={() => {
                setShowExitModal(false);
                sessionController.stop();
                onExitedOrDone();
              }}
              className="min-h-12 rounded-full bg-error px-6 text-sm font-semibold text-on-error"
            >
              {t('exit_timer_confirm')}
            </button>
          </div>
        </div>
      </ModalDialog>
    </div>
  );
}

function WorkoutCompleteView({
  workout,
  activeState,
  onDone,
  onRepeat,
}: {
  workout: ExpandedWorkout;
  activeState: ActiveTimerState;
  onDone: () => void;
  onRepeat: () => void;
}) {
  const { t } = useI18n();

  const { distinctElements, workSets } = useMemo(
    () => computeWorkoutSummaryCounts(workout),
    [workout],
  );

  const actualTotalSeconds = getActualTotalDurationSeconds(activeState);

  const breakdownRows = useMemo(() => {
    const byType = new Map<
      string,
      { label: string; colorKey: IntervalStep['colorKey']; seconds: number; isBuiltIn: boolean }
    >();
    for (let idx = 0; idx < workout.steps.length; idx += 1) {
      const step = workout.steps[idx];
      const stepSec = getActualStepSeconds(activeState, idx);
      const existing = byType.get(step.blockTypeId);
      if (existing) {
        existing.seconds += stepSec;
      } else {
        byType.set(step.blockTypeId, {
          label: resolveBadgeLabel(step, t),
          colorKey: step.colorKey,
          seconds: stepSec,
          isBuiltIn: BUILTIN_BLOCK_TYPES.some((bt) => bt.id === step.blockTypeId),
        });
      }
    }
    const builtInOrder = new Map(BUILTIN_BLOCK_TYPES.map((bt, idx) => [bt.id, idx]));
    return Array.from(byType.entries()).sort(([aId, a], [bId, b]) => {
      if (a.isBuiltIn && b.isBuiltIn) {
        return (builtInOrder.get(aId) ?? 99) - (builtInOrder.get(bId) ?? 99);
      }
      if (a.isBuiltIn) return -1;
      if (b.isBuiltIn) return 1;
      return a.label.localeCompare(b.label);
    });
  }, [workout.steps, activeState, t]);

  const title = workout.title.trim() || t('quick_timer_default_name');
  const subtitle = workout.hasMainZone
    ? t(
        'workout_complete_subtitle_group',
        title,
        workout.totalRounds === 1
          ? t('round_singular', workout.totalRounds)
          : t('round_plural', workout.totalRounds),
      )
    : title;

  return (
    <div className="pt-safe pb-safe flex min-h-dvh flex-1 flex-col justify-between bg-background px-4 py-3">
      <div className="flex justify-end">
        <button
          type="button"
          aria-label={t('action_done')}
          onClick={onDone}
          className="flex h-12 w-12 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container"
        >
          <CloseIcon className="h-6 w-6" />
        </button>
      </div>

      <div className="flex flex-1 flex-col items-center justify-center gap-5 py-4">
        <div className="flex h-20 w-20 items-center justify-center rounded-full bg-phase-work-container text-phase-on-work-container">
          <CheckCircleIcon className="h-11 w-11" />
        </div>

        <div className="text-center">
          <h1 className="text-[28px] leading-9 font-normal text-on-surface">
            {t('workout_complete_title')}
          </h1>
          <p className="mt-1 text-sm text-on-surface-variant">{subtitle}</p>
        </div>

        {/* Summary Card */}
        <div className="grid w-full grid-cols-3 divide-x divide-surface-container-high rounded-3xl bg-surface-container p-4 text-center">
          <div>
            <p className="font-mono-tnum text-xl font-bold text-primary">
              {formatDurationSeconds(actualTotalSeconds)}
            </p>
            <p className="mt-0.5 text-xs text-on-surface-variant">
              {t('workout_complete_total_time')}
            </p>
          </div>
          <div>
            <p className="font-mono-tnum text-xl font-bold text-on-surface">{distinctElements}</p>
            <p className="mt-0.5 text-xs text-on-surface-variant">{t('workout_complete_items')}</p>
          </div>
          <div>
            <p className="font-mono-tnum text-xl font-bold text-on-surface">{workSets}</p>
            <p className="mt-0.5 text-xs text-on-surface-variant">{t('workout_complete_sets')}</p>
          </div>
        </div>

        {/* Dynamic Breakdown Card */}
        <div className="flex w-full flex-col gap-3 rounded-3xl bg-surface-container-low p-4">
          {breakdownRows.map(([typeId, row]) => {
            const colors = getSemanticColorVars(row.colorKey);
            return (
              <div key={typeId} className="flex items-center justify-between text-sm">
                <div className="flex items-center gap-2">
                  <span
                    className="h-2.5 w-2.5 rounded-full"
                    style={{ backgroundColor: colors.accentVar }}
                    aria-hidden="true"
                  />
                  <span className="text-on-surface">{row.label}</span>
                </div>
                <span
                  className="font-mono-tnum font-semibold"
                  style={{ color: colors.accentVar }}
                >
                  {formatDurationSeconds(row.seconds)}
                </span>
              </div>
            );
          })}
        </div>
      </div>

      <div className="flex flex-col gap-2 pb-2">
        <button
          type="button"
          onClick={onDone}
          className="min-h-14 w-full rounded-full bg-primary-container text-sm font-semibold text-on-primary-container"
        >
          {t('action_done')}
        </button>
        <button
          type="button"
          onClick={onRepeat}
          className="flex min-h-12 w-full items-center justify-center gap-2 rounded-full bg-surface-container-high text-sm font-semibold text-on-surface hover:bg-surface-container-highest"
        >
          <ReplayIcon className="h-5 w-5" />
          <span>{t('workout_repeat')}</span>
        </button>
      </div>
    </div>
  );
}
