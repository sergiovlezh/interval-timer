package com.sergiovlezh.intervaltimer.data.local.prefs

import android.app.LocaleManager
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.model.AppLanguageOption
import com.sergiovlezh.intervaltimer.domain.model.AppLanguageResolver
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.xmlpull.v1.XmlPullParser

/**
 * Manages per-app language selection using `res/xml/locales_config.xml` as the single source of
 * truth, syncing with Android 13+ system app locales and falling back to SharedPreferences on API < 33.
 */
object AppLanguageManager {
  private const val PREFS_NAME = "app_language_prefs"
  private const val KEY_LANGUAGE_TAG = "language_tag"
  private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"
  private val DEFAULT_TAGS = listOf("en", "es")

  private val _languageChangeVersion = MutableStateFlow(0)
  val languageChangeVersion: StateFlow<Int> = _languageChangeVersion.asStateFlow()

  /** Parses supported BCP-47 tags from `R.xml.locales_config`. */
  fun getSupportedLanguageTags(context: Context): List<String> {
    val parser = context.resources.getXml(R.xml.locales_config)
    val tags = mutableListOf<String>()
    try {
      var eventType = parser.eventType
      while (eventType != XmlPullParser.END_DOCUMENT) {
        if (eventType == XmlPullParser.START_TAG && parser.name == "locale") {
          val tag = parser.getAttributeValue(ANDROID_NAMESPACE, "name")?.trim()
          if (!tag.isNullOrEmpty() && tags.none { it.equals(tag, ignoreCase = true) }) {
            tags += tag
          }
        }
        eventType = parser.next()
      }
    } finally {
      parser.close()
    }
    return tags.ifEmpty { DEFAULT_TAGS }
  }

  /** Returns System default followed by every locale declared in `locales_config.xml`. */
  fun getAvailableOptions(context: Context): List<AppLanguageOption> =
    AppLanguageResolver.buildOptions(getSupportedLanguageTags(context))

  /** Returns the currently active language tag, or `null` when following the system language. */
  fun getSelectedLanguageTag(context: Context): String? {
    val supported = getSupportedLanguageTags(context)
    val rawTag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val locales = context.getSystemService(LocaleManager::class.java)?.applicationLocales
      if (locales == null || locales.isEmpty) null else locales[0]?.toLanguageTag()
    } else {
      prefs(context).getString(KEY_LANGUAGE_TAG, null)
    }
    return AppLanguageResolver.matchSupportedTag(rawTag, supported)
  }

  /** Applies [languageTag] (`null` = System) and updates the active UI/system locale. */
  fun setLanguageTag(context: Context, languageTag: String?) {
    val targetTag = AppLanguageResolver.matchSupportedTag(
      requestedTag = languageTag,
      supportedTags = getSupportedLanguageTags(context),
    )
    if (getSelectedLanguageTag(context) == targetTag) return

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val localeManager = context.getSystemService(LocaleManager::class.java) ?: return
      localeManager.applicationLocales = if (targetTag == null) {
        LocaleList.getEmptyLocaleList()
      } else {
        LocaleList.forLanguageTags(targetTag)
      }
    } else {
      prefs(context).edit().apply {
        if (targetTag == null) {
          remove(KEY_LANGUAGE_TAG)
        } else {
          putString(KEY_LANGUAGE_TAG, targetTag)
        }
      }.apply()
    }
    _languageChangeVersion.value += 1
  }

  /** Wraps [base] with the stored locale configuration on API < 33; returns [base] on API 33+. */
  fun wrapContext(base: Context): Context {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      return base
    }
    val rawTag = prefs(base).getString(KEY_LANGUAGE_TAG, null)
    if (rawTag.isNullOrBlank()) {
      return base
    }
    val locale = Locale.forLanguageTag(rawTag)
    if (locale.language.isBlank()) {
      return base
    }
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    config.setLocales(LocaleList(locale))
    return base.createConfigurationContext(config)
  }

  private fun prefs(context: Context): SharedPreferences =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
