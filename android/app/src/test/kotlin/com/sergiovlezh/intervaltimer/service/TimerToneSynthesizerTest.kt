package com.sergiovlezh.intervaltimer.service

import com.sergiovlezh.intervaltimer.domain.model.AlertSoundStyle
import com.sergiovlezh.intervaltimer.domain.model.AlertVolume
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerToneSynthesizerTest {

  private fun rms(pcm: ShortArray): Double {
    if (pcm.isEmpty()) return 0.0
    var sumSquares = 0.0
    for (sample in pcm) {
      val v = sample.toDouble()
      sumSquares += v * v
    }
    return sqrt(sumSquares / pcm.size)
  }

  private fun peak(pcm: ShortArray): Int {
    var maxAbs = 0
    for (sample in pcm) {
      val a = abs(sample.toInt())
      if (a > maxAbs) maxAbs = a
    }
    return maxAbs
  }

  @Test
  fun muteReturnsEmptyPcmForAllCues() {
    for (style in AlertSoundStyle.entries) {
      assertEquals(0, TimerToneSynthesizer.synthesizeCountdownBeep(style, AlertVolume.MUTE).size)
      for (phase in IntervalPhase.entries) {
        assertEquals(
          0,
          TimerToneSynthesizer.synthesizePhaseChanged(style, phase, AlertVolume.MUTE).size,
        )
      }
      assertEquals(0, TimerToneSynthesizer.synthesizeWorkoutCompleted(style, AlertVolume.MUTE).size)
    }
  }

  @Test
  fun rmsStrictlyIncreasesAcrossVolumeLevelsForAllStyles() {
    val orderedLevels = listOf(
      AlertVolume.LOW,
      AlertVolume.NORMAL,
      AlertVolume.LOUD,
      AlertVolume.EXTRA_LOUD,
    )
    for (style in AlertSoundStyle.entries) {
      val countdownRms = orderedLevels.map { rms(TimerToneSynthesizer.synthesizeCountdownBeep(style, it)) }
      val phaseRms = orderedLevels.map {
        rms(TimerToneSynthesizer.synthesizePhaseChanged(style, IntervalPhase.WORK, it))
      }
      val completeRms = orderedLevels.map { rms(TimerToneSynthesizer.synthesizeWorkoutCompleted(style, it)) }

      for (i in 0 until orderedLevels.lastIndex) {
        assertTrue(
          "Expected countdown RMS ${orderedLevels[i]} < ${orderedLevels[i + 1]} for $style",
          countdownRms[i] < countdownRms[i + 1],
        )
        assertTrue(
          "Expected phase RMS ${orderedLevels[i]} < ${orderedLevels[i + 1]} for $style",
          phaseRms[i] < phaseRms[i + 1],
        )
        assertTrue(
          "Expected completion RMS ${orderedLevels[i]} < ${orderedLevels[i + 1]} for $style",
          completeRms[i] < completeRms[i + 1],
        )
      }
    }
  }

  @Test
  fun loudPeakReachesTargetAndStaysWithinShortBounds() {
    val minExpectedPeak = (Short.MAX_VALUE * 0.90).toInt()
    for (style in AlertSoundStyle.entries) {
      val countdown = TimerToneSynthesizer.synthesizeCountdownBeep(style, AlertVolume.LOUD)
      val work = TimerToneSynthesizer.synthesizePhaseChanged(style, IntervalPhase.WORK, AlertVolume.LOUD)
      val extraLoud = TimerToneSynthesizer.synthesizeCountdownBeep(style, AlertVolume.EXTRA_LOUD)

      assertTrue("Expected loud countdown peak >= $minExpectedPeak for $style", peak(countdown) >= minExpectedPeak)
      assertTrue("Expected loud work peak >= $minExpectedPeak for $style", peak(work) >= minExpectedPeak)
      assertTrue("Expected extra loud peak <= Short.MAX_VALUE", peak(extraLoud) <= Short.MAX_VALUE)
    }
  }

  @Test
  fun phaseChangedWaveformsAreDistinctAndExpectedDuration() {
    for (style in AlertSoundStyle.entries) {
      val work = TimerToneSynthesizer.synthesizePhaseChanged(style, IntervalPhase.WORK, AlertVolume.LOUD)
      val rest = TimerToneSynthesizer.synthesizePhaseChanged(style, IntervalPhase.REST, AlertVolume.LOUD)
      val complete = TimerToneSynthesizer.synthesizeWorkoutCompleted(style, AlertVolume.LOUD)

      val workMs = TimerToneSynthesizer.durationMs(work)
      val restMs = TimerToneSynthesizer.durationMs(rest)
      val completeMs = TimerToneSynthesizer.durationMs(complete)

      assertTrue("Expected WORK duration ~475-525ms for $style, got $workMs", workMs in 475L..525L)
      assertTrue("Expected REST duration ~475-525ms for $style, got $restMs", restMs in 475L..525L)
      assertTrue("Expected COMPLETE duration ~660-720ms for $style, got $completeMs", completeMs in 660L..720L)
      assertFalse("Expected WORK and REST waveforms to differ for $style", work.contentEquals(rest))
    }
  }
}
