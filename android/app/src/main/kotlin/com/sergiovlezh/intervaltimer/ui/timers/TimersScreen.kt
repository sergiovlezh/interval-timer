package com.sergiovlezh.intervaltimer.ui.timers

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.StartResult
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkout
import com.sergiovlezh.intervaltimer.service.TimerSessionController
import com.sergiovlezh.intervaltimer.ui.components.DurationPickerDialog
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens

@Composable
fun TimersScreen(
  viewModel: TimersViewModel,
  sessionController: TimerSessionController,
  onNavigateToActiveTimer: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val snackbarHostState = remember { SnackbarHostState() }

  var pendingPermissionWorkout by remember { mutableStateOf<ExpandedWorkout?>(null) }
  var requestedNotificationsOnce by remember { mutableStateOf(false) }

  val bannerName = uiState.updatedTimerBannerName
  val updatedMessage = bannerName?.let { stringResource(R.string.timer_updated_snackbar, it) }
  LaunchedEffect(bannerName) {
    if (updatedMessage != null) {
      snackbarHostState.showSnackbar(updatedMessage)
      viewModel.consumeUpdatedBanner()
    }
  }

  fun launchWorkout(workout: ExpandedWorkout) {
    val v2Workout = com.sergiovlezh.intervaltimer.domain.engine.expandRoutine(
      com.sergiovlezh.intervaltimer.domain.model.Routine(
        id = workout.id,
        name = workout.title,
        rounds = 1,
        mainItems = workout.steps.mapIndexed { idx, s ->
          com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2(
            id = "${workout.id}_$idx",
            name = s.label,
            typeId = when (s.phase) {
              com.sergiovlezh.intervaltimer.domain.model.IntervalPhase.WORK ->
                com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
              com.sergiovlezh.intervaltimer.domain.model.IntervalPhase.REST ->
                com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_REST
              com.sergiovlezh.intervaltimer.domain.model.IntervalPhase.PREP ->
                com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_PREP
              com.sergiovlezh.intervaltimer.domain.model.IntervalPhase.COOL_DOWN ->
                com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_COOLDOWN
              com.sergiovlezh.intervaltimer.domain.model.IntervalPhase.BLOCK ->
                com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
            },
            durationSeconds = s.durationSeconds.coerceAtLeast(1),
          )
        },
      ),
    )
    if (sessionController.startWorkout(v2Workout, forceReplace = true) is
      com.sergiovlezh.intervaltimer.domain.engine.StartResultV2.Started
    ) {
      onNavigateToActiveTimer()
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
    val workout = viewModel.buildWorkoutToStart()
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
    snackbarHostState = snackbarHostState,
    onToggleSavedTimers = viewModel::toggleSavedTimersExpanded,
    onSelectTimer = viewModel::selectTimer,
    onClear = viewModel::clearSelectionAndReset,
    onSaveButtonClick = viewModel::onSaveButtonClicked,
    onDeleteIconClick = viewModel::openDeleteConfirmModal,
    onAdjustSets = viewModel::adjustSets,
    onAdjustWork = viewModel::adjustWork,
    onAdjustRest = viewModel::adjustRest,
    onEnablePrep = viewModel::enablePrep,
    onDisablePrep = viewModel::disablePrep,
    onEnableCoolDown = viewModel::enableCoolDown,
    onDisableCoolDown = viewModel::disableCoolDown,
    onOpenKeypad = viewModel::openDurationKeypad,
    onStart = ::onStartClicked,
    modifier = modifier,
  )

  if (uiState.showSaveModal) {
    SaveTimerModal(
      initialName = "",
      sets = uiState.sets,
      workSeconds = uiState.workSeconds,
      restSeconds = uiState.restSeconds,
      onDismiss = viewModel::dismissSaveModal,
      onSave = viewModel::saveNewTimer,
    )
  }

  val selectedForDelete = uiState.selectedTimer
  if (uiState.showDeleteConfirmModal && selectedForDelete != null) {
    ConfirmDeleteTimerModal(
      timerName = selectedForDelete.name,
      onCancel = viewModel::dismissDeleteConfirmModal,
      onConfirm = viewModel::confirmDeleteSelectedTimer,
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
    DurationPickerDialog(
      title = stringResource(titleRes),
      initialSeconds = initialSec,
      minSeconds = minSec,
      onDismiss = viewModel::dismissDurationKeypad,
      onConfirm = { seconds ->
        viewModel.confirmDuration(editingField, seconds)
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun TimersScreenContent(
  uiState: TimersUiState,
  snackbarHostState: SnackbarHostState,
  onToggleSavedTimers: () -> Unit,
  onSelectTimer: (ExerciseTimer) -> Unit,
  onClear: () -> Unit,
  onSaveButtonClick: () -> Unit,
  onDeleteIconClick: () -> Unit,
  onAdjustSets: (Int) -> Unit,
  onAdjustWork: (Int) -> Unit,
  onAdjustRest: (Int) -> Unit,
  onEnablePrep: () -> Unit,
  onDisablePrep: () -> Unit,
  onEnableCoolDown: () -> Unit,
  onDisableCoolDown: () -> Unit,
  onOpenKeypad: (DurationField) -> Unit,
  onStart: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val phaseColors = IntervalTimerThemeTokens.phaseColors
  val mono = IntervalTimerThemeTokens.monoTypography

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
          if (uiState.selectedTimer != null) {
            FilledTonalIconButton(
              onClick = onDeleteIconClick,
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
            onClick = onSaveButtonClick,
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
        if (uiState.savedTimers.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .clickable(onClick = onToggleSavedTimers)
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
                imageVector = if (uiState.savedTimersExpanded) {
                  Icons.Rounded.ExpandLess
                } else {
                  Icons.Rounded.ExpandMore
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            if (uiState.savedTimersExpanded) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(max = 128.dp)
                  .verticalScroll(rememberScrollState()),
              ) {
                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  uiState.savedTimers.forEach { timer ->
                    SavedTimerChip(
                      label = timer.name,
                      selected = uiState.selectedTimerId == timer.id,
                      onClick = { onSelectTimer(timer) },
                    )
                  }
                }
              }
            } else {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                uiState.savedTimers.forEach { timer ->
                  SavedTimerChip(
                    label = timer.name,
                    selected = uiState.selectedTimerId == timer.id,
                    onClick = { onSelectTimer(timer) },
                  )
                }
              }
            }
          }
        }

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
              // Top Row: Sets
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

    SnackbarHost(
      hostState = snackbarHostState,
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 84.dp, start = 16.dp, end = 16.dp),
    )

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
private fun SavedTimerChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  FilterChip(
    selected = selected,
    onClick = onClick,
    shape = CircleShape,
    label = { Text(label) },
    colors = FilterChipDefaults.filterChipColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
      labelColor = MaterialTheme.colorScheme.onSurface,
      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
      selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ),
  )
}

@Composable
private fun ConfirmDeleteTimerModal(
  timerName: String,
  onCancel: () -> Unit,
  onConfirm: () -> Unit,
) {
  Dialog(onDismissRequest = onCancel) {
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
            text = stringResource(R.string.delete_timer_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.delete_timer_message, timerName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
          TextButton(onClick = onCancel) {
            Text(stringResource(R.string.action_cancel))
          }
          Button(
            onClick = onConfirm,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.error,
              contentColor = MaterialTheme.colorScheme.onError,
            ),
          ) {
            Text(stringResource(R.string.action_delete))
          }
        }
      }
    }
  }
}

@Composable
private fun StepperIconButton(
  icon: ImageVector,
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

@Preview(showBackground = true)
@Composable
private fun TimersQuickBuilderPreview() {
  IntervalTimerTheme {
    TimersScreenContent(
      uiState = TimersUiState(
        savedTimers = listOf(
          ExerciseTimer(
            id = "t-plank",
            name = "Plank Hold",
            sets = 1,
            workSeconds = 90,
            restSeconds = 0,
            prepSeconds = 10,
          ),
          ExerciseTimer(
            id = "t-tabata",
            name = "Tabata 8x0:20",
            sets = 8,
            workSeconds = 20,
            restSeconds = 10,
            prepSeconds = 10,
          ),
        ),
      ),
      snackbarHostState = SnackbarHostState(),
      onToggleSavedTimers = {},
      onSelectTimer = {},
      onClear = {},
      onSaveButtonClick = {},
      onDeleteIconClick = {},
      onAdjustSets = {},
      onAdjustWork = {},
      onAdjustRest = {},
      onEnablePrep = {},
      onDisablePrep = {},
      onEnableCoolDown = {},
      onDisableCoolDown = {},
      onOpenKeypad = {},
      onStart = {},
    )
  }
}
