package com.sergiovlezh.intervaltimer.ui.settings

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.data.local.prefs.AppLanguageManager
import com.sergiovlezh.intervaltimer.data.local.prefs.SettingsDataStore
import com.sergiovlezh.intervaltimer.domain.model.AccentPalette
import com.sergiovlezh.intervaltimer.domain.model.AlertSoundStyle
import com.sergiovlezh.intervaltimer.domain.model.AlertVolume
import com.sergiovlezh.intervaltimer.domain.model.AppLanguageOption
import com.sergiovlezh.intervaltimer.domain.model.AppLanguageResolver
import com.sergiovlezh.intervaltimer.domain.model.BaseTheme
import com.sergiovlezh.intervaltimer.domain.model.CenterTapAction
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import com.sergiovlezh.intervaltimer.service.TimerFeedbackManager
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.resolveDarkTheme
import com.sergiovlezh.intervaltimer.ui.theme.swatchColors
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
  settings: TimerSettings,
  settingsDataStore: SettingsDataStore,
  feedbackManager: TimerFeedbackManager,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val scope = rememberCoroutineScope()
  val context = LocalContext.current
  val configuration = LocalConfiguration.current
  val languageVersion by AppLanguageManager.languageChangeVersion.collectAsStateWithLifecycle()
  val languageOptions = remember(context) { AppLanguageManager.getAvailableOptions(context) }
  val selectedLanguageTag = remember(context, configuration, languageVersion) {
    AppLanguageManager.getSelectedLanguageTag(context)
  }

  SettingsContent(
    settings = settings,
    languageOptions = languageOptions,
    selectedLanguageTag = selectedLanguageTag,
    onBack = onBack,
    onCenterTapActionChange = { action ->
      scope.launch { settingsDataStore.setCenterTapAction(action) }
    },
    onShowPrevNextChange = { enabled ->
      scope.launch { settingsDataStore.setShowPrevNextButtons(enabled) }
    },
    onShowStopChange = { enabled ->
      scope.launch { settingsDataStore.setShowStopButton(enabled) }
    },
    onShowRestartChange = { enabled ->
      scope.launch { settingsDataStore.setShowRestartButton(enabled) }
    },
    onBaseThemeChange = { theme ->
      scope.launch { settingsDataStore.setBaseTheme(theme) }
    },
    onAccentPaletteChange = { palette ->
      scope.launch { settingsDataStore.setAccentPalette(palette) }
    },
    onCountdownBeepsChange = { enabled ->
      scope.launch { settingsDataStore.setCountdownBeepsEnabled(enabled) }
    },
    onAudioDuckingChange = { enabled ->
      scope.launch { settingsDataStore.setAudioDuckingEnabled(enabled) }
      if (!enabled) {
        feedbackManager.releaseAudioFocus()
      }
    },
    onVibrationChange = { enabled ->
      scope.launch { settingsDataStore.setVibrationEnabled(enabled) }
      if (enabled) {
        feedbackManager.vibratePhaseChange()
      }
    },
    onAlertVolumeChange = { volume ->
      scope.launch { settingsDataStore.setAlertVolume(volume) }
      if (volume == AlertVolume.MUTE) {
        feedbackManager.releaseAudioFocus()
      } else {
        feedbackManager.playPhaseChanged(
          style = settings.alertSoundStyle,
          phase = IntervalPhase.WORK,
          volume = volume,
          duckAudio = settings.audioDuckingEnabled,
        )
      }
    },
    onAlertSoundStyleChange = { style ->
      scope.launch { settingsDataStore.setAlertSoundStyle(style) }
      feedbackManager.playPhaseChanged(
        style = style,
        phase = IntervalPhase.WORK,
        volume = settings.alertVolume,
        duckAudio = settings.audioDuckingEnabled,
      )
    },
    onKeepScreenOnChange = { enabled ->
      scope.launch { settingsDataStore.setKeepScreenOn(enabled) }
    },
    onSkipFinalRestChange = { enabled ->
      scope.launch { settingsDataStore.setSkipFinalRestOnLastSet(enabled) }
    },
    onSkipNestedPrepCooldownChange = { enabled ->
      scope.launch { settingsDataStore.setSkipNestedPrepAndCooldown(enabled) }
    },
    onCompactTimerBuilderChange = { enabled ->
      scope.launch { settingsDataStore.setCompactTimerBuilder(enabled) }
    },
    onLanguageTagChange = { tag ->
      AppLanguageManager.setLanguageTag(context, tag)
    },
    modifier = modifier,
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SettingsContent(
  settings: TimerSettings,
  languageOptions: List<AppLanguageOption>,
  selectedLanguageTag: String?,
  onBack: () -> Unit,
  onCenterTapActionChange: (CenterTapAction) -> Unit,
  onShowPrevNextChange: (Boolean) -> Unit,
  onShowStopChange: (Boolean) -> Unit,
  onShowRestartChange: (Boolean) -> Unit,
  onBaseThemeChange: (BaseTheme) -> Unit,
  onAccentPaletteChange: (AccentPalette) -> Unit,
  onCountdownBeepsChange: (Boolean) -> Unit,
  onAudioDuckingChange: (Boolean) -> Unit,
  onVibrationChange: (Boolean) -> Unit,
  onAlertVolumeChange: (AlertVolume) -> Unit,
  onAlertSoundStyleChange: (AlertSoundStyle) -> Unit,
  onKeepScreenOnChange: (Boolean) -> Unit,
  onSkipFinalRestChange: (Boolean) -> Unit,
  onSkipNestedPrepCooldownChange: (Boolean) -> Unit,
  onCompactTimerBuilderChange: (Boolean) -> Unit,
  onLanguageTagChange: (String?) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showLanguageDialog by remember { mutableStateOf(false) }
  val activeLanguageLabel = if (selectedLanguageTag == null) {
    stringResource(R.string.settings_language_system)
  } else {
    languageOptions.firstOrNull { it.languageTag == selectedLanguageTag }?.nativeLabel
      ?: AppLanguageResolver.nativeDisplayName(selectedLanguageTag)
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(R.string.menu_settings_title),
            style = MaterialTheme.typography.headlineSmall,
          )
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Section 1: Active Player Controls
      SettingsSectionCard(title = stringResource(R.string.settings_section_controls)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.settings_center_tap_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          val tapOptions = listOf(
            CenterTapAction.PAUSE_RESUME to R.string.settings_tap_pause,
            CenterTapAction.NEXT_INTERVAL to R.string.settings_tap_next,
            CenterTapAction.NONE to R.string.settings_tap_none,
          )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            tapOptions.forEachIndexed { index, (action, labelRes) ->
              SegmentedButton(
                selected = settings.centerTapAction == action,
                onClick = { onCenterTapActionChange(action) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = tapOptions.size),
                label = {
                  Text(
                    text = stringResource(labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                  )
                },
              )
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)

        Text(
          text = stringResource(R.string.settings_visible_buttons),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        SettingsSwitchRow(
          label = stringResource(R.string.settings_show_prev_next),
          checked = settings.showPrevNextButtons,
          onCheckedChange = onShowPrevNextChange,
        )
        SettingsSwitchRow(
          label = stringResource(R.string.settings_show_stop),
          checked = settings.showStopButton,
          onCheckedChange = onShowStopChange,
        )
        SettingsSwitchRow(
          label = stringResource(R.string.settings_show_restart),
          checked = settings.showRestartButton,
          onCheckedChange = onShowRestartChange,
        )
      }

      // Section 2: Appearance & Color Palettes
      SettingsSectionCard(title = stringResource(R.string.settings_section_appearance)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.settings_base_theme),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          val themes = listOf(
            BaseTheme.OLED_BLACK to R.string.settings_theme_oled,
            BaseTheme.LIGHT to R.string.settings_theme_light,
            BaseTheme.SYSTEM to R.string.settings_theme_system,
          )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            themes.forEachIndexed { index, (theme, labelRes) ->
              SegmentedButton(
                selected = settings.baseTheme == theme,
                onClick = { onBaseThemeChange(theme) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = themes.size),
                label = {
                  Text(
                    text = stringResource(labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall,
                  )
                },
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = stringResource(R.string.settings_accent_palette),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          val isDark = resolveDarkTheme(settings.baseTheme)
          val context = LocalContext.current
          val palettes = listOf(
            AccentPalette.MINT_TEAL to R.string.palette_mint_teal,
            AccentPalette.DYNAMIC to R.string.palette_dynamic,
            AccentPalette.ELECTRIC_CORAL to R.string.palette_coral,
            AccentPalette.COBALT_BLUE to R.string.palette_cobalt,
            AccentPalette.AMBER_GOLD to R.string.palette_amber,
            AccentPalette.MONOCHROME_WHITE to R.string.palette_mono,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            palettes.forEach { (palette, descRes) ->
              val (swatchColor, iconTint) = if (
                palette == AccentPalette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
              ) {
                val dyn = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                dyn.primary to dyn.onPrimary
              } else {
                palette.swatchColors(isDark)
              }
              val selected = settings.accentPalette == palette
              val desc = stringResource(descRes)
              Box(
                modifier = Modifier
                  .size(44.dp)
                  .clip(CircleShape)
                  .background(swatchColor)
                  .then(
                    if (selected) {
                      Modifier.border(
                        BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface),
                        CircleShape,
                      )
                    } else {
                      Modifier
                    }
                  )
                  .semantics { contentDescription = desc }
                  .clickable { onAccentPaletteChange(palette) },
                contentAlignment = Alignment.Center,
              ) {
                when {
                  selected -> Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                  )
                  palette == AccentPalette.DYNAMIC -> Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)

        SettingsSwitchRow(
          label = stringResource(R.string.settings_compact_timer_builder),
          subtitle = stringResource(R.string.settings_compact_timer_builder_subtitle),
          checked = settings.compactTimerBuilder,
          onCheckedChange = onCompactTimerBuilderChange,
        )
      }

      // Section 3: Sound & Haptics
      SettingsSectionCard(title = stringResource(R.string.settings_section_sound)) {
        SettingsSwitchRow(
          label = stringResource(R.string.settings_countdown_beeps),
          checked = settings.countdownBeepsEnabled,
          onCheckedChange = onCountdownBeepsChange,
        )
        SettingsSwitchRow(
          label = stringResource(R.string.settings_audio_ducking),
          checked = settings.audioDuckingEnabled,
          onCheckedChange = onAudioDuckingChange,
        )
        SettingsSwitchRow(
          label = stringResource(R.string.settings_vibration),
          checked = settings.vibrationEnabled,
          onCheckedChange = onVibrationChange,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.settings_alert_volume),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          val volumes = listOf(
            AlertVolume.MUTE to R.string.volume_mute,
            AlertVolume.LOW to R.string.volume_low,
            AlertVolume.NORMAL to R.string.volume_normal,
            AlertVolume.LOUD to R.string.volume_loud,
            AlertVolume.EXTRA_LOUD to R.string.volume_extra_loud,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            volumes.forEach { (volume, labelRes) ->
              val selected = settings.alertVolume == volume
              FilterChip(
                selected = selected,
                onClick = { onAlertVolumeChange(volume) },
                shape = CircleShape,
                label = { Text(stringResource(labelRes)) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.settings_sound_style),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          val styles = listOf(
            AlertSoundStyle.CRISP_BELL to R.string.sound_crisp_bell,
            AlertSoundStyle.SOFT_CHIME to R.string.sound_soft_chime,
            AlertSoundStyle.DIGITAL_BEEP to R.string.sound_digital_beep,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            styles.forEach { (style, labelRes) ->
              val selected = settings.alertSoundStyle == style
              FilterChip(
                selected = selected,
                onClick = { onAlertSoundStyleChange(style) },
                shape = CircleShape,
                label = { Text(stringResource(labelRes)) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
              )
            }
          }
        }
      }

      // Section 4: Workout Behavior
      SettingsSectionCard(title = stringResource(R.string.settings_section_behavior)) {
        SettingsSwitchRow(
          label = stringResource(R.string.settings_keep_screen_on),
          checked = settings.keepScreenOn,
          onCheckedChange = onKeepScreenOnChange,
        )
        SettingsSwitchRow(
          label = stringResource(R.string.settings_skip_final_rest),
          checked = settings.skipFinalRestOnLastSet,
          onCheckedChange = onSkipFinalRestChange,
        )
        SettingsSwitchRow(
          label = stringResource(R.string.settings_skip_nested_prep_cooldown),
          checked = settings.skipNestedPrepAndCooldown,
          onCheckedChange = onSkipNestedPrepCooldownChange,
        )
        Text(
          text = stringResource(R.string.settings_skip_nested_prep_cooldown_desc),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Section 5: General
      SettingsSectionCard(title = stringResource(R.string.settings_section_general)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable { showLanguageDialog = true }
            .padding(vertical = 4.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Rounded.Language,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = stringResource(R.string.settings_language_title),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = activeLanguageLabel,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }

  if (showLanguageDialog) {
    LanguagePickerDialog(
      options = languageOptions,
      selectedTag = selectedLanguageTag,
      onSelect = { tag ->
        showLanguageDialog = false
        onLanguageTagChange(tag)
      },
      onDismiss = { showLanguageDialog = false },
    )
  }
}

@Composable
private fun LanguagePickerDialog(
  options: List<AppLanguageOption>,
  selectedTag: String?,
  onSelect: (String?) -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(text = stringResource(R.string.settings_language_dialog_title))
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .selectableGroup(),
      ) {
        options.forEach { option ->
          val selected = option.languageTag == selectedTag
          val label = if (option.isSystem) {
            stringResource(R.string.settings_language_system)
          } else {
            option.nativeLabel
          }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = { onSelect(option.languageTag) },
              )
              .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            RadioButton(
              selected = selected,
              onClick = null,
            )
            Text(
              text = label,
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(text = stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
private fun SettingsSectionCard(
  title: String,
  content: @Composable () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
      )
      content()
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  label: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  subtitle: String? = null,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onCheckedChange(!checked) }
      .padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .padding(end = 12.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (subtitle != null) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun SettingsContentPreview() {
  IntervalTimerTheme {
    SettingsContent(
      settings = TimerSettings(),
      languageOptions = AppLanguageResolver.buildOptions(listOf("en", "es")),
      selectedLanguageTag = null,
      onBack = {},
      onCenterTapActionChange = {},
      onShowPrevNextChange = {},
      onShowStopChange = {},
      onShowRestartChange = {},
      onBaseThemeChange = {},
      onAccentPaletteChange = {},
      onCountdownBeepsChange = {},
      onAudioDuckingChange = {},
      onVibrationChange = {},
      onAlertVolumeChange = {},
      onAlertSoundStyleChange = {},
      onKeepScreenOnChange = {},
      onSkipFinalRestChange = {},
      onSkipNestedPrepCooldownChange = {},
      onCompactTimerBuilderChange = {},
      onLanguageTagChange = {},
    )
  }
}
