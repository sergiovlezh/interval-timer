package com.sergiovlezh.intervaltimer.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.sergiovlezh.intervaltimer.domain.model.AccentPalette
import com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey

// Exact OLED Material 3 Tokens from design-docs/stitch/DESIGN.md & tailwind.config.js

val MintTealAccent = Color(0xFF00D2B8)
val CyanAccent = Color(0xFF4FD8EB)

val OledDarkColorScheme = darkColorScheme(
  primary = Color(0xFF46EFD4),
  onPrimary = Color(0xFF00382F),
  primaryContainer = Color(0xFF00D2B8),
  onPrimaryContainer = Color(0xFF00382F),
  secondary = Color(0xFF4FD8EB),
  onSecondary = Color(0xFF00363D),
  secondaryContainer = Color(0xFF004F57),
  onSecondaryContainer = Color(0xFF96F0FF),
  tertiary = Color(0xFFD0BCFF),
  onTertiary = Color(0xFF37265E),
  tertiaryContainer = Color(0xFF4D3D76),
  onTertiaryContainer = Color(0xFFE9DDFF),
  error = Color(0xFFFFB4AB),
  onError = Color(0xFF690005),
  errorContainer = Color(0xFF93000A),
  onErrorContainer = Color(0xFFFFDAD6),
  background = Color(0xFF000000),
  onBackground = Color(0xFFE2E2E5),
  surface = Color(0xFF000000),
  onSurface = Color(0xFFE2E2E5),
  surfaceVariant = Color(0xFF3B4A46),
  onSurfaceVariant = Color(0xFFBACAC5),
  outline = Color(0xFF85948F),
  outlineVariant = Color(0xFF3B4A46),
  inverseSurface = Color(0xFFE2E2E5),
  inverseOnSurface = Color(0xFF1A1C1E),
  inversePrimary = Color(0xFF006B5D),
  surfaceDim = Color(0xFF000000),
  surfaceBright = Color(0xFF2C3035),
  surfaceContainerLowest = Color(0xFF000000),
  surfaceContainerLow = Color(0xFF121416),
  surfaceContainer = Color(0xFF1A1C1E),
  surfaceContainerHigh = Color(0xFF24282C),
  surfaceContainerHighest = Color(0xFF2E3237),
)

val DarkGrayColorScheme = OledDarkColorScheme.copy(
  background = Color(0xFF101416),
  surface = Color(0xFF101416),
  surfaceDim = Color(0xFF101416),
  surfaceBright = Color(0xFF363A3C),
  surfaceContainerLowest = Color(0xFF0B0F11),
  surfaceContainerLow = Color(0xFF161A1D),
  surfaceContainer = Color(0xFF1D2125),
  surfaceContainerHigh = Color(0xFF272B30),
  surfaceContainerHighest = Color(0xFF31363B),
)

val LightAppColorScheme = lightColorScheme(
  primary = Color(0xFF006B5D),
  onPrimary = Color(0xFFFFFFFF),
  primaryContainer = Color(0xFF00D2B8),
  onPrimaryContainer = Color(0xFF00382F),
  secondary = Color(0xFF006874),
  onSecondary = Color(0xFFFFFFFF),
  secondaryContainer = Color(0xFF68ECFF),
  onSecondaryContainer = Color(0xFF00363D),
  tertiary = Color(0xFF665590),
  onTertiary = Color(0xFFFFFFFF),
  tertiaryContainer = Color(0xFFE9DDFF),
  onTertiaryContainer = Color(0xFF210F48),
  error = Color(0xFFBA1A1A),
  onError = Color(0xFFFFFFFF),
  errorContainer = Color(0xFFFFDAD6),
  onErrorContainer = Color(0xFF410002),
  background = Color(0xFFF9F9FC),
  onBackground = Color(0xFF1A1C1E),
  surface = Color(0xFFF9F9FC),
  onSurface = Color(0xFF1A1C1E),
  surfaceVariant = Color(0xFFD6E6E1),
  onSurfaceVariant = Color(0xFF3B4A46),
  outline = Color(0xFF687673),
  outlineVariant = Color(0xFFBACAC5),
  inverseSurface = Color(0xFF2F3133),
  inverseOnSurface = Color(0xFFF0F0F3),
  inversePrimary = Color(0xFF2ADEC3),
  surfaceDim = Color(0xFFDADADC),
  surfaceBright = Color(0xFFFFFFFF),
  surfaceContainerLowest = Color(0xFFFFFFFF),
  surfaceContainerLow = Color(0xFFF3F3F6),
  surfaceContainer = Color(0xFFEEEEF0),
  surfaceContainerHigh = Color(0xFFE8E8EA),
  surfaceContainerHighest = Color(0xFFE2E2E5),
)

/** Semantic color tokens for one of the 8 adaptive `SemanticColorKey` values. */
@Immutable
data class SemanticColorTokens(
  val accent: Color,
  val onAccent: Color,
  val container: Color,
  val onContainer: Color,
)

/** Semantic interval phase colors harmonized for OLED dark and daylight contrast (8-color v2 palette). */
@Immutable
data class PhaseColorScheme(
  val preparation: Color,
  val onPreparation: Color,
  val preparationContainer: Color,
  val onPreparationContainer: Color,
  val work: Color,
  val onWork: Color,
  val workContainer: Color,
  val onWorkContainer: Color,
  val rest: Color,
  val onRest: Color,
  val restContainer: Color,
  val onRestContainer: Color,
  val coolDown: Color,
  val onCoolDown: Color,
  val coolDownContainer: Color,
  val onCoolDownContainer: Color,
  val timeBlock: Color,
  val onTimeBlock: Color,
  val timeBlockContainer: Color,
  val onTimeBlockContainer: Color,
  val coral: Color,
  val onCoral: Color,
  val coralContainer: Color,
  val onCoralContainer: Color,
  val cyan: Color,
  val onCyan: Color,
  val cyanContainer: Color,
  val onCyanContainer: Color,
  val mono: Color,
  val onMono: Color,
  val monoContainer: Color,
  val onMonoContainer: Color,
) {
  fun forKey(key: SemanticColorKey): SemanticColorTokens = when (key) {
    SemanticColorKey.MINT_TEAL -> SemanticColorTokens(work, onWork, workContainer, onWorkContainer)
    SemanticColorKey.SKY_BLUE -> SemanticColorTokens(rest, onRest, restContainer, onRestContainer)
    SemanticColorKey.AMBER -> SemanticColorTokens(preparation, onPreparation, preparationContainer, onPreparationContainer)
    SemanticColorKey.LAVENDER -> SemanticColorTokens(coolDown, onCoolDown, coolDownContainer, onCoolDownContainer)
    SemanticColorKey.SLATE -> SemanticColorTokens(timeBlock, onTimeBlock, timeBlockContainer, onTimeBlockContainer)
    SemanticColorKey.CORAL -> SemanticColorTokens(coral, onCoral, coralContainer, onCoralContainer)
    SemanticColorKey.CYAN -> SemanticColorTokens(cyan, onCyan, cyanContainer, onCyanContainer)
    SemanticColorKey.MONO -> SemanticColorTokens(mono, onMono, monoContainer, onMonoContainer)
  }
}

val DarkPhaseColors = PhaseColorScheme(
  preparation = Color(0xFFFFB951),
  onPreparation = Color(0xFF452B00),
  preparationContainer = Color(0xFF633F00),
  onPreparationContainer = Color(0xFFFFDDB3),
  work = Color(0xFF00E5C3),
  onWork = Color(0xFF00382E),
  workContainer = Color(0xFF005143),
  onWorkContainer = Color(0xFF42FDDA),
  rest = Color(0xFF7CC8FF),
  onRest = Color(0xFF00344E),
  restContainer = Color(0xFF004B6F),
  onRestContainer = Color(0xFFCAE6FF),
  coolDown = Color(0xFFD0BCFF),
  onCoolDown = Color(0xFF37265E),
  coolDownContainer = Color(0xFF4D3D76),
  onCoolDownContainer = Color(0xFFE9DDFF),
  timeBlock = Color(0xFFB8C8D0),
  onTimeBlock = Color(0xFF0F1E23),
  timeBlockContainer = Color(0xFF243339),
  onTimeBlockContainer = Color(0xFFD5E5ED),
  coral = Color(0xFFFF8A80),
  onCoral = Color(0xFF410002),
  coralContainer = Color(0xFF69000A),
  onCoralContainer = Color(0xFFFFDAD6),
  cyan = Color(0xFF4FD8EB),
  onCyan = Color(0xFF00363D),
  cyanContainer = Color(0xFF004F57),
  onCyanContainer = Color(0xFF96F0FF),
  mono = Color(0xFFE2E2E5),
  onMono = Color(0xFF121416),
  monoContainer = Color(0xFF3B4046),
  onMonoContainer = Color(0xFFF3F3F6),
)

val LightPhaseColors = PhaseColorScheme(
  preparation = Color(0xFF825500),
  onPreparation = Color(0xFFFFFFFF),
  preparationContainer = Color(0xFFFFDDB3),
  onPreparationContainer = Color(0xFF291800),
  work = Color(0xFF006B5A),
  onWork = Color(0xFFFFFFFF),
  workContainer = Color(0xFF42FDDA),
  onWorkContainer = Color(0xFF00201A),
  rest = Color(0xFF006492),
  onRest = Color(0xFFFFFFFF),
  restContainer = Color(0xFFCAE6FF),
  onRestContainer = Color(0xFF001E2F),
  coolDown = Color(0xFF684FA4),
  onCoolDown = Color(0xFFFFFFFF),
  coolDownContainer = Color(0xFFE9DDFF),
  onCoolDownContainer = Color(0xFF23005C),
  timeBlock = Color(0xFF4A626D),
  onTimeBlock = Color(0xFFFFFFFF),
  timeBlockContainer = Color(0xFFD5E5ED),
  onTimeBlockContainer = Color(0xFF0F1E23),
  coral = Color(0xFFB3261E),
  onCoral = Color(0xFFFFFFFF),
  coralContainer = Color(0xFFFFDAD6),
  onCoralContainer = Color(0xFF410002),
  cyan = Color(0xFF006874),
  onCyan = Color(0xFFFFFFFF),
  cyanContainer = Color(0xFF96F0FF),
  onCyanContainer = Color(0xFF001F24),
  mono = Color(0xFF1A1C1E),
  onMono = Color(0xFFFFFFFF),
  monoContainer = Color(0xFFD4D6DC),
  onMonoContainer = Color(0xFF121416),
)

/** Applies one of the 5 non-dynamic accent color palettes to a base [ColorScheme]. */
fun ColorScheme.withAccentPalette(
  palette: AccentPalette,
  isDark: Boolean,
): ColorScheme =
  when (palette) {
    AccentPalette.MINT_TEAL, AccentPalette.DYNAMIC -> this
    AccentPalette.ELECTRIC_CORAL -> if (isDark) {
      copy(
        primary = Color(0xFFFF8A80),
        onPrimary = Color(0xFF4A0005),
        primaryContainer = Color(0xFFFF5252),
        onPrimaryContainer = Color(0xFF2D0002),
        secondary = Color(0xFFFFB4AB),
        onSecondary = Color(0xFF4A0005),
        secondaryContainer = Color(0xFF69000A),
        onSecondaryContainer = Color(0xFFFFDAD6),
      )
    } else {
      copy(
        primary = Color(0xFFB3261E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFF8A80),
        onPrimaryContainer = Color(0xFF410002),
        secondary = Color(0xFF9E3F37),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFDAD6),
        onSecondaryContainer = Color(0xFF410002),
      )
    }
    AccentPalette.COBALT_BLUE -> if (isDark) {
      copy(
        primary = Color(0xFF7CC8FF),
        onPrimary = Color(0xFF00344E),
        primaryContainer = Color(0xFF4CA8EB),
        onPrimaryContainer = Color(0xFF001E2F),
        secondary = Color(0xFFA0D5FF),
        onSecondary = Color(0xFF00344E),
        secondaryContainer = Color(0xFF004B6F),
        onSecondaryContainer = Color(0xFFCAE6FF),
      )
    } else {
      copy(
        primary = Color(0xFF006492),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF7CC8FF),
        onPrimaryContainer = Color(0xFF001E2F),
        secondary = Color(0xFF2B6088),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFCAE6FF),
        onSecondaryContainer = Color(0xFF001E2F),
      )
    }
    AccentPalette.AMBER_GOLD -> if (isDark) {
      copy(
        primary = Color(0xFFFFB951),
        onPrimary = Color(0xFF452B00),
        primaryContainer = Color(0xFFF5A623),
        onPrimaryContainer = Color(0xFF291800),
        secondary = Color(0xFFFFD180),
        onSecondary = Color(0xFF452B00),
        secondaryContainer = Color(0xFF633F00),
        onSecondaryContainer = Color(0xFFFFDDB3),
      )
    } else {
      copy(
        primary = Color(0xFF825500),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFFB951),
        onPrimaryContainer = Color(0xFF291800),
        secondary = Color(0xFF7A591C),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFFDDB3),
        onSecondaryContainer = Color(0xFF291800),
      )
    }
    AccentPalette.MONOCHROME_WHITE -> if (isDark) {
      copy(
        primary = Color(0xFFFFFFFF),
        onPrimary = Color(0xFF1A1C1E),
        primaryContainer = Color(0xFFE2E2E5),
        onPrimaryContainer = Color(0xFF121416),
        secondary = Color(0xFFBACAC5),
        onSecondary = Color(0xFF1A1C1E),
        secondaryContainer = Color(0xFF2E3237),
        onSecondaryContainer = Color(0xFFE2E2E5),
      )
    } else {
      copy(
        primary = Color(0xFF1A1C1E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF2F3133),
        onPrimaryContainer = Color(0xFFFFFFFF),
        secondary = Color(0xFF4A4D50),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE2E2E5),
        onSecondaryContainer = Color(0xFF1A1C1E),
      )
    }
  }

/** Returns `(swatchBackground, iconTint)` matching each palette's real primary/onPrimary in the active theme. */
fun AccentPalette.swatchColors(isDark: Boolean): Pair<Color, Color> = when (this) {
  AccentPalette.MINT_TEAL -> if (isDark) {
    MintTealAccent to Color(0xFF001F1A)
  } else {
    Color(0xFF006B5D) to Color.White
  }
  AccentPalette.DYNAMIC -> if (isDark) {
    Color(0xFFD0BCFF) to Color(0xFF210F48)
  } else {
    Color(0xFF665590) to Color.White
  }
  AccentPalette.ELECTRIC_CORAL -> if (isDark) {
    Color(0xFFFF8A80) to Color(0xFF4A0005)
  } else {
    Color(0xFFB3261E) to Color.White
  }
  AccentPalette.COBALT_BLUE -> if (isDark) {
    Color(0xFF7CC8FF) to Color(0xFF001E2F)
  } else {
    Color(0xFF006492) to Color.White
  }
  AccentPalette.AMBER_GOLD -> if (isDark) {
    Color(0xFFFFB951) to Color(0xFF291800)
  } else {
    Color(0xFF825500) to Color.White
  }
  AccentPalette.MONOCHROME_WHITE -> if (isDark) {
    Color(0xFFE2E2E5) to Color(0xFF121416)
  } else {
    Color(0xFF1A1C1E) to Color.White
  }
}
