import type { IntervalStep } from './models.ts';

/** Resolves the "Up Next" pill title matching Android's ActiveTimerScreen.kt. */
export function resolveUpNextTitle(
  nextStep: IntervalStep,
  phaseLabel: string,
  namedPrepLabel: string,
): string {
  const customName = nextStep.label.trim();
  switch (nextStep.phase) {
    case 'BLOCK':
    case 'WORK':
      return customName.length > 0 ? customName : phaseLabel;
    case 'PREP':
      return customName.length > 0 ? namedPrepLabel : phaseLabel;
    case 'REST':
    case 'COOL_DOWN':
      return phaseLabel;
  }
}
