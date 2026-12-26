import type { IntervalStep } from './models.ts';

/** Formats the active step primary title (h1) deterministically from structural names. */
export function formatStepTitle(step: IntervalStep, fallbackTitle: string): string {
  const parts = [step.groupName, step.subGroupName].filter((s): s is string =>
    Boolean(s && s.trim().length > 0),
  );
  const blockName = step.blockName.trim();

  if (parts.length === 0) {
    return blockName || fallbackTitle;
  }
  if (parts.length === 1) {
    return blockName ? `${parts[0]} - ${blockName}` : parts[0];
  }
  return blockName ? `${parts[0]} - ${parts[1]} (${blockName})` : `${parts[0]} - ${parts[1]}`;
}

export interface StepSubtitleFormatters {
  standaloneBlock: string;
  setOf: (index: number, total: number) => string;
  stepOf: (index: number, total: number) => string;
}

/** Formats the adaptive progress subtitle beneath the active step title. */
export function formatStepSubtitle(
  step: IntervalStep,
  badgeLabel: string,
  formatters: StepSubtitleFormatters,
): string {
  if (step.origin === 'STANDALONE_BLOCK') return formatters.standaloneBlock;
  if (step.origin === 'GROUP_START' || step.origin === 'GROUP_END') return badgeLabel;

  const segments: string[] = [];
  if (step.outerSetIndex !== null && step.outerTotalSets !== null && step.outerTotalSets > 1) {
    segments.push(formatters.setOf(step.outerSetIndex, step.outerTotalSets));
  }
  if (
    step.outerStepUnitIndex !== null &&
    step.outerTotalStepUnits !== null &&
    step.outerTotalStepUnits > 1
  ) {
    segments.push(formatters.stepOf(step.outerStepUnitIndex, step.outerTotalStepUnits));
  }

  const hideRedundantInnerSingleSet =
    step.outerTotalSets !== null && step.outerTotalSets > 1 && step.totalSets === 1;
  if (
    step.setIndex !== null &&
    step.totalSets !== null &&
    !hideRedundantInnerSingleSet &&
    (step.totalSets > 1 || (step.totalStepUnits ?? 0) <= 1)
  ) {
    segments.push(formatters.setOf(step.setIndex, step.totalSets));
  }

  if (step.stepUnitIndex !== null && step.totalStepUnits !== null && step.totalStepUnits > 1) {
    segments.push(formatters.stepOf(step.stepUnitIndex, step.totalStepUnits));
  }

  return segments.length > 0 ? segments.join(' • ') : badgeLabel;
}

/** Formats the "Up Next" pill title for a v2 IntervalStep. */
export function resolveUpNextTitle(
  nextStep: IntervalStep,
  nextBadgeLabel: string,
  prepNamedFormatter: (name: string) => string,
): string {
  if (nextStep.origin === 'GROUP_START' && nextStep.blockTypeId === 'builtin:prep') {
    const target = formatStepTitle(nextStep, '').trim();
    return target.length > 0 ? prepNamedFormatter(target) : nextBadgeLabel;
  }
  if (nextStep.role === 'REST' && nextStep.blockName.trim().length === 0) {
    return nextBadgeLabel;
  }
  return formatStepTitle(nextStep, nextBadgeLabel);
}
