package com.sergiovlezh.intervaltimer.ui.theme

import androidx.compose.ui.graphics.Color
import com.sergiovlezh.intervaltimer.domain.model.AccentPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AccentSwatchColorsTest {

  @Test
  fun lightAndDarkSwatchesMatchPaletteTokensAndAreDistinct() {
    AccentPalette.entries.forEach { palette ->
      val (darkBg, _) = palette.swatchColors(isDark = true)
      val (lightBg, lightIcon) = palette.swatchColors(isDark = false)
      assertNotEquals("Expected distinct light/dark swatch for $palette", darkBg, lightBg)
      assertEquals("Expected white icon tint in light mode for $palette", Color.White, lightIcon)
    }

    assertEquals(
      Color(0xFF1A1C1E) to Color.White,
      AccentPalette.MONOCHROME_WHITE.swatchColors(isDark = false),
    )
    assertEquals(
      Color(0xFFE2E2E5) to Color(0xFF121416),
      AccentPalette.MONOCHROME_WHITE.swatchColors(isDark = true),
    )
  }

  @Test
  fun lightSwatchesMatchResolvedLightPrimaryColors() {
    listOf(
      AccentPalette.MINT_TEAL,
      AccentPalette.ELECTRIC_CORAL,
      AccentPalette.COBALT_BLUE,
      AccentPalette.AMBER_GOLD,
      AccentPalette.MONOCHROME_WHITE,
    ).forEach { palette ->
      val expected = LightAppColorScheme.withAccentPalette(palette, isDark = false).primary
      val (actual, _) = palette.swatchColors(isDark = false)
      assertEquals("Light swatch mismatch for $palette", expected, actual)
    }
  }
}
