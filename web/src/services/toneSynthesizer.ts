import {
  BUILTIN_BLOCK_TYPES,
  type AlertSoundStyle,
  type AlertVolume,
  type SoundCueProfile,
} from '../domain/models.ts';

export const SAMPLE_RATE = 44_100;

interface VolumeProfile {
  peakAmplitude: number;
  drive: number;
}

function volumeProfile(volume: AlertVolume): VolumeProfile | null {
  switch (volume) {
    case 'MUTE':
      return null;
    case 'LOW':
      return { peakAmplitude: 0.3, drive: 1.0 };
    case 'NORMAL':
      return { peakAmplitude: 0.68, drive: 1.2 };
    case 'LOUD':
      return { peakAmplitude: 0.96, drive: 1.65 };
    case 'EXTRA_LOUD':
      return { peakAmplitude: 0.99, drive: 2.3 };
  }
}

function harmonicsFor(style: AlertSoundStyle): ReadonlyArray<readonly [number, number]> {
  switch (style) {
    case 'CRISP_BELL':
      return [
        [1.0, 1.0],
        [2.0, 0.55],
        [2.76, 0.35],
        [4.0, 0.18],
      ];
    case 'SOFT_CHIME':
      return [
        [1.0, 1.0],
        [2.0, 0.42],
        [3.0, 0.18],
      ];
    case 'DIGITAL_BEEP':
      return [
        [1.0, 1.0],
        [2.0, 0.3],
        [3.0, 0.5],
        [5.0, 0.22],
      ];
  }
}

function silence(durationMs: number): Float32Array {
  return new Float32Array(Math.floor((SAMPLE_RATE * durationMs) / 1000));
}

function concatSamples(...chunks: Float32Array[]): Float32Array {
  const total = chunks.reduce((sum, c) => sum + c.length, 0);
  const out = new Float32Array(total);
  let offset = 0;
  for (const chunk of chunks) {
    out.set(chunk, offset);
    offset += chunk.length;
  }
  return out;
}

export function waveformDurationMs(samples: Float32Array): number {
  return Math.round((samples.length * 1000) / SAMPLE_RATE);
}

/** Synthesizes a single harmonic note normalized and soft-saturated via tanh. */
export function synthesizeNote(
  frequencies: readonly number[],
  style: AlertSoundStyle,
  durationMs: number,
  volume: AlertVolume,
  sustainFraction: number,
  decayRate: number,
): Float32Array {
  const profile = volumeProfile(volume);
  if (!profile) return new Float32Array(0);
  const totalSamples = Math.floor((SAMPLE_RATE * durationMs) / 1000);
  if (totalSamples <= 0) return new Float32Array(0);

  const attackSamples = Math.min(Math.floor((SAMPLE_RATE * 5) / 1000), totalSamples);
  const releaseSamples = Math.min(Math.floor((SAMPLE_RATE * 6) / 1000), totalSamples);
  const clampedSustain = Math.min(1, Math.max(0, sustainFraction));
  const sustainEndSample = Math.floor(totalSamples * clampedSustain);
  const decaySpan = Math.max(1, totalSamples - sustainEndSample);

  const harmonics = harmonicsFor(style);
  const normTanh = Math.tanh(profile.drive);
  const raw = new Float64Array(totalSamples);
  let maxAbs = 0;

  for (let i = 0; i < totalSamples; i += 1) {
    const t = i / SAMPLE_RATE;
    let mixed = 0;
    for (let f = 0; f < frequencies.length; f += 1) {
      const freq = frequencies[f];
      for (let h = 0; h < harmonics.length; h += 1) {
        const [multiplier, weight] = harmonics[h];
        mixed += weight * Math.sin(2 * Math.PI * freq * multiplier * t);
      }
    }
    raw[i] = mixed;
    const absVal = Math.abs(mixed);
    if (absVal > maxAbs) maxAbs = absVal;
  }

  const normDivisor = Math.max(maxAbs, 1e-9);
  const samples = new Float32Array(totalSamples);

  for (let i = 0; i < totalSamples; i += 1) {
    const attackEnv = i < attackSamples ? i / attackSamples : 1;
    const sustainDecayEnv =
      i <= sustainEndSample
        ? 1
        : Math.exp(-decayRate * ((i - sustainEndSample) / decaySpan));
    const releaseRemaining = totalSamples - 1 - i;
    const releaseEnv = releaseRemaining < releaseSamples ? releaseRemaining / releaseSamples : 1;
    const envelope = attackEnv * sustainDecayEnv * releaseEnv;

    const normalizedRaw = raw[i] / normDivisor;
    const saturated = Math.tanh(profile.drive * normalizedRaw) / normTanh;
    const scaled = saturated * profile.peakAmplitude * envelope;
    samples[i] = Math.min(1, Math.max(-1, scaled));
  }

  return samples;
}

/** 1:1 port of Android's TimerToneSynthesizer.synthesizeCountdownBeep. */
export function synthesizeCountdownBeep(
  style: AlertSoundStyle,
  volume: AlertVolume,
): Float32Array {
  if (volume === 'MUTE') return new Float32Array(0);
  switch (style) {
    case 'CRISP_BELL':
      return synthesizeNote([880.0], style, 145, volume, 0.5, 2.6);
    case 'SOFT_CHIME':
      return synthesizeNote([659.25], style, 155, volume, 0.5, 2.4);
    case 'DIGITAL_BEEP':
      return synthesizeNote([1046.5], style, 135, volume, 0.65, 1.6);
  }
}

/** 1:1 port of Android's TimerToneSynthesizer.synthesizePhaseChanged. */
export function synthesizePhaseChanged(
  style: AlertSoundStyle,
  phase: SoundCueProfile,
  volume: AlertVolume,
): Float32Array {
  if (volume === 'MUTE') return new Float32Array(0);
  const gapMs = style === 'DIGITAL_BEEP' ? 45 : 35;
  const gap = silence(gapMs);
  const firstDurationMs = style === 'CRISP_BELL' ? 150 : style === 'SOFT_CHIME' ? 160 : 120;
  const secondDurationMs = style === 'CRISP_BELL' ? 320 : style === 'SOFT_CHIME' ? 330 : 310;

  let firstFreqs: number[];
  let secondFreqs: number[];

  if (phase === 'WORK') {
    if (style === 'CRISP_BELL') {
      firstFreqs = [1046.5];
      secondFreqs = [1318.51, 1975.53];
    } else if (style === 'SOFT_CHIME') {
      firstFreqs = [659.25];
      secondFreqs = [880.0, 1108.73];
    } else {
      firstFreqs = [1318.51];
      secondFreqs = [1567.98];
    }
  } else if (phase === 'REST') {
    if (style === 'CRISP_BELL') {
      firstFreqs = [1046.5];
      secondFreqs = [783.99, 1174.66];
    } else if (style === 'SOFT_CHIME') {
      firstFreqs = [783.99];
      secondFreqs = [523.25, 659.25];
    } else {
      firstFreqs = [1318.51];
      secondFreqs = [987.77];
    }
  } else {
    if (style === 'CRISP_BELL') {
      firstFreqs = [932.33];
      secondFreqs = [932.33, 1396.91];
    } else if (style === 'SOFT_CHIME') {
      firstFreqs = [659.25];
      secondFreqs = [659.25, 987.77];
    } else {
      firstFreqs = [1174.66];
      secondFreqs = [1174.66];
    }
  }

  const sustain = style === 'DIGITAL_BEEP' ? 0.65 : 0.55;
  const decay = style === 'DIGITAL_BEEP' ? 1.5 : 2.3;
  const first = synthesizeNote(firstFreqs, style, firstDurationMs, volume, sustain, decay);
  const second = synthesizeNote(secondFreqs, style, secondDurationMs, volume, sustain, decay);
  return concatSamples(first, gap, second);
}

export { BUILTIN_BLOCK_TYPES };

/** 1:1 port of Android's TimerToneSynthesizer.synthesizeWorkoutCompleted. */
export function synthesizeWorkoutCompleted(
  style: AlertSoundStyle,
  volume: AlertVolume,
): Float32Array {
  if (volume === 'MUTE') return new Float32Array(0);
  const gap = silence(30);
  let notes: [number[], number[], number[]];

  if (style === 'CRISP_BELL') {
    notes = [[880.0], [1108.73], [1318.51, 1760.0]];
  } else if (style === 'SOFT_CHIME') {
    notes = [[523.25], [659.25], [783.99, 1046.5]];
  } else {
    notes = [[987.77], [1318.51], [1567.98]];
  }

  const sustain = style === 'DIGITAL_BEEP' ? 0.65 : 0.55;
  const decay = style === 'DIGITAL_BEEP' ? 1.5 : 2.2;
  const first = synthesizeNote(notes[0], style, 140, volume, sustain, decay);
  const second = synthesizeNote(notes[1], style, 140, volume, sustain, decay);
  const third = synthesizeNote(notes[2], style, 380, volume, sustain, decay);
  return concatSamples(first, gap, second, gap, third);
}
