import { describe, expect, it } from 'vitest';
import {
  combineDurationSeconds,
  sanitizeTimeFieldDigits,
  splitDurationSeconds,
  wrapTimeUnit,
} from '../domain/durationPickerLogic.ts';

describe('durationPickerLogic', () => {
  it('splits and combines durations accurately within 0..3599', () => {
    expect(splitDurationSeconds(0)).toEqual([0, 0]);
    expect(splitDurationSeconds(305)).toEqual([5, 5]);
    expect(splitDurationSeconds(9999)).toEqual([59, 59]);
    expect(splitDurationSeconds(-10)).toEqual([0, 0]);

    expect(combineDurationSeconds(5, 5)).toBe(305);
    expect(combineDurationSeconds(99, 99)).toBe(3599);
    expect(combineDurationSeconds(-1, -1)).toBe(0);
  });

  it('wraps time units cleanly across 0..59', () => {
    expect(wrapTimeUnit(0)).toBe(0);
    expect(wrapTimeUnit(60)).toBe(0);
    expect(wrapTimeUnit(-1)).toBe(59);
    expect(wrapTimeUnit(65)).toBe(5);
  });

  it('sanitizes numeric field digits and clamps at max', () => {
    expect(sanitizeTimeFieldDigits('4a2b9')).toBe('42');
    expect(sanitizeTimeFieldDigits('99')).toBe('59');
    expect(sanitizeTimeFieldDigits('7')).toBe('7');
    expect(sanitizeTimeFieldDigits('00')).toBe('00');
  });
});
