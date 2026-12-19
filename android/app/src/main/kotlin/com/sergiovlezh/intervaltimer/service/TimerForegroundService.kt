package com.sergiovlezh.intervaltimer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.sergiovlezh.intervaltimer.IntervalTimerApplication
import com.sergiovlezh.intervaltimer.MainActivity
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.data.local.prefs.AppLanguageManager
import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerState
import com.sergiovlezh.intervaltimer.domain.engine.TimerStatus
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Foreground service keeping active interval workouts alive and visible in the notification shade. */
class TimerForegroundService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var observerJob: Job? = null

  private val controller: TimerSessionController by lazy {
    (application as IntervalTimerApplication).container.timerSessionController
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_TOGGLE_PAUSE -> controller.togglePauseResume()
      ACTION_STOP -> {
        controller.stop()
        stopSelfCompat()
        return START_NOT_STICKY
      }
    }

    val current = controller.state.value
    if (!current.isActive) {
      stopSelfCompat()
      return START_NOT_STICKY
    }

    createNotificationChannel()
    startInForeground(buildNotification(current))
    observeState()
    return START_STICKY
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    createNotificationChannel()
    val current = controller.state.value
    if (current.isActive) {
      getSystemService(NotificationManager::class.java)?.notify(
        NOTIFICATION_ID,
        buildNotification(current),
      )
    }
  }

  override fun onDestroy() {
    observerJob?.cancel()
    serviceScope.cancel()
    super.onDestroy()
  }

  private fun observeState() {
    if (observerJob?.isActive == true) return
    var lastSecond = -1
    var lastStepIdx = -1
    var lastStatus: TimerStatus? = null

    observerJob = serviceScope.launch {
      controller.state.collect { state ->
        if (!state.isActive) {
          stopSelfCompat()
          return@collect
        }
        val stepSec = state.displayStepSeconds
        if (stepSec != lastSecond || state.currentStepIndex != lastStepIdx || state.status != lastStatus) {
          lastSecond = stepSec
          lastStepIdx = state.currentStepIndex
          lastStatus = state.status
          val manager = getSystemService(NotificationManager::class.java)
          manager?.notify(NOTIFICATION_ID, buildNotification(state))
        }
      }
    }
  }

  private fun startInForeground(notification: Notification) {
    val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
    } else {
      0
    }
    ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
  }

  private fun stopSelfCompat() {
    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
    stopSelf()
  }

  private fun localizedContext(): Context = AppLanguageManager.wrapContext(this)

  private fun buildNotification(state: ActiveTimerState): Notification {
    val ctx = localizedContext()
    val step = state.currentStep
    val phaseLabel = when (step?.phase) {
      IntervalPhase.PREP -> ctx.getString(R.string.phase_preparation)
      IntervalPhase.WORK -> ctx.getString(R.string.phase_work)
      IntervalPhase.REST -> ctx.getString(R.string.phase_rest)
      IntervalPhase.COOL_DOWN -> ctx.getString(R.string.phase_cool_down)
      IntervalPhase.BLOCK -> ctx.getString(R.string.phase_time_block)
      null -> ctx.getString(R.string.app_name)
    }
    val exerciseTitle = step?.label?.takeIf { it.isNotBlank() }
      ?: state.workout?.title?.takeIf { it.isNotBlank() }
      ?: ctx.getString(R.string.quick_timer_default_name)

    val titlePrefix = if (state.status == TimerStatus.PAUSED) {
      "${ctx.getString(R.string.status_paused)} • $phaseLabel"
    } else {
      phaseLabel
    }
    val contentTitle = "$titlePrefix • $exerciseTitle"

    val stepRemaining = formatDurationSeconds(state.displayStepSeconds)
    val totalRemaining = formatDurationSeconds(state.displayTotalRemainingSeconds)
    val contentText = "$stepRemaining • ${ctx.getString(R.string.notification_total_remaining, totalRemaining)}"

    val openAppIntent = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(EXTRA_OPEN_ACTIVE_TIMER, true)
      },
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val toggleActionLabel = if (state.status == TimerStatus.PAUSED) {
      ctx.getString(R.string.action_resume)
    } else {
      ctx.getString(R.string.action_pause)
    }
    val toggleIntent = PendingIntent.getService(
      this,
      1,
      Intent(this, TimerForegroundService::class.java).setAction(ACTION_TOGGLE_PAUSE),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val stopIntent = PendingIntent.getService(
      this,
      2,
      Intent(this, TimerForegroundService::class.java).setAction(ACTION_STOP),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_notification_timer)
      .setContentTitle(contentTitle)
      .setContentText(contentText)
      .setContentIntent(openAppIntent)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
      .addAction(0, toggleActionLabel, toggleIntent)
      .addAction(0, ctx.getString(R.string.action_stop), stopIntent)
      .build()
  }

  private fun createNotificationChannel() {
    val ctx = localizedContext()
    val channel = NotificationChannel(
      CHANNEL_ID,
      ctx.getString(R.string.notification_channel_name),
      NotificationManager.IMPORTANCE_LOW,
    ).apply {
      description = ctx.getString(R.string.notification_channel_description)
      setShowBadge(false)
      setSound(null, null)
    }
    getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
  }

  companion object {
    const val CHANNEL_ID = "active_timer_channel"
    const val NOTIFICATION_ID = 1001
    const val ACTION_TOGGLE_PAUSE = "com.sergiovlezh.intervaltimer.ACTION_TOGGLE_PAUSE"
    const val ACTION_STOP = "com.sergiovlezh.intervaltimer.ACTION_STOP"
    const val EXTRA_OPEN_ACTIVE_TIMER = "open_active_timer"

    fun start(context: Context) {
      runCatching {
        ContextCompat.startForegroundService(
          context.applicationContext,
          Intent(context.applicationContext, TimerForegroundService::class.java),
        )
      }
    }

    fun stop(context: Context) {
      runCatching {
        context.applicationContext.stopService(
          Intent(context.applicationContext, TimerForegroundService::class.java),
        )
      }
    }
  }
}
