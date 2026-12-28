import { millisToDisplaySeconds } from './formatters.ts';
import type { CenterTapAction, ExpandedWorkout, IntervalStep } from './models.ts';

export type TimerStatus = 'IDLE' | 'RUNNING' | 'PAUSED' | 'COMPLETED';

export type TimerCueEvent =
  | { type: 'countdownBeep'; secondsRemaining: number }
  | { type: 'phaseChanged'; step: IntervalStep }
  | { type: 'workoutCompleted'; workout: ExpandedWorkout };

export interface ActiveTimerState {
  status: TimerStatus;
  workout: ExpandedWorkout | null;
  currentStepIndex: number;
  phaseEndRealtimeMs: number | null;
  stepStartRealtimeMs: number | null;
  elapsedInStepMs: number;
  remainingInStepMs: number;
  totalRemainingMs: number;
  lastAnnouncedCountdownSecond: number | null;
  stepActualElapsedMs: number[];
}

export type StartResult =
  | { ok: true; state: ActiveTimerState }
  | { ok: false; reason: 'ACTIVE_SESSION_CONFLICT'; activeWorkoutTitle: string };

export interface Clock {
  elapsedRealtimeMs(): number;
}

export const defaultClock: Clock = {
  elapsedRealtimeMs: () => Date.now(),
};

export const INITIAL_ACTIVE_TIMER_STATE: ActiveTimerState = {
  status: 'IDLE',
  workout: null,
  currentStepIndex: 0,
  phaseEndRealtimeMs: null,
  stepStartRealtimeMs: null,
  elapsedInStepMs: 0,
  remainingInStepMs: 0,
  totalRemainingMs: 0,
  lastAnnouncedCountdownSecond: null,
  stepActualElapsedMs: [],
};

export function getActualStepSeconds(state: ActiveTimerState, stepIndex: number): number {
  return Math.floor(Math.max(0, state.stepActualElapsedMs[stepIndex] ?? 0) / 1000);
}

export function getActualTotalDurationSeconds(state: ActiveTimerState): number {
  let sum = 0;
  for (let i = 0; i < state.stepActualElapsedMs.length; i += 1) {
    sum += getActualStepSeconds(state, i);
  }
  return sum;
}

function addElapsedMs(list: number[], index: number, deltaMs: number): number[] {
  if (deltaMs <= 0 || index < 0 || index >= list.length) return list;
  const next = list.slice();
  next[index] += deltaMs;
  return next;
}

function getCurrentStepLiveElapsedMs(state: ActiveTimerState, nowMs: number): number {
  const step = state.workout?.steps[state.currentStepIndex];
  if (!step) return 0;
  if (step.manualAdvance) {
    return state.status === 'RUNNING'
      ? Math.max(0, nowMs - (state.stepStartRealtimeMs ?? nowMs))
      : Math.max(0, state.elapsedInStepMs);
  }
  if (state.status === 'RUNNING') {
    const rem = Math.max(0, (state.phaseEndRealtimeMs ?? nowMs) - nowMs);
    return Math.max(0, step.durationMs - rem);
  }
  return Math.max(0, step.durationMs - state.remainingInStepMs);
}

export function isTimerActive(state: ActiveTimerState): boolean {
  return state.status === 'RUNNING' || state.status === 'PAUSED';
}

export function getCurrentStep(state: ActiveTimerState): IntervalStep | null {
  return state.workout?.steps[state.currentStepIndex] ?? null;
}

export function getNextStep(state: ActiveTimerState): IntervalStep | null {
  return state.workout?.steps[state.currentStepIndex + 1] ?? null;
}

export function getDisplayStepSeconds(state: ActiveTimerState): number {
  if (getCurrentStep(state)?.manualAdvance) {
    return Math.floor(Math.max(0, state.elapsedInStepMs) / 1000);
  }
  return millisToDisplaySeconds(state.remainingInStepMs);
}

export function getDisplayTotalRemainingSeconds(state: ActiveTimerState): number {
  return millisToDisplaySeconds(state.totalRemainingMs);
}

export function getStepRemainingFraction(state: ActiveTimerState): number {
  const step = getCurrentStep(state);
  if (!step) return 0;
  if (step.manualAdvance) return 1;
  if (step.durationMs <= 0) return 0;
  return Math.min(1, Math.max(0, state.remainingInStepMs / step.durationMs));
}

export function hasRemainingEstimatedSteps(state: ActiveTimerState): boolean {
  if (!state.workout) return false;
  for (let i = state.currentStepIndex; i < state.workout.steps.length; i += 1) {
    if (state.workout.steps[i].manualAdvance) return true;
  }
  return false;
}

function futureStepsDurationMs(workout: ExpandedWorkout, currentStepIndex: number): number {
  let sum = 0;
  for (let i = currentStepIndex + 1; i < workout.steps.length; i += 1) {
    sum += workout.steps[i].durationMs;
  }
  return sum;
}

/**
 * Timestamp-driven interval timer state machine enforcing a single active workout and zero-drift
 * phase rollovers via [Clock], matching Android's ActiveTimerEngine.kt 1:1.
 */
export class ActiveTimerEngine {
  private clock: Clock;
  private currentState: ActiveTimerState = INITIAL_ACTIVE_TIMER_STATE;
  private listeners = new Set<(state: ActiveTimerState) => void>();

  constructor(clock: Clock = defaultClock) {
    this.clock = clock;
  }

  get state(): ActiveTimerState {
    return this.currentState;
  }

  subscribe(listener: (state: ActiveTimerState) => void): () => void {
    this.listeners.add(listener);
    return () => {
      this.listeners.delete(listener);
    };
  }

  private setState(next: ActiveTimerState): void {
    this.currentState = next;
    for (const listener of this.listeners) {
      listener(next);
    }
  }

  start(workout: ExpandedWorkout, forceReplace = false): StartResult {
    if (workout.steps.length === 0) {
      throw new Error('Cannot start workout with zero steps');
    }
    const current = this.currentState;
    if (isTimerActive(current) && !forceReplace) {
      return {
        ok: false,
        reason: 'ACTIVE_SESSION_CONFLICT',
        activeWorkoutTitle: current.workout?.title ?? '',
      };
    }

    const nowMs = this.clock.elapsedRealtimeMs();
    const firstStep = workout.steps[0];
    const isManual = Boolean(firstStep.manualAdvance);
    const nextState: ActiveTimerState = {
      status: 'RUNNING',
      workout,
      currentStepIndex: 0,
      phaseEndRealtimeMs: isManual ? null : nowMs + firstStep.durationMs,
      stepStartRealtimeMs: isManual ? nowMs : null,
      elapsedInStepMs: 0,
      remainingInStepMs: firstStep.durationMs,
      totalRemainingMs: workout.totalDurationMs,
      lastAnnouncedCountdownSecond: null,
      stepActualElapsedMs: workout.steps.map(() => 0),
    };
    this.setState(nextState);
    return { ok: true, state: nextState };
  }

  tick(): TimerCueEvent[] {
    const current = this.currentState;
    const workout = current.workout;
    if (!workout || current.status !== 'RUNNING') {
      return [];
    }

    const nowMs = this.clock.elapsedRealtimeMs();
    const currentStep = workout.steps[current.currentStepIndex];

    // Manual-advance steps count up indefinitely and never auto-advance or beep 3-2-1.
    if (currentStep?.manualAdvance) {
      const startMs = current.stepStartRealtimeMs ?? nowMs;
      const elapsedMs = Math.max(0, nowMs - startMs);
      const remainingMs = Math.max(0, currentStep.durationMs - elapsedMs);
      this.setState({
        ...current,
        phaseEndRealtimeMs: null,
        stepStartRealtimeMs: startMs,
        elapsedInStepMs: elapsedMs,
        remainingInStepMs: remainingMs,
        totalRemainingMs: remainingMs + futureStepsDurationMs(workout, current.currentStepIndex),
        lastAnnouncedCountdownSecond: null,
      });
      return [];
    }

    const initialEndMs = current.phaseEndRealtimeMs;
    if (initialEndMs === null) {
      return [];
    }

    let stepIndex = current.currentStepIndex;
    let endMs = initialEndMs;
    let lastAnnounced = current.lastAnnouncedCountdownSecond;
    let actual = current.stepActualElapsedMs;
    let advanced = false;

    while (nowMs >= endMs) {
      actual = addElapsedMs(actual, stepIndex, workout.steps[stepIndex].durationMs);
      if (stepIndex + 1 >= workout.steps.length) {
        this.setState({
          ...current,
          status: 'COMPLETED',
          currentStepIndex: workout.steps.length - 1,
          phaseEndRealtimeMs: null,
          stepStartRealtimeMs: null,
          elapsedInStepMs: 0,
          remainingInStepMs: 0,
          totalRemainingMs: 0,
          lastAnnouncedCountdownSecond: null,
          stepActualElapsedMs: actual,
        });
        return [{ type: 'workoutCompleted', workout }];
      }
      const transitionMs = endMs;
      stepIndex += 1;
      const nextStep = workout.steps[stepIndex];
      lastAnnounced = null;
      advanced = true;

      if (nextStep.manualAdvance) {
        const elapsedMs = Math.max(0, nowMs - transitionMs);
        const remainingMs = Math.max(0, nextStep.durationMs - elapsedMs);
        this.setState({
          ...current,
          currentStepIndex: stepIndex,
          phaseEndRealtimeMs: null,
          stepStartRealtimeMs: transitionMs,
          elapsedInStepMs: elapsedMs,
          remainingInStepMs: remainingMs,
          totalRemainingMs: remainingMs + futureStepsDurationMs(workout, stepIndex),
          lastAnnouncedCountdownSecond: null,
          stepActualElapsedMs: actual,
        });
        return [{ type: 'phaseChanged', step: nextStep }];
      }

      endMs += nextStep.durationMs;
    }

    const events: TimerCueEvent[] = [];
    if (advanced) {
      events.push({ type: 'phaseChanged', step: workout.steps[stepIndex] });
    }

    const remainingMs = Math.max(0, endMs - nowMs);
    const totalRemainingMs = remainingMs + futureStepsDurationMs(workout, stepIndex);
    const displaySec = millisToDisplaySeconds(remainingMs);
    if (displaySec >= 1 && displaySec <= 3 && displaySec !== lastAnnounced) {
      events.push({ type: 'countdownBeep', secondsRemaining: displaySec });
      lastAnnounced = displaySec;
    }

    this.setState({
      ...current,
      currentStepIndex: stepIndex,
      phaseEndRealtimeMs: endMs,
      stepStartRealtimeMs: null,
      elapsedInStepMs: Math.max(0, workout.steps[stepIndex].durationMs - remainingMs),
      remainingInStepMs: remainingMs,
      totalRemainingMs,
      lastAnnouncedCountdownSecond: lastAnnounced,
      stepActualElapsedMs: actual,
    });
    return events;
  }

  pause(): TimerCueEvent[] {
    if (this.currentState.status !== 'RUNNING') return [];
    const events = this.tick();
    const refreshed = this.currentState;
    if (refreshed.status !== 'RUNNING' || !refreshed.workout) {
      return events;
    }
    const step = refreshed.workout.steps[refreshed.currentStepIndex];
    const nowMs = this.clock.elapsedRealtimeMs();

    if (step?.manualAdvance) {
      const elapsedMs = Math.max(0, nowMs - (refreshed.stepStartRealtimeMs ?? nowMs));
      const remainingMs = Math.max(0, step.durationMs - elapsedMs);
      this.setState({
        ...refreshed,
        status: 'PAUSED',
        phaseEndRealtimeMs: null,
        stepStartRealtimeMs: null,
        elapsedInStepMs: elapsedMs,
        remainingInStepMs: remainingMs,
        totalRemainingMs: remainingMs + futureStepsDurationMs(refreshed.workout, refreshed.currentStepIndex),
      });
      return events;
    }

    if (refreshed.phaseEndRealtimeMs === null) {
      return events;
    }
    const remainingMs = Math.max(0, refreshed.phaseEndRealtimeMs - nowMs);
    this.setState({
      ...refreshed,
      status: 'PAUSED',
      phaseEndRealtimeMs: null,
      stepStartRealtimeMs: null,
      remainingInStepMs: remainingMs,
      totalRemainingMs: remainingMs + futureStepsDurationMs(refreshed.workout, refreshed.currentStepIndex),
    });
    return events;
  }

  resume(): void {
    const current = this.currentState;
    if (current.status !== 'PAUSED' || !current.workout) return;
    const nowMs = this.clock.elapsedRealtimeMs();
    const step = current.workout.steps[current.currentStepIndex];
    if (step?.manualAdvance) {
      this.setState({
        ...current,
        status: 'RUNNING',
        phaseEndRealtimeMs: null,
        stepStartRealtimeMs: nowMs - current.elapsedInStepMs,
      });
      return;
    }
    this.setState({
      ...current,
      status: 'RUNNING',
      phaseEndRealtimeMs: nowMs + current.remainingInStepMs,
      stepStartRealtimeMs: null,
    });
  }

  togglePauseResume(): TimerCueEvent[] {
    if (this.currentState.status === 'RUNNING') {
      return this.pause();
    }
    if (this.currentState.status === 'PAUSED') {
      this.resume();
    }
    return [];
  }

  nextInterval(): TimerCueEvent[] {
    const current = this.currentState;
    if (!isTimerActive(current) || !current.workout) return [];
    const workout = current.workout;
    const nextIndex = current.currentStepIndex + 1;

    const nowMs = this.clock.elapsedRealtimeMs();
    const updatedActual = addElapsedMs(
      current.stepActualElapsedMs,
      current.currentStepIndex,
      getCurrentStepLiveElapsedMs(current, nowMs),
    );

    if (nextIndex >= workout.steps.length) {
      this.setState({
        ...current,
        status: 'COMPLETED',
        currentStepIndex: workout.steps.length - 1,
        phaseEndRealtimeMs: null,
        stepStartRealtimeMs: null,
        remainingInStepMs: 0,
        totalRemainingMs: 0,
        lastAnnouncedCountdownSecond: null,
        stepActualElapsedMs: updatedActual,
      });
      return [{ type: 'workoutCompleted', workout }];
    }

    const nextStep = workout.steps[nextIndex];
    this.applyJump(current, workout, nextIndex, nextStep, updatedActual);
    return [{ type: 'phaseChanged', step: nextStep }];
  }

  previousInterval(): void {
    const current = this.currentState;
    if (!isTimerActive(current) || !current.workout) return;
    const prevIndex = Math.max(0, current.currentStepIndex - 1);
    const nowMs = this.clock.elapsedRealtimeMs();
    const updatedActual = addElapsedMs(
      current.stepActualElapsedMs,
      current.currentStepIndex,
      getCurrentStepLiveElapsedMs(current, nowMs),
    );
    this.applyJump(current, current.workout, prevIndex, current.workout.steps[prevIndex], updatedActual);
  }

  restartInterval(): void {
    const current = this.currentState;
    if (!isTimerActive(current) || !current.workout) return;
    const step = current.workout.steps[current.currentStepIndex];
    if (!step) return;
    const nowMs = this.clock.elapsedRealtimeMs();
    const updatedActual = addElapsedMs(
      current.stepActualElapsedMs,
      current.currentStepIndex,
      getCurrentStepLiveElapsedMs(current, nowMs),
    );
    this.applyJump(current, current.workout, current.currentStepIndex, step, updatedActual);
  }

  jumpToStep(stepIndex: number): TimerCueEvent[] {
    const current = this.currentState;
    if (!isTimerActive(current) || !current.workout) return [];
    const targetStep = current.workout.steps[stepIndex];
    if (!targetStep || stepIndex === current.currentStepIndex) return [];
    const nowMs = this.clock.elapsedRealtimeMs();
    const updatedActual = addElapsedMs(
      current.stepActualElapsedMs,
      current.currentStepIndex,
      getCurrentStepLiveElapsedMs(current, nowMs),
    );
    this.applyJump(current, current.workout, stepIndex, targetStep, updatedActual);
    return [{ type: 'phaseChanged', step: targetStep }];
  }

  stop(): void {
    this.setState(INITIAL_ACTIVE_TIMER_STATE);
  }

  handleCenterTap(action: CenterTapAction): TimerCueEvent[] {
    switch (action) {
      case 'PAUSE_RESUME':
        return this.togglePauseResume();
      case 'NEXT_INTERVAL':
        return this.nextInterval();
      case 'RESTART_INTERVAL':
        this.restartInterval();
        return [];
      case 'NONE':
        return [];
    }
  }

  private applyJump(
    current: ActiveTimerState,
    workout: ExpandedWorkout,
    targetIndex: number,
    targetStep: IntervalStep,
    stepActualElapsedMs: number[],
  ): void {
    const stepDurationMs = targetStep.durationMs;
    const isManual = Boolean(targetStep.manualAdvance);
    const nowMs = this.clock.elapsedRealtimeMs();
    this.setState({
      ...current,
      currentStepIndex: targetIndex,
      phaseEndRealtimeMs: !isManual && current.status === 'RUNNING' ? nowMs + stepDurationMs : null,
      stepStartRealtimeMs: isManual && current.status === 'RUNNING' ? nowMs : null,
      elapsedInStepMs: 0,
      remainingInStepMs: stepDurationMs,
      totalRemainingMs: stepDurationMs + futureStepsDurationMs(workout, targetIndex),
      lastAnnouncedCountdownSecond: null,
      stepActualElapsedMs,
    });
  }
}
