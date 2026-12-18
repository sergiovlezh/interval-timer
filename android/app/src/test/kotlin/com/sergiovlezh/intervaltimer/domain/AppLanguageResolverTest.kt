package com.sergiovlezh.intervaltimer.domain

import com.sergiovlezh.intervaltimer.domain.model.AppLanguageOption
import com.sergiovlezh.intervaltimer.domain.model.AppLanguageResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageResolverTest {

  private val defaultSupported = listOf("en", "es")

  @Test
  fun matchSupportedTagResolvesBlankExactRegionalAndUnsupportedTags() {
    assertNull(AppLanguageResolver.matchSupportedTag(null, defaultSupported))
    assertNull(AppLanguageResolver.matchSupportedTag("", defaultSupported))
    assertNull(AppLanguageResolver.matchSupportedTag("   ", defaultSupported))
    assertNull(AppLanguageResolver.matchSupportedTag("und", defaultSupported))

    assertEquals("en", AppLanguageResolver.matchSupportedTag("en", defaultSupported))
    assertEquals("es", AppLanguageResolver.matchSupportedTag("es", defaultSupported))
    assertEquals("es", AppLanguageResolver.matchSupportedTag("ES", defaultSupported))

    assertEquals("es", AppLanguageResolver.matchSupportedTag("es-CO", defaultSupported))
    assertEquals("es", AppLanguageResolver.matchSupportedTag("es-419", defaultSupported))
    assertEquals("en", AppLanguageResolver.matchSupportedTag("en-US", defaultSupported))

    val regionalSupported = listOf("en", "es", "pt-BR")
    assertEquals("pt-BR", AppLanguageResolver.matchSupportedTag("pt-br", regionalSupported))

    assertNull(AppLanguageResolver.matchSupportedTag("fr", defaultSupported))
  }

  @Test
  fun nativeDisplayNameFormatsEndonymsWithLeadingCapital() {
    assertEquals("English", AppLanguageResolver.nativeDisplayName("en"))
    assertEquals("Español", AppLanguageResolver.nativeDisplayName("es"))
    assertEquals("Français", AppLanguageResolver.nativeDisplayName("fr"))
  }

  @Test
  fun buildOptionsStartsWithSystemAndDeduplicatesCaseInsensitively() {
    val options: List<AppLanguageOption> = AppLanguageResolver.buildOptions(
      listOf("en", "es", "ES", "fr", " "),
    )

    assertEquals(4, options.size)
    assertTrue(options[0].isSystem)
    assertNull(options[0].languageTag)

    assertFalse(options[1].isSystem)
    assertEquals("en", options[1].languageTag)
    assertEquals("English", options[1].nativeLabel)

    assertEquals("es", options[2].languageTag)
    assertEquals("Español", options[2].nativeLabel)

    assertEquals("fr", options[3].languageTag)
    assertEquals("Français", options[3].nativeLabel)
  }
}
