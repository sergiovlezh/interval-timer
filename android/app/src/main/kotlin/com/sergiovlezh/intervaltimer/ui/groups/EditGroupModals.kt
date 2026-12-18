package com.sergiovlezh.intervaltimer.ui.groups

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.MAX_DURATION_SECONDS
import com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import com.sergiovlezh.intervaltimer.ui.components.DurationPickerDialog
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens

private enum class ExerciseDurationField {
  PREP,
  WORK,
  REST,
  COOL_DOWN,
}

@Composable
fun EditExerciseDialog(
  initialExercise: ExerciseTimer,
  isNew: Boolean,
  savedTimers: List<ExerciseTimer>,
  skipFinalRestOnLastSet: Boolean,
  onDismiss: () -> Unit,
  onSave: (ExerciseTimer) -> Unit,
) {
  var name by remember(initialExercise.id) { mutableStateOf(initialExercise.name) }
  var sets by remember(initialExercise.id) { mutableIntStateOf(initialExercise.sets) }
  var prepSeconds by remember(initialExercise.id) { mutableIntStateOf(initialExercise.prepSeconds) }
  var workSeconds by remember(initialExercise.id) { mutableIntStateOf(initialExercise.workSeconds) }
  var restSeconds by remember(initialExercise.id) { mutableIntStateOf(initialExercise.restSeconds) }
  var coolDownSeconds by remember(initialExercise.id) { mutableIntStateOf(initialExercise.coolDownSeconds) }
  var editingField by remember { mutableStateOf<ExerciseDurationField?>(null) }

  val phaseColors = IntervalTimerThemeTokens.phaseColors
  val mono = IntervalTimerThemeTokens.monoTypography
  val canSave = name.trim().isNotEmpty()
  val previewDuration = WorkoutExpander.expand(
    ExerciseTimer(
      id = initialExercise.id,
      name = name.trim(),
      sets = sets,
      workSeconds = workSeconds,
      restSeconds = restSeconds,
      prepSeconds = prepSeconds,
      coolDownSeconds = coolDownSeconds,
    ),
    skipFinalRestOnLastSet = skipFinalRestOnLastSet,
  ).totalDurationSeconds

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
      shape = MaterialTheme.shapes.extraLarge,
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(if (isNew) R.string.add_exercise_title else R.string.edit_exercise_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
          ) {
            Text(
              text = formatDurationSeconds(previewDuration),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
              style = mono.monoSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        if (isNew && savedTimers.isNotEmpty()) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = stringResource(R.string.import_saved_timer),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              savedTimers.forEach { preset ->
                FilterChip(
                  selected = false,
                  onClick = {
                    name = preset.name
                    sets = preset.sets
                    prepSeconds = preset.prepSeconds
                    workSeconds = preset.workSeconds
                    restSeconds = preset.restSeconds
                    coolDownSeconds = preset.coolDownSeconds
                  },
                  shape = CircleShape,
                  label = { Text(preset.name) },
                )
              }
            }
          }
        }

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(stringResource(R.string.exercise_name_label)) },
          placeholder = { Text(stringResource(R.string.exercise_name_placeholder)) },
          singleLine = true,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        )

        // Sets stepper
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = stringResource(R.string.sets_title),
              style = MaterialTheme.typography.titleMedium,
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
            SmallCircleStepper(
              icon = Icons.Rounded.Remove,
              contentDescription = stringResource(R.string.sets_title),
              onClick = { sets = (sets - 1).coerceAtLeast(1) },
            )
            Text(
              text = sets.toString(),
              modifier = Modifier.widthIn(min = 32.dp),
              textAlign = TextAlign.Center,
              style = mono.monoLarge,
            )
            SmallCircleStepper(
              icon = Icons.Rounded.Add,
              contentDescription = stringResource(R.string.sets_title),
              onClick = { sets = (sets + 1).coerceAtMost(99) },
            )
          }
        }

        // Prep optional
        if (prepSeconds > 0) {
          CompactOptionalRow(
            dotColor = phaseColors.preparation,
            title = stringResource(R.string.preparation_title),
            durationSeconds = prepSeconds,
            onDurationClick = { editingField = ExerciseDurationField.PREP },
            onRemove = { prepSeconds = 0 },
          )
        } else {
          OutlinedButton(
            onClick = { prepSeconds = 5 },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.add_preparation_cta), style = MaterialTheme.typography.labelMedium)
          }
        }

        // Work stepper
        CompactDurationStepperRow(
          dotColor = phaseColors.work,
          title = stringResource(R.string.work_subtitle),
          durationSeconds = workSeconds,
          onDecrease = { workSeconds = (workSeconds - 5).coerceAtLeast(1) },
          onIncrease = { workSeconds = (workSeconds + 5).coerceAtMost(MAX_DURATION_SECONDS) },
          onDurationClick = { editingField = ExerciseDurationField.WORK },
        )

        // Rest stepper
        CompactDurationStepperRow(
          dotColor = phaseColors.rest,
          title = stringResource(R.string.rest_title),
          durationSeconds = restSeconds,
          onDecrease = { restSeconds = (restSeconds - 5).coerceAtLeast(0) },
          onIncrease = { restSeconds = (restSeconds + 5).coerceAtMost(MAX_DURATION_SECONDS) },
          onDurationClick = { editingField = ExerciseDurationField.REST },
        )

        // Cool Down optional
        if (coolDownSeconds > 0) {
          CompactOptionalRow(
            dotColor = phaseColors.coolDown,
            title = stringResource(R.string.cool_down_title),
            durationSeconds = coolDownSeconds,
            onDurationClick = { editingField = ExerciseDurationField.COOL_DOWN },
            onRemove = { coolDownSeconds = 0 },
          )
        } else {
          OutlinedButton(
            onClick = { coolDownSeconds = 30 },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.add_cool_down_cta), style = MaterialTheme.typography.labelMedium)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_cancel))
          }
          Button(
            onClick = {
              onSave(
                initialExercise.copy(
                  name = name.trim(),
                  sets = sets,
                  prepSeconds = prepSeconds,
                  workSeconds = workSeconds,
                  restSeconds = restSeconds,
                  coolDownSeconds = coolDownSeconds,
                )
              )
            },
            enabled = canSave,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.action_save))
          }
        }
      }
    }
  }

  val activeField = editingField
  if (activeField != null) {
    val (titleRes, initialSec, minSec) = when (activeField) {
      ExerciseDurationField.PREP -> Triple(R.string.preparation_title, prepSeconds, 0)
      ExerciseDurationField.WORK -> Triple(R.string.work_title, workSeconds, 1)
      ExerciseDurationField.REST -> Triple(R.string.rest_title, restSeconds, 0)
      ExerciseDurationField.COOL_DOWN -> Triple(R.string.cool_down_title, coolDownSeconds, 0)
    }
    DurationPickerDialog(
      title = stringResource(titleRes),
      initialSeconds = initialSec,
      minSeconds = minSec,
      onDismiss = { editingField = null },
      onConfirm = { sec ->
        when (activeField) {
          ExerciseDurationField.PREP -> prepSeconds = sec
          ExerciseDurationField.WORK -> workSeconds = sec
          ExerciseDurationField.REST -> restSeconds = sec
          ExerciseDurationField.COOL_DOWN -> coolDownSeconds = sec
        }
        editingField = null
      },
    )
  }
}

private data class BlockPresetItem(
  val titleRes: Int,
  val defaultNameRes: Int,
  val durationSeconds: Int,
  val iconKey: String,
  val icon: ImageVector,
)

@Composable
fun AddTimeBlockDialog(
  initialBlock: TimeBlock,
  isNew: Boolean,
  onDismiss: () -> Unit,
  onSave: (TimeBlock) -> Unit,
) {
  var name by remember(initialBlock.id) { mutableStateOf(initialBlock.name) }
  var durationSeconds by remember(initialBlock.id) { mutableIntStateOf(initialBlock.durationSeconds) }
  var selectedIconKey by remember(initialBlock.id) { mutableStateOf(initialBlock.iconName) }
  var showKeypad by remember { mutableStateOf(false) }

  val phaseColors = IntervalTimerThemeTokens.phaseColors
  val mono = IntervalTimerThemeTokens.monoTypography
  val canSave = name.trim().isNotEmpty() && durationSeconds >= 1

  val presets = listOf(
    BlockPresetItem(R.string.preset_warmup_title, R.string.preset_warmup_name, 180, "timer", Icons.Rounded.Timer),
    BlockPresetItem(R.string.preset_hydration_title, R.string.preset_hydration_name, 90, "water_drop", Icons.Rounded.WaterDrop),
    BlockPresetItem(R.string.preset_mobility_title, R.string.preset_mobility_name, 120, "self_improvement", Icons.Rounded.SelfImprovement),
    BlockPresetItem(R.string.preset_transition_title, R.string.preset_transition_name, 60, "fitness_center", Icons.Rounded.FitnessCenter),
  )

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
      shape = MaterialTheme.shapes.extraLarge,
      color = MaterialTheme.colorScheme.surfaceContainerHigh,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = stringResource(if (isNew) R.string.add_time_block_title else R.string.edit_time_block_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.time_block_subtitle),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.quick_presets),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          presets.chunked(2).forEach { rowPresets ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              rowPresets.forEach { preset ->
                val presetName = stringResource(preset.defaultNameRes)
                val selected = name == presetName && durationSeconds == preset.durationSeconds
                Surface(
                  onClick = {
                    name = presetName
                    durationSeconds = preset.durationSeconds
                    selectedIconKey = preset.iconKey
                  },
                  modifier = Modifier.weight(1f),
                  shape = MaterialTheme.shapes.large,
                  color = MaterialTheme.colorScheme.surfaceContainer,
                  border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                ) {
                  Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = preset.icon,
                      contentDescription = null,
                      tint = if (selected) MaterialTheme.colorScheme.primary else phaseColors.timeBlock,
                    )
                    Text(
                      text = stringResource(preset.titleRes),
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = formatDurationSeconds(preset.durationSeconds),
                      style = mono.monoSmall,
                      color = if (selected) MaterialTheme.colorScheme.primary else phaseColors.timeBlock,
                    )
                  }
                }
              }
            }
          }
        }

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(stringResource(R.string.block_name_label)) },
          placeholder = { Text(stringResource(R.string.block_name_placeholder)) },
          singleLine = true,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.icon_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            timeBlockIconOptions.forEach { option ->
              val active = selectedIconKey == option.key
              FilledTonalIconButton(
                onClick = { selectedIconKey = option.key },
                modifier = Modifier.size(44.dp),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                  containerColor = if (active) {
                    MaterialTheme.colorScheme.primaryContainer
                  } else {
                    MaterialTheme.colorScheme.surfaceContainer
                  },
                  contentColor = if (active) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                  } else {
                    MaterialTheme.colorScheme.onSurface
                  },
                ),
              ) {
                Icon(option.icon, contentDescription = option.key, modifier = Modifier.size(20.dp))
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = stringResource(R.string.duration_label),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.single_block_subtitle),
              style = MaterialTheme.typography.labelSmall,
              color = phaseColors.timeBlock,
            )
          }
          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            SmallCircleStepper(
              icon = Icons.Rounded.Remove,
              contentDescription = stringResource(R.string.duration_label),
              onClick = { durationSeconds = (durationSeconds - 15).coerceAtLeast(15) },
            )
            Surface(
              onClick = { showKeypad = true },
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainer,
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
            SmallCircleStepper(
              icon = Icons.Rounded.Add,
              contentDescription = stringResource(R.string.duration_label),
              onClick = { durationSeconds = (durationSeconds + 15).coerceAtMost(MAX_DURATION_SECONDS) },
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_cancel))
          }
          Button(
            onClick = {
              onSave(
                initialBlock.copy(
                  name = name.trim(),
                  durationSeconds = durationSeconds,
                  iconName = selectedIconKey,
                )
              )
            },
            enabled = canSave,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(stringResource(R.string.action_save))
          }
        }
      }
    }
  }

  if (showKeypad) {
    DurationPickerDialog(
      title = stringResource(R.string.duration_label),
      initialSeconds = durationSeconds,
      minSeconds = 1,
      onDismiss = { showKeypad = false },
      onConfirm = { sec ->
        durationSeconds = sec
        showKeypad = false
      },
    )
  }
}

@Composable
private fun SmallCircleStepper(
  icon: ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
) {
  FilledTonalIconButton(
    onClick = onClick,
    modifier = Modifier.size(44.dp),
    colors = IconButtonDefaults.filledTonalIconButtonColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
      contentColor = MaterialTheme.colorScheme.onSurface,
    ),
  ) {
    Icon(icon, contentDescription = contentDescription)
  }
}

@Composable
private fun CompactDurationStepperRow(
  dotColor: Color,
  title: String,
  durationSeconds: Int,
  onDecrease: () -> Unit,
  onIncrease: () -> Unit,
  onDurationClick: () -> Unit,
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
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      SmallCircleStepper(Icons.Rounded.Remove, title, onDecrease)
      Surface(
        onClick = onDurationClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
      ) {
        Text(
          text = formatDurationSeconds(durationSeconds),
          modifier = Modifier
            .widthIn(min = 72.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp),
          textAlign = TextAlign.Center,
          style = IntervalTimerThemeTokens.monoTypography.monoMedium,
        )
      }
      SmallCircleStepper(Icons.Rounded.Add, title, onIncrease)
    }
  }
}

@Composable
private fun CompactOptionalRow(
  dotColor: Color,
  title: String,
  durationSeconds: Int,
  onDurationClick: () -> Unit,
  onRemove: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 6.dp),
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
        Text(text = title, style = MaterialTheme.typography.bodyMedium)
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
          onClick = onDurationClick,
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = formatDurationSeconds(durationSeconds),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = IntervalTimerThemeTokens.monoTypography.monoSmall,
            color = dotColor,
          )
        }
        IconButton(onClick = onRemove) {
          Icon(Icons.Rounded.Close, contentDescription = title)
        }
      }
    }
  }
}
