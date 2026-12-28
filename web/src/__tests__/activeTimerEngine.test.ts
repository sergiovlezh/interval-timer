import { describe, expect, it } from 'vitest';
import {
  ActiveTimerEngine,
  getActualStepSeconds,
  getActualTotalDurationSeconds,
  getDisplayStepSeconds,
  getStepRemainingFraction,
  hasRemainingEstimatedSteps,
  isTimerActive,
  type Clock,
} from '../domain/activeTimerEngine.ts';
import type { WorkoutGroup } from '../domain/models.ts';
import { expandLibraryItem } from '../domain/workoutExpander.ts';

class FakeClock implements Clock {
  now = 1_000;
  elapsedRealtimeMs(): number {
    return this.now;
  }
  advance(ms: number): void {
    this.now += ms;
  }
}

const sampleExercise: WorkoutGroup = {
  kind: 'group',
  id: 't-1',
  name: 'Burpees',
  tagIds: [],
  sets: 2,
  startBlock: {
    kind: 'block',
    id: 't-1-prep',
    name: '',
    typeId: 'builtin:prep',
    durationSeconds: 5,
    iconName: 'timer',
  },
  items: [
    {
      kind: 'block',
      id: 't-1-work',
      name: '',
      typeId: 'builtin:work',
      durationSeconds: 10,
      iconName: 'timer',
    },
    {
      kind: 'block',
      id: 't-1-rest',
      name: '',
      typeId: 'builtin:rest',
      durationSeconds: 5,
      iconName: 'timer',
    },
  ],
  endBlock: null,
  pinnedToQuickAccess: false,
};

const sampleCompoundGroup: WorkoutGroup = {
  kind: 'group',
  id: 'cg-1',
  name: 'Warm-up',
  tagIds: ['gt-warmup'],
  sets: 1,
  startBlock: null,
  items: [
    {
      kind: 'group',
      id: 'sg-1',
      name: 'Arm circles',
      tagIds: [],
      sets: 1,
      startBlock: null,
      items: [
        {
          kind: 'block',
          id: 'sg-1-w',
          name: '',
          typeId: 'builtin:work',
          durationSeconds: 20,
          iconName: 'timer',
        },
      ],
      endBlock: null,
      pinnedToQuickAccess: false,
    },
    {
      kind: 'group',
      id: 'sg-2',
      name: 'Jumping jacks',
      tagIds: [],
      sets: 1,
      startBlock: null,
      items: [
        {
          kind: 'block',
          id: 'sg-2-w',
          name: '',
          typeId: 'builtin:work',
          durationSeconds: 30,
          iconName: 'timer',
        },
      ],
      endBlock: null,
      pinnedToQuickAccess: false,
    },
  ],
  endBlock: null,
  pinnedToQuickAccess: false,
};

describe('ActiveTimerEngine', () => {
  it('enforces single active session unless forceReplace is true', () => {
    const clock = new FakeClock();
    const engine = new ActiveTimerEngine(clock);
    const workout = expandLibraryItem(sampleExercise, { skipFinalRestOnLastSet: true });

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
    engine.start(expandLibraryItem(sampleExercise, { skipFinalRestOnLastSet: true }));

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
    engine.start(expandLibraryItem(sampleExercise, { skipFinalRestOnLastSet: true })); // 5 + 10 + 5 + 10 = 30s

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
    engine.start(expandLibraryItem(sampleExercise, { skipFinalRestOnLastSet: true }));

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
    engine.start(expandLibraryItem(sampleExercise, { skipFinalRestOnLastSet: true }));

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

  it('supports jumpToStep directly into a composite group sub-step', () => {
    const clock = new FakeClock();
    const engine = new ActiveTimerEngine(clock);
    const workout = expandLibraryItem(sampleCompoundGroup);
    expect(workout.hasQueue).toBe(true);
    const subItems = workout.queue[0].items[0].subItems;
    expect(subItems).toHaveLength(2);

    engine.start(workout);
    const jumpEvents = engine.jumpToStep(subItems[1].firstStepIndex);
    expect(jumpEvents).toHaveLength(1);
    expect(jumpEvents[0].type).toBe('phaseChanged');
    expect(engine.state.currentStepIndex).toBe(subItems[1].firstStepIndex);
    expect(engine.state.remainingInStepMs).toBe(30_000);
    expect(workout.steps[engine.state.currentStepIndex].subGroupName).toBe('Jumping jacks');
  });

  it('handles manual-advance rep steps: count-up, no auto-advance, rollover stops cleanly, pause/resume', () => {
    const clock = new FakeClock();
    const engine = new ActiveTimerEngine(clock);
    const workout = expandLibraryItem({
      kind: 'group',
      id: 'reps-ex',
      name: 'Deadlift',
      tagIds: [],
      sets: 1,
      startBlock: {
        kind: 'block',
        id: 'p',
        name: '',
        typeId: 'builtin:prep',
        durationSeconds: 5,
        iconName: 'timer',
      },
      items: [
        {
          kind: 'block',
          id: 'w-reps',
          name: '',
          typeId: 'builtin:work',
          durationSeconds: 30,
          iconName: 'timer',
          targetReps: 10,
          manualAdvance: true,
        },
        {
          kind: 'block',
          id: 'r',
          name: 'Rest',
          typeId: 'builtin:rest',
          durationSeconds: 30,
          iconName: 'timer',
        },
      ],
      endBlock: null,
      pinnedToQuickAccess: false,
    });

    expect(workout.hasEstimatedDuration).toBe(true);
    // 5 prep + 10*6s estimated manual + 30 rest = 95s
    expect(workout.totalDurationSeconds).toBe(95);

    engine.start(workout);
    expect(hasRemainingEstimatedSteps(engine.state)).toBe(true);

    // Overshoot past prep (5s) into manual step: must stop AT manual step, not skip past it.
    clock.advance(8_000);
    const rolloverEvents = engine.tick();
    expect(rolloverEvents).toHaveLength(1);
    expect(rolloverEvents[0].type).toBe('phaseChanged');
    expect(engine.state.currentStepIndex).toBe(1);
    expect(engine.state.phaseEndRealtimeMs).toBeNull();
    expect(getStepRemainingFraction(engine.state)).toBe(1);
    expect(getDisplayStepSeconds(engine.state)).toBe(3);

    // Advance far past the 60s estimate: must stay on manual step with zero beeps.
    clock.advance(90_000);
    const stayEvents = engine.tick();
    expect(stayEvents).toEqual([]);
    expect(engine.state.currentStepIndex).toBe(1);
    expect(getDisplayStepSeconds(engine.state)).toBe(93);
    expect(engine.state.totalRemainingMs).toBe(30_000);

    // Pause and resume preserves count-up elapsed time.
    engine.pause();
    clock.advance(20_000);
    engine.resume();
    clock.advance(2_000);
    engine.tick();
    expect(getDisplayStepSeconds(engine.state)).toBe(95);

    // Manual advance moves to Rest (no remaining estimated steps).
    const nextEvents = engine.nextInterval();
    expect(nextEvents[0].type).toBe('phaseChanged');
    expect(engine.state.currentStepIndex).toBe(2);
    expect(hasRemainingEstimatedSteps(engine.state)).toBe(false);
    expect(engine.state.remainingInStepMs).toBe(30_000);
    expect(getActualStepSeconds(engine.state, 0)).toBe(5);
    expect(getActualStepSeconds(engine.state, 1)).toBe(95);

    // Let Rest complete naturally (30s) and verify actual totals match real elapsed time.
    clock.advance(30_000);
    engine.tick();
    expect(engine.state.status).toBe('COMPLETED');
    expect(getActualStepSeconds(engine.state, 2)).toBe(30);
    expect(getActualTotalDurationSeconds(engine.state)).toBe(130);
  });

  it('tracks exact actual elapsed time for natural rollover and early skip', () => {
    const clock = new FakeClock();
    const engine = new ActiveTimerEngine(clock);
    const timed = expandLibraryItem(sampleExercise, { skipFinalRestOnLastSet: true }); // 5 + 10 + 5 + 10 = 30s

    engine.start(timed);
    clock.advance(30_000);
    engine.tick();
    expect(engine.state.status).toBe('COMPLETED');
    expect(getActualTotalDurationSeconds(engine.state)).toBe(timed.totalDurationSeconds);

    engine.start(timed, true);
    clock.advance(3_000); // 3s into 5s prep
    engine.nextInterval();
    expect(getActualStepSeconds(engine.state, 0)).toBe(3);
    clock.advance(4_000); // 4s into 10s work
    engine.nextInterval();
    engine.nextInterval(); // 0s in rest
    clock.advance(2_000); // 2s into final work
    engine.nextInterval();
    expect(engine.state.status).toBe('COMPLETED');
    expect(getActualTotalDurationSeconds(engine.state)).toBe(9);
  });
});
