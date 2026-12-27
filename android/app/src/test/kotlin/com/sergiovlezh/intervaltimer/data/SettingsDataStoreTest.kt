package com.sergiovlezh.intervaltimer.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.domain.model.AccentPalette
import com.sergiovlezh.intervaltimer.domain.model.AlertSoundStyle
import com.sergiovlezh.intervaltimer.domain.model.AlertVolume
import com.sergiovlezh.intervaltimer.domain.model.BaseTheme
import com.sergiovlezh.intervaltimer.domain.model.CenterTapAction
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsDataStoreTest {

  @get:Rule
  val tempFolder = TemporaryFolder()

  @Test
  fun emitsDefaultsAndPersistsAllUpdatedSettings() = runTest {
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.newFolder(), "test_settings.preferences_pb") },
    )
    val settingsStore = SettingsDataStore(dataStore)

    val defaults = TimerSettings()
    assertEquals(AlertVolume.LOUD, defaults.alertVolume)
    assertTrue(defaults.audioDuckingEnabled)
    assertTrue(defaults.skipNestedPrepAndCooldown)
    assertFalse(defaults.compactTimerBuilder)
    assertEquals(defaults, settingsStore.settings.first())
    assertFalse(settingsStore.isSeedInitialized())

    settingsStore.setCenterTapAction(CenterTapAction.NEXT_INTERVAL)
    settingsStore.setShowPrevNextButtons(false)
    settingsStore.setShowStopButton(false)
    settingsStore.setShowRestartButton(false)
    settingsStore.setBaseTheme(BaseTheme.LIGHT)
    settingsStore.setAccentPalette(AccentPalette.ELECTRIC_CORAL)
    settingsStore.setCountdownBeepsEnabled(false)
    settingsStore.setVibrationEnabled(false)
    settingsStore.setAlertSoundStyle(AlertSoundStyle.SOFT_CHIME)
    settingsStore.setAlertVolume(AlertVolume.EXTRA_LOUD)
    settingsStore.setAudioDuckingEnabled(false)
    settingsStore.setKeepScreenOn(false)
    settingsStore.setSkipFinalRestOnLastSet(false)
    settingsStore.setSkipNestedPrepAndCooldown(false)
    settingsStore.setCompactTimerBuilder(true)
    settingsStore.markSeedInitialized()

    val updated = settingsStore.settings.first()
    assertEquals(
      TimerSettings(
        centerTapAction = CenterTapAction.NEXT_INTERVAL,
        showPrevNextButtons = false,
        showStopButton = false,
        showRestartButton = false,
        baseTheme = BaseTheme.LIGHT,
        accentPalette = AccentPalette.ELECTRIC_CORAL,
        countdownBeepsEnabled = false,
        vibrationEnabled = false,
        alertSoundStyle = AlertSoundStyle.SOFT_CHIME,
        alertVolume = AlertVolume.EXTRA_LOUD,
        audioDuckingEnabled = false,
        keepScreenOn = false,
        skipFinalRestOnLastSet = false,
        skipNestedPrepAndCooldown = false,
        compactTimerBuilder = true,
      ),
      updated,
    )
    assertTrue(settingsStore.isSeedInitialized())
  }

  @Test
  fun migratesLegacySilentSoundStyleToAlertVolumeMute() = runTest {
    val dataStore = PreferenceDataStoreFactory.create(
      scope = backgroundScope,
      produceFile = { File(tempFolder.newFolder(), "legacy_settings.preferences_pb") },
    )
    dataStore.edit { prefs ->
      prefs[stringPreferencesKey("alert_sound_style")] = "SILENT"
    }
    val settingsStore = SettingsDataStore(dataStore)

    val migrated = settingsStore.settings.first()
    assertEquals(AlertVolume.MUTE, migrated.alertVolume)
    assertEquals(AlertSoundStyle.CRISP_BELL, migrated.alertSoundStyle)
  }
}
