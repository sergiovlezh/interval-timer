package com.sergiovlezh.intervaltimer.ui.timers

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.StartResult
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkout
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import com.sergiovlezh.intervaltimer.service.TimerSessionController
import com.sergiovlezh.intervaltimer.ui.components.DurationKeypadDialog
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens

@Composable
fun TimersScreen(
  viewModel: TimersViewModel,
  sessionController: TimerSessionController,
  onNavigateToActiveTimer: () -> Unit,
  onEditGroup: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val defaultQuickName = stringResource(R.string.quick_timer_default_name)

  var pendingPermissionWorkout by remember { mutableStateOf<ExpandedWorkout?>(null) }
  var requestedNotificationsOnce by remember { mutableStateOf(false) }

  fun launchWorkout(workout: ExpandedWorkout) {
    when (sessionController.startWorkout(workout, forceReplace = false)) {
      is StartResult.Started -> onNavigateToActiveTimer()
      is StartResult.ActiveSessionConflict -> viewModel.setPendingReplaceWorkout(workout)
    }
  }

  val notificationLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) {
    pendingPermissionWorkout?.let { workout ->
      pendingPermissionWorkout = null
      launchWorkout(workout)
    }
  }

  fun onStartClicked() {
    val workout = viewModel.buildWorkoutToStart(defaultQuickName)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !requestedNotificationsOnce) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        requestedNotificationsOnce = true
        pendingPermissionWorkout = workout
        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        return
      }
    }
    launchWorkout(workout)
  }

  TimersScreenContent(
    uiState = uiState,
    onToggleQuickAccess = viewModel::toggleQuickAccessExpanded,
    onSelectTimer = viewModel::selectTimer,
    onSelectGroup = viewModel::selectGroup,
    onClear = viewModel::clearSelectionAndReset,
    onOpenSaveModal = viewModel::openSaveModal,
    onDeleteSelectedTimer = viewModel::deleteSelectedTimer,
    onAdjustSets = viewModel::adjustSets,
    onAdjustWork = viewModel::adjustWork,
    onAdjustRest = viewModel::adjustRest,
    onEnablePrep = viewModel::enablePrep,
    onDisablePrep = viewModel::disablePrep,
    onEnableCoolDown = viewModel::enableCoolDown,
    onDisableCoolDown = viewModel::disableCoolDown,
    onOpenKeypad = viewModel::openDurationKeypad,
    onEditGroup = onEditGroup,
    onStart = ::onStartClicked,
    modifier = modifier,
  )

  if (uiState.showSaveModal) {
    SaveTimerModal(
      initialName = uiState.selectedTimer?.name.orEmpty(),
      initialPinned = uiState.selectedTimer?.pinnedToQuickAccess ?: true,
      sets = uiState.sets,
      workSeconds = uiState.workSeconds,
      restSeconds = uiState.restSeconds,
      onDismiss = viewModel::dismissSaveModal,
      onSave = viewModel::saveCurrentTimer,
    )
  }

  val editingField = uiState.editingDurationField
  if (editingField != null) {
    val (titleRes, initialSec, minSec) = when (editingField) {
      DurationField.PREP -> Triple(R.string.preparation_title, uiState.prepSeconds, 0)
      DurationField.WORK -> Triple(R.string.work_title, uiState.workSeconds, 1)
      DurationField.REST -> Triple(R.string.rest_title, uiState.restSeconds, 0)
      DurationField.COOL_DOWN -> Triple(R.string.cool_down_title, uiState.coolDownSeconds, 0)
    }
    DurationKeypadDialog(
      title = stringResource(titleRes),
      initialSeconds = initialSec,
      minSeconds = minSec,
      onDismiss = viewModel::dismissDurationKeypad,
      onConfirm = { seconds ->
        viewModel.confirmDuration(editingField, seconds)
      },
    )
  }

  val pendingReplace = uiState.pendingReplaceWorkout
  if (pendingReplace != null) {
    val activeTitle = sessionController.state.collectAsStateWithLifecycle().value.workout?.title
      ?.takeIf { it.isNotBlank() } ?: stringResource(R.string.quick_timer_default_name)
    AlertDialog(
      onDismissRequest = { viewModel.setPendingReplaceWorkout(null) },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = { Text(stringResource(R.string.replace_timer_title)) },
      text = { Text(stringResource(R.string.replace_timer_message, activeTitle)) },
      dismissButton = {
        TextButton(onClick = { viewModel.setPendingReplaceWorkout(null) }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.setPendingReplaceWorkout(null)
            if (sessionController.startWorkout(pendingReplace, forceReplace = true) is StartResult.Started) {
              onNavigateToActiveTimer()
            }
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
        ) {
          Text(stringResource(R.string.replace_timer_confirm))
        }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimersScreenContent(
  uiState: TimersUiState,
  onToggleQuickAccess: () -> Unit,
  onSelectTimer: (ExerciseTimer) -> Unit,
  onSelectGroup: (RoutineGroup) -> Unit,
  onClear: () -> Unit,
  onOpenSaveModal: () -> Unit,
  onDeleteSelectedTimer: () -> Unit,
  onAdjustSets: (Int) -> Unit,
  onAdjustWork: (Int) -> Unit,
  onAdjustRest: (Int) -> Unit,
  onEnablePrep: () -> Unit,
  onDisablePrep: () -> Unit,
  onEnableCoolDown: () -> Unit,
  onDisableCoolDown: () -> Unit,
  onOpenKeypad: (DurationField) -> Unit,
  onEditGroup: (String) -> Unit,
  onStart: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val phaseColors = IntervalTimerThemeTokens.phaseColors
  val mono = IntervalTimerThemeTokens.monoTypography
  val hasQuickAccessItems = uiState.quickAccessTimers.isNotEmpty() || uiState.quickAccessGroups.isNotEmpty()

  Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
          )
        },
        actions = {
          if (uiState.selectedGroup != null) {
            TextButton(onClick = onClear) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.size(4.dp))
              Text(stringResource(R.string.action_clear))
            }
          } else {
            if (uiState.selectedTimer != null) {
              FilledTonalIconButton(
                onClick = onDeleteSelectedTimer,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor = MaterialTheme.colorScheme.errorContainer,
                  contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Delete,
                  contentDescription = stringResource(R.string.delete_timer_cd),
                )
              }
            }
            FilledTonalIconButton(
              onClick = onOpenSaveModal,
              colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
              ),
            ) {
              Icon(
                imageVector = Icons.Rounded.BookmarkAdd,
                contentDescription = stringResource(R.string.save_timer_cd),
              )
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
      )

      Column(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 16.dp)
          .padding(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        if (hasQuickAccessItems) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable(onClick = onToggleQuickAccess)
                .padding(vertical = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.quick_access),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Icon(
                imageVector = if (uiState.quickAccessExpanded) {
                  Icons.Rounded.ExpandLess
                } else {
                  Icons.Rounded.ExpandMore
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            AnimatedVisibility(visible = uiState.quickAccessExpanded) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                uiState.quickAccessGroups.forEach { group ->
                  val selected = uiState.selectedGroupId == group.id
                  QuickAccessChip(
                    label = group.name,
                    selected = selected,
                    onClick = { onSelectGroup(group) },
                  )
                }
                uiState.quickAccessTimers.forEach { timer ->
                  val selected = uiState.selectedTimerId == timer.id
                  QuickAccessChip(
                    label = timer.name,
                    selected = selected,
                    onClick = { onSelectTimer(timer) },
                  )
                }
              }
            }
          }
        }

        val activeGroup = uiState.selectedGroup
        if (activeGroup != null) {
          SelectedGroupSummaryCard(
            group = activeGroup,
            totalDurationSeconds = uiState.totalDurationSeconds,
            onEditGroup = { onEditGroup(activeGroup.id) },
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.timer_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              TextButton(onClick = onClear) {
                Text(stringResource(R.string.action_clear))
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
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                // Sets Row
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = stringResource(R.string.sets_title),
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = stringResource(R.string.sets_subtitle),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    StepperIconButton(
                      icon = Icons.Rounded.Remove,
                      contentDescription = stringResource(R.string.sets_title),
                      onClick = { onAdjustSets(-1) },
                    )
                    Text(
                      text = uiState.sets.toString(),
                      modifier = Modifier.widthIn(min = 36.dp),
                      textAlign = TextAlign.Center,
                      style = mono.monoLarge,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    StepperIconButton(
                      icon = Icons.Rounded.Add,
                      contentDescription = stringResource(R.string.sets_title),
                      onClick = { onAdjustSets(1) },
                    )
                  }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)

                // Optional Preparation Row
                if (uiState.prepSeconds > 0) {
                  OptionalPhaseRow(
                    dotColor = phaseColors.preparation,
                    title = stringResource(R.string.preparation_title),
                    subtitle = stringResource(R.string.preparation_subtitle),
                    durationSeconds = uiState.prepSeconds,
                    onDurationClick = { onOpenKeypad(DurationField.PREP) },
                    onDisable = onDisablePrep,
                  )
                } else {
                  OptionalAddDashedRow(
                    label = stringResource(R.string.add_preparation_cta),
                    accentColor = phaseColors.preparation,
                    onClick = onEnablePrep,
                  )
                }

                // Required Work Row
                DurationStepperRow(
                  dotColor = phaseColors.work,
                  title = stringResource(R.string.work_title),
                  subtitle = stringResource(R.string.work_subtitle),
                  subtitleColor = phaseColors.work,
                  durationSeconds = uiState.workSeconds,
                  onDecrease = { onAdjustWork(-5) },
                  onIncrease = { onAdjustWork(5) },
                  onDurationClick = { onOpenKeypad(DurationField.WORK) },
                )

                // Required Rest Row
                DurationStepperRow(
                  dotColor = phaseColors.rest,
                  title = stringResource(R.string.rest_title),
                  subtitle = stringResource(R.string.rest_subtitle),
                  subtitleColor = phaseColors.rest,
                  durationSeconds = uiState.restSeconds,
                  onDecrease = { onAdjustRest(-5) },
                  onIncrease = { onAdjustRest(5) },
                  onDurationClick = { onOpenKeypad(DurationField.REST) },
                )

                // Optional Cool Down Row
                if (uiState.coolDownSeconds > 0) {
                  OptionalPhaseRow(
                    dotColor = phaseColors.coolDown,
                    title = stringResource(R.string.cool_down_title),
                    subtitle = stringResource(R.string.cool_down_subtitle),
                    durationSeconds = uiState.coolDownSeconds,
                    onDurationClick = { onOpenKeypad(DurationField.COOL_DOWN) },
                    onDisable = onDisableCoolDown,
                  )
                } else {
                  OptionalAddDashedRow(
                    label = stringResource(R.string.add_cool_down_cta),
                    accentColor = phaseColors.coolDown,
                    onClick = onEnableCoolDown,
                  )
                }
              }
            }
          }
        }
      }
    }

    ExtendedFloatingActionButton(
      onClick = onStart,
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(16.dp),
      shape = CircleShape,
      containerColor = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      icon = {
        Icon(
          imageVector = Icons.Rounded.PlayArrow,
          contentDescription = null,
        )
      },
      text = {
        Text(
          text = stringResource(
            R.string.start_with_duration,
            formatDurationSeconds(uiState.totalDurationSeconds),
          ),
          style = MaterialTheme.typography.labelLarge,
        )
      },
    )
  }
}

@Composable
private fun QuickAccessChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    shape = CircleShape,
    leadingIcon = if (selected) {
      {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
      }
    } else {
      null
    },
    trailingIcon = if (selected) {
      {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = stringResource(R.string.deselect_item_cd, label),
          modifier = Modifier.size(16.dp),
        )
      }
    } else {
      null
    },
    label = { Text(label) },
    colors = FilterChipDefaults.filterChipColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
      labelColor = MaterialTheme.colorScheme.onSurface,
      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
      selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
      selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ),
  )
}

@Composable
private fun StepperIconButton(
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
private fun DurationStepperRow(
  dotColor: Color,
  title: String,
  subtitle: String,
  subtitleColor: Color,
  durationSeconds: Int,
  onDecrease: () -> Unit,
  onIncrease: () -> Unit,
  onDurationClick: () -> Unit,
) {
  val mono = IntervalTimerThemeTokens.monoTypography
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier = Modifier.weight(1f),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(10.dp)
          .clip(CircleShape)
          .background(dotColor),
      )
      Column {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = subtitleColor,
        )
      }
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      StepperIconButton(
        icon = Icons.Rounded.Remove,
        contentDescription = title,
        onClick = onDecrease,
      )
      Surface(
        onClick = onDurationClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
      ) {
        Text(
          text = formatDurationSeconds(durationSeconds),
          modifier = Modifier
            .widthIn(min = 76.dp)
            .padding(horizontal = 12.dp, vertical = 10.dp),
          textAlign = TextAlign.Center,
          style = mono.monoMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      StepperIconButton(
        icon = Icons.Rounded.Add,
        contentDescription = title,
        onClick = onIncrease,
      )
    }
  }
}

@Composable
private fun OptionalPhaseRow(
  dotColor: Color,
  title: String,
  subtitle: String,
  durationSeconds: Int,
  onDurationClick: () -> Unit,
  onDisable: () -> Unit,
) {
  val mono = IntervalTimerThemeTokens.monoTypography
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(dotColor),
        )
        Column {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          onClick = onDurationClick,
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = formatDurationSeconds(durationSeconds),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = mono.monoMedium,
            color = dotColor,
          )
        }
        IconButton(onClick = onDisable) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = title,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
private fun OptionalAddDashedRow(
  label: String,
  accentColor: Color,
  onClick: () -> Unit,
) {
  OutlinedButton(
    onClick = onClick,
    modifier = Modifier
      .fillMaxWidth()
      .height(48.dp),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    colors = ButtonDefaults.outlinedButtonColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
      contentColor = accentColor,
    ),
    contentPadding = PaddingValues(horizontal = 12.dp),
  ) {
    Icon(
      imageVector = Icons.Rounded.Add,
      contentDescription = null,
      modifier = Modifier.size(18.dp),
    )
    Spacer(Modifier.size(8.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
private fun SelectedGroupSummaryCard(
  group: RoutineGroup,
  totalDurationSeconds: Int,
  onEditGroup: () -> Unit,
) {
  val phaseColors = IntervalTimerThemeTokens.phaseColors
  val mono = IntervalTimerThemeTokens.monoTypography
  val exerciseCount = group.items.count { it is ExerciseTimer }
  val blockCount = group.items.count { it is TimeBlock }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = group.name,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val roundsText = if (group.rounds == 1) {
              stringResource(R.string.round_singular, group.rounds)
            } else {
              stringResource(R.string.round_plural, group.rounds)
            }
            val countsText = if (blockCount > 0) {
              stringResource(R.string.group_summary_counts_mixed, exerciseCount, blockCount)
            } else {
              stringResource(R.string.group_summary_counts_exercises, exerciseCount)
            }
            SummaryBadge(
              text = roundsText,
              container = MaterialTheme.colorScheme.surfaceContainerHigh,
              content = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SummaryBadge(
              text = countsText,
              container = MaterialTheme.colorScheme.surfaceContainerHigh,
              content = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SummaryBadge(
              text = stringResource(R.string.group_summary_total, formatDurationSeconds(totalDurationSeconds)),
              container = MaterialTheme.colorScheme.primaryContainer,
              content = MaterialTheme.colorScheme.onPrimaryContainer,
              useMono = true,
            )
          }
        }

        FilledTonalIconButton(
          onClick = onEditGroup,
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
          ),
        ) {
          Icon(
            imageVector = Icons.Rounded.Edit,
            contentDescription = stringResource(R.string.action_edit),
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val previewItems = group.items.take(4)
        var exerciseNumber = 0
        previewItems.forEach { item ->
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              when (item) {
                is TimeBlock -> {
                  Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Box(
                      modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(phaseColors.timeBlock),
                    )
                    Text(
                      text = item.name,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Text(
                    text = formatDurationSeconds(item.durationSeconds),
                    style = mono.monoSmall,
                    color = phaseColors.timeBlock,
                  )
                }
                is ExerciseTimer -> {
                  exerciseNumber += 1
                  Text(
                    text = "$exerciseNumber. ${item.name}",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = stringResource(
                      R.string.group_item_sets_summary,
                      item.sets,
                      formatDurationSeconds(item.workSeconds),
                      formatDurationSeconds(item.restSeconds),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
        if (group.items.size > 4) {
          Text(
            text = stringResource(R.string.group_more_items, group.items.size - 4),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }
  }
}

@Composable
private fun SummaryBadge(
  text: String,
  container: Color,
  content: Color,
  useMono: Boolean = false,
) {
  Surface(
    shape = CircleShape,
    color = container,
  ) {
    Text(
      text = text,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      style = if (useMono) {
        IntervalTimerThemeTokens.monoTypography.monoSmall
      } else {
        MaterialTheme.typography.labelSmall
      },
      color = content,
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun TimersQuickBuilderPreview() {
  IntervalTimerTheme {
    TimersScreenContent(
      uiState = TimersUiState(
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
      ),
      onToggleQuickAccess = {},
      onSelectTimer = {},
      onSelectGroup = {},
      onClear = {},
      onOpenSaveModal = {},
      onDeleteSelectedTimer = {},
      onAdjustSets = {},
      onAdjustWork = {},
      onAdjustRest = {},
      onEnablePrep = {},
      onDisablePrep = {},
      onEnableCoolDown = {},
      onDisableCoolDown = {},
      onOpenKeypad = {},
      onEditGroup = {},
      onStart = {},
    )
  }
}
