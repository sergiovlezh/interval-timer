import { describe, expect, it } from 'vitest';
import {
  formatDurationSeconds,
  formatRemainingMs,
  millisToDisplaySeconds,
} from '../domain/formatters.ts';

describe('formatters', () => {
  it('formats seconds as MM:SS and H:MM:SS', () => {
    expect(formatDurationSeconds(0)).toBe('00:00');
    expect(formatDurationSeconds(-5)).toBe('00:00');
    expect(formatDurationSeconds(5)).toBe('00:05');
    expect(formatDurationSeconds(305)).toBe('05:05');
    expect(formatDurationSeconds(3599)).toBe('59:59');
    expect(formatDurationSeconds(3600)).toBe('1:00:00');
    expect(formatDurationSeconds(3661)).toBe('1:01:01');
  });

  it('ceils remaining milliseconds without floating-point drift', () => {
    expect(millisToDisplaySeconds(0)).toBe(0);
    expect(millisToDisplaySeconds(-100)).toBe(0);
    expect(millisToDisplaySeconds(1)).toBe(1);
    expect(millisToDisplaySeconds(1000)).toBe(1);
    expect(millisToDisplaySeconds(1001)).toBe(2);
    expect(formatRemainingMs(59_001)).toBe('01:00');
  });
});
