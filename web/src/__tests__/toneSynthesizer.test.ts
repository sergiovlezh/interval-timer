import { describe, expect, it } from 'vitest';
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
  waveformDurationMs,
} from '../services/toneSynthesizer.ts';

const styles: AlertSoundStyle[] = ['CRISP_BELL', 'SOFT_CHIME', 'DIGITAL_BEEP'];
const volumes: AlertVolume[] = ['LOW', 'NORMAL', 'LOUD', 'EXTRA_LOUD'];
const phases: IntervalPhase[] = ['PREP', 'WORK', 'REST', 'COOL_DOWN', 'BLOCK'];

function peak(samples: Float32Array): number {
  let max = 0;
  for (let i = 0; i < samples.length; i += 1) {
    const a = Math.abs(samples[i]);
    if (a > max) max = a;
  }
  return max;
}

describe('toneSynthesizer', () => {
  it('returns empty buffers when muted', () => {
    for (const style of styles) {
      expect(synthesizeCountdownBeep(style, 'MUTE').length).toBe(0);
      expect(synthesizePhaseChanged(style, 'WORK', 'MUTE').length).toBe(0);
      expect(synthesizeWorkoutCompleted(style, 'MUTE').length).toBe(0);
    }
  });

  it('produces normalized bounded waveforms across all styles, phases, and volumes', () => {
    expect(SAMPLE_RATE).toBe(44_100);
    for (const style of styles) {
      for (const volume of volumes) {
        const beep = synthesizeCountdownBeep(style, volume);
        expect(beep.length).toBeGreaterThan(0);
        expect(peak(beep)).toBeLessThanOrEqual(1);
        expect(waveformDurationMs(beep)).toBeGreaterThan(100);

        for (const phase of phases) {
          const cue = synthesizePhaseChanged(style, phase, volume);
          expect(cue.length).toBeGreaterThan(beep.length);
          expect(peak(cue)).toBeLessThanOrEqual(1);
        }

        const done = synthesizeWorkoutCompleted(style, volume);
        expect(done.length).toBeGreaterThan(beep.length);
        expect(peak(done)).toBeLessThanOrEqual(1);
      }
    }
  });

  it('orders peak amplitude monotonically by volume level', () => {
    const low = peak(synthesizeCountdownBeep('CRISP_BELL', 'LOW'));
    const normal = peak(synthesizeCountdownBeep('CRISP_BELL', 'NORMAL'));
    const loud = peak(synthesizeCountdownBeep('CRISP_BELL', 'LOUD'));
    const extra = peak(synthesizeCountdownBeep('CRISP_BELL', 'EXTRA_LOUD'));

    expect(low).toBeLessThan(normal);
    expect(normal).toBeLessThan(loud);
    expect(loud).toBeLessThanOrEqual(extra);
  });

  it('supports v2 SoundCueProfile cues matching legacy phase semantics', () => {
    const profiles: SoundCueProfile[] = ['WORK', 'REST', 'NEUTRAL'];
    for (const style of styles) {
      for (const profile of profiles) {
        const cue = synthesizePhaseChanged(style, profile, 'NORMAL');
        expect(cue.length).toBeGreaterThan(0);
        expect(peak(cue)).toBeLessThanOrEqual(1);
      }
      // REST and COOL_DOWN share the exact same descending waveform.
      const restWave = synthesizePhaseChanged(style, 'REST', 'NORMAL');
      const coolWave = synthesizePhaseChanged(style, 'COOL_DOWN', 'NORMAL');
      expect(Array.from(restWave)).toEqual(Array.from(coolWave));
    }
  });
});
