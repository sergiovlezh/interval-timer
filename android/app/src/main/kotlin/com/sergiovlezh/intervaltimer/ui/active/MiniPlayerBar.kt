package com.sergiovlezh.intervaltimer.ui.active

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.ActiveTimerState
import com.sergiovlezh.intervaltimer.domain.engine.TimerStatus
import com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.ui.components.visualTokens
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens

/** Persistent mini-player docked above the bottom navigation bar while a timer is active. */
@Composable
fun MiniPlayerBar(
  state: ActiveTimerState,
  onTogglePauseResume: () -> Unit,
  onExpand: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val step = state.currentStep ?: return
  val phaseVisual = step.phase.visualTokens()
  val phaseLabel = stringResource(phaseVisual.labelRes)
  val mono = IntervalTimerThemeTokens.monoTypography
  val subtitle = if (step.setIndex != null && step.totalSets != null) {
    stringResource(R.string.mini_player_phase_set, phaseLabel, step.setIndex, step.totalSets)
  } else {
    phaseLabel
  }
  val title = step.label.takeIf { it.isNotBlank() }
    ?: state.workout?.title?.takeIf { it.isNotBlank() }
    ?: stringResource(R.string.quick_timer_default_name)

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 6.dp)
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onExpand),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Column {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(phaseVisual.accent),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = subtitle,
              style = MaterialTheme.typography.labelSmall,
              color = phaseVisual.accent,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = formatDurationSeconds(state.displayStepSeconds),
            modifier = Modifier.padding(end = 4.dp),
            style = mono.monoMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          FilledTonalIconButton(
            onClick = onTogglePauseResume,
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainer,
              contentColor = MaterialTheme.colorScheme.onSurface,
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
            )
          }
          IconButton(onClick = onExpand) {
            Icon(
              imageVector = Icons.Rounded.ExpandLess,
              contentDescription = stringResource(R.string.mini_player_expand_cd),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(3.dp)
          .background(MaterialTheme.colorScheme.surfaceContainer),
      ) {
        Box(
          modifier = Modifier
            .fillMaxWidth(fraction = state.stepRemainingFraction.coerceIn(0f, 1f))
            .height(3.dp)
            .background(phaseVisual.accent),
        )
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun MiniPlayerBarPreview() {
  val workout = WorkoutExpander.expand(
    ExerciseTimer(
      id = "t-1",
      name = "Push-ups",
      sets = 3,
      workSeconds = 60,
      restSeconds = 60,
    )
  )
  IntervalTimerTheme {
    MiniPlayerBar(
      state = ActiveTimerState(
        status = TimerStatus.RUNNING,
        workout = workout,
        currentStepIndex = 2,
        remainingInStepMs = 38_000L,
        totalRemainingMs = 158_000L,
      ),
      onTogglePauseResume = {},
      onExpand = {},
    )
  }
}
