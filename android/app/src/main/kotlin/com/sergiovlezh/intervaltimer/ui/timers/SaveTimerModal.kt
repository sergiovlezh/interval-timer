package com.sergiovlezh.intervaltimer.ui.timers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme

/** Centered modal dialog matching docs/stitch/screens/save-timer-modal/SaveTimerModal.html. */
@Composable
fun SaveTimerModal(
  initialName: String,
  initialPinned: Boolean,
  sets: Int,
  workSeconds: Int,
  restSeconds: Int,
  onDismiss: () -> Unit,
  onSave: (name: String, pinToQuickAccess: Boolean) -> Unit,
) {
  var name by remember(initialName) { mutableStateOf(initialName) }
  var pinToQuickAccess by remember(initialPinned) { mutableStateOf(initialPinned) }
  val canSave = name.trim().isNotEmpty()

  Dialog(onDismissRequest = onDismiss) {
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
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = stringResource(R.string.save_timer_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(
              R.string.save_timer_summary,
              sets,
              formatDurationSeconds(workSeconds),
              formatDurationSeconds(restSeconds),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(stringResource(R.string.timer_name_label)) },
          placeholder = { Text(stringResource(R.string.timer_name_placeholder)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.small,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = stringResource(R.string.pin_to_quick_access),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Switch(
            checked = pinToQuickAccess,
            onCheckedChange = { pinToQuickAccess = it },
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_cancel))
          }
          Button(
            onClick = { onSave(name, pinToQuickAccess) },
            enabled = canSave,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          ) {
            Text(stringResource(R.string.action_save))
          }
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun SaveTimerModalPreview() {
  IntervalTimerTheme {
    SaveTimerModal(
      initialName = "Kettlebell Swings",
      initialPinned = true,
      sets = 3,
      workSeconds = 60,
      restSeconds = 60,
      onDismiss = {},
      onSave = { _, _ -> },
    )
  }
}
