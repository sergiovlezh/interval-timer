import { useEffect, useId, useMemo, useRef } from 'react';
import type { ActiveTimerState } from '../domain/activeTimerEngine.ts';
import { formatDurationSeconds } from '../domain/formatters.ts';
import type { ExpandedWorkout, RoutineGroup } from '../domain/models.ts';
import { buildQueueRounds } from '../domain/queueModel.ts';
import { useI18n } from '../i18n/index.tsx';
import { CheckCircleIcon, CloseIcon, PlayIcon } from './Icons.tsx';

interface RoutineQueueDrawerProps {
  open: boolean;
  state: ActiveTimerState;
  workout: ExpandedWorkout;
  group: RoutineGroup | null;
  onJumpToStep: (stepIndex: number) => void;
  onDismiss: () => void;
}

/**
 * Right-aligned modal side sheet displaying the Routine Queue.
 * Uses native `<dialog>` opened via `showModal()` per Modern Web Guidance
 * (with Safari click-outside fallback and auto-scroll to the active section).
 */
export function RoutineQueueDrawer({
  open,
  state,
  workout,
  group,
  onJumpToStep,
  onDismiss,
}: RoutineQueueDrawerProps) {
  const { t } = useI18n();
  const titleId = useId();
  const dialogRef = useRef<HTMLDialogElement>(null);
  const sheetRef = useRef<HTMLDivElement>(null);
  const activeItemRef = useRef<HTMLButtonElement>(null);

  const currentStep = workout.steps[state.currentStepIndex] ?? null;
  const currentRound = currentStep?.roundIndex ?? 1;
  const currentItemIdx = currentStep?.itemIndex ?? 0;

  const rounds = useMemo(() => buildQueueRounds(workout, group), [workout, group]);
  const showRoundHeaders = rounds.length > 1;

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open && !dialog.open) {
      dialog.showModal();
      requestAnimationFrame(() => {
        activeItemRef.current?.scrollIntoView({ block: 'center', behavior: 'instant' });
      });
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  // Light-dismiss when tapping outside the side sheet.
  useEffect(() => {
    const dialog = dialogRef.current;
    const sheet = sheetRef.current;
    if (!dialog || !sheet) return;
    const handleClick = (e: MouseEvent) => {
      if (!sheet.contains(e.target as Node)) {
        onDismiss();
      }
    };
    dialog.addEventListener('click', handleClick);
    return () => dialog.removeEventListener('click', handleClick);
  }, [onDismiss]);

  return (
    <dialog
      ref={dialogRef}
      aria-labelledby={titleId}
      onClose={() => {
        if (dialogRef.current) dialogRef.current.returnValue = '';
        onDismiss();
      }}
      className="fixed inset-0 m-0 h-dvh max-h-none w-screen max-w-none bg-transparent p-0"
    >
      {open ? (
        <div className="flex h-full w-full justify-end">
          <div
            ref={sheetRef}
            className="animate-drawer-in pt-safe pb-safe flex h-full w-[82vw] max-w-[360px] flex-col gap-3 rounded-l-[28px] border-y border-l border-outline-variant bg-surface-container-high p-4 text-on-surface"
          >
            {/* Header */}
            <div className="flex items-start justify-between gap-2">
              <div className="flex min-w-0 flex-1 flex-col gap-1.5">
                <h1 id={titleId} className="truncate text-lg font-semibold text-on-surface">
                  {t('queue_title_suffix', workout.title)}
                </h1>
                <span className="inline-flex w-fit rounded-full bg-surface-container px-2.5 py-0.5 text-xs font-medium text-primary">
                  {t('queue_round_badge', currentRound, workout.totalRounds)}
                </span>
                <p className="text-xs text-on-surface-variant">{t('queue_tap_hint')}</p>
              </div>
              <button
                type="button"
                aria-label={t('queue_close_cd')}
                onClick={onDismiss}
                className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-highest"
              >
                <CloseIcon className="h-5 w-5" />
              </button>
            </div>

            {/* Scrollable Rounds List */}
            <div className="flex flex-1 flex-col gap-2 overflow-y-auto pr-0.5">
              {rounds.map((roundGroup, roundPos) => {
                const isCurrentRound = roundGroup.roundIndex === currentRound;
                return (
                  <div key={roundGroup.roundIndex} className="flex flex-col gap-2">
                    {showRoundHeaders ? (
                      <h2
                        className={`px-1 text-xs font-medium tracking-wider uppercase ${
                          roundPos > 0 ? 'mt-2' : ''
                        } ${isCurrentRound ? 'text-primary' : 'text-on-surface-variant'}`}
                      >
                        {t('queue_round_header', roundGroup.roundIndex)}
                      </h2>
                    ) : null}

                    {roundGroup.items.map((section) => {
                      const isCompleted =
                        section.roundIndex < currentRound ||
                        (section.roundIndex === currentRound && section.itemIndex < currentItemIdx);
                      const isActive =
                        section.roundIndex === currentRound && section.itemIndex === currentItemIdx;

                      const subtitle =
                        section.metadata.kind === 'block'
                          ? t(
                              'queue_standalone_block',
                              formatDurationSeconds(section.metadata.durationSeconds),
                            )
                          : isActive &&
                              currentStep?.setIndex !== null &&
                              currentStep?.totalSets !== null
                            ? t('active_set_subtitle', currentStep.setIndex, currentStep.totalSets)
                            : t(
                                'group_item_sets_summary',
                                section.metadata.sets,
                                formatDurationSeconds(section.metadata.workSeconds),
                                formatDurationSeconds(section.metadata.restSeconds),
                              );

                      return (
                        <button
                          key={`r${section.roundIndex}_i${section.itemIndex}`}
                          ref={isActive ? activeItemRef : undefined}
                          type="button"
                          onClick={() => {
                            if (!isActive) {
                              onJumpToStep(section.firstStepIndex);
                            }
                            onDismiss();
                          }}
                          className={`flex w-full items-center gap-2.5 rounded-2xl p-3 text-left transition-colors ${
                            isActive
                              ? 'bg-primary-container text-on-primary-container'
                              : isCompleted
                                ? 'bg-surface-container text-on-surface-variant hover:bg-surface-container-highest'
                                : 'bg-surface-container-low text-on-surface hover:bg-surface-container'
                          }`}
                        >
                          {isCompleted ? (
                            <CheckCircleIcon className="h-[18px] w-[18px] shrink-0 text-primary" />
                          ) : null}
                          <div className="min-w-0 flex-1">
                            {isActive ? (
                              <span className="block text-[11px] font-semibold uppercase tracking-wide opacity-90">
                                {t('queue_active_now')}
                              </span>
                            ) : null}
                            <p className="truncate text-sm font-semibold">
                              {section.itemIndex + 1}. {section.name}
                            </p>
                            <p
                              className={`text-xs ${
                                isActive ? 'opacity-85' : 'text-on-surface-variant'
                              }`}
                            >
                              {subtitle}
                            </p>
                          </div>
                          {isActive ? <PlayIcon className="h-5 w-5 shrink-0" /> : null}
                        </button>
                      );
                    })}
                  </div>
                );
              })}
            </div>
          </div>
        </div>
      ) : null}
    </dialog>
  );
}
