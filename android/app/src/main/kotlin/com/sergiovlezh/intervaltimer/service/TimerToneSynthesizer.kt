package com.sergiovlezh.intervaltimer.service

import com.sergiovlezh.intervaltimer.domain.model.AlertSoundStyle
import com.sergiovlezh.intervaltimer.domain.model.AlertVolume
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import com.sergiovlezh.intervaltimer.domain.model.SoundCueProfile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure PCM harmonic tone synthesizer generating high-presence interval timer cues.
 * Kept free of Android framework dependencies so waveforms can be verified with JVM unit tests.
 */
object TimerToneSynthesizer {
  const val SAMPLE_RATE = 44_100

  private data class VolumeProfile(
    val peakAmplitude: Double,
    val drive: Double,
  )

  private fun volumeProfile(volume: AlertVolume): VolumeProfile? = when (volume) {
    AlertVolume.MUTE -> null
    AlertVolume.LOW -> VolumeProfile(peakAmplitude = 0.30, drive = 1.0)
    AlertVolume.NORMAL -> VolumeProfile(peakAmplitude = 0.68, drive = 1.2)
    AlertVolume.LOUD -> VolumeProfile(peakAmplitude = 0.96, drive = 1.65)
    AlertVolume.EXTRA_LOUD -> VolumeProfile(peakAmplitude = 0.99, drive = 2.30)
  }

  private fun harmonicsFor(style: AlertSoundStyle): List<Pair<Double, Double>> = when (style) {
    AlertSoundStyle.CRISP_BELL -> listOf(1.0 to 1.0, 2.0 to 0.55, 2.76 to 0.35, 4.0 to 0.18)
    AlertSoundStyle.SOFT_CHIME -> listOf(1.0 to 1.0, 2.0 to 0.42, 3.0 to 0.18)
    AlertSoundStyle.DIGITAL_BEEP -> listOf(1.0 to 1.0, 2.0 to 0.30, 3.0 to 0.50, 5.0 to 0.22)
  }

  fun durationMs(pcm: ShortArray): Long = ((pcm.size * 1000.0) / SAMPLE_RATE).roundToLong()

  fun synthesizeCountdownBeep(
    style: AlertSoundStyle,
    volume: AlertVolume,
  ): ShortArray {
    if (volume == AlertVolume.MUTE) return ShortArray(0)
    return when (style) {
      AlertSoundStyle.CRISP_BELL -> synthesizeNote(
        frequencies = doubleArrayOf(880.0),
        style = style,
        durationMs = 145,
        volume = volume,
        sustainFraction = 0.50,
        decayRate = 2.6,
      )
      AlertSoundStyle.SOFT_CHIME -> synthesizeNote(
        frequencies = doubleArrayOf(659.25),
        style = style,
        durationMs = 155,
        volume = volume,
        sustainFraction = 0.50,
        decayRate = 2.4,
      )
      AlertSoundStyle.DIGITAL_BEEP -> synthesizeNote(
        frequencies = doubleArrayOf(1046.5),
        style = style,
        durationMs = 135,
        volume = volume,
        sustainFraction = 0.65,
        decayRate = 1.6,
      )
    }
  }

  fun synthesizePhaseChanged(
    style: AlertSoundStyle,
    phase: IntervalPhase,
    volume: AlertVolume,
  ): ShortArray {
    val profile = when (phase) {
      IntervalPhase.WORK -> SoundCueProfile.WORK
      IntervalPhase.REST, IntervalPhase.COOL_DOWN -> SoundCueProfile.REST
      IntervalPhase.PREP, IntervalPhase.BLOCK -> SoundCueProfile.NEUTRAL
    }
    return synthesizePhaseChanged(style = style, soundProfile = profile, volume = volume)
  }

  fun synthesizePhaseChanged(
    style: AlertSoundStyle,
    soundProfile: SoundCueProfile,
    volume: AlertVolume,
  ): ShortArray {
    if (volume == AlertVolume.MUTE) return ShortArray(0)
    val gapMs = if (style == AlertSoundStyle.DIGITAL_BEEP) 45 else 35
    val gap = silence(gapMs)
    val firstDurationMs = when (style) {
      AlertSoundStyle.CRISP_BELL -> 150
      AlertSoundStyle.SOFT_CHIME -> 160
      AlertSoundStyle.DIGITAL_BEEP -> 120
    }
    val secondDurationMs = when (style) {
      AlertSoundStyle.CRISP_BELL -> 320
      AlertSoundStyle.SOFT_CHIME -> 330
      AlertSoundStyle.DIGITAL_BEEP -> 310
    }
    val (firstFreqs, secondFreqs) = when (soundProfile) {
      SoundCueProfile.WORK -> when (style) {
        AlertSoundStyle.CRISP_BELL -> doubleArrayOf(1046.5) to doubleArrayOf(1318.51, 1975.53)
        AlertSoundStyle.SOFT_CHIME -> doubleArrayOf(659.25) to doubleArrayOf(880.0, 1108.73)
        AlertSoundStyle.DIGITAL_BEEP -> doubleArrayOf(1318.51) to doubleArrayOf(1567.98)
      }
      SoundCueProfile.REST -> when (style) {
        AlertSoundStyle.CRISP_BELL -> doubleArrayOf(1046.5) to doubleArrayOf(783.99, 1174.66)
        AlertSoundStyle.SOFT_CHIME -> doubleArrayOf(783.99) to doubleArrayOf(523.25, 659.25)
        AlertSoundStyle.DIGITAL_BEEP -> doubleArrayOf(1318.51) to doubleArrayOf(987.77)
      }
      SoundCueProfile.NEUTRAL -> when (style) {
        AlertSoundStyle.CRISP_BELL -> doubleArrayOf(932.33) to doubleArrayOf(932.33, 1396.91)
        AlertSoundStyle.SOFT_CHIME -> doubleArrayOf(659.25) to doubleArrayOf(659.25, 987.77)
        AlertSoundStyle.DIGITAL_BEEP -> doubleArrayOf(1174.66) to doubleArrayOf(1174.66)
      }
    }
    val sustain = if (style == AlertSoundStyle.DIGITAL_BEEP) 0.65 else 0.55
    val decay = if (style == AlertSoundStyle.DIGITAL_BEEP) 1.5 else 2.3
    val first = synthesizeNote(firstFreqs, style, firstDurationMs, volume, sustain, decay)
    val second = synthesizeNote(secondFreqs, style, secondDurationMs, volume, sustain, decay)
    return first + gap + second
  }

  fun synthesizeWorkoutCompleted(
    style: AlertSoundStyle,
    volume: AlertVolume,
  ): ShortArray {
    if (volume == AlertVolume.MUTE) return ShortArray(0)
    val gap = silence(30)
    val notes: List<DoubleArray> = when (style) {
      AlertSoundStyle.CRISP_BELL -> listOf(
        doubleArrayOf(880.0),
        doubleArrayOf(1108.73),
        doubleArrayOf(1318.51, 1760.0),
      )
      AlertSoundStyle.SOFT_CHIME -> listOf(
        doubleArrayOf(523.25),
        doubleArrayOf(659.25),
        doubleArrayOf(783.99, 1046.5),
      )
      AlertSoundStyle.DIGITAL_BEEP -> listOf(
        doubleArrayOf(987.77),
        doubleArrayOf(1318.51),
        doubleArrayOf(1567.98),
      )
    }
    val sustain = if (style == AlertSoundStyle.DIGITAL_BEEP) 0.65 else 0.55
    val decay = if (style == AlertSoundStyle.DIGITAL_BEEP) 1.5 else 2.2
    val first = synthesizeNote(notes[0], style, 140, volume, sustain, decay)
    val second = synthesizeNote(notes[1], style, 140, volume, sustain, decay)
    val third = synthesizeNote(notes[2], style, 380, volume, sustain, decay)
    return first + gap + second + gap + third
  }

  internal fun synthesizeNote(
    frequencies: DoubleArray,
    style: AlertSoundStyle,
    durationMs: Int,
    volume: AlertVolume,
    sustainFraction: Double,
    decayRate: Double,
  ): ShortArray {
    val profile = volumeProfile(volume) ?: return ShortArray(0)
    val totalSamples = (SAMPLE_RATE * durationMs) / 1000
    if (totalSamples <= 0) return ShortArray(0)

    val attackSamples = ((SAMPLE_RATE * 5) / 1000).coerceAtMost(totalSamples)
    val releaseSamples = ((SAMPLE_RATE * 6) / 1000).coerceAtMost(totalSamples)
    val sustainEndSample = (totalSamples * sustainFraction.coerceIn(0.0, 1.0)).toInt()
    val decaySpan = (totalSamples - sustainEndSample).coerceAtLeast(1)

    val harmonics = harmonicsFor(style)
    val normTanh = tanh(profile.drive)
    val raw = DoubleArray(totalSamples)
    var maxAbs = 0.0

    for (i in 0 until totalSamples) {
      val t = i.toDouble() / SAMPLE_RATE
      var mixed = 0.0
      for (freq in frequencies) {
        for ((multiplier, weight) in harmonics) {
          mixed += weight * sin(2.0 * PI * freq * multiplier * t)
        }
      }
      raw[i] = mixed
      val a = abs(mixed)
      if (a > maxAbs) maxAbs = a
    }

    // Peak-normalize the harmonic sum so non-aligned partials do not waste loudness headroom.
    val normDivisor = maxAbs.coerceAtLeast(1e-9)
    val samples = ShortArray(totalSamples)
    for (i in 0 until totalSamples) {
      val attackEnvelope = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
      val sustainDecayEnvelope = if (i <= sustainEndSample) {
        1.0
      } else {
        exp(-decayRate * ((i - sustainEndSample).toDouble() / decaySpan))
      }
      val releaseSamplesRemaining = totalSamples - 1 - i
      val releaseEnvelope = if (releaseSamplesRemaining < releaseSamples) {
        releaseSamplesRemaining.toDouble() / releaseSamples
      } else {
        1.0
      }
      val envelope = attackEnvelope * sustainDecayEnvelope * releaseEnvelope
      val normalizedRaw = raw[i] / normDivisor
      val saturated = tanh(profile.drive * normalizedRaw) / normTanh
      val scaled = saturated * profile.peakAmplitude * envelope
      samples[i] = (scaled * Short.MAX_VALUE).roundToInt()
        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        .toShort()
    }
    return samples
  }

  private fun silence(durationMs: Int): ShortArray =
    ShortArray((SAMPLE_RATE * durationMs) / 1000)
}
