import { MAX_DURATION_SECONDS } from './formatters.ts';

export const TIME_UNIT_COUNT = 60;

export function splitDurationSeconds(totalSeconds: number): [number, number] {
  const clamped = Math.min(MAX_DURATION_SECONDS, Math.max(0, Math.trunc(totalSeconds)));
  return [Math.floor(clamped / TIME_UNIT_COUNT), clamped % TIME_UNIT_COUNT];
}

export function combineDurationSeconds(minutes: number, seconds: number): number {
  const m = Math.min(TIME_UNIT_COUNT - 1, Math.max(0, Math.trunc(minutes)));
  const s = Math.min(TIME_UNIT_COUNT - 1, Math.max(0, Math.trunc(seconds)));
  return m * TIME_UNIT_COUNT + s;
}

export function wrapTimeUnit(index: number): number {
  return ((Math.trunc(index) % TIME_UNIT_COUNT) + TIME_UNIT_COUNT) % TIME_UNIT_COUNT;
}

export function sanitizeTimeFieldDigits(raw: string, max = TIME_UNIT_COUNT - 1): string {
  const digits = raw.replace(/\D/g, '').slice(0, 2);
  if (digits.length < 2) return digits;
  const numeric = Number.parseInt(digits, 10);
  if (Number.isNaN(numeric)) return digits;
  return numeric > max ? String(max) : digits;
}
