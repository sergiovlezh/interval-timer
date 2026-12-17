package com.sergiovlezh.intervaltimer.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.sergiovlezh.intervaltimer.domain.model.AlertSoundStyle
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Synthesizes crisp PCM audio cues and haptic pulses for countdowns, phase changes, and completion. */
class TimerFeedbackManager(context: Context) {

  private val appContext = context.applicationContext
  private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  fun playCountdownBeep(style: AlertSoundStyle, secondsRemaining: Int) {
    if (style == AlertSoundStyle.SILENT) return
    val baseFreq = when (style) {
      AlertSoundStyle.CRISP_BELL -> if (secondsRemaining == 1) 1046.5 else 880.0
      AlertSoundStyle.SOFT_CHIME -> if (secondsRemaining == 1) 783.99 else 659.25
      AlertSoundStyle.DIGITAL_BEEP -> if (secondsRemaining == 1) 1318.5 else 987.77
      AlertSoundStyle.SILENT -> return
    }
    val pcm = synthesizeTone(
      frequencies = doubleArrayOf(baseFreq),
      durationMs = 95,
      amplitude = 0.45,
      decayRate = if (style == AlertSoundStyle.DIGITAL_BEEP) 2.5 else 7.0,
    )
    playPcmAsync(pcm, 95L)
  }

  fun playPhaseChanged(style: AlertSoundStyle, phase: IntervalPhase) {
    if (style == AlertSoundStyle.SILENT) return
    when (style) {
      AlertSoundStyle.CRISP_BELL -> {
        val root = when (phase) {
          IntervalPhase.WORK -> 1046.5
          IntervalPhase.REST -> 783.99
          IntervalPhase.PREP -> 880.0
          IntervalPhase.COOL_DOWN -> 659.25
          IntervalPhase.BLOCK -> 932.33
        }
        val pcm = synthesizeTone(
          frequencies = doubleArrayOf(root, root * 1.5),
          durationMs = 280,
          amplitude = 0.55,
          decayRate = 5.5,
        )
        playPcmAsync(pcm, 280L)
      }
      AlertSoundStyle.SOFT_CHIME -> {
        val root = if (phase == IntervalPhase.REST || phase == IntervalPhase.COOL_DOWN) 523.25 else 659.25
        val pcm = synthesizeTone(
          frequencies = doubleArrayOf(root, root * 1.25),
          durationMs = 320,
          amplitude = 0.5,
          decayRate = 4.5,
        )
        playPcmAsync(pcm, 320L)
      }
      AlertSoundStyle.DIGITAL_BEEP -> {
        val single = synthesizeTone(
          frequencies = doubleArrayOf(1318.5),
          durationMs = 90,
          amplitude = 0.5,
          decayRate = 2.0,
        )
        val gap = ShortArray((SAMPLE_RATE * 60) / 1000)
        val doubleBeep = single + gap + single
        playPcmAsync(doubleBeep, 240L)
      }
      AlertSoundStyle.SILENT -> Unit
    }
  }

  fun playWorkoutCompleted(style: AlertSoundStyle) {
    if (style == AlertSoundStyle.SILENT) return
    val notes = when (style) {
      AlertSoundStyle.CRISP_BELL -> doubleArrayOf(880.0, 1108.73, 1318.51)
      AlertSoundStyle.SOFT_CHIME -> doubleArrayOf(523.25, 659.25, 783.99)
      AlertSoundStyle.DIGITAL_BEEP -> doubleArrayOf(987.77, 1318.51, 1567.98)
      AlertSoundStyle.SILENT -> return
    }
    var combined = ShortArray(0)
    notes.forEachIndexed { index, freq ->
      val dur = if (index == notes.lastIndex) 260 else 120
      combined += synthesizeTone(
        frequencies = doubleArrayOf(freq),
        durationMs = dur,
        amplitude = 0.55,
        decayRate = 4.5,
      )
    }
    playPcmAsync(combined, 500L)
  }

  fun vibratePhaseChange() {
    vibratePattern(longArrayOf(0L, 90L), intArrayOf(0, VibrationEffect.DEFAULT_AMPLITUDE))
  }

  fun vibrateWorkoutComplete() {
    vibratePattern(
      longArrayOf(0L, 120L, 80L, 180L),
      intArrayOf(0, VibrationEffect.DEFAULT_AMPLITUDE, 0, VibrationEffect.DEFAULT_AMPLITUDE),
    )
  }

  private fun vibratePattern(timings: LongArray, amplitudes: IntArray) {
    runCatching {
      val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = appContext.getSystemService(VibratorManager::class.java)
        manager?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Vibrator::class.java)
      }
      if (vibrator?.hasVibrator() != true) return
      vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
    }
  }

  private fun playPcmAsync(pcm: ShortArray, durationMs: Long) {
    if (pcm.isEmpty()) return
    audioScope.launch {
      runCatching {
        val bufferBytes = pcm.size * 2
        val track = AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(SAMPLE_RATE)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setTransferMode(AudioTrack.MODE_STATIC)
          .setBufferSizeInBytes(bufferBytes)
          .build()

        try {
          track.write(pcm, 0, pcm.size)
          track.play()
          delay(durationMs + 80L)
        } finally {
          runCatching { track.stop() }
          track.release()
        }
      }
    }
  }

  private fun synthesizeTone(
    frequencies: DoubleArray,
    durationMs: Int,
    amplitude: Double,
    decayRate: Double,
  ): ShortArray {
    val totalSamples = (SAMPLE_RATE * durationMs) / 1000
    val attackSamples = (SAMPLE_RATE * 6) / 1000
    val samples = ShortArray(totalSamples)
    val freqCount = frequencies.size.coerceAtLeast(1)

    for (i in 0 until totalSamples) {
      val t = i.toDouble() / SAMPLE_RATE
      val progress = i.toDouble() / totalSamples
      val attackEnvelope = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
      val decayEnvelope = exp(-decayRate * progress)
      var mixed = 0.0
      for (freq in frequencies) {
        mixed += sin(2.0 * PI * freq * t)
      }
      val normalized = (mixed / freqCount) * amplitude * attackEnvelope * decayEnvelope
      samples[i] = (normalized * Short.MAX_VALUE).roundToInt()
        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
        .toShort()
    }
    return samples
  }

  private companion object {
    const val SAMPLE_RATE = 44_100
  }
}
