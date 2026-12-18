package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.MAX_DURATION_SECONDS
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.model.BaseTheme
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val TIME_UNIT_COUNT = 60
internal const val WHEEL_VIRTUAL_COUNT = 600_000
internal const val WHEEL_MIDDLE_BASE = 300_000

private val WHEEL_ITEM_HEIGHT = 56.dp
private val WHEEL_VIEWPORT_HEIGHT = WHEEL_ITEM_HEIGHT * 3
private val WHEEL_COLUMN_WIDTH = 96.dp
private val COLON_HORIZONTAL_PADDING = 10.dp

internal fun splitDurationSeconds(totalSeconds: Int): Pair<Int, Int> {
  val clamped = totalSeconds.coerceIn(0, MAX_DURATION_SECONDS)
  return (clamped / TIME_UNIT_COUNT) to (clamped % TIME_UNIT_COUNT)
}

internal fun combineDurationSeconds(minutes: Int, seconds: Int): Int {
  val m = minutes.coerceIn(0, TIME_UNIT_COUNT - 1)
  val s = seconds.coerceIn(0, TIME_UNIT_COUNT - 1)
  return (m * TIME_UNIT_COUNT) + s
}

internal fun wrapTimeUnit(index: Int): Int =
  ((index % TIME_UNIT_COUNT) + TIME_UNIT_COUNT) % TIME_UNIT_COUNT

internal fun wheelFirstVisibleIndexForValue(value: Int): Int =
  WHEEL_MIDDLE_BASE + value.coerceIn(0, TIME_UNIT_COUNT - 1) - 1

internal fun sanitizeTimeFieldDigits(raw: String, max: Int = TIME_UNIT_COUNT - 1): String {
  val digits = raw.filter(Char::isDigit).take(2)
  if (digits.length < 2) return digits
  val numeric = digits.toIntOrNull() ?: return digits
  return if (numeric > max) max.toString() else digits
}

private enum class PickerField {
  MINUTES,
  SECONDS,
}

/**
 * Samsung Clock-style circular MM:SS wheel picker dialog.
 *
 * Dragging/flinging scrolls infinitely across 00–59 with magnetic snapping and subtle haptics.
 * Tapping an adjacent number steps by ±1, and tapping the centered value switches to direct
 * numeric keyboard input.
 */
@Composable
fun DurationPickerDialog(
  title: String,
  initialSeconds: Int,
  minSeconds: Int = 0,
  onDismiss: () -> Unit,
  onConfirm: (Int) -> Unit,
) {
  val (initialMinutes, initialSecondsPart) = remember(initialSeconds) {
    splitDurationSeconds(initialSeconds)
  }

  var minutes by remember(initialSeconds) { mutableIntStateOf(initialMinutes) }
  var seconds by remember(initialSeconds) { mutableIntStateOf(initialSecondsPart) }
  var isKeyboardMode by remember { mutableStateOf(false) }
  var focusedField by remember { mutableStateOf(PickerField.MINUTES) }

  val minutesListState = rememberLazyListState(
    initialFirstVisibleItemIndex = wheelFirstVisibleIndexForValue(initialMinutes),
  )
  val secondsListState = rememberLazyListState(
    initialFirstVisibleItemIndex = wheelFirstVisibleIndexForValue(initialSecondsPart),
  )

  var minutesField by remember {
    mutableStateOf(
      TextFieldValue(
        text = "%02d".format(Locale.US, initialMinutes),
        selection = TextRange(0, 2),
      ),
    )
  }
  var secondsField by remember {
    mutableStateOf(
      TextFieldValue(
        text = "%02d".format(Locale.US, initialSecondsPart),
        selection = TextRange(0, 2),
      ),
    )
  }

  val minutesFocusRequester = remember { FocusRequester() }
  val secondsFocusRequester = remember { FocusRequester() }
  val keyboardController = LocalSoftwareKeyboardController.current
  val coroutineScope = rememberCoroutineScope()

  val totalSeconds = combineDurationSeconds(minutes, seconds)
  val isValid = totalSeconds >= minSeconds
  val activeColor = if (isValid) {
    MaterialTheme.colorScheme.primary
  } else {
    MaterialTheme.colorScheme.error
  }

  fun enterKeyboardMode(targetField: PickerField) {
    val formattedMinutes = "%02d".format(Locale.US, minutes)
    val formattedSeconds = "%02d".format(Locale.US, seconds)
    minutesField = TextFieldValue(
      text = formattedMinutes,
      selection = if (targetField == PickerField.MINUTES) {
        TextRange(0, formattedMinutes.length)
      } else {
        TextRange(formattedMinutes.length)
      },
    )
    secondsField = TextFieldValue(
      text = formattedSeconds,
      selection = if (targetField == PickerField.SECONDS) {
        TextRange(0, formattedSeconds.length)
      } else {
        TextRange(formattedSeconds.length)
      },
    )
    focusedField = targetField
    isKeyboardMode = true
  }

  fun exitKeyboardMode() {
    if (!isKeyboardMode) return
    keyboardController?.hide()
    isKeyboardMode = false
    coroutineScope.launch {
      minutesListState.scrollToItem(wheelFirstVisibleIndexForValue(minutes))
      secondsListState.scrollToItem(wheelFirstVisibleIndexForValue(seconds))
    }
  }

  LaunchedEffect(isKeyboardMode, focusedField) {
    if (!isKeyboardMode) return@LaunchedEffect
    val requester = when (focusedField) {
      PickerField.MINUTES -> minutesFocusRequester
      PickerField.SECONDS -> secondsFocusRequester
    }
    requester.requestFocus()
    keyboardController?.show()
    // Ensure full selection survives initial pointer/focus settlement on field switches.
    delay(16)
    when (focusedField) {
      PickerField.MINUTES -> {
        minutesField = minutesField.copy(selection = TextRange(0, minutesField.text.length))
      }
      PickerField.SECONDS -> {
        secondsField = secondsField.copy(selection = TextRange(0, secondsField.text.length))
      }
    }
  }

  Dialog(onDismissRequest = {
    keyboardController?.hide()
    onDismiss()
  }) {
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
            text = stringResource(R.string.duration_picker_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.duration_picker_minutes),
              modifier = Modifier.width(WHEEL_COLUMN_WIDTH),
              textAlign = TextAlign.Center,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(COLON_HORIZONTAL_PADDING * 2 + 18.dp))
            Text(
              text = stringResource(R.string.duration_picker_seconds),
              modifier = Modifier.width(WHEEL_COLUMN_WIDTH),
              textAlign = TextAlign.Center,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(WHEEL_VIEWPORT_HEIGHT)
              .let { baseModifier ->
                if (isKeyboardMode) {
                  baseModifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                  ) {
                    exitKeyboardMode()
                  }
                } else {
                  baseModifier
                }
              },
            contentAlignment = Alignment.Center,
          ) {
            if (!isKeyboardMode) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(WHEEL_ITEM_HEIGHT)
                  .clip(MaterialTheme.shapes.medium)
                  .background(MaterialTheme.colorScheme.surfaceContainerLow),
              )

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
              ) {
                CircularNumberWheel(
                  listState = minutesListState,
                  activeColor = activeColor,
                  syncEnabled = !isKeyboardMode,
                  onValueChanged = { minutes = it },
                  onCenterClick = { enterKeyboardMode(PickerField.MINUTES) },
                )
                Text(
                  text = ":",
                  modifier = Modifier.padding(horizontal = COLON_HORIZONTAL_PADDING),
                  style = IntervalTimerThemeTokens.monoTypography.displayMedium,
                  color = activeColor,
                )
                CircularNumberWheel(
                  listState = secondsListState,
                  activeColor = activeColor,
                  syncEnabled = !isKeyboardMode,
                  onValueChanged = { seconds = it },
                  onCenterClick = { enterKeyboardMode(PickerField.SECONDS) },
                )
              }
            } else {
              InlineDurationKeyboardEditor(
                minutesField = minutesField,
                secondsField = secondsField,
                activeColor = activeColor,
                minutesFocusRequester = minutesFocusRequester,
                secondsFocusRequester = secondsFocusRequester,
                onMinutesFocusGain = { focusedField = PickerField.MINUTES },
                onSecondsFocusGain = { focusedField = PickerField.SECONDS },
                onMinutesValueChange = { incoming ->
                  val previousText = minutesField.text
                  val sanitized = sanitizeTimeFieldDigits(incoming.text)
                  val updatedSelection = if (sanitized != incoming.text) {
                    TextRange(sanitized.length)
                  } else {
                    incoming.selection
                  }
                  minutesField = TextFieldValue(text = sanitized, selection = updatedSelection)
                  minutes = sanitized.toIntOrNull() ?: 0
                  if (previousText.length < 2 && sanitized.length == 2) {
                    focusedField = PickerField.SECONDS
                  }
                },
                onSecondsValueChange = { incoming ->
                  val sanitized = sanitizeTimeFieldDigits(incoming.text)
                  val updatedSelection = if (sanitized != incoming.text) {
                    TextRange(sanitized.length)
                  } else {
                    incoming.selection
                  }
                  secondsField = TextFieldValue(text = sanitized, selection = updatedSelection)
                  seconds = sanitized.toIntOrNull() ?: 0
                },
                onMinutesNext = { focusedField = PickerField.SECONDS },
                onSecondsDone = { exitKeyboardMode() },
              )
            }
          }
        }

        if (!isValid) {
          Text(
            text = stringResource(
              R.string.duration_picker_min_error,
              formatDurationSeconds(minSeconds),
            ),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.error,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = {
            keyboardController?.hide()
            onDismiss()
          }) {
            Text(stringResource(R.string.action_cancel))
          }
          Button(
            onClick = {
              keyboardController?.hide()
              onConfirm(totalSeconds)
            },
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
private fun CircularNumberWheel(
  listState: LazyListState,
  activeColor: Color,
  syncEnabled: Boolean,
  onValueChanged: (Int) -> Unit,
  onCenterClick: () -> Unit,
) {
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val snapFlingBehavior = rememberSnapFlingBehavior(
    lazyListState = listState,
    snapPosition = SnapPosition.Start,
  )

  val centeredIndex by remember {
    derivedStateOf {
      val layoutInfo = listState.layoutInfo
      val visibleItems = layoutInfo.visibleItemsInfo
      if (visibleItems.isEmpty()) {
        listState.firstVisibleItemIndex + 1
      } else {
        val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
        visibleItems.minByOrNull { item ->
          abs((item.offset + item.size / 2f) - viewportCenter)
        }?.index ?: (listState.firstVisibleItemIndex + 1)
      }
    }
  }

  LaunchedEffect(centeredIndex, syncEnabled) {
    if (!syncEnabled) return@LaunchedEffect
    onValueChanged(wrapTimeUnit(centeredIndex))
    if (listState.isScrollInProgress) {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  val monoDisplayMedium = IntervalTimerThemeTokens.monoTypography.displayMedium
  val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant

  LazyColumn(
    state = listState,
    flingBehavior = snapFlingBehavior,
    modifier = Modifier
      .width(WHEEL_COLUMN_WIDTH)
      .height(WHEEL_VIEWPORT_HEIGHT),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    items(
      count = WHEEL_VIRTUAL_COUNT,
      key = { it },
    ) { index ->
      val value = wrapTimeUnit(index)
      val isCentered = index == centeredIndex

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(WHEEL_ITEM_HEIGHT)
          .graphicsLayer {
            val layoutInfo = listState.layoutInfo
            val viewportCenter =
              (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2f
            val itemInfo = layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
            val distanceFraction = if (itemInfo != null && itemInfo.size > 0) {
              val itemCenter = itemInfo.offset + itemInfo.size / 2f
              (abs(itemCenter - viewportCenter) / itemInfo.size.toFloat()).coerceIn(0f, 1f)
            } else {
              1f
            }
            val scale = 1f - (0.28f * distanceFraction)
            scaleX = scale
            scaleY = scale
            alpha = 1f - (0.65f * distanceFraction)
          }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) {
            if (isCentered && !listState.isScrollInProgress) {
              onCenterClick()
            } else {
              coroutineScope.launch {
                val targetFirstVisible = (index - 1).coerceIn(0, WHEEL_VIRTUAL_COUNT - 3)
                listState.animateScrollToItem(targetFirstVisible)
              }
            }
          },
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = "%02d".format(Locale.US, value),
          style = monoDisplayMedium,
          color = if (isCentered) activeColor else inactiveColor,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun InlineDurationKeyboardEditor(
  minutesField: TextFieldValue,
  secondsField: TextFieldValue,
  activeColor: Color,
  minutesFocusRequester: FocusRequester,
  secondsFocusRequester: FocusRequester,
  onMinutesFocusGain: () -> Unit,
  onSecondsFocusGain: () -> Unit,
  onMinutesValueChange: (TextFieldValue) -> Unit,
  onSecondsValueChange: (TextFieldValue) -> Unit,
  onMinutesNext: () -> Unit,
  onSecondsDone: () -> Unit,
) {
  val selectionColors = TextSelectionColors(
    handleColor = MaterialTheme.colorScheme.primary,
    backgroundColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
  )

  CompositionLocalProvider(LocalTextSelectionColors provides selectionColors) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      InlineTimeDigitField(
        value = minutesField,
        onValueChange = onMinutesValueChange,
        activeColor = activeColor,
        focusRequester = minutesFocusRequester,
        onFocusGain = onMinutesFocusGain,
        imeAction = ImeAction.Next,
        onImeAction = onMinutesNext,
      )
      Text(
        text = ":",
        modifier = Modifier.padding(horizontal = COLON_HORIZONTAL_PADDING),
        style = IntervalTimerThemeTokens.monoTypography.displayMedium,
        color = activeColor,
      )
      InlineTimeDigitField(
        value = secondsField,
        onValueChange = onSecondsValueChange,
        activeColor = activeColor,
        focusRequester = secondsFocusRequester,
        onFocusGain = onSecondsFocusGain,
        imeAction = ImeAction.Done,
        onImeAction = onSecondsDone,
      )
    }
  }
}

@Composable
private fun InlineTimeDigitField(
  value: TextFieldValue,
  onValueChange: (TextFieldValue) -> Unit,
  activeColor: Color,
  focusRequester: FocusRequester,
  onFocusGain: () -> Unit,
  imeAction: ImeAction,
  onImeAction: () -> Unit,
) {
  var isFocused by remember { mutableStateOf(false) }

  Surface(
    modifier = Modifier
      .width(WHEEL_COLUMN_WIDTH)
      .height(WHEEL_ITEM_HEIGHT),
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = if (isFocused) {
      BorderStroke(1.5.dp, activeColor)
    } else {
      BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    },
  ) {
    Box(
      modifier = Modifier.fillMaxSize(),
      contentAlignment = Alignment.Center,
    ) {
      BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = IntervalTimerThemeTokens.monoTypography.displayMedium.copy(
          color = activeColor,
          textAlign = TextAlign.Center,
        ),
        cursorBrush = SolidColor(activeColor),
        keyboardOptions = KeyboardOptions(
          keyboardType = KeyboardType.Number,
          imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
          onNext = { onImeAction() },
          onDone = { onImeAction() },
        ),
        modifier = Modifier
          .fillMaxWidth()
          .focusRequester(focusRequester)
          .onFocusChanged { state ->
            val gained = !isFocused && state.isFocused
            isFocused = state.isFocused
            if (gained) {
              onFocusGain()
            }
          },
      )
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun DurationPickerDialogDarkPreview() {
  IntervalTimerTheme(baseTheme = BaseTheme.OLED_BLACK) {
    DurationPickerDialog(
      title = "Time per Set",
      initialSeconds = 85,
      minSeconds = 1,
      onDismiss = {},
      onConfirm = {},
    )
  }
}

@Preview(showBackground = true)
@Composable
private fun DurationPickerDialogLightPreview() {
  IntervalTimerTheme(baseTheme = BaseTheme.LIGHT) {
    DurationPickerDialog(
      title = "Rest",
      initialSeconds = 60,
      minSeconds = 0,
      onDismiss = {},
      onConfirm = {},
    )
  }
}
