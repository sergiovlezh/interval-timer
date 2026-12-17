package com.sergiovlezh.intervaltimer.ui.timers

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimersScreen(
  savedTimers: List<ExerciseTimer>,
  groups: List<RoutineGroup>,
  modifier: Modifier = Modifier,
) {
  val pinnedTimers = savedTimers.filter { it.pinnedToQuickAccess }
  val pinnedGroups = groups.filter { it.pinnedToQuickAccess }

  Column(
    modifier = modifier.fillMaxSize(),
  ) {
    TopAppBar(
      title = {
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineSmall,
        )
      },
      colors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
      ),
    )

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      if (pinnedTimers.isNotEmpty() || pinnedGroups.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.quick_access),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            pinnedTimers.forEach { timer ->
              FilterChip(
                selected = false,
                onClick = {},
                shape = androidx.compose.foundation.shape.CircleShape,
                label = { Text(timer.name) },
              )
            }
            pinnedGroups.forEach { group ->
              FilterChip(
                selected = false,
                onClick = {},
                shape = androidx.compose.foundation.shape.CircleShape,
                label = { Text(group.name) },
              )
            }
          }
        }
      }

      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
      ) {
        Column(
          modifier = Modifier.padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = stringResource(R.string.timers_shell_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.timers_shell_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = stringResource(R.string.saved_timers_count, savedTimers.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun TimersScreenPreview() {
  IntervalTimerTheme {
    TimersScreen(
      savedTimers = listOf(
        ExerciseTimer(
          id = "starter-default-3x1",
          name = "Default 3x1:00",
          sets = 3,
          workSeconds = 60,
          restSeconds = 60,
          prepSeconds = 5,
          pinnedToQuickAccess = true,
        )
      ),
      groups = emptyList(),
    )
  }
}
