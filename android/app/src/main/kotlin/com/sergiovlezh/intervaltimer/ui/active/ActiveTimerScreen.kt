package com.sergiovlezh.intervaltimer.ui.active

import android.app.Activity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerStateV2
import com.sergiovlezh.intervaltimer.domain.engine.StepSubtitleFormatters
import com.sergiovlezh.intervaltimer.domain.engine.TimerStatus
import com.sergiovlezh.intervaltimer.domain.engine.computeWorkoutSummaryCounts
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.formatEstimatedDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.formatStepSubtitle
import com.sergiovlezh.intervaltimer.domain.engine.formatStepTitle
import com.sergiovlezh.intervaltimer.domain.engine.isQueueRangeActive
import com.sergiovlezh.intervaltimer.domain.engine.isQueueRangeCompleted
import com.sergiovlezh.intervaltimer.domain.engine.resolveUpNextTitle
import com.sergiovlezh.intervaltimer.domain.model.BlockRole
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_COOLDOWN
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_PREP
import com.sergiovlezh.intervaltimer.domain.model.CenterTapAction
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkoutV2
import com.sergiovlezh.intervaltimer.domain.model.IntervalStepV2
import com.sergiovlezh.intervaltimer.domain.model.QueueSectionItem
import com.sergiovlezh.intervaltimer.domain.model.RoutineZone
import com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import com.sergiovlezh.intervaltimer.service.TimerSessionController
import com.sergiovlezh.intervaltimer.ui.components.resolveStepBadgeLabel
import com.sergiovlezh.intervaltimer.ui.components.visualTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveTimerScreen(
  sessionController: TimerSessionController,
  settings: TimerSettings,
  onExitedOrDone: () -> Unit,
) {
  val state by sessionController.state.collectAsStateWithLifecycle()
  var showExitDialog by remember { mutableStateOf(false) }
  var showQueueSheet by remember { mutableStateOf(false) }

  val context = LocalContext.current
  val resources = LocalResources.current
  DisposableEffect(settings.keepScreenOn, state.isActive) {
    val window = (context as? Activity)?.window
    if (settings.keepScreenOn && state.isActive) {
      window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    } else {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    onDispose {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }

  LaunchedEffect(state.status) {
    if (state.status == TimerStatus.IDLE) {
      onExitedOrDone()
    }
  }

  BackHandler {
    when {
      showQueueSheet -> showQueueSheet = false
      state.isActive -> showExitDialog = true
      else -> onExitedOrDone()
    }
  }

  val workout = state.workout
  if (state.status == TimerStatus.COMPLETED && workout != null) {
    WorkoutCompleteView(
      workout = workout,
      actualTotalSeconds = state.actualTotalDurationSeconds,
      stepActualSeconds = { index -> state.actualStepSeconds(index) },
      onRepeat = { sessionController.repeatLastWorkout() },
      onDone = {
        sessionController.stop()
        onExitedOrDone()
      },
    )
    return
  }

  val currentStep = state.currentStep
  if (workout == null || currentStep == null) {
    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    return
  }

  val nextStep = state.nextStep
  val tokens = currentStep.colorKey.visualTokens()
  val animatedAccent by animateColorAsState(
    targetValue = tokens.accent,
    animationSpec = tween(220),
    label = "phaseAccent",
  )
  val animatedContainer by animateColorAsState(
    targetValue = tokens.container,
    animationSpec = tween(220),
    label = "phaseContainer",
  )
  val animatedOnContainer by animateColorAsState(
    targetValue = tokens.onContainer,
    animationSpec = tween(220),
    label = "phaseOnContainer",
  )

  val badgeLabel = resolveStepBadgeLabel(currentStep)
  val fallbackTitle = stringResource(R.string.quick_timer_default_name)
  val topSubtitle = when {
    currentStep.zone == RoutineZone.START ->
      stringResource(R.string.active_zone_start_subtitle, workout.title)
    currentStep.zone == RoutineZone.END ->
      stringResource(R.string.active_zone_end_subtitle, workout.title)
    currentStep.zone == RoutineZone.MAIN &&
      currentStep.roundIndex != null &&
      currentStep.totalRounds != null ->
      stringResource(
        R.string.active_round_subtitle,
        workout.title,
        currentStep.roundIndex,
        currentStep.totalRounds,
      )
    else -> workout.title.ifBlank { fallbackTitle }
  }

  val standaloneBlockLabel = stringResource(R.string.active_standalone_block)
  val stepTitle = formatStepTitle(currentStep, workout.title.ifBlank { fallbackTitle })
  val subtitleFormatters = StepSubtitleFormatters(
    standaloneBlock = standaloneBlockLabel,
    setOf = { i, t -> resources.getString(R.string.active_set_subtitle, i, t) },
    stepOf = { i, t -> resources.getString(R.string.active_step_subtitle, i, t) },
  )
  val stepSubtitle = formatStepSubtitle(currentStep, badgeLabel, subtitleFormatters)

  val nextText = if (nextStep != null) {
    val nextBadge = resolveStepBadgeLabel(nextStep)
    val prepNamed: (String) -> String = { name ->
      resources.getString(R.string.active_up_next_prep_named, name)
    }
    val nextTitle = resolveUpNextTitle(nextStep, nextBadge, prepNamed)
    val nextDur = formatEstimatedDurationSeconds(nextStep.durationSeconds, nextStep.manualAdvance)
    if (nextStep.targetReps != null && nextStep.targetReps >= 1) {
      stringResource(R.string.active_up_next_reps, nextTitle, nextStep.targetReps, nextDur)
    } else {
      stringResource(R.string.active_up_next, nextTitle, nextDur)
    }
  } else {
    stringResource(R.string.active_final_interval)
  }

  val isPaused = state.status == TimerStatus.PAUSED
  val centerTapEnabled = settings.centerTapAction != CenterTapAction.NONE
  val needsManualDoneButton = currentStep.manualAdvance &&
    !settings.showPrevNextButtons &&
    settings.centerTapAction != CenterTapAction.NEXT_INTERVAL

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.SpaceBetween,
  ) {
    // 1. Minimal Top Bar
    Row(
      modifier = Modifier.fillMaxWidth().height(48.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      IconButton(onClick = { showExitDialog = true }) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = stringResource(R.string.exit_timer_confirm),
          tint = MaterialTheme.colorScheme.onSurface,
        )
      }

      Text(
        text = topSubtitle,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
      )

      if (workout.hasQueue) {
        Surface(
          onClick = { showQueueSheet = true },
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
              contentDescription = stringResource(R.string.active_queue_cd),
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "${currentStep.index + 1}/${workout.steps.size}",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      } else {
        Spacer(modifier = Modifier.size(48.dp))
      }
    }

    // 2. Phase Badge + Title + Reps Chip (outside ring) + Circular Ring + Up Next Pill
    Column(
      modifier = Modifier.weight(1f).fillMaxWidth(),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(shape = CircleShape, color = animatedContainer) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(8.dp)
                  .clip(CircleShape)
                  .background(animatedAccent),
              )
              Text(
                text = badgeLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = 0.8.sp,
                ),
                color = animatedOnContainer,
              )
            }
          }
          if (isPaused) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
              Text(
                text = stringResource(R.string.status_paused),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.SemiBold,
                  letterSpacing = 0.6.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }
        }

        Text(
          text = stepTitle,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        Text(
          text = stepSubtitle,
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        val targetReps = currentStep.targetReps
        if (targetReps != null && targetReps >= 1) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(top = 2.dp),
          ) {
            Text(
              text = stringResource(R.string.reps_badge, targetReps),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
            )
          }
        }
      }

      // Circular Countdown / Count-Up Ring
      val trackColor = MaterialTheme.colorScheme.surfaceContainer
      Box(
        modifier = Modifier
          .size(272.dp)
          .clip(CircleShape)
          .clickable(
            enabled = centerTapEnabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { sessionController.handleCenterTap() },
          ),
        contentAlignment = Alignment.Center,
      ) {
        val fraction = state.stepRemainingFraction
        Canvas(modifier = Modifier.fillMaxSize()) {
          val strokeWidth = 14.dp.toPx()
          val inset = strokeWidth / 2f
          val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
          drawArc(
            color = trackColor,
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth),
          )
          drawArc(
            color = animatedAccent,
            startAngle = -90f,
            sweepAngle = 360f * fraction,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
          )
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = formatDurationSeconds(state.displayStepSeconds),
            style = MaterialTheme.typography.displayLarge.copy(
              fontSize = 54.sp,
              fontWeight = FontWeight.Bold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = formatEstimatedDurationSeconds(
              totalSeconds = state.displayTotalRemainingSeconds,
              isEstimated = state.hasRemainingEstimatedSteps,
            ),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Up Next Pill
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
      ) {
        Text(
          text = nextText,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }

    // 3. Conditional Manual Done CTA + Transport Controls
    Column(
      modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (needsManualDoneButton) {
        Button(
          onClick = { sessionController.nextInterval() },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
          contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
        ) {
          Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.active_manual_done_cta),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (settings.showStopButton) {
          FilledTonalIconButton(
            onClick = { showExitDialog = true },
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurface,
            ),
          ) {
            Icon(Icons.Rounded.Stop, contentDescription = stringResource(R.string.action_stop))
          }
        }

        if (settings.showPrevNextButtons) {
          FilledTonalIconButton(
            onClick = { sessionController.previousInterval() },
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurface,
            ),
          ) {
            Icon(
              Icons.Rounded.SkipPrevious,
              contentDescription = stringResource(R.string.active_prev_cd),
            )
          }
        }

        Surface(
          onClick = { sessionController.togglePauseResume() },
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.size(72.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
              contentDescription = stringResource(
                if (isPaused) R.string.action_resume else R.string.action_pause,
              ),
              modifier = Modifier.size(36.dp),
            )
          }
        }

        if (settings.showPrevNextButtons) {
          FilledTonalIconButton(
            onClick = { sessionController.nextInterval() },
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurface,
            ),
          ) {
            Icon(
              Icons.Rounded.SkipNext,
              contentDescription = stringResource(R.string.active_next_cd),
            )
          }
        }

        if (settings.showRestartButton) {
          FilledTonalIconButton(
            onClick = { sessionController.restartInterval() },
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurface,
            ),
          ) {
            Icon(
              Icons.Rounded.Replay,
              contentDescription = stringResource(R.string.active_restart_cd),
            )
          }
        }
      }
    }
  }

  if (showExitDialog) {
    AlertDialog(
      onDismissRequest = { showExitDialog = false },
      title = { Text(stringResource(R.string.exit_timer_title)) },
      text = { Text(stringResource(R.string.exit_timer_message)) },
      dismissButton = {
        TextButton(onClick = { showExitDialog = false }) {
          Text(stringResource(R.string.exit_timer_keep_going))
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showExitDialog = false
            sessionController.stop()
            onExitedOrDone()
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        ) {
          Text(stringResource(R.string.exit_timer_confirm))
        }
      },
    )
  }

  if (showQueueSheet && workout.hasQueue) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showQueueSheet = false },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
      RoutineQueueSheetContent(
        workout = workout,
        currentStepIndex = currentStep.index,
        onJumpToStep = { stepIdx ->
          sessionController.jumpToStep(stepIdx)
          showQueueSheet = false
        },
        onClose = { showQueueSheet = false },
      )
    }
  }
}

@Composable
private fun RoutineQueueSheetContent(
  workout: ExpandedWorkoutV2,
  currentStepIndex: Int,
  onJumpToStep: (Int) -> Unit,
  onClose: () -> Unit,
) {
  val expandedKeys = remember { mutableStateMapOf<String, Boolean>() }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp)
      .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = stringResource(R.string.queue_title_suffix, workout.title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = stringResource(R.string.queue_tap_hint),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(onClick = onClose) {
        Icon(
          Icons.Rounded.Close,
          contentDescription = stringResource(R.string.queue_close_cd),
        )
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxWidth().height(420.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      workout.queue.forEachIndexed { zoneIdx, section ->
        val headerText = when (section.zone) {
          RoutineZone.START -> contextFreeLabel(R.string.queue_zone_start)
          RoutineZone.END -> contextFreeLabel(R.string.queue_zone_end)
          RoutineZone.MAIN -> null
          null -> null
        }
        if (section.zone != null) {
          item(key = "zone_${zoneIdx}") {
            Text(
              text = when (section.zone) {
                RoutineZone.START -> stringResource(R.string.queue_zone_start)
                RoutineZone.END -> stringResource(R.string.queue_zone_end)
                RoutineZone.MAIN -> stringResource(R.string.queue_round_header, section.roundIndex ?: 1)
              },
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            )
          }
        }
        items(
          items = section.items,
          key = { item -> "q_${zoneIdx}_${item.itemIndex}_${item.firstStepIndex}" },
        ) { item ->
          QueueSectionRow(
            item = item,
            currentStepIndex = currentStepIndex,
            expanded = expandedKeys["${zoneIdx}_${item.itemIndex}"]
              ?: isQueueRangeActive(item.firstStepIndex, item.lastStepIndex, currentStepIndex),
            onToggleExpand = {
              val key = "${zoneIdx}_${item.itemIndex}"
              val cur = expandedKeys[key]
                ?: isQueueRangeActive(item.firstStepIndex, item.lastStepIndex, currentStepIndex)
              expandedKeys[key] = !cur
            },
            onJump = onJumpToStep,
          )
        }
        @Suppress("UNUSED_EXPRESSION") headerText
      }
    }
  }
}

private fun contextFreeLabel(res: Int): Int = res

@Composable
private fun QueueSectionRow(
  item: QueueSectionItem,
  currentStepIndex: Int,
  expanded: Boolean,
  onToggleExpand: () -> Unit,
  onJump: (Int) -> Unit,
) {
  val isActive = isQueueRangeActive(item.firstStepIndex, item.lastStepIndex, currentStepIndex)
  val isDone = isQueueRangeCompleted(item.lastStepIndex, currentStepIndex)
  val colorTokens = item.colorKey.visualTokens()

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (isActive) {
      MaterialTheme.colorScheme.surfaceContainerHigh
    } else {
      MaterialTheme.colorScheme.surfaceContainer
    },
    modifier = Modifier
      .fillMaxWidth()
      .alpha(if (isDone) 0.55f else 1f),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onJump(item.firstStepIndex) }
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(colorTokens.accent),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = item.name.ifBlank { stringResource(R.string.phase_time_block) },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val durText = formatEstimatedDurationSeconds(item.durationSeconds, item.isEstimated)
          val meta = buildString {
            if (isActive) append("${stringResource(R.string.queue_active_now)} • ")
            if (item.sets != null && item.sets > 1) {
              append("${stringResource(R.string.chip_sets_count, item.sets)} • ")
            }
            if (item.targetReps != null) {
              append("${stringResource(R.string.reps_badge, item.targetReps)} • ")
            }
            append(durText)
          }
          Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (item.isExpandable) {
          IconButton(onClick = onToggleExpand, modifier = Modifier.size(36.dp)) {
            Icon(
              imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      if (item.isExpandable && expanded) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        Column(
          modifier = Modifier.padding(start = 28.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          item.subItems.forEach { sub ->
            val subActive = isQueueRangeActive(sub.firstStepIndex, sub.lastStepIndex, currentStepIndex)
            val subDone = isQueueRangeCompleted(sub.lastStepIndex, currentStepIndex)
            val subColor = sub.colorKey.visualTokens().accent
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                  if (subActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                  else MaterialTheme.colorScheme.surfaceContainer,
                )
                .alpha(if (subDone) 0.5f else 1f)
                .clickable { onJump(sub.firstStepIndex) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(subColor))
              Text(
                text = sub.name.ifBlank { stringResource(R.string.phase_work) },
                style = MaterialTheme.typography.bodySmall.copy(
                  fontWeight = if (subActive) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              val subDur = formatEstimatedDurationSeconds(sub.durationSeconds, sub.isEstimated)
              Text(
                text = if (sub.targetReps != null) {
                  "${stringResource(R.string.reps_badge, sub.targetReps)} • $subDur"
                } else {
                  subDur
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun WorkoutCompleteView(
  workout: ExpandedWorkoutV2,
  actualTotalSeconds: Int,
  stepActualSeconds: (Int) -> Int,
  onRepeat: () -> Unit,
  onDone: () -> Unit,
) {
  val summary = remember(workout) { computeWorkoutSummaryCounts(workout) }
  val workSec = remember(workout, actualTotalSeconds) {
    workout.steps.filter { it.role == BlockRole.WORK }.sumOf { stepActualSeconds(it.index) }
  }
  val restSec = remember(workout, actualTotalSeconds) {
    workout.steps.filter { it.role == BlockRole.REST }.sumOf { stepActualSeconds(it.index) }
  }
  val prepSec = remember(workout, actualTotalSeconds) {
    workout.steps.filter { it.blockTypeId == BUILTIN_BLOCK_TYPE_PREP }.sumOf { stepActualSeconds(it.index) }
  }
  val coolSec = remember(workout, actualTotalSeconds) {
    workout.steps.filter { it.blockTypeId == BUILTIN_BLOCK_TYPE_COOLDOWN }.sumOf { stepActualSeconds(it.index) }
  }
  val blockSec = remember(workout, actualTotalSeconds) {
    workout.steps
      .filter {
        it.role == BlockRole.TRANSITION &&
          it.blockTypeId != BUILTIN_BLOCK_TYPE_PREP &&
          it.blockTypeId != BUILTIN_BLOCK_TYPE_COOLDOWN
      }
      .sumOf { stepActualSeconds(it.index) }
  }

  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .verticalScroll(rememberScrollState())
      .padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
  ) {
    Icon(
      imageVector = Icons.Rounded.CheckCircle,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(64.dp),
    )

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = stringResource(R.string.workout_complete_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      if (workout.title.isNotBlank()) {
        Text(
          text = if (workout.hasMainZone && workout.totalRounds > 1) {
            stringResource(
              R.string.workout_complete_subtitle_group,
              workout.title,
              stringResource(R.string.round_plural, workout.totalRounds),
            )
          } else {
            workout.title
          },
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }

    // Main stats
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      SummaryStatCard(
        label = stringResource(R.string.workout_complete_total_time),
        value = formatDurationSeconds(actualTotalSeconds),
        modifier = Modifier.weight(1.2f),
      )
      SummaryStatCard(
        label = stringResource(R.string.workout_complete_items),
        value = summary.distinctElements.toString(),
        modifier = Modifier.weight(1f),
      )
      SummaryStatCard(
        label = stringResource(R.string.workout_complete_sets),
        value = summary.workSets.toString(),
        modifier = Modifier.weight(1f),
      )
    }

    // Breakdown
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (workSec > 0) BreakdownRow(stringResource(R.string.workout_complete_work_time), workSec, SemanticColorKey.MINT_TEAL)
        if (restSec > 0) BreakdownRow(stringResource(R.string.workout_complete_rest_time), restSec, SemanticColorKey.SKY_BLUE)
        if (prepSec > 0) BreakdownRow(stringResource(R.string.workout_complete_prep_time), prepSec, SemanticColorKey.AMBER)
        if (coolSec > 0) BreakdownRow(stringResource(R.string.workout_complete_cooldown_time), coolSec, SemanticColorKey.LAVENDER)
        if (blockSec > 0) BreakdownRow(stringResource(R.string.workout_complete_blocks_time), blockSec, SemanticColorKey.SLATE)
      }
    }

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Button(
        onClick = onDone,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = CircleShape,
      ) {
        Text(stringResource(R.string.action_done), style = MaterialTheme.typography.titleMedium)
      }
      TextButton(
        onClick = onRepeat,
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.workout_repeat))
      }
    }
  }
}

@Composable
private fun SummaryStatCard(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(vertical = 14.dp, horizontal = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun BreakdownRow(label: String, seconds: Int, colorKey: SemanticColorKey) {
  val accent = colorKey.visualTokens().accent
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(accent))
      Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
    Text(
      text = formatDurationSeconds(seconds),
      style = MaterialTheme.typography.labelLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}
