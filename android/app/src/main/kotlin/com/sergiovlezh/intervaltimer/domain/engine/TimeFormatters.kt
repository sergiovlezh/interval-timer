package com.sergiovlezh.intervaltimer.domain.engine

import java.util.Locale

const val MAX_DURATION_SECONDS = 3599

/** Formats a non-negative second count as `MM:SS` (or `H:MM:SS` when >= 1 hour). */
fun formatDurationSeconds(totalSeconds: Int): String {
  val clamped = totalSeconds.coerceAtLeast(0)
  val hours = clamped / 3600
  val minutes = (clamped % 3600) / 60
  val seconds = clamped % 60
  return if (hours > 0) {
    "%d:%02d:%02d".format(Locale.US, hours, minutes, seconds)
  } else {
    "%02d:%02d".format(Locale.US, minutes, seconds)
  }
}

/** Formats a duration, prefixing `~` when the duration is an estimate (manual-advance reps). */
fun formatEstimatedDurationSeconds(totalSeconds: Int, isEstimated: Boolean): String =
  if (isEstimated) "~${formatDurationSeconds(totalSeconds)}" else formatDurationSeconds(totalSeconds)

/** Converts remaining milliseconds to display seconds (ceiling without float drift) and formats it. */
fun formatRemainingMs(remainingMs: Long): String {
  val seconds = millisToDisplaySeconds(remainingMs)
  return formatDurationSeconds(seconds)
}

internal fun millisToDisplaySeconds(remainingMs: Long): Int =
  if (remainingMs <= 0L) 0 else ((remainingMs + 999L) / 1000L).toInt()
