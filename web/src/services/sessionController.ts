import {
  ActiveTimerEngine,
  type ActiveTimerState,
  type StartResult,
  type TimerCueEvent,
} from '../domain/activeTimerEngine.ts';
import type { ExpandedWorkout, TimerSettings } from '../domain/models.ts';
import type { TimerFeedbackManager } from './feedbackManager.ts';

export const supportsWakeLock = (): boolean =>
  typeof navigator !== 'undefined' && 'wakeLock' in navigator;

interface WakeLockSentinelLike {
  released?: boolean;
  release(): Promise<void>;
}

/**
 * Coordinates ActiveTimerEngine with a Web Worker ticker (plus main-thread fallback),
 * `visibilitychange` catch-up, Web Audio / Vibration cues, and Screen Wake Lock.
 */
export class TimerSessionController {
  private engine = new ActiveTimerEngine();
  private feedback: TimerFeedbackManager;
  private getSettings: () => TimerSettings;
  private lastWorkout: ExpandedWorkout | null = null;
  private worker: Worker | null = null;
  private fallbackInterval: ReturnType<typeof setInterval> | null = null;
  private wakeLock: WakeLockSentinelLike | null = null;
  private lifecycleBound = false;

  constructor(feedback: TimerFeedbackManager, getSettings: () => TimerSettings) {
    this.feedback = feedback;
    this.getSettings = getSettings;
  }

  getSnapshot = (): ActiveTimerState => this.engine.state;

  subscribe = (listener: () => void): (() => void) => this.engine.subscribe(listener);

  private bindLifecycleListeners(): void {
    if (this.lifecycleBound || typeof document === 'undefined') return;
    this.lifecycleBound = true;

    const handleVisibilityOrShow = () => {
      if (document.visibilityState === 'visible') {
        if (this.engine.state.status === 'RUNNING') {
          this.handleTick();
          void this.syncWakeLock();
        }
      }
    };

    document.addEventListener('visibilitychange', handleVisibilityOrShow);
    window.addEventListener('pageshow', handleVisibilityOrShow);
  }

  private startTicker(): void {
    this.stopTicker();
    this.bindLifecycleListeners();

    if (typeof Worker !== 'undefined') {
      try {
        if (!this.worker) {
          this.worker = new Worker(new URL('./timerWorker.ts', import.meta.url), {
            type: 'module',
          });
          this.worker.onmessage = () => this.handleTick();
        }
        this.worker.postMessage('start');
        return;
      } catch {
        this.worker = null;
      }
    }

    this.fallbackInterval = setInterval(() => this.handleTick(), 100);
  }

  private stopTicker(): void {
    if (this.worker) {
      this.worker.postMessage('stop');
    }
    if (this.fallbackInterval !== null) {
      clearInterval(this.fallbackInterval);
      this.fallbackInterval = null;
    }
  }

  private async syncWakeLock(): Promise<void> {
    if (!supportsWakeLock()) return;
    const settings = this.getSettings();
    const shouldHold = settings.keepScreenOn && this.engine.state.status === 'RUNNING';

    if (shouldHold && (!this.wakeLock || this.wakeLock.released)) {
      if (typeof document !== 'undefined' && document.visibilityState !== 'visible') return;
      try {
        const nav = navigator as unknown as {
          wakeLock: { request(type: 'screen'): Promise<WakeLockSentinelLike> };
        };
        this.wakeLock = await nav.wakeLock.request('screen');
      } catch {
        this.wakeLock = null;
      }
    } else if (!shouldHold && this.wakeLock) {
      const current = this.wakeLock;
      this.wakeLock = null;
      try {
        await current.release();
      } catch {
        // Ignore release errors when browser already reclaimed lock.
      }
    }
  }

  private handleTick(): void {
    const events = this.engine.tick();
    this.dispatchCueEvents(events);
    if (this.engine.state.status !== 'RUNNING') {
      this.stopTicker();
      void this.syncWakeLock();
    }
  }

  private dispatchCueEvents(events: TimerCueEvent[]): void {
    if (events.length === 0) return;
    const settings = this.getSettings();

    for (const event of events) {
      if (event.type === 'countdownBeep') {
        if (settings.countdownBeepsEnabled) {
          this.feedback.playCountdownBeep(settings.alertSoundStyle, settings.alertVolume);
        }
        if (settings.vibrationEnabled) {
          this.feedback.vibrateCountdown();
        }
      } else if (event.type === 'phaseChanged') {
        this.feedback.playPhaseChanged(
          settings.alertSoundStyle,
          event.step.soundProfile,
          settings.alertVolume,
        );
        if (settings.vibrationEnabled) {
          this.feedback.vibratePhaseChange();
        }
      } else if (event.type === 'workoutCompleted') {
        this.feedback.playWorkoutCompleted(settings.alertSoundStyle, settings.alertVolume);
        if (settings.vibrationEnabled) {
          this.feedback.vibrateCompleted();
        }
      }
    }
  }

  unlockAudio(): void {
    this.feedback.unlock();
  }

  startWorkout(workout: ExpandedWorkout, forceReplace = false): StartResult {
    this.feedback.unlock();
    const result = this.engine.start(workout, forceReplace);
    if (result.ok) {
      this.lastWorkout = workout;
      this.startTicker();
      void this.syncWakeLock();
      const firstStep = workout.steps[0];
      if (firstStep) {
        this.dispatchCueEvents([{ type: 'phaseChanged', step: firstStep }]);
      }
    }
    return result;
  }

  repeatLastWorkout(): void {
    if (!this.lastWorkout) return;
    this.startWorkout(this.lastWorkout, true);
  }

  togglePauseResume(): void {
    this.feedback.unlock();
    const events = this.engine.togglePauseResume();
    this.dispatchCueEvents(events);
    if (this.engine.state.status === 'RUNNING') {
      this.startTicker();
    } else {
      this.stopTicker();
    }
    void this.syncWakeLock();
  }

  nextInterval(): void {
    this.feedback.unlock();
    const events = this.engine.nextInterval();
    this.dispatchCueEvents(events);
    if (this.engine.state.status !== 'RUNNING') {
      this.stopTicker();
      void this.syncWakeLock();
    }
  }

  previousInterval(): void {
    this.feedback.unlock();
    this.engine.previousInterval();
  }

  restartInterval(): void {
    this.feedback.unlock();
    this.engine.restartInterval();
  }

  jumpToStep(stepIndex: number): void {
    this.feedback.unlock();
    const events = this.engine.jumpToStep(stepIndex);
    this.dispatchCueEvents(events);
  }

  handleCenterTap(): void {
    this.feedback.unlock();
    const settings = this.getSettings();
    const events = this.engine.handleCenterTap(settings.centerTapAction);
    this.dispatchCueEvents(events);
    if (this.engine.state.status === 'RUNNING') {
      this.startTicker();
    } else {
      this.stopTicker();
    }
    void this.syncWakeLock();
  }

  stop(): void {
    this.stopTicker();
    this.engine.stop();
    void this.syncWakeLock();
  }

  refreshWakeLock(): void {
    void this.syncWakeLock();
  }
}
