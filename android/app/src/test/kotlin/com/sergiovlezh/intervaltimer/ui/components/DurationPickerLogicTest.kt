package com.sergiovlezh.intervaltimer.ui.components

import com.sergiovlezh.intervaltimer.domain.engine.MAX_DURATION_SECONDS
import org.junit.Assert.assertEquals
import org.junit.Test

class DurationPickerLogicTest {

  @Test
  fun splitDurationSecondsHandlesStandardAndOutOfBoundsValues() {
    assertEquals(0 to 0, splitDurationSeconds(0))
    assertEquals(0 to 5, splitDurationSeconds(5))
    assertEquals(1 to 0, splitDurationSeconds(60))
    assertEquals(59 to 59, splitDurationSeconds(MAX_DURATION_SECONDS))
    assertEquals(0 to 0, splitDurationSeconds(-10))
    assertEquals(59 to 59, splitDurationSeconds(5999))
  }

  @Test
  fun combineDurationSecondsClampsMinutesAndSeconds() {
    assertEquals(0, combineDurationSeconds(0, 0))
    assertEquals(90, combineDurationSeconds(1, 30))
    assertEquals(MAX_DURATION_SECONDS, combineDurationSeconds(59, 59))
    assertEquals(0, combineDurationSeconds(-1, -5))
    assertEquals(MAX_DURATION_SECONDS, combineDurationSeconds(99, 75))
  }

  @Test
  fun wrapTimeUnitWrapsInfinitelyAcrossZeroAndFiftyNine() {
    assertEquals(0, wrapTimeUnit(0))
    assertEquals(59, wrapTimeUnit(59))
    assertEquals(0, wrapTimeUnit(60))
    assertEquals(59, wrapTimeUnit(-1))
    assertEquals(59, wrapTimeUnit(-61))
    assertEquals(0, wrapTimeUnit(WHEEL_MIDDLE_BASE))
    assertEquals(59, wrapTimeUnit(WHEEL_MIDDLE_BASE - 1))
  }

  @Test
  fun wheelFirstVisibleIndexCentersTargetValueInThreeRowViewport() {
    for (value in 0 until TIME_UNIT_COUNT) {
      val firstVisible = wheelFirstVisibleIndexForValue(value)
      val centeredValue = wrapTimeUnit(firstVisible + 1)
      assertEquals("Centered value mismatch for $value", value, centeredValue)
    }
  }

  @Test
  fun sanitizeTimeFieldDigitsFiltersAndClampsToFiftyNine() {
    assertEquals("", sanitizeTimeFieldDigits(""))
    assertEquals("0", sanitizeTimeFieldDigits("0"))
    assertEquals("9", sanitizeTimeFieldDigits("9"))
    assertEquals("05", sanitizeTimeFieldDigits("05"))
    assertEquals("59", sanitizeTimeFieldDigits("59"))
    assertEquals("59", sanitizeTimeFieldDigits("60"))
    assertEquals("59", sanitizeTimeFieldDigits("99"))
    assertEquals("12", sanitizeTimeFieldDigits("1a2b"))
    assertEquals("12", sanitizeTimeFieldDigits("123"))
  }
}
