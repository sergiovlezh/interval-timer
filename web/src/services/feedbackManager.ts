import type {
  AlertSoundStyle,
  AlertVolume,
  IntervalPhase,
  SoundCueProfile,
} from '../domain/models.ts';
import {
  SAMPLE_RATE,
  synthesizeCountdownBeep,
  synthesizePhaseChanged,
  synthesizeWorkoutCompleted,
} from './toneSynthesizer.ts';

export const supportsVibration = (): boolean =>
  typeof navigator !== 'undefined' && typeof navigator.vibrate === 'function';

/**
 * Web Audio PCM cue player & haptic vibration helper.
 * Call `unlock()` synchronously inside a user click/tap handler so iOS Safari and
 * Chrome allow scheduled audio cues during the workout.
 */
export class TimerFeedbackManager {
  private ctx: AudioContext | null = null;
  private bufferCache = new Map<string, AudioBuffer>();

  private ensureContext(): AudioContext | null {
    if (typeof window === 'undefined') return null;
    if (!this.ctx) {
      const AudioCtx =
        window.AudioContext ??
        (window as unknown as { webkitAudioContext?: typeof AudioContext }).webkitAudioContext;
      if (!AudioCtx) return null;
      this.ctx = new AudioCtx();
    }
    return this.ctx;
  }

  unlock(): void {
    const ctx = this.ensureContext();
    if (!ctx) return;
    if (ctx.state === 'suspended') {
      void ctx.resume().catch(() => {});
    }
    // 1-sample silent buffer unlocks audio playback reliably on iOS Safari PWAs.
    try {
      const silent = ctx.createBuffer(1, 1, ctx.sampleRate);
      const source = ctx.createBufferSource();
      source.buffer = silent;
      source.connect(ctx.destination);
      source.start(0);
    } catch {
      // Ignore unlock failures on restricted environments.
    }
  }

  private getOrCreateBuffer(key: string, generator: () => Float32Array): AudioBuffer | null {
    const ctx = this.ensureContext();
    if (!ctx) return null;
    const cached = this.bufferCache.get(key);
    if (cached) return cached;

    const pcm = generator();
    if (pcm.length === 0) return null;
    const buffer = ctx.createBuffer(1, pcm.length, SAMPLE_RATE);
    buffer.copyToChannel(pcm as Float32Array<ArrayBuffer>, 0);
    this.bufferCache.set(key, buffer);
    return buffer;
  }

  private playBuffer(buffer: AudioBuffer | null): void {
    if (!buffer) return;
    const ctx = this.ensureContext();
    if (!ctx) return;
    if (ctx.state === 'suspended') {
      void ctx.resume().catch(() => {});
    }
    try {
      const source = ctx.createBufferSource();
      source.buffer = buffer;
      source.connect(ctx.destination);
      source.start(0);
    } catch {
      // Ignore transient playback failures.
    }
  }

  playCountdownBeep(style: AlertSoundStyle, volume: AlertVolume): void {
    if (volume === 'MUTE') return;
    const key = `beep:${style}:${volume}`;
    this.playBuffer(this.getOrCreateBuffer(key, () => synthesizeCountdownBeep(style, volume)));
  }

  playPhaseChanged(
    style: AlertSoundStyle,
    phase: IntervalPhase | SoundCueProfile,
    volume: AlertVolume,
  ): void {
    if (volume === 'MUTE') return;
    const key = `phase:${style}:${phase}:${volume}`;
    this.playBuffer(
      this.getOrCreateBuffer(key, () => synthesizePhaseChanged(style, phase, volume)),
    );
  }

  playWorkoutCompleted(style: AlertSoundStyle, volume: AlertVolume): void {
    if (volume === 'MUTE') return;
    const key = `done:${style}:${volume}`;
    this.playBuffer(this.getOrCreateBuffer(key, () => synthesizeWorkoutCompleted(style, volume)));
  }

  vibrateCountdown(): void {
    if (supportsVibration()) navigator.vibrate(90);
  }

  vibratePhaseChange(): void {
    if (supportsVibration()) navigator.vibrate([160, 70, 220]);
  }

  vibrateCompleted(): void {
    if (supportsVibration()) navigator.vibrate([200, 80, 200, 80, 380]);
  }
}
