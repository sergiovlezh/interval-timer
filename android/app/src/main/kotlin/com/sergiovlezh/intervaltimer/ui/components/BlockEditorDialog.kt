package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.MAX_DURATION_SECONDS
import com.sergiovlezh.intervaltimer.domain.engine.resolveBlockType
import com.sergiovlezh.intervaltimer.domain.engine.supportsRepsBlockType
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_BLOCK_ICON
import com.sergiovlezh.intervaltimer.domain.model.ESTIMATED_SECONDS_PER_REP
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2

/** Modal dialog for adding/editing child blocks inside a group or zone blocks in a routine. */
@Composable
fun BlockEditorDialog(
  initialBlock: TimeBlockV2,
  isNew: Boolean,
  requireName: Boolean,
  onDismiss: () -> Unit,
  onSave: (TimeBlockV2) -> Unit,
) {
  val initialResolvedName = if (initialBlock.name.isBlank() && initialBlock.defaultNameKey != null) {
    resolveDefaultNameKey(initialBlock.defaultNameKey)
  } else {
    initialBlock.name
  }
  var name by remember(initialBlock.id) { mutableStateOf(initialResolvedName) }
  var typeId by remember(initialBlock.id) { mutableStateOf(initialBlock.typeId) }
  var durationSeconds by remember(initialBlock.id) {
    mutableIntStateOf(initialBlock.durationSeconds.coerceIn(1, MAX_DURATION_SECONDS))
  }
  var icon by remember(initialBlock.id) {
    mutableStateOf(BlockIconSelection(initialBlock.iconName, initialBlock.iconEmoji))
  }
  var targetReps by remember(initialBlock.id) { mutableStateOf(initialBlock.targetReps) }
  var manualAdvance by remember(initialBlock.id) {
    mutableStateOf(initialBlock.manualAdvance == true && (initialBlock.targetReps ?: 0) >= 1)
  }
  var showPicker by remember { mutableStateOf(false) }

  val repsAllowed = supportsRepsBlockType(typeId)
  val isManual = repsAllowed && manualAdvance
  val missingReps = isManual && (targetReps == null || targetReps!! < 1)
  val canSave = (!requireName || name.trim().isNotEmpty()) && !missingReps
  val accentColor = resolveBlockType(typeId).colorKey.visualTokens().accent

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainerLow,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Text(
          text = stringResource(
            if (isNew) R.string.add_time_block_title else R.string.edit_time_block_title,
          ),
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = {
            Text(
              stringResource(
                if (requireName) R.string.block_name_label else R.string.block_name_optional_label,
              ),
            )
          },
          placeholder = {
            Text(
              stringResource(
                if (requireName) R.string.block_name_placeholder else R.string.block_name_optional_placeholder,
              ),
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        BlockTypeSelector(selectedTypeId = typeId, onSelect = { typeId = it })

        BlockIconPicker(
          value = icon,
          defaultIconName = if (requireName) DEFAULT_BLOCK_ICON else "none",
          onChange = { icon = it },
        )

        if (repsAllowed) {
          RepsConfigSection(
            targetReps = targetReps,
            manualAdvance = manualAdvance,
            onChangeReps = { targetReps = it },
            onChangeManual = { manualAdvance = it },
          )
        }

        DurationCard(
          accentColor = accentColor,
          seconds = durationSeconds,
          disabled = isManual,
          estimatedSeconds = if (isManual && targetReps != null) {
            targetReps!! * ESTIMATED_SECONDS_PER_REP
          } else {
            null
          },
          onDecrease = { durationSeconds = (durationSeconds - 5).coerceAtLeast(1) },
          onIncrease = { durationSeconds = (durationSeconds + 5).coerceAtMost(MAX_DURATION_SECONDS) },
          onPick = { showPicker = true },
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_cancel))
          }
          Button(
            enabled = canSave,
            onClick = {
              onSave(
                TimeBlockV2(
                  id = initialBlock.id,
                  name = name.trim(),
                  defaultNameKey = null,
                  typeId = typeId,
                  durationSeconds = durationSeconds.coerceAtLeast(1),
                  iconName = icon.iconName,
                  iconEmoji = icon.iconEmoji?.takeIf { it.isNotBlank() },
                  targetReps = if (repsAllowed) targetReps?.takeIf { it >= 1 } else null,
                  manualAdvance = if (isManual && (targetReps ?: 0) >= 1) true else null,
                ),
              )
            },
          ) {
            Text(stringResource(R.string.action_save))
          }
        }
      }
    }
  }

  if (showPicker) {
    DurationPickerDialog(
      title = stringResource(R.string.duration_label),
      initialSeconds = durationSeconds,
      minSeconds = 1,
      onDismiss = { showPicker = false },
      onConfirm = { sec ->
        durationSeconds = sec.coerceIn(1, MAX_DURATION_SECONDS)
        showPicker = false
      },
    )
  }
}
