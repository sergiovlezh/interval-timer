package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens
import java.util.Locale

/** Fast numeric keypad dialog for entering MM:SS durations without typing colons. */
@Composable
fun DurationKeypadDialog(
  title: String,
  initialSeconds: Int,
  minSeconds: Int = 0,
  onDismiss: () -> Unit,
  onConfirm: (Int) -> Unit,
) {
  val initialDigits = remember(initialSeconds) {
    val clamped = initialSeconds.coerceIn(0, 5999)
    val mins = clamped / 60
    val secs = clamped % 60
    "%02d%02d".format(Locale.US, mins, secs).trimStart('0')
  }
  var rawDigits by remember { mutableStateOf(initialDigits) }

  val padded = rawDigits.padStart(4, '0')
  val mins = padded.substring(0, 2).toInt()
  val secs = padded.substring(2, 4).toInt()
  val totalSeconds = (mins * 60) + secs
  val isValid = totalSeconds >= minSeconds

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
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = stringResource(R.string.duration_keypad_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
          Text(
            text = "%02d:%02d".format(Locale.US, mins, secs),
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 14.dp),
            textAlign = TextAlign.Center,
            style = IntervalTimerThemeTokens.monoTypography.displayMedium,
            color = if (isValid) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.error
            },
          )
        }

        val rows = listOf(
          listOf("1", "2", "3"),
          listOf("4", "5", "6"),
          listOf("7", "8", "9"),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          rows.forEach { row ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              row.forEach { digit ->
                KeypadDigitButton(
                  label = digit,
                  modifier = Modifier.weight(1f),
                  onClick = {
                    if (rawDigits.length < 4) {
                      rawDigits = (rawDigits + digit).trimStart('0')
                    }
                  },
                )
              }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalButton(
              onClick = { rawDigits = "" },
              modifier = Modifier
                .weight(1f)
                .height(52.dp),
              shape = CircleShape,
            ) {
              Text(
                text = "C",
                style = MaterialTheme.typography.titleMedium,
              )
            }
            KeypadDigitButton(
              label = "0",
              modifier = Modifier.weight(1f),
              onClick = {
                if (rawDigits.isNotEmpty() && rawDigits.length < 4) {
                  rawDigits += "0"
                }
              },
            )
            FilledTonalButton(
              onClick = {
                if (rawDigits.isNotEmpty()) {
                  rawDigits = rawDigits.dropLast(1)
                }
              },
              modifier = Modifier
                .weight(1f)
                .height(52.dp),
              shape = CircleShape,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                contentDescription = stringResource(R.string.duration_keypad_backspace_cd),
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_cancel))
          }
          Button(
            onClick = { onConfirm(totalSeconds) },
            enabled = isValid,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          ) {
            Text(stringResource(R.string.action_ok))
          }
        }
      }
    }
  }
}

@Composable
private fun KeypadDigitButton(
  label: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  FilledTonalButton(
    onClick = onClick,
    modifier = modifier.height(52.dp),
    shape = CircleShape,
  ) {
    Text(
      text = label,
      style = IntervalTimerThemeTokens.monoTypography.monoLarge,
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun DurationKeypadDialogPreview() {
  IntervalTimerTheme {
    DurationKeypadDialog(
      title = "Time per Set",
      initialSeconds = 60,
      minSeconds = 1,
      onDismiss = {},
      onConfirm = {},
    )
  }
}
