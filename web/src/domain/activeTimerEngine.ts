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
  remainingInStepMs: number;
  totalRemainingMs: number;
  lastAnnouncedCountdownSecond: number | null;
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
  remainingInStepMs: 0,
  totalRemainingMs: 0,
  lastAnnouncedCountdownSecond: null,
};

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
  return millisToDisplaySeconds(state.remainingInStepMs);
}

export function getDisplayTotalRemainingSeconds(state: ActiveTimerState): number {
  return millisToDisplaySeconds(state.totalRemainingMs);
}

export function getStepRemainingFraction(state: ActiveTimerState): number {
  const step = getCurrentStep(state);
  if (!step || step.durationMs <= 0) return 0;
  return Math.min(1, Math.max(0, state.remainingInStepMs / step.durationMs));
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
    const nextState: ActiveTimerState = {
      status: 'RUNNING',
      workout,
      currentStepIndex: 0,
      phaseEndRealtimeMs: nowMs + firstStep.durationMs,
      remainingInStepMs: firstStep.durationMs,
      totalRemainingMs: workout.totalDurationMs,
      lastAnnouncedCountdownSecond: null,
    };
    this.setState(nextState);
    return { ok: true, state: nextState };
  }

  tick(): TimerCueEvent[] {
    const current = this.currentState;
    const workout = current.workout;
    const initialEndMs = current.phaseEndRealtimeMs;
    if (!workout || initialEndMs === null || current.status !== 'RUNNING') {
      return [];
    }

    const nowMs = this.clock.elapsedRealtimeMs();
    let stepIndex = current.currentStepIndex;
    let endMs = initialEndMs;
    let lastAnnounced = current.lastAnnouncedCountdownSecond;
    let advanced = false;

    while (nowMs >= endMs) {
      if (stepIndex + 1 >= workout.steps.length) {
        this.setState({
          ...current,
          status: 'COMPLETED',
          currentStepIndex: workout.steps.length - 1,
          phaseEndRealtimeMs: null,
          remainingInStepMs: 0,
          totalRemainingMs: 0,
          lastAnnouncedCountdownSecond: null,
        });
        return [{ type: 'workoutCompleted', workout }];
      }
      stepIndex += 1;
      endMs += workout.steps[stepIndex].durationMs;
      lastAnnounced = null;
      advanced = true;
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
      remainingInStepMs: remainingMs,
      totalRemainingMs,
      lastAnnouncedCountdownSecond: lastAnnounced,
    });
    return events;
  }

  pause(): TimerCueEvent[] {
    if (this.currentState.status !== 'RUNNING') return [];
    const events = this.tick();
    const refreshed = this.currentState;
    if (refreshed.status !== 'RUNNING' || !refreshed.workout || refreshed.phaseEndRealtimeMs === null) {
      return events;
    }
    const remainingMs = Math.max(0, refreshed.phaseEndRealtimeMs - this.clock.elapsedRealtimeMs());
    this.setState({
      ...refreshed,
      status: 'PAUSED',
      phaseEndRealtimeMs: null,
      remainingInStepMs: remainingMs,
      totalRemainingMs: remainingMs + futureStepsDurationMs(refreshed.workout, refreshed.currentStepIndex),
    });
    return events;
  }

  resume(): void {
    const current = this.currentState;
    if (current.status !== 'PAUSED') return;
    const nowMs = this.clock.elapsedRealtimeMs();
    this.setState({
      ...current,
      status: 'RUNNING',
      phaseEndRealtimeMs: nowMs + current.remainingInStepMs,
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

    if (nextIndex >= workout.steps.length) {
      this.setState({
        ...current,
        status: 'COMPLETED',
        currentStepIndex: workout.steps.length - 1,
        phaseEndRealtimeMs: null,
        remainingInStepMs: 0,
        totalRemainingMs: 0,
        lastAnnouncedCountdownSecond: null,
      });
      return [{ type: 'workoutCompleted', workout }];
    }

    const nextStep = workout.steps[nextIndex];
    this.applyJump(current, workout, nextIndex, nextStep);
    return [{ type: 'phaseChanged', step: nextStep }];
  }

  previousInterval(): void {
    const current = this.currentState;
    if (!isTimerActive(current) || !current.workout) return;
    const prevIndex = Math.max(0, current.currentStepIndex - 1);
    this.applyJump(current, current.workout, prevIndex, current.workout.steps[prevIndex]);
  }

  restartInterval(): void {
    const current = this.currentState;
    if (!isTimerActive(current) || !current.workout) return;
    const step = current.workout.steps[current.currentStepIndex];
    if (!step) return;
    this.applyJump(current, current.workout, current.currentStepIndex, step);
  }

  jumpToStep(stepIndex: number): TimerCueEvent[] {
    const current = this.currentState;
    if (!isTimerActive(current) || !current.workout) return [];
    const targetStep = current.workout.steps[stepIndex];
    if (!targetStep || stepIndex === current.currentStepIndex) return [];
    this.applyJump(current, current.workout, stepIndex, targetStep);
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
  ): void {
    const stepDurationMs = targetStep.durationMs;
    const newEndMs =
      current.status === 'RUNNING' ? this.clock.elapsedRealtimeMs() + stepDurationMs : null;
    this.setState({
      ...current,
      currentStepIndex: targetIndex,
      phaseEndRealtimeMs: newEndMs,
      remainingInStepMs: stepDurationMs,
      totalRemainingMs: stepDurationMs + futureStepsDurationMs(workout, targetIndex),
      lastAnnouncedCountdownSecond: null,
    });
  }
}
