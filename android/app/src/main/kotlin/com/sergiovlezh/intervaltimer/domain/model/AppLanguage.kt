package com.sergiovlezh.intervaltimer.domain.model

import java.util.Locale

/** Selectable language option (`languageTag == null` represents the system default). */
data class AppLanguageOption(
  val languageTag: String?,
  val nativeLabel: String = "",
) {
  val isSystem: Boolean get() = languageTag == null
}

/** Pure resolver for BCP-47 language tags and native locale display labels. */
object AppLanguageResolver {

  /** Formats [languageTag] in its own locale with a capitalized leading character (e.g. `Español`). */
  fun nativeDisplayName(languageTag: String): String {
    val locale = Locale.forLanguageTag(languageTag)
    val displayName = locale.getDisplayName(locale).trim().ifBlank { languageTag }
    return displayName.replaceFirstChar { ch ->
      if (ch.isLowerCase()) ch.titlecase(locale) else ch.toString()
    }
  }

  /**
   * Maps [requestedTag] to a canonical entry from [supportedTags], falling back from regional
   * variants (such as `es-419` or `en-US`) to the matching primary language subtag.
   */
  fun matchSupportedTag(
    requestedTag: String?,
    supportedTags: List<String>,
  ): String? {
    val trimmed = requestedTag?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.equals("und", ignoreCase = true)) {
      return null
    }
    val requestedLocale = Locale.forLanguageTag(trimmed)
    val normalizedRequest = requestedLocale.toLanguageTag()

    supportedTags.firstOrNull { candidate ->
      Locale.forLanguageTag(candidate).toLanguageTag().equals(normalizedRequest, ignoreCase = true)
    }?.let { return it }

    val primaryLanguage = requestedLocale.language
    if (primaryLanguage.isBlank()) return null

    return supportedTags.firstOrNull { candidate ->
      Locale.forLanguageTag(candidate).language.equals(primaryLanguage, ignoreCase = true)
    }
  }

  /** Builds the ordered list of selectable options starting with the System default entry. */
  fun buildOptions(supportedTags: List<String>): List<AppLanguageOption> {
    val uniqueTags = LinkedHashMap<String, String>()
    supportedTags.forEach { rawTag ->
      val trimmed = rawTag.trim()
      if (trimmed.isNotEmpty()) {
        uniqueTags.putIfAbsent(trimmed.lowercase(Locale.ROOT), trimmed)
      }
    }
    return buildList {
      add(AppLanguageOption(languageTag = null))
      uniqueTags.values.forEach { tag ->
        add(AppLanguageOption(languageTag = tag, nativeLabel = nativeDisplayName(tag)))
      }
    }
  }
}
