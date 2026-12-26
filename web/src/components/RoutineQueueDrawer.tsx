import { useEffect, useId, useRef, useState } from 'react';
import type { ActiveTimerState } from '../domain/activeTimerEngine.ts';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatEstimatedDurationSeconds } from '../domain/formatters.ts';
import type { ExpandedWorkout, QueueZoneSection } from '../domain/models.ts';
import { isQueueRangeActive, isQueueRangeCompleted } from '../domain/queueModel.ts';
import { useI18n } from '../i18n/index.tsx';
import {
  CheckCircleIcon,
  CloseIcon,
  ExpandLessIcon,
  ExpandMoreIcon,
  PlayIcon,
} from './Icons.tsx';

interface RoutineQueueDrawerProps {
  open: boolean;
  state: ActiveTimerState;
  workout: ExpandedWorkout;
  onJumpToStep: (stepIndex: number) => void;
  onDismiss: () => void;
}

/**
 * Right-aligned modal side sheet displaying the precomputed workout queue.
 * Supports 3-zone Routines (START / MAIN Rounds / END) AND standalone compound groups,
 * with collapsible sub-items for jumping straight into any sub-exercise.
 */
export function RoutineQueueDrawer({
  open,
  state,
  workout,
  onJumpToStep,
  onDismiss,
}: RoutineQueueDrawerProps) {
  const { t } = useI18n();
  const titleId = useId();
  const dialogRef = useRef<HTMLDialogElement>(null);
  const sheetRef = useRef<HTMLDivElement>(null);
  const activeItemRef = useRef<HTMLButtonElement>(null);
  const [expandedKeys, setExpandedKeys] = useState<Set<string>>(() => new Set());

  const currentStepIdx = state.currentStepIndex;
  const currentStep = workout.steps[currentStepIdx] ?? null;

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open && !dialog.open) {
      // Auto-expand the active compound group on open.
      const autoKeys = new Set<string>();
      workout.queue.forEach((zoneSection, zi) => {
        zoneSection.items.forEach((item, ii) => {
          if (
            item.isExpandable &&
            isQueueRangeActive(item.firstStepIndex, item.lastStepIndex, currentStepIdx)
          ) {
            autoKeys.add(`z${zi}_i${ii}`);
          }
        });
      });
      setExpandedKeys(autoKeys);
      dialog.showModal();
      requestAnimationFrame(() => {
        activeItemRef.current?.scrollIntoView({ block: 'center', behavior: 'instant' });
      });
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open, workout.queue, currentStepIdx]);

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

  const toggleExpand = (key: string) => {
    setExpandedKeys((prev) => {
      const next = new Set(prev);
      if (next.has(key)) next.delete(key);
      else next.add(key);
      return next;
    });
  };

  const badgeText = (() => {
    if (currentStep?.zone === 'START') return t('queue_zone_start');
    if (currentStep?.zone === 'END') return t('queue_zone_end');
    if (currentStep?.zone === 'MAIN' && currentStep.roundIndex !== null) {
      return t('queue_round_badge', currentStep.roundIndex, workout.totalRounds);
    }
    return t('queue_standalone_steps_badge', workout.steps.length);
  })();

  const zoneHeaderLabel = (section: QueueZoneSection): string | null => {
    if (section.zone === 'START') return t('queue_zone_start');
    if (section.zone === 'END') return t('queue_zone_end');
    if (section.zone === 'MAIN' && section.roundIndex !== null) {
      return t('queue_round_header', section.roundIndex);
    }
    return null;
  };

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
            className="animate-drawer-in pt-safe pb-safe flex h-full w-[84vw] max-w-[368px] flex-col gap-3 rounded-l-[28px] border-y border-l border-outline-variant bg-surface-container-high p-4 text-on-surface"
          >
            {/* Header */}
            <div className="flex items-start justify-between gap-2">
              <div className="flex min-w-0 flex-1 flex-col gap-1.5">
                <h1 id={titleId} className="truncate text-lg font-semibold text-on-surface">
                  {t('queue_title_suffix', workout.title)}
                </h1>
                <span className="inline-flex w-fit rounded-full bg-surface-container px-2.5 py-0.5 text-xs font-medium text-primary">
                  {badgeText}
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

            {/* Scrollable Zones List */}
            <div className="flex flex-1 flex-col gap-2 overflow-y-auto pr-0.5">
              {workout.queue.map((zoneSection, zi) => {
                const header = zoneHeaderLabel(zoneSection);
                const isActiveZone = zoneSection.items.some((it) =>
                  isQueueRangeActive(it.firstStepIndex, it.lastStepIndex, currentStepIdx),
                );
                return (
                  <div key={`z${zi}`} className="flex flex-col gap-2">
                    {header ? (
                      <h2
                        className={`px-1 text-xs font-medium tracking-wider uppercase ${
                          zi > 0 ? 'mt-2' : ''
                        } ${isActiveZone ? 'text-primary' : 'text-on-surface-variant'}`}
                      >
                        {header}
                      </h2>
                    ) : null}

                    {zoneSection.items.map((section, ii) => {
                      const sectionKey = `z${zi}_i${ii}`;
                      const isCompleted = isQueueRangeCompleted(
                        section.lastStepIndex,
                        currentStepIdx,
                      );
                      const isActive = isQueueRangeActive(
                        section.firstStepIndex,
                        section.lastStepIndex,
                        currentStepIdx,
                      );
                      const isExpanded = expandedKeys.has(sectionKey);
                      const formattedDur = formatEstimatedDurationSeconds(
                        section.durationSeconds,
                        Boolean(section.isEstimated),
                      );
                      const subtitle =
                        section.kind === 'block'
                          ? section.targetReps
                            ? `${t('reps_badge', section.targetReps)} • ${formattedDur}`
                            : t('queue_standalone_block', formattedDur)
                          : t(
                              'group_items_count_summary',
                              section.subItems.length > 0 ? section.subItems.length : section.sets ?? 1,
                              formattedDur,
                            );
                      const colors = getSemanticColorVars(section.colorKey);

                      return (
                        <div key={sectionKey} className="flex flex-col gap-1.5">
                          <div
                            className={`flex w-full items-center gap-1 rounded-2xl p-1 transition-colors ${
                              isActive
                                ? 'bg-primary-container text-on-primary-container'
                                : isCompleted
                                  ? 'bg-surface-container text-on-surface-variant'
                                  : 'bg-surface-container-low text-on-surface'
                            }`}
                          >
                            <button
                              ref={isActive && !isExpanded ? activeItemRef : undefined}
                              type="button"
                              onClick={() => {
                                if (!isActive) {
                                  onJumpToStep(section.firstStepIndex);
                                }
                                onDismiss();
                              }}
                              className="flex min-w-0 flex-1 items-center gap-2.5 rounded-xl p-2 text-left"
                            >
                              {isCompleted ? (
                                <CheckCircleIcon className="h-[18px] w-[18px] shrink-0 text-primary" />
                              ) : (
                                <span
                                  className="h-2.5 w-2.5 shrink-0 rounded-full"
                                  style={{
                                    backgroundColor: isActive ? 'currentColor' : colors.accentVar,
                                  }}
                                  aria-hidden="true"
                                />
                              )}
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
                              {isActive && !section.isExpandable ? (
                                <PlayIcon className="h-5 w-5 shrink-0" />
                              ) : null}
                            </button>

                            {section.isExpandable ? (
                              <button
                                type="button"
                                aria-expanded={isExpanded}
                                aria-label={
                                  isExpanded
                                    ? t('queue_collapse_cd', section.name)
                                    : t('queue_expand_cd', section.name)
                                }
                                onClick={() => toggleExpand(sectionKey)}
                                className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full hover:bg-black/10"
                              >
                                {isExpanded ? (
                                  <ExpandLessIcon className="h-5 w-5" />
                                ) : (
                                  <ExpandMoreIcon className="h-5 w-5" />
                                )}
                              </button>
                            ) : null}
                          </div>

                          {section.isExpandable && isExpanded ? (
                            <div className="ml-4 flex flex-col gap-1 border-l-2 border-outline-variant/40 pl-3">
                              {section.subItems.map((sub) => {
                                const subDone = isQueueRangeCompleted(
                                  sub.lastStepIndex,
                                  currentStepIdx,
                                );
                                const subActive = isQueueRangeActive(
                                  sub.firstStepIndex,
                                  sub.lastStepIndex,
                                  currentStepIdx,
                                );
                                const subColors = getSemanticColorVars(sub.colorKey);
                                return (
                                  <button
                                    key={sub.key}
                                    ref={subActive ? activeItemRef : undefined}
                                    type="button"
                                    onClick={() => {
                                      if (!subActive) {
                                        onJumpToStep(sub.firstStepIndex);
                                      }
                                      onDismiss();
                                    }}
                                    className={`flex min-h-10 w-full items-center gap-2 rounded-xl px-2.5 py-1.5 text-left text-xs transition-colors ${
                                      subActive
                                        ? 'bg-primary/20 font-semibold text-primary'
                                        : subDone
                                          ? 'text-on-surface-variant hover:bg-surface-container'
                                          : 'text-on-surface hover:bg-surface-container'
                                    }`}
                                  >
                                    {subDone ? (
                                      <CheckCircleIcon className="h-4 w-4 shrink-0 text-primary" />
                                    ) : (
                                      <span
                                        className="h-2 w-2 shrink-0 rounded-full"
                                        style={{ backgroundColor: subColors.accentVar }}
                                        aria-hidden="true"
                                      />
                                    )}
                                    <span className="min-w-0 flex-1 truncate">{sub.name}</span>
                                    <span className="font-mono-tnum shrink-0 opacity-80">
                                      {sub.targetReps ? `${t('reps_badge', sub.targetReps)} · ` : ''}
                                      {formatEstimatedDurationSeconds(
                                        sub.durationSeconds,
                                        Boolean(sub.isEstimated),
                                      )}
                                    </span>
                                  </button>
                                );
                              })}
                            </div>
                          ) : null}
                        </div>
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
