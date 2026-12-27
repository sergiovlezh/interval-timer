package com.sergiovlezh.intervaltimer.domain.model

/** Action executed when tapping the center of the active timer ring. */
enum class CenterTapAction {
  PAUSE_RESUME,
  NEXT_INTERVAL,
  RESTART_INTERVAL,
  NONE,
}

/** Base canvas theme mode configured in Settings. */
enum class BaseTheme {
  OLED_BLACK,
  DARK_GRAY,
  LIGHT,
  SYSTEM,
}

/** Accent color palette configured in Settings. */
enum class AccentPalette {
  MINT_TEAL,
  DYNAMIC,
  ELECTRIC_CORAL,
  COBALT_BLUE,
  AMBER_GOLD,
  MONOCHROME_WHITE,
}

/** Audio cue sound profile for countdown beeps and phase transitions. */
enum class AlertSoundStyle {
  CRISP_BELL,
  SOFT_CHIME,
  DIGITAL_BEEP,
}

/** Relative volume level applied to synthesized timer audio cues on the media stream. */
enum class AlertVolume {
  MUTE,
  LOW,
  NORMAL,
  LOUD,
  EXTRA_LOUD,
}

/** User preferences governing active player controls, appearance, audio, and rules. */
data class TimerSettings(
  val centerTapAction: CenterTapAction = CenterTapAction.PAUSE_RESUME,
  val showPrevNextButtons: Boolean = true,
  val showStopButton: Boolean = true,
  val showRestartButton: Boolean = true,
  val baseTheme: BaseTheme = BaseTheme.OLED_BLACK,
  val accentPalette: AccentPalette = AccentPalette.MINT_TEAL,
  val countdownBeepsEnabled: Boolean = true,
  val vibrationEnabled: Boolean = true,
  val alertSoundStyle: AlertSoundStyle = AlertSoundStyle.CRISP_BELL,
  val alertVolume: AlertVolume = AlertVolume.LOUD,
  val audioDuckingEnabled: Boolean = true,
  val keepScreenOn: Boolean = true,
  val skipFinalRestOnLastSet: Boolean = true,
  val skipNestedPrepAndCooldown: Boolean = true,
  val compactTimerBuilder: Boolean = false,
)
