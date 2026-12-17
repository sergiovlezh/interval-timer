package com.sergiovlezh.intervaltimer.domain.engine

import android.os.SystemClock

/** Abstraction over a monotonic millisecond clock for drift-free timing and deterministic tests. */
fun interface MonotonicClock {
  fun elapsedRealtimeMs(): Long
}

/** Production monotonic clock backed by [SystemClock.elapsedRealtime]. */
object SystemMonotonicClock : MonotonicClock {
  override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
}
