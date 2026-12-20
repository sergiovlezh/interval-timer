import { describe, expect, it } from 'vitest';
import {
  ActiveTimerEngine,
  getStepRemainingFraction,
  isTimerActive,
  type Clock,
} from '../domain/activeTimerEngine.ts';
import type { ExerciseTimer } from '../domain/models.ts';
import { expandTimer } from '../domain/workoutExpander.ts';

class FakeClock implements Clock {
  now = 1_000;
  elapsedRealtimeMs(): number {
    return this.now;
  }
  advance(ms: number): void {
    this.now += ms;
  }
}

const sampleTimer: ExerciseTimer = {
  kind: 'exercise',
  id: 't-1',
  name: 'Burpees',
  sets: 2,
  prepSeconds: 5,
  workSeconds: 10,
  restSeconds: 5,
  coolDownSeconds: 0,
  pinnedToQuickAccess: false,
};

describe('ActiveTimerEngine', () => {
  it('enforces single active session unless forceReplace is true', () => {
    const clock = new FakeClock();
    const engine = new ActiveTimerEngine(clock);
    const workout = expandTimer(sampleTimer, true);

    const first = engine.start(workout);
    expect(first.ok).toBe(true);
    expect(isTimerActive(engine.state)).toBe(true);

    const conflict = engine.start(workout);
    expect(conflict.ok).toBe(false);
    if (!conflict.ok) {
      expect(conflict.activeWorkoutTitle).toBe('Burpees');
    }

    const replaced = engine.start(workout, true);
    expect(replaced.ok).toBe(true);
  });

  it('emits deduplicated 3-2-1 countdown beeps and advances phases without drift', () => {
    const clock = new FakeClock();
    const engine = new ActiveTimerEngine(clock);
    engine.start(expandTimer(sampleTimer, true));

    // Remaining 2500ms -> display 3
    clock.advance(2_500);
    expect(engine.tick()).toEqual([{ type: 'countdownBeep', secondsRemaining: 3 }]);
    // Calling tick again during same second does not duplicate
    clock.advance(200);
    expect(engine.tick()).toEqual([]);

    // Remaining 1300ms -> display 2
    clock.advance(1_000);
    expect(engine.tick()).toEqual([{ type: 'countdownBeep', secondsRemaining: 2 }]);

    // Remaining 300ms -> display 1
    clock.advance(1_000);
    expect(engine.tick()).toEqual([{ type: 'countdownBeep', secondsRemaining: 1 }]);

    // Roll over 300ms + 500ms into WORK (10s) -> 9500ms left
    clock.advance(800);
    const rollover = engine.tick();
    expect(rollover).toHaveLength(1);
    expect(rollover[0].type).toBe('phaseChanged');
    expect(engine.state.currentStepIndex).toBe(1);
    expect(engine.state.remainingInStepMs).toBe(9_500);
    expect(getStepRemainingFraction(engine.state)).toBeCloseTo(0.95, 5);
  });

  it('handles multi-step rollover catch-up after sleep', () => {
    const clock = new FakeClock();
    const engine = new ActiveTimerEngine(clock);
    engine.start(expandTimer(sampleTimer, true)); // 5s prep + 10s work + 5s rest + 10s work = 30s

    // Jump 22s ahead straight into final WORK step (8s left)
    clock.advance(22_000);
    const events = engine.tick();
    expect(events[0].type).toBe('phaseChanged');
    expect(engine.state.currentStepIndex).toBe(3);
    expect(engine.state.remainingInStepMs).toBe(8_000);

    // Jump past completion
    clock.advance(10_000);
    const doneEvents = engine.tick();
    expect(doneEvents).toHaveLength(1);
    expect(doneEvents[0].type).toBe('workoutCompleted');
    expect(engine.state.status).toBe('COMPLETED');
    expect(engine.state.totalRemainingMs).toBe(0);
  });

  it('preserves remaining time accurately across pause and resume', () => {
    const clock = new FakeClock();
    const engine = new ActiveTimerEngine(clock);
    engine.start(expandTimer(sampleTimer, true));

    clock.advance(2_200);
    engine.pause();
    expect(engine.state.status).toBe('PAUSED');
    expect(engine.state.remainingInStepMs).toBe(2_800);

    // Time passes while paused
    clock.advance(60_000);
    expect(engine.tick()).toEqual([]);
    expect(engine.state.remainingInStepMs).toBe(2_800);

    engine.resume();
    expect(engine.state.status).toBe('RUNNING');
    clock.advance(1_000);
    engine.tick();
    expect(engine.state.remainingInStepMs).toBe(1_800);
  });

  it('supports next, previous, restart, jumpToStep, and center-tap actions', () => {
    const clock = new FakeClock();
    const engine = new ActiveTimerEngine(clock);
    engine.start(expandTimer(sampleTimer, true));

    expect(engine.nextInterval()[0].type).toBe('phaseChanged');
    expect(engine.state.currentStepIndex).toBe(1);

    clock.advance(3_000);
    engine.tick();
    expect(engine.state.remainingInStepMs).toBe(7_000);

    engine.restartInterval();
    expect(engine.state.remainingInStepMs).toBe(10_000);

    engine.previousInterval();
    expect(engine.state.currentStepIndex).toBe(0);

    // Same step jump is a no-op
    expect(engine.jumpToStep(0)).toEqual([]);

    // Valid jump triggers phaseChanged and preserves paused status
    engine.pause();
    expect(engine.jumpToStep(2)[0].type).toBe('phaseChanged');
    expect(engine.state.currentStepIndex).toBe(2);
    expect(engine.state.status).toBe('PAUSED');

    engine.handleCenterTap('PAUSE_RESUME');
    expect(engine.state.status).toBe('RUNNING');

    engine.handleCenterTap('NEXT_INTERVAL');
    expect(engine.state.currentStepIndex).toBe(3);

    engine.handleCenterTap('NONE');
    expect(engine.state.currentStepIndex).toBe(3);

    engine.stop();
    expect(engine.state.status).toBe('IDLE');
  });
});
