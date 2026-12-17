package com.sergiovlezh.intervaltimer.ui.groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.RoutineItem
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens

@Composable
fun EditGroupScreen(
  groupId: String?,
  viewModel: EditGroupViewModel,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val defaultBlockName = stringResource(R.string.preset_hydration_name)

  LaunchedEffect(groupId) {
    viewModel.loadGroup(groupId)
  }

  EditGroupContent(
    uiState = uiState,
    onBack = onBack,
    onSaveGroup = { viewModel.saveGroup(onSaved = onBack) },
    onNameChange = viewModel::setName,
    onAdjustRounds = viewModel::adjustRounds,
    onPinnedChange = viewModel::setPinned,
    onMoveUp = viewModel::moveItemUp,
    onMoveDown = viewModel::moveItemDown,
    onRemoveItem = viewModel::removeItem,
    onEditItem = { item ->
      when (item) {
        is ExerciseTimer -> viewModel.openEditExercise(item)
        is TimeBlock -> viewModel.openEditTimeBlock(item)
      }
    },
    onAddExercise = viewModel::openAddExercise,
    onAddTimeBlock = { viewModel.openAddTimeBlock(defaultName = defaultBlockName) },
    modifier = modifier,
  )

  val editingExercise = uiState.editingExercise
  if (editingExercise != null) {
    EditExerciseDialog(
      initialExercise = editingExercise,
      isNew = uiState.isAddingNewExercise,
      savedTimers = uiState.savedTimers,
      skipFinalRestOnLastSet = uiState.skipFinalRestOnLastSet,
      onDismiss = viewModel::dismissExerciseEditor,
      onSave = viewModel::saveExercise,
    )
  }

  val editingBlock = uiState.editingTimeBlock
  if (editingBlock != null) {
    AddTimeBlockDialog(
      initialBlock = editingBlock,
      isNew = uiState.isAddingNewTimeBlock,
      onDismiss = viewModel::dismissTimeBlockEditor,
      onSave = viewModel::saveTimeBlock,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditGroupContent(
  uiState: EditGroupUiState,
  onBack: () -> Unit,
  onSaveGroup: () -> Unit,
  onNameChange: (String) -> Unit,
  onAdjustRounds: (Int) -> Unit,
  onPinnedChange: (Boolean) -> Unit,
  onMoveUp: (Int) -> Unit,
  onMoveDown: (Int) -> Unit,
  onRemoveItem: (String) -> Unit,
  onEditItem: (RoutineItem) -> Unit,
  onAddExercise: () -> Unit,
  onAddTimeBlock: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val mono = IntervalTimerThemeTokens.monoTypography

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
            )
          }
        },
        title = {
          Text(
            text = stringResource(
              if (uiState.isNewGroup) R.string.new_group_title else R.string.edit_group_title
            ),
            style = MaterialTheme.typography.titleLarge,
          )
        },
        actions = {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(end = 4.dp),
          ) {
            Text(
              text = formatDurationSeconds(uiState.totalDurationSeconds),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              style = mono.monoSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          FilledTonalIconButton(
            onClick = onSaveGroup,
            enabled = uiState.canSave,
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          ) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = stringResource(R.string.action_save),
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 0.dp,
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onAddExercise,
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(
              text = stringResource(R.string.add_exercise_cta),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          FilledTonalButton(
            onClick = onAddTimeBlock,
            modifier = Modifier
              .weight(1f)
              .height(48.dp),
            shape = CircleShape,
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(6.dp))
            Text(
              text = stringResource(R.string.add_time_block_cta),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
          value = uiState.name,
          onValueChange = onNameChange,
          label = { Text(stringResource(R.string.group_name_label)) },
          placeholder = { Text(stringResource(R.string.group_name_placeholder)) },
          singleLine = true,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.large,
          colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
          ),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column {
                Text(
                  text = stringResource(R.string.rounds_title),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = stringResource(R.string.rounds_subtitle),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                FilledTonalIconButton(
                  onClick = { onAdjustRounds(-1) },
                  modifier = Modifier.size(44.dp),
                  colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  ),
                ) {
                  Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.rounds_title))
                }
                Text(
                  text = uiState.rounds.toString(),
                  modifier = Modifier.widthIn(min = 32.dp),
                  textAlign = TextAlign.Center,
                  style = mono.monoLarge,
                )
                FilledTonalIconButton(
                  onClick = { onAdjustRounds(1) },
                  modifier = Modifier.size(44.dp),
                  colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                  ),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.rounds_title))
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.pin_to_quick_access),
                style = MaterialTheme.typography.bodyMedium,
              )
              Switch(
                checked = uiState.pinnedToQuickAccess,
                onCheckedChange = onPinnedChange,
              )
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.sequence_header, uiState.items.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = stringResource(R.string.sequence_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.outline,
          )
        }
      }

      if (uiState.items.isEmpty()) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
          ) {
            Text(
              text = stringResource(R.string.sequence_empty_hint),
              modifier = Modifier.padding(20.dp),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
          }
        }
      } else {
        itemsIndexed(uiState.items, key = { _, item -> item.id }) { index, item ->
          SequenceItemCard(
            item = item,
            canMoveUp = index > 0,
            canMoveDown = index < uiState.items.lastIndex,
            onClick = { onEditItem(item) },
            onMoveUp = { onMoveUp(index) },
            onMoveDown = { onMoveDown(index) },
            onRemove = { onRemoveItem(item.id) },
          )
        }
      }

      item { Spacer(Modifier.height(16.dp)) }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SequenceItemCard(
  item: RoutineItem,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onClick: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onRemove: () -> Unit,
) {
  val phaseColors = IntervalTimerThemeTokens.phaseColors
  val mono = IntervalTimerThemeTokens.monoTypography

  when (item) {
    is TimeBlock -> {
      Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = phaseColors.timeBlockContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Rounded.Timer,
              contentDescription = null,
              tint = phaseColors.timeBlock,
              modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = item.name,
                style = MaterialTheme.typography.titleMedium,
                color = phaseColors.onTimeBlockContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = formatDurationSeconds(item.durationSeconds),
                style = mono.monoSmall,
                color = phaseColors.timeBlock,
              )
            }
          }
          SequenceActionsRow(
            itemName = item.name,
            tint = phaseColors.onTimeBlockContainer,
            canMoveUp = canMoveUp,
            canMoveDown = canMoveDown,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
            onRemove = onRemove,
          )
        }
      }
    }

    is ExerciseTimer -> {
      Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
          containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Top,
        ) {
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = item.name,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ItemMetaPill(
                text = stringResource(R.string.chip_sets_count, item.sets),
                container = MaterialTheme.colorScheme.surfaceContainerHigh,
                content = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              ItemMetaPill(
                text = stringResource(R.string.chip_work_duration, formatDurationSeconds(item.workSeconds)),
                container = phaseColors.workContainer,
                content = phaseColors.onWorkContainer,
              )
              ItemMetaPill(
                text = stringResource(R.string.chip_rest_duration, formatDurationSeconds(item.restSeconds)),
                container = phaseColors.restContainer,
                content = phaseColors.onRestContainer,
              )
              if (item.prepSeconds > 0) {
                ItemMetaPill(
                  text = stringResource(R.string.chip_prep_duration, formatDurationSeconds(item.prepSeconds)),
                  container = phaseColors.preparationContainer,
                  content = phaseColors.onPreparationContainer,
                )
              }
              if (item.coolDownSeconds > 0) {
                ItemMetaPill(
                  text = stringResource(R.string.chip_cooldown_duration, formatDurationSeconds(item.coolDownSeconds)),
                  container = phaseColors.coolDownContainer,
                  content = phaseColors.onCoolDownContainer,
                )
              }
            }
          }
          SequenceActionsRow(
            itemName = item.name,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            canMoveUp = canMoveUp,
            canMoveDown = canMoveDown,
            onMoveUp = onMoveUp,
            onMoveDown = onMoveDown,
            onRemove = onRemove,
          )
        }
      }
    }
  }
}

@Composable
private fun SequenceActionsRow(
  itemName: String,
  tint: Color,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onRemove: () -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(36.dp)) {
      Icon(
        imageVector = Icons.Rounded.ArrowUpward,
        contentDescription = stringResource(R.string.move_up_cd),
        tint = if (canMoveUp) tint else tint.copy(alpha = 0.25f),
        modifier = Modifier.size(18.dp),
      )
    }
    IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(36.dp)) {
      Icon(
        imageVector = Icons.Rounded.ArrowDownward,
        contentDescription = stringResource(R.string.move_down_cd),
        tint = if (canMoveDown) tint else tint.copy(alpha = 0.25f),
        modifier = Modifier.size(18.dp),
      )
    }
    IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
      Icon(
        imageVector = Icons.Rounded.Delete,
        contentDescription = stringResource(R.string.remove_item_cd, itemName),
        tint = tint,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun ItemMetaPill(
  text: String,
  container: Color,
  content: Color,
) {
  Surface(
    shape = CircleShape,
    color = container,
  ) {
    Text(
      text = text,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      style = MaterialTheme.typography.labelSmall,
      color = content,
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun EditGroupContentPreview() {
  IntervalTimerTheme {
    EditGroupContent(
      uiState = EditGroupUiState(
        groupId = "g-1",
        isNewGroup = false,
        name = "Full Body B",
        rounds = 1,
        items = listOf(
          TimeBlock(id = "b-1", name = "General Warm-up", durationSeconds = 180),
          ExerciseTimer(id = "e-1", name = "Romanian Deadlift", sets = 3, workSeconds = 60, restSeconds = 60),
        ),
      ),
      onBack = {},
      onSaveGroup = {},
      onNameChange = {},
      onAdjustRounds = {},
      onPinnedChange = {},
      onMoveUp = {},
      onMoveDown = {},
      onRemoveItem = {},
      onEditItem = {},
      onAddExercise = {},
      onAddTimeBlock = {},
    )
  }
}
