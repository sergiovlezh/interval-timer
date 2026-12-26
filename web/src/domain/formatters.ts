export const MAX_DURATION_SECONDS = 3599;

/** Formats a non-negative second count as `MM:SS` (or `H:MM:SS` when >= 1 hour). */
export function formatDurationSeconds(totalSeconds: number): string {
  const clamped = Math.max(0, Math.trunc(totalSeconds));
  const hours = Math.floor(clamped / 3600);
  const minutes = Math.floor((clamped % 3600) / 60);
  const seconds = clamped % 60;
  const pad2 = (n: number) => String(n).padStart(2, '0');
  if (hours > 0) {
    return `${hours}:${pad2(minutes)}:${pad2(seconds)}`;
  }
  return `${pad2(minutes)}:${pad2(seconds)}`;
}

/** Converts remaining milliseconds to display seconds (integer ceiling without float drift). */
export function millisToDisplaySeconds(remainingMs: number): number {
  if (remainingMs <= 0) return 0;
  return Math.floor((Math.trunc(remainingMs) + 999) / 1000);
}

/** Converts remaining milliseconds to formatted `MM:SS` / `H:MM:SS`. */
export function formatRemainingMs(remainingMs: number): string {
  return formatDurationSeconds(millisToDisplaySeconds(remainingMs));
}

/** Prefixes `~` when a duration includes manual-advance rep estimates. */
export function formatEstimatedDurationSeconds(totalSeconds: number, isEstimated: boolean): string {
  return isEstimated ? `~${formatDurationSeconds(totalSeconds)}` : formatDurationSeconds(totalSeconds);
}
