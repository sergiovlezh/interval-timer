package com.sergiovlezh.intervaltimer.ui.active

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerState
import com.sergiovlezh.intervaltimer.domain.engine.TimerStatus
import com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.model.CenterTapAction
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkout
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import com.sergiovlezh.intervaltimer.domain.model.IntervalStep
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import com.sergiovlezh.intervaltimer.service.TimerSessionController
import com.sergiovlezh.intervaltimer.ui.components.visualTokens
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens

@Composable
fun ActiveTimerScreen(
  sessionController: TimerSessionController,
  settings: TimerSettings,
  groups: List<RoutineGroup>,
  onExitedOrDone: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by sessionController.state.collectAsStateWithLifecycle()
  val context = LocalContext.current
  var showExitModal by remember { mutableStateOf(false) }
  var showQueueSheet by remember { mutableStateOf(false) }

  BackHandler(enabled = showQueueSheet) {
    showQueueSheet = false
  }
  BackHandler(enabled = state.isActive && !showQueueSheet && !showExitModal) {
    showExitModal = true
  }

  val shouldKeepScreenOn = settings.keepScreenOn && state.status == TimerStatus.RUNNING
  DisposableEffect(shouldKeepScreenOn, context) {
    val window = context.findActivity()?.window
    if (shouldKeepScreenOn) {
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

  val workout = state.workout
  if (state.status == TimerStatus.COMPLETED && workout != null) {
    WorkoutCompleteContent(
      workout = workout,
      onDone = {
        sessionController.stop()
        onExitedOrDone()
      },
      onRepeat = {
        sessionController.repeatLastWorkout()
      },
      modifier = modifier,
    )
    return
  }

  val activeGroup = if (state.isGroup && workout != null) {
    groups.firstOrNull { it.id == workout.id }
  } else {
    null
  }

  Box(modifier = modifier.fillMaxSize()) {
    ActiveTimerContent(
      state = state,
      settings = settings,
      onExitClick = { showExitModal = true },
      onOpenQueue = { showQueueSheet = true },
      onCenterTap = sessionController::handleCenterTap,
      onStopClick = { showExitModal = true },
      onPrevious = sessionController::previousInterval,
      onTogglePauseResume = sessionController::togglePauseResume,
      onNext = sessionController::nextInterval,
      onRestart = sessionController::restartInterval,
    )

    if (showQueueSheet && workout != null) {
      RoutineQueueOverlay(
        state = state,
        workout = workout,
        group = activeGroup,
        onJumpToStep = sessionController::jumpToStep,
        onDismiss = { showQueueSheet = false },
      )
    }

    if (showExitModal) {
      ExitTimerModal(
        onKeepGoing = { showExitModal = false },
        onExit = {
          showExitModal = false
          sessionController.stop()
          onExitedOrDone()
        },
      )
    }
  }
}

@Composable
internal fun ActiveTimerContent(
  state: ActiveTimerState,
  settings: TimerSettings,
  onExitClick: () -> Unit,
  onOpenQueue: () -> Unit,
  onCenterTap: () -> Unit,
  onStopClick: () -> Unit,
  onPrevious: () -> Unit,
  onTogglePauseResume: () -> Unit,
  onNext: () -> Unit,
  onRestart: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val step = state.currentStep ?: return
  val workout = state.workout ?: return
  val phaseVisual = step.phase.visualTokens()
  val animatedPhaseAccent by animateColorAsState(
    targetValue = phaseVisual.accent,
    animationSpec = tween(durationMillis = 220),
    label = "phaseAccent",
  )
  val animatedPhaseContainer by animateColorAsState(
    targetValue = phaseVisual.container,
    animationSpec = tween(durationMillis = 220),
    label = "phaseContainer",
  )
  val mono = IntervalTimerThemeTokens.monoTypography

  val topSubtitle = if (workout.isGroup && step.roundIndex != null && step.totalRounds != null) {
    stringResource(R.string.active_round_subtitle, workout.title, step.roundIndex, step.totalRounds)
  } else {
    workout.title.takeIf { it.isNotBlank() } ?: stringResource(R.string.quick_timer_default_name)
  }

  val exerciseTitle = step.label.takeIf { it.isNotBlank() }
    ?: workout.title.takeIf { it.isNotBlank() }
    ?: stringResource(R.string.quick_timer_default_name)

  val stepSubtitle = when {
    step.phase == IntervalPhase.BLOCK -> stringResource(R.string.active_standalone_block)
    step.setIndex != null && step.totalSets != null ->
      stringResource(R.string.active_set_subtitle, step.setIndex, step.totalSets)
    else -> stringResource(phaseVisual.labelRes)
  }

  Surface(
    modifier = modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.SpaceBetween,
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // 1. Minimal Top Bar (NO volume slider)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onExitClick,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.exit_timer_confirm),
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }

        Text(
          text = topSubtitle,
          modifier = Modifier
            .weight(1f)
            .padding(horizontal = 8.dp),
          textAlign = TextAlign.Center,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        if (state.isGroup && step.itemIndex != null && step.totalItems != null) {
          Surface(
            onClick = onOpenQueue,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = stringResource(R.string.active_queue_cd),
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${step.itemIndex + 1}/${step.totalItems}",
                style = mono.monoSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        } else {
          Spacer(Modifier.size(48.dp))
        }
      }

      // 2. Phase Badge + Exercise Header + Circular Ring + Up Next Pill
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(
            shape = CircleShape,
            color = animatedPhaseContainer,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(8.dp)
                  .clip(CircleShape)
                  .background(animatedPhaseAccent),
              )
              Text(
                text = stringResource(phaseVisual.labelRes),
                style = MaterialTheme.typography.labelMedium,
                color = phaseVisual.onContainer,
              )
            }
          }

          Text(
            text = exerciseTitle,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )

          Text(
            text = stepSubtitle,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        // Interactive Circular Countdown Ring
        val trackColor = MaterialTheme.colorScheme.surfaceContainer
        Box(
          modifier = Modifier
            .size(264.dp)
            .clip(CircleShape)
            .clickable(enabled = settings.centerTapAction != CenterTapAction.NONE, onClick = onCenterTap),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidthPx = 14.dp.toPx()
            val inset = strokeWidthPx / 2f
            val arcSize = size.copy(
              width = size.width - strokeWidthPx,
              height = size.height - strokeWidthPx,
            )
            drawArc(
              color = trackColor,
              startAngle = 0f,
              sweepAngle = 360f,
              useCenter = false,
              topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
              size = arcSize,
              style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round),
            )
            drawArc(
              color = animatedPhaseAccent,
              startAngle = -90f,
              sweepAngle = 360f * state.stepRemainingFraction,
              useCenter = false,
              topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
              size = arcSize,
              style = Stroke(width = strokeWidthPx, cap = StrokeCap.Round),
            )
          }

          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 24.dp),
          ) {
            Text(
              text = formatDurationSeconds(state.displayStepSeconds),
              style = mono.displayLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = formatDurationSeconds(state.displayTotalRemainingSeconds),
              style = mono.monoMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Subtle "Up Next" Pill
        val nextStep = state.nextStep
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
          val nextText = if (nextStep != null) {
            val nextPhaseVisual = nextStep.phase.visualTokens()
            val phaseLabel = stringResource(nextPhaseVisual.labelRes)
            val customName = nextStep.label.trim()
            val namedPrepLabel = if (customName.isNotEmpty()) {
              stringResource(R.string.active_up_next_prep_named, customName)
            } else {
              phaseLabel
            }
            val nextTitle = resolveUpNextTitle(
              nextStep = nextStep,
              phaseLabel = phaseLabel,
              namedPrepLabel = namedPrepLabel,
            )
            stringResource(
              R.string.active_up_next,
              nextTitle,
              formatDurationSeconds(nextStep.durationSeconds),
            )
          } else {
            stringResource(R.string.active_final_interval)
          }
          Text(
            text = nextText,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // 3. Bottom Customizable Transport Controls Row
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (settings.showStopButton) {
          TransportSecondaryButton(
            icon = Icons.Rounded.Stop,
            contentDescription = stringResource(R.string.action_stop),
            onClick = onStopClick,
          )
        }
        if (settings.showPrevNextButtons) {
          TransportSecondaryButton(
            icon = Icons.Rounded.SkipPrevious,
            contentDescription = stringResource(R.string.active_prev_cd),
            onClick = onPrevious,
          )
        }

        FilledTonalIconButton(
          onClick = onTogglePauseResume,
          modifier = Modifier.size(72.dp),
          shape = CircleShape,
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
        ) {
          Icon(
            imageVector = if (state.status == TimerStatus.PAUSED) {
              Icons.Rounded.PlayArrow
            } else {
              Icons.Rounded.Pause
            },
            contentDescription = stringResource(
              if (state.status == TimerStatus.PAUSED) R.string.action_resume else R.string.action_pause
            ),
            modifier = Modifier.size(34.dp),
          )
        }

        if (settings.showPrevNextButtons) {
          TransportSecondaryButton(
            icon = Icons.Rounded.SkipNext,
            contentDescription = stringResource(R.string.active_next_cd),
            onClick = onNext,
          )
        }
        if (settings.showRestartButton) {
          TransportSecondaryButton(
            icon = Icons.Rounded.Replay,
            contentDescription = stringResource(R.string.active_restart_cd),
            onClick = onRestart,
          )
        }
      }
    }
  }
}

@Composable
private fun TransportSecondaryButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
) {
  FilledTonalIconButton(
    onClick = onClick,
    modifier = Modifier.size(48.dp),
    colors = IconButtonDefaults.filledTonalIconButtonColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      contentColor = MaterialTheme.colorScheme.onSurface,
    ),
  ) {
    Icon(icon, contentDescription = contentDescription)
  }
}

@Composable
private fun ExitTimerModal(
  onKeepGoing: () -> Unit,
  onExit: () -> Unit,
) {
  Dialog(onDismissRequest = onKeepGoing) {
    Surface(
      shape = MaterialTheme.shapes.extraLarge,
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = stringResource(R.string.exit_timer_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.exit_timer_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onKeepGoing) {
            Text(stringResource(R.string.exit_timer_keep_going))
          }
          Button(
            onClick = onExit,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          ) {
            Text(stringResource(R.string.exit_timer_confirm))
          }
        }
      }
    }
  }
}

internal sealed interface QueueItemMetadata {
  data class Block(val durationSeconds: Int) : QueueItemMetadata
  data class Exercise(
    val sets: Int,
    val workSeconds: Int,
    val restSeconds: Int,
  ) : QueueItemMetadata
}

internal data class QueueSectionItem(
  val roundIndex: Int,
  val itemIndex: Int,
  val firstStepIndex: Int,
  val name: String,
  val metadata: QueueItemMetadata,
)

internal data class QueueRoundGroup(
  val roundIndex: Int,
  val items: List<QueueSectionItem>,
)

internal fun buildQueueRounds(
  workout: ExpandedWorkout,
  group: RoutineGroup?,
): List<QueueRoundGroup> {
  val groupedSteps = workout.steps.filter { it.roundIndex != null && it.itemIndex != null }
  if (groupedSteps.isEmpty()) return emptyList()

  return groupedSteps
    .groupBy { requireNotNull(it.roundIndex) }
    .toSortedMap()
    .map { (roundIndex, roundSteps) ->
      val items = roundSteps
        .groupBy { requireNotNull(it.itemIndex) }
        .toSortedMap()
        .map { (itemIndex, itemSteps) ->
          val firstStep = itemSteps.first()
          val matchedGroupItem = group?.items
            ?.getOrNull(itemIndex)
            ?.takeIf { it.id == firstStep.sourceItemId }

          val metadata = when (matchedGroupItem) {
            is TimeBlock -> QueueItemMetadata.Block(durationSeconds = matchedGroupItem.durationSeconds)
            is ExerciseTimer -> QueueItemMetadata.Exercise(
              sets = matchedGroupItem.sets,
              workSeconds = matchedGroupItem.workSeconds,
              restSeconds = matchedGroupItem.restSeconds,
            )
            null -> if (firstStep.phase == IntervalPhase.BLOCK) {
              QueueItemMetadata.Block(durationSeconds = firstStep.durationSeconds)
            } else {
              val workSteps = itemSteps.filter { it.phase == IntervalPhase.WORK }
              QueueItemMetadata.Exercise(
                sets = workSteps.firstOrNull()?.totalSets ?: workSteps.size,
                workSeconds = workSteps.firstOrNull()?.durationSeconds ?: 0,
                restSeconds = itemSteps.firstOrNull { it.phase == IntervalPhase.REST }?.durationSeconds ?: 0,
              )
            }
          }

          QueueSectionItem(
            roundIndex = roundIndex,
            itemIndex = itemIndex,
            firstStepIndex = firstStep.index,
            name = firstStep.label,
            metadata = metadata,
          )
        }

      QueueRoundGroup(roundIndex = roundIndex, items = items)
    }
}

internal fun computeInitialQueueScrollIndex(
  rounds: List<QueueRoundGroup>,
  currentRound: Int,
  currentItemIndex: Int,
): Int {
  val showRoundHeaders = rounds.size > 1
  var flatIndex = 0
  for (roundGroup in rounds) {
    if (showRoundHeaders) {
      flatIndex += 1
    }
    for (item in roundGroup.items) {
      if (item.roundIndex == currentRound && item.itemIndex == currentItemIndex) {
        return (flatIndex - 1).coerceAtLeast(0)
      }
      flatIndex += 1
    }
  }
  return 0
}

@Composable
private fun RoutineQueueOverlay(
  state: ActiveTimerState,
  workout: ExpandedWorkout,
  group: RoutineGroup?,
  onJumpToStep: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val currentStep = state.currentStep
  val currentRound = currentStep?.roundIndex ?: 1
  val currentItemIdx = currentStep?.itemIndex ?: 0
  val rounds = remember(workout, group) { buildQueueRounds(workout, group) }
  val initialScrollIndex = remember(rounds) {
    computeInitialQueueScrollIndex(rounds, currentRound, currentItemIdx)
  }
  val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialScrollIndex)
  val showRoundHeaders = rounds.size > 1

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.65f))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = onDismiss,
        ),
    )

    AnimatedVisibility(
      visible = true,
      enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
      exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
      modifier = Modifier.align(Alignment.CenterEnd),
    ) {
      Surface(
        modifier = Modifier
          .fillMaxWidth(0.80f)
          .fillMaxHeight(),
        shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = stringResource(R.string.queue_title_suffix, workout.title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
              ) {
                Text(
                  text = stringResource(R.string.queue_round_badge, currentRound, workout.totalRounds),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                )
              }
              Text(
                text = stringResource(R.string.queue_tap_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = onDismiss) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.queue_close_cd),
              )
            }
          }

          if (rounds.isNotEmpty()) {
            LazyColumn(
              state = listState,
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              rounds.forEachIndexed { roundPosition, roundGroup ->
                if (showRoundHeaders) {
                  item(key = "round_header_${roundGroup.roundIndex}") {
                    val isCurrentRound = roundGroup.roundIndex == currentRound
                    Text(
                      text = stringResource(R.string.queue_round_header, roundGroup.roundIndex),
                      style = MaterialTheme.typography.labelMedium,
                      color = if (isCurrentRound) {
                        MaterialTheme.colorScheme.primary
                      } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                      },
                      modifier = Modifier.padding(
                        start = 4.dp,
                        top = if (roundPosition > 0) 8.dp else 0.dp,
                        bottom = 2.dp,
                      ),
                    )
                  }
                }
                items(
                  items = roundGroup.items,
                  key = { section -> "r${section.roundIndex}_i${section.itemIndex}" },
                ) { section ->
                  val isCompleted = section.roundIndex < currentRound ||
                    (section.roundIndex == currentRound && section.itemIndex < currentItemIdx)
                  val isActive = section.roundIndex == currentRound && section.itemIndex == currentItemIdx
                  val subtitle = when (val metadata = section.metadata) {
                    is QueueItemMetadata.Block -> stringResource(
                      R.string.queue_standalone_block,
                      formatDurationSeconds(metadata.durationSeconds),
                    )
                    is QueueItemMetadata.Exercise -> if (isActive && currentStep?.setIndex != null && currentStep.totalSets != null) {
                      stringResource(R.string.active_set_subtitle, currentStep.setIndex, currentStep.totalSets)
                    } else {
                      stringResource(
                        R.string.group_item_sets_summary,
                        metadata.sets,
                        formatDurationSeconds(metadata.workSeconds),
                        formatDurationSeconds(metadata.restSeconds),
                      )
                    }
                  }
                  QueueItemCard(
                    title = "${section.itemIndex + 1}. ${section.name}",
                    subtitle = subtitle,
                    isCompleted = isCompleted,
                    isActive = isActive,
                    onClick = {
                      if (!isActive) {
                        onJumpToStep(section.firstStepIndex)
                      }
                      onDismiss()
                    },
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun QueueItemCard(
  title: String,
  subtitle: String,
  isCompleted: Boolean,
  isActive: Boolean,
  onClick: () -> Unit,
) {
  val container = when {
    isActive -> MaterialTheme.colorScheme.primaryContainer
    isCompleted -> MaterialTheme.colorScheme.surfaceContainer
    else -> MaterialTheme.colorScheme.surfaceContainerLow
  }
  val titleColor = when {
    isActive -> MaterialTheme.colorScheme.onPrimaryContainer
    isCompleted -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.onSurface
  }
  val subtitleColor = when {
    isActive -> MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
    else -> MaterialTheme.colorScheme.onSurfaceVariant
  }

  Surface(
    onClick = onClick,
    shape = MaterialTheme.shapes.medium,
    color = container,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (isCompleted) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
      }
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        if (isActive) {
          Text(
            text = stringResource(R.string.queue_active_now),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = titleColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = subtitleColor,
        )
      }
      if (isActive) {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
    }
  }
}

@Composable
internal fun WorkoutCompleteContent(
  workout: ExpandedWorkout,
  onDone: () -> Unit,
  onRepeat: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val phaseColors = IntervalTimerThemeTokens.phaseColors
  val mono = IntervalTimerThemeTokens.monoTypography
  val workSeconds = workout.steps.filter { it.phase == IntervalPhase.WORK }.sumOf { it.durationSeconds }
  val restSeconds = workout.steps.filter { it.phase == IntervalPhase.REST }.sumOf { it.durationSeconds }
  val prepSeconds = workout.steps.filter { it.phase == IntervalPhase.PREP }.sumOf { it.durationSeconds }
  val coolDownSeconds = workout.steps.filter { it.phase == IntervalPhase.COOL_DOWN }.sumOf { it.durationSeconds }
  val blockSeconds = workout.steps.filter { it.phase == IntervalPhase.BLOCK }.sumOf { it.durationSeconds }
  val workSetCount = workout.steps.count { it.phase == IntervalPhase.WORK }
  val distinctItemsCount = workout.steps.map { it.sourceItemId }.distinct().size
  val roundsLabel = if (workout.totalRounds == 1) {
    stringResource(R.string.round_singular, workout.totalRounds)
  } else {
    stringResource(R.string.round_plural, workout.totalRounds)
  }

  Surface(
    modifier = modifier.fillMaxSize(),
    color = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        IconButton(onClick = onDone) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.action_done),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Surface(
          modifier = Modifier.size(80.dp),
          shape = CircleShape,
          color = phaseColors.workContainer,
          contentColor = phaseColors.onWorkContainer,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              modifier = Modifier.size(42.dp),
            )
          }
        }

        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = stringResource(R.string.workout_complete_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
          )
          val title = workout.title.takeIf { it.isNotBlank() } ?: stringResource(R.string.quick_timer_default_name)
          Text(
            text = stringResource(R.string.workout_complete_subtitle_group, title, roundsLabel),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
          ),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            CompleteMetricColumn(
              value = formatDurationSeconds(workout.totalDurationSeconds),
              label = stringResource(R.string.workout_complete_total_time),
              valueColor = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
            Box(
              modifier = Modifier
                .width(1.dp)
                .height(36.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
            CompleteMetricColumn(
              value = distinctItemsCount.toString(),
              label = stringResource(R.string.workout_complete_items),
              valueColor = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            Box(
              modifier = Modifier
                .width(1.dp)
                .height(36.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
            CompleteMetricColumn(
              value = workSetCount.toString(),
              label = stringResource(R.string.workout_complete_sets),
              valueColor = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
          }
        }

        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
          ),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (prepSeconds > 0) {
              BreakdownRow(
                dotColor = phaseColors.preparation,
                label = stringResource(R.string.workout_complete_prep_time),
                durationSeconds = prepSeconds,
              )
            }
            BreakdownRow(
              dotColor = phaseColors.work,
              label = stringResource(R.string.workout_complete_work_time),
              durationSeconds = workSeconds,
            )
            BreakdownRow(
              dotColor = phaseColors.rest,
              label = stringResource(R.string.workout_complete_rest_time),
              durationSeconds = restSeconds,
            )
            if (coolDownSeconds > 0) {
              BreakdownRow(
                dotColor = phaseColors.coolDown,
                label = stringResource(R.string.workout_complete_cooldown_time),
                durationSeconds = coolDownSeconds,
              )
            }
            if (blockSeconds > 0) {
              BreakdownRow(
                dotColor = phaseColors.timeBlock,
                label = stringResource(R.string.workout_complete_blocks_time),
                durationSeconds = blockSeconds,
              )
            }
          }
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onDone,
          modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
        ) {
          Text(
            text = stringResource(R.string.action_done),
            style = MaterialTheme.typography.labelLarge,
          )
        }
        FilledTonalButton(
          onClick = onRepeat,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
          shape = CircleShape,
        ) {
          Icon(
            imageVector = Icons.Rounded.Replay,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.size(8.dp))
          Text(
            text = stringResource(R.string.workout_repeat),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

@Composable
private fun CompleteMetricColumn(
  value: String,
  label: String,
  valueColor: Color,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier,
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp),
  ) {
    Text(
      text = value,
      style = IntervalTimerThemeTokens.monoTypography.monoLarge,
      color = valueColor,
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun BreakdownRow(
  dotColor: Color,
  label: String,
  durationSeconds: Int,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(10.dp)
          .clip(CircleShape)
          .background(dotColor),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
    Text(
      text = formatDurationSeconds(durationSeconds),
      style = IntervalTimerThemeTokens.monoTypography.monoMedium,
      color = dotColor,
    )
  }
}

internal fun resolveUpNextTitle(
  nextStep: IntervalStep,
  phaseLabel: String,
  namedPrepLabel: String,
): String {
  val customName = nextStep.label.trim()
  return when (nextStep.phase) {
    IntervalPhase.BLOCK,
    IntervalPhase.WORK -> customName.ifEmpty { phaseLabel }
    IntervalPhase.PREP -> if (customName.isNotEmpty()) namedPrepLabel else phaseLabel
    IntervalPhase.REST,
    IntervalPhase.COOL_DOWN -> phaseLabel
  }
}

private tailrec fun Context.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

@Preview(showBackground = true)
@Composable
private fun ActiveTimerContentPreview() {
  val workout = WorkoutExpander.expand(
    ExerciseTimer(
      id = "t-1",
      name = "Push-ups",
      sets = 3,
      prepSeconds = 5,
      workSeconds = 60,
      restSeconds = 60,
    )
  )
  IntervalTimerTheme {
    ActiveTimerContent(
      state = ActiveTimerState(
        status = TimerStatus.RUNNING,
        workout = workout,
        currentStepIndex = 1,
        remainingInStepMs = 42_000L,
        totalRemainingMs = 222_000L,
      ),
      settings = TimerSettings(),
      onExitClick = {},
      onOpenQueue = {},
      onCenterTap = {},
      onStopClick = {},
      onPrevious = {},
      onTogglePauseResume = {},
      onNext = {},
      onRestart = {},
    )
  }
}
