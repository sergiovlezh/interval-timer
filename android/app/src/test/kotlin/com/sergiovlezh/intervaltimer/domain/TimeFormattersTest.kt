package com.sergiovlezh.intervaltimer.domain

import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.formatRemainingMs
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeFormattersTest {

  @Test
  fun formatsSecondsAsMmSsAndHmmSs() {
    assertEquals("00:00", formatDurationSeconds(-10))
    assertEquals("00:00", formatDurationSeconds(0))
    assertEquals("00:05", formatDurationSeconds(5))
    assertEquals("00:59", formatDurationSeconds(59))
    assertEquals("01:00", formatDurationSeconds(60))
    assertEquals("05:05", formatDurationSeconds(305))
    assertEquals("59:59", formatDurationSeconds(3599))
    assertEquals("1:00:00", formatDurationSeconds(3600))
    assertEquals("1:01:01", formatDurationSeconds(3661))
  }

  @Test
  fun formatsRemainingMsWithCeilingBoundaryPrecision() {
    assertEquals("00:00", formatRemainingMs(-5L))
    assertEquals("00:00", formatRemainingMs(0L))
    assertEquals("00:01", formatRemainingMs(1L))
    assertEquals("00:01", formatRemainingMs(999L))
    assertEquals("00:01", formatRemainingMs(1000L))
    assertEquals("00:02", formatRemainingMs(1001L))
    assertEquals("05:05", formatRemainingMs(305_000L))
  }
}
