package com.sergiovlezh.intervaltimer

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.data.local.prefs.AppLanguageManager
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import com.sergiovlezh.intervaltimer.service.TimerForegroundService
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.resolveDarkTheme

class MainActivity : ComponentActivity() {

  private var openActiveTimerSignal by mutableIntStateOf(0)

  override fun attachBaseContext(newBase: Context) {
    super.attachBaseContext(AppLanguageManager.wrapContext(newBase))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val container = (application as IntervalTimerApplication).container
    handleLaunchIntent(intent)

    setContent {
      val settings by container.settingsDataStore.settings
        .collectAsStateWithLifecycle(initialValue = TimerSettings())
      val languageVersion by AppLanguageManager.languageChangeVersion
        .collectAsStateWithLifecycle()
      val isDark = resolveDarkTheme(settings.baseTheme)

      LaunchedEffect(isDark) {
        val barStyle = if (isDark) {
          SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
          SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
      }

      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        val localizedContext = remember(languageVersion) {
          AppLanguageManager.wrapContext(this@MainActivity)
        }
        CompositionLocalProvider(
          LocalResources provides localizedContext.resources,
          LocalConfiguration provides localizedContext.resources.configuration,
        ) {
          IntervalTimerTheme(
            baseTheme = settings.baseTheme,
            accentPalette = settings.accentPalette,
          ) {
            AppNavigation(
              container = container,
              openActiveTimerSignal = openActiveTimerSignal,
            )
          }
        }
      } else {
        IntervalTimerTheme(
          baseTheme = settings.baseTheme,
          accentPalette = settings.accentPalette,
        ) {
          AppNavigation(
            container = container,
            openActiveTimerSignal = openActiveTimerSignal,
          )
        }
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    handleLaunchIntent(intent)
  }

  private fun handleLaunchIntent(intent: Intent?) {
    if (intent?.getBooleanExtra(TimerForegroundService.EXTRA_OPEN_ACTIVE_TIMER, false) == true) {
      openActiveTimerSignal += 1
    }
  }
}
