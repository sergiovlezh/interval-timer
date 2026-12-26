package com.sergiovlezh.intervaltimer.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.sergiovlezh.intervaltimer.domain.model.AlertSoundStyle
import com.sergiovlezh.intervaltimer.domain.model.AlertVolume
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import com.sergiovlezh.intervaltimer.domain.model.SoundCueProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays high-presence synthesized PCM cues with optional continuous Audio Ducking
 * and strong alarm-priority haptic pulses for countdowns, phase changes, and completion.
 */
class TimerFeedbackManager(context: Context) {

  private val appContext = context.applicationContext
  private val audioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val audioManager: AudioManager? = appContext.getSystemService(AudioManager::class.java)

  private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
    .build()

  private val audioFocusRequest: AudioFocusRequest =
    AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
      .setAudioAttributes(audioAttributes)
      .setOnAudioFocusChangeListener { }
      .build()

  private val focusLock = Any()
  private var hasAudioFocus = false
  private var focusGeneration = 0L
  private var focusReleaseJob: Job? = null

  fun playCountdownBeep(
    style: AlertSoundStyle,
    volume: AlertVolume,
    duckAudio: Boolean,
  ) {
    if (volume == AlertVolume.MUTE) return
    val pcm = TimerToneSynthesizer.synthesizeCountdownBeep(style, volume)
    playPcmAsync(
      pcm = pcm,
      volume = volume,
      duckAudio = duckAudio,
      duckHoldMs = COUNTDOWN_DUCK_HOLD_MS,
    )
  }

  fun playPhaseChanged(
    style: AlertSoundStyle,
    phase: IntervalPhase,
    volume: AlertVolume,
    duckAudio: Boolean,
  ) {
    val profile = when (phase) {
      IntervalPhase.WORK -> SoundCueProfile.WORK
      IntervalPhase.REST, IntervalPhase.COOL_DOWN -> SoundCueProfile.REST
      IntervalPhase.PREP, IntervalPhase.BLOCK -> SoundCueProfile.NEUTRAL
    }
    playPhaseChanged(style = style, soundProfile = profile, volume = volume, duckAudio = duckAudio)
  }

  fun playPhaseChanged(
    style: AlertSoundStyle,
    soundProfile: SoundCueProfile,
    volume: AlertVolume,
    duckAudio: Boolean,
  ) {
    if (volume == AlertVolume.MUTE) return
    val pcm = TimerToneSynthesizer.synthesizePhaseChanged(style, soundProfile, volume)
    val durationMs = TimerToneSynthesizer.durationMs(pcm)
    playPcmAsync(
      pcm = pcm,
      volume = volume,
      duckAudio = duckAudio,
      duckHoldMs = durationMs + ALERT_DUCK_TAIL_MS,
    )
  }

  fun playWorkoutCompleted(
    style: AlertSoundStyle,
    volume: AlertVolume,
    duckAudio: Boolean,
  ) {
    if (volume == AlertVolume.MUTE) return
    val pcm = TimerToneSynthesizer.synthesizeWorkoutCompleted(style, volume)
    val durationMs = TimerToneSynthesizer.durationMs(pcm)
    playPcmAsync(
      pcm = pcm,
      volume = volume,
      duckAudio = duckAudio,
      duckHoldMs = durationMs + ALERT_DUCK_TAIL_MS,
    )
  }

  fun releaseAudioFocus() {
    synchronized(focusLock) {
      focusGeneration += 1L
      focusReleaseJob?.cancel()
      focusReleaseJob = null
      if (hasAudioFocus) {
        hasAudioFocus = false
        runCatching { audioManager?.abandonAudioFocusRequest(audioFocusRequest) }
      }
    }
  }

  fun vibrateCountdownTick() {
    vibratePattern(longArrayOf(0L, 75L)) { hasAmplitudeControl ->
      val amp = if (hasAmplitudeControl) COUNTDOWN_VIBRATION_AMPLITUDE else VibrationEffect.DEFAULT_AMPLITUDE
      intArrayOf(0, amp)
    }
  }

  fun vibratePhaseChange() {
    vibratePattern(longArrayOf(0L, 200L, 75L, 260L)) { hasAmplitudeControl ->
      val amp = if (hasAmplitudeControl) MAX_VIBRATION_AMPLITUDE else VibrationEffect.DEFAULT_AMPLITUDE
      intArrayOf(0, amp, 0, amp)
    }
  }

  fun vibrateWorkoutComplete() {
    vibratePattern(longArrayOf(0L, 200L, 75L, 200L, 75L, 380L)) { hasAmplitudeControl ->
      val amp = if (hasAmplitudeControl) MAX_VIBRATION_AMPLITUDE else VibrationEffect.DEFAULT_AMPLITUDE
      intArrayOf(0, amp, 0, amp, 0, amp)
    }
  }

  private fun acquireDuckingFocus(holdDurationMs: Long): Boolean {
    synchronized(focusLock) {
      focusGeneration += 1L
      val generation = focusGeneration
      focusReleaseJob?.cancel()

      val newlyAcquired = if (!hasAudioFocus) {
        val result = runCatching {
          audioManager?.requestAudioFocus(audioFocusRequest)
        }.getOrNull()
        val granted = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (granted) {
          hasAudioFocus = true
        }
        granted
      } else {
        false
      }

      if (hasAudioFocus) {
        focusReleaseJob = audioScope.launch {
          delay(holdDurationMs)
          releaseAudioFocusIfCurrent(generation)
        }
      }
      return newlyAcquired
    }
  }

  private fun releaseAudioFocusIfCurrent(generation: Long) {
    synchronized(focusLock) {
      if (generation != focusGeneration) return
      focusReleaseJob = null
      if (hasAudioFocus) {
        hasAudioFocus = false
        runCatching { audioManager?.abandonAudioFocusRequest(audioFocusRequest) }
      }
    }
  }

  private fun vibratePattern(
    timings: LongArray,
    amplitudeBuilder: (hasAmplitudeControl: Boolean) -> IntArray,
  ) {
    runCatching {
      val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = appContext.getSystemService(VibratorManager::class.java)
        manager?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Vibrator::class.java)
      }
      if (vibrator?.hasVibrator() != true) return
      val effect = VibrationEffect.createWaveform(
        timings,
        amplitudeBuilder(vibrator.hasAmplitudeControl()),
        -1,
      )
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        vibrator.vibrate(
          effect,
          VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM),
        )
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(
          effect,
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build(),
        )
      }
    }
  }

  private fun trackGainFor(volume: AlertVolume): Float = when (volume) {
    AlertVolume.MUTE -> 0f
    AlertVolume.LOW -> 0.55f
    AlertVolume.NORMAL -> 0.85f
    AlertVolume.LOUD -> 1.0f
    AlertVolume.EXTRA_LOUD -> 1.0f
  }

  private fun playPcmAsync(
    pcm: ShortArray,
    volume: AlertVolume,
    duckAudio: Boolean,
    duckHoldMs: Long,
  ) {
    if (pcm.isEmpty()) return
    val durationMs = TimerToneSynthesizer.durationMs(pcm)
    audioScope.launch {
      runCatching {
        if (duckAudio) {
          val newlyAcquired = acquireDuckingFocus(duckHoldMs)
          if (newlyAcquired) {
            // Brief lead-in so Android's audio mixer starts ducking music before the cue attack.
            delay(DUCK_LEAD_IN_MS)
          }
        }

        val bufferBytes = pcm.size * 2
        val track = AudioTrack.Builder()
          .setAudioAttributes(audioAttributes)
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(TimerToneSynthesizer.SAMPLE_RATE)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setTransferMode(AudioTrack.MODE_STATIC)
          .setBufferSizeInBytes(bufferBytes)
          .build()

        var enhancer: LoudnessEnhancer? = null
        try {
          track.setVolume(trackGainFor(volume))
          if (volume == AlertVolume.EXTRA_LOUD) {
            enhancer = runCatching {
              LoudnessEnhancer(track.audioSessionId).apply {
                setTargetGain(EXTRA_LOUD_GAIN_MB)
                enabled = true
              }
            }.getOrNull()
          }
          track.write(pcm, 0, pcm.size)
          track.play()
          delay(durationMs + TRACK_TAIL_MS)
        } finally {
          runCatching { enhancer?.release() }
          runCatching { track.stop() }
          track.release()
        }
      }
    }
  }

  private companion object {
    const val COUNTDOWN_DUCK_HOLD_MS = 1_350L
    const val ALERT_DUCK_TAIL_MS = 160L
    const val DUCK_LEAD_IN_MS = 35L
    const val TRACK_TAIL_MS = 80L
    const val EXTRA_LOUD_GAIN_MB = 900
    const val COUNTDOWN_VIBRATION_AMPLITUDE = 210
    const val MAX_VIBRATION_AMPLITUDE = 255
  }
}
