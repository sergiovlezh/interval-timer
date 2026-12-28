package com.sergiovlezh.intervaltimer.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sergiovlezh.intervaltimer.domain.model.AccentPalette
import com.sergiovlezh.intervaltimer.domain.model.AlertSoundStyle
import com.sergiovlezh.intervaltimer.domain.model.AlertVolume
import com.sergiovlezh.intervaltimer.domain.model.BaseTheme
import com.sergiovlezh.intervaltimer.domain.model.CenterTapAction
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

val Context.intervalTimerDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "interval_timer_settings"
)

/** Preferences DataStore wrapper managing [TimerSettings] and one-time seed state. */
class SettingsDataStore(
  private val dataStore: DataStore<Preferences>,
) {
  private object Keys {
    val CENTER_TAP_ACTION = stringPreferencesKey("center_tap_action")
    val SHOW_PREV_NEXT = booleanPreferencesKey("show_prev_next_buttons")
    val SHOW_STOP = booleanPreferencesKey("show_stop_button")
    val SHOW_RESTART = booleanPreferencesKey("show_restart_button")
    val BASE_THEME = stringPreferencesKey("base_theme")
    val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
    val COUNTDOWN_BEEPS = booleanPreferencesKey("countdown_beeps_enabled")
    val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
    val ALERT_SOUND_STYLE = stringPreferencesKey("alert_sound_style")
    val ALERT_VOLUME = stringPreferencesKey("alert_volume")
    val AUDIO_DUCKING = booleanPreferencesKey("audio_ducking_enabled")
    val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    val SKIP_FINAL_REST = booleanPreferencesKey("skip_final_rest_on_last_set")
    val SKIP_NESTED_PREP_COOLDOWN = booleanPreferencesKey("skip_nested_prep_and_cooldown")
    val COMPACT_TIMER_BUILDER = booleanPreferencesKey("compact_timer_builder")
    val SEED_INITIALIZED = booleanPreferencesKey("seed_initialized")
    val LEGACY_STARTER_CLEANED = booleanPreferencesKey("legacy_starter_cleaned")
  }

  val settings: Flow<TimerSettings> = dataStore.data.map { prefs ->
    val defaults = TimerSettings()
    val rawTapAction = parseEnum(prefs[Keys.CENTER_TAP_ACTION], defaults.centerTapAction)
    val sanitizedTapAction = if (rawTapAction == CenterTapAction.RESTART_INTERVAL) {
      CenterTapAction.PAUSE_RESUME
    } else {
      rawTapAction
    }
    val rawBaseTheme = parseEnum(prefs[Keys.BASE_THEME], defaults.baseTheme)
    val sanitizedBaseTheme = if (rawBaseTheme == BaseTheme.DARK_GRAY) {
      BaseTheme.OLED_BLACK
    } else {
      rawBaseTheme
    }
    val rawSoundStyle = prefs[Keys.ALERT_SOUND_STYLE]
    val rawAlertVolume = prefs[Keys.ALERT_VOLUME]
    // Migrate legacy AlertSoundStyle.SILENT to unified AlertVolume.MUTE.
    val migratedFromLegacySilent = rawAlertVolume == null && rawSoundStyle == LEGACY_SILENT_STYLE
    val resolvedAlertVolume = if (migratedFromLegacySilent) {
      AlertVolume.MUTE
    } else {
      parseEnum(rawAlertVolume, defaults.alertVolume)
    }
    val resolvedSoundStyle = if (migratedFromLegacySilent) {
      AlertSoundStyle.CRISP_BELL
    } else {
      parseEnum(rawSoundStyle, defaults.alertSoundStyle)
    }
    TimerSettings(
      centerTapAction = sanitizedTapAction,
      showPrevNextButtons = prefs[Keys.SHOW_PREV_NEXT] ?: defaults.showPrevNextButtons,
      showStopButton = prefs[Keys.SHOW_STOP] ?: defaults.showStopButton,
      showRestartButton = prefs[Keys.SHOW_RESTART] ?: defaults.showRestartButton,
      baseTheme = sanitizedBaseTheme,
      accentPalette = parseEnum(prefs[Keys.ACCENT_PALETTE], defaults.accentPalette),
      countdownBeepsEnabled = prefs[Keys.COUNTDOWN_BEEPS] ?: defaults.countdownBeepsEnabled,
      vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: defaults.vibrationEnabled,
      alertSoundStyle = resolvedSoundStyle,
      alertVolume = resolvedAlertVolume,
      audioDuckingEnabled = prefs[Keys.AUDIO_DUCKING] ?: defaults.audioDuckingEnabled,
      keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: defaults.keepScreenOn,
      skipFinalRestOnLastSet = prefs[Keys.SKIP_FINAL_REST] ?: defaults.skipFinalRestOnLastSet,
      skipNestedPrepAndCooldown = prefs[Keys.SKIP_NESTED_PREP_COOLDOWN]
        ?: defaults.skipNestedPrepAndCooldown,
      compactTimerBuilder = prefs[Keys.COMPACT_TIMER_BUILDER] ?: defaults.compactTimerBuilder,
    )
  }

  suspend fun isSeedInitialized(): Boolean =
    dataStore.data.first()[Keys.SEED_INITIALIZED] == true

  suspend fun markSeedInitialized() {
    dataStore.edit { prefs ->
      prefs[Keys.SEED_INITIALIZED] = true
    }
  }

  suspend fun isLegacyStarterCleaned(): Boolean =
    dataStore.data.first()[Keys.LEGACY_STARTER_CLEANED] == true

  suspend fun markLegacyStarterCleaned() {
    dataStore.edit { prefs ->
      prefs[Keys.LEGACY_STARTER_CLEANED] = true
    }
  }

  suspend fun updateSettings(transform: (TimerSettings) -> TimerSettings) {
    val current = settings.first()
    val updated = transform(current)
    dataStore.edit { prefs ->
      prefs[Keys.CENTER_TAP_ACTION] = updated.centerTapAction.name
      prefs[Keys.SHOW_PREV_NEXT] = updated.showPrevNextButtons
      prefs[Keys.SHOW_STOP] = updated.showStopButton
      prefs[Keys.SHOW_RESTART] = updated.showRestartButton
      prefs[Keys.BASE_THEME] = updated.baseTheme.name
      prefs[Keys.ACCENT_PALETTE] = updated.accentPalette.name
      prefs[Keys.COUNTDOWN_BEEPS] = updated.countdownBeepsEnabled
      prefs[Keys.VIBRATION_ENABLED] = updated.vibrationEnabled
      prefs[Keys.ALERT_SOUND_STYLE] = updated.alertSoundStyle.name
      prefs[Keys.ALERT_VOLUME] = updated.alertVolume.name
      prefs[Keys.AUDIO_DUCKING] = updated.audioDuckingEnabled
      prefs[Keys.KEEP_SCREEN_ON] = updated.keepScreenOn
      prefs[Keys.SKIP_FINAL_REST] = updated.skipFinalRestOnLastSet
      prefs[Keys.SKIP_NESTED_PREP_COOLDOWN] = updated.skipNestedPrepAndCooldown
      prefs[Keys.COMPACT_TIMER_BUILDER] = updated.compactTimerBuilder
    }
  }

  suspend fun setCenterTapAction(action: CenterTapAction) =
    updateSettings { it.copy(centerTapAction = action) }

  suspend fun setShowPrevNextButtons(enabled: Boolean) =
    updateSettings { it.copy(showPrevNextButtons = enabled) }

  suspend fun setShowStopButton(enabled: Boolean) =
    updateSettings { it.copy(showStopButton = enabled) }

  suspend fun setShowRestartButton(enabled: Boolean) =
    updateSettings { it.copy(showRestartButton = enabled) }

  suspend fun setBaseTheme(theme: BaseTheme) =
    updateSettings { it.copy(baseTheme = theme) }

  suspend fun setAccentPalette(palette: AccentPalette) =
    updateSettings { it.copy(accentPalette = palette) }

  suspend fun setCountdownBeepsEnabled(enabled: Boolean) =
    updateSettings { it.copy(countdownBeepsEnabled = enabled) }

  suspend fun setVibrationEnabled(enabled: Boolean) =
    updateSettings { it.copy(vibrationEnabled = enabled) }

  suspend fun setAlertSoundStyle(style: AlertSoundStyle) =
    updateSettings { it.copy(alertSoundStyle = style) }

  suspend fun setAlertVolume(volume: AlertVolume) =
    updateSettings { it.copy(alertVolume = volume) }

  suspend fun setAudioDuckingEnabled(enabled: Boolean) =
    updateSettings { it.copy(audioDuckingEnabled = enabled) }

  suspend fun setKeepScreenOn(enabled: Boolean) =
    updateSettings { it.copy(keepScreenOn = enabled) }

  suspend fun setSkipFinalRestOnLastSet(enabled: Boolean) =
    updateSettings { it.copy(skipFinalRestOnLastSet = enabled) }

  suspend fun setSkipNestedPrepAndCooldown(enabled: Boolean) =
    updateSettings { it.copy(skipNestedPrepAndCooldown = enabled) }

  suspend fun setCompactTimerBuilder(enabled: Boolean) =
    updateSettings { it.copy(compactTimerBuilder = enabled) }

  private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T =
    if (raw == null) {
      fallback
    } else {
      runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

  private companion object {
    const val LEGACY_SILENT_STYLE = "SILENT"
  }
}
