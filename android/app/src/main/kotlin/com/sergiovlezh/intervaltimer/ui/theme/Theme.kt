package com.sergiovlezh.intervaltimer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.sergiovlezh.intervaltimer.domain.model.AccentPalette
import com.sergiovlezh.intervaltimer.domain.model.BaseTheme

val LocalPhaseColors = staticCompositionLocalOf { DarkPhaseColors }
val LocalMonoTypography = staticCompositionLocalOf { DefaultMonoTypography }

/** Convenience accessor for custom theme tokens outside standard [MaterialTheme]. */
object IntervalTimerThemeTokens {
  val phaseColors: PhaseColorScheme
    @Composable
    @ReadOnlyComposable
    get() = LocalPhaseColors.current

  val monoTypography: MonoTypography
    @Composable
    @ReadOnlyComposable
    get() = LocalMonoTypography.current
}

/** Resolves whether the given [BaseTheme] should render in dark mode. */
@Composable
fun resolveDarkTheme(baseTheme: BaseTheme): Boolean =
  when (baseTheme) {
    BaseTheme.OLED_BLACK, BaseTheme.DARK_GRAY -> true
    BaseTheme.LIGHT -> false
    BaseTheme.SYSTEM -> isSystemInDarkTheme()
  }

@Composable
fun IntervalTimerTheme(
  baseTheme: BaseTheme = BaseTheme.OLED_BLACK,
  accentPalette: AccentPalette = AccentPalette.MINT_TEAL,
  content: @Composable () -> Unit,
) {
  val isDark = resolveDarkTheme(baseTheme)
  val context = LocalContext.current

  val baseColorScheme: ColorScheme = when {
    accentPalette == AccentPalette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
      if (isDark) {
        val dynamic = dynamicDarkColorScheme(context)
        if (baseTheme == BaseTheme.OLED_BLACK || baseTheme == BaseTheme.SYSTEM) {
          dynamic.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceDim = Color(0xFF000000),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF121416),
            surfaceContainer = Color(0xFF1A1C1E),
            surfaceContainerHigh = Color(0xFF24282C),
            surfaceContainerHighest = Color(0xFF2E3237),
          )
        } else {
          dynamic
        }
      } else {
        dynamicLightColorScheme(context)
      }
    }
    !isDark -> LightAppColorScheme
    baseTheme == BaseTheme.DARK_GRAY -> DarkGrayColorScheme
    else -> OledDarkColorScheme
  }

  val colorScheme = baseColorScheme.withAccentPalette(palette = accentPalette, isDark = isDark)
  val phaseColors = if (isDark) DarkPhaseColors else LightPhaseColors

  CompositionLocalProvider(
    LocalPhaseColors provides phaseColors,
    LocalMonoTypography provides DefaultMonoTypography,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      shapes = IntervalTimerShapes,
      typography = IntervalTimerTypography,
      content = content,
    )
  }
}
