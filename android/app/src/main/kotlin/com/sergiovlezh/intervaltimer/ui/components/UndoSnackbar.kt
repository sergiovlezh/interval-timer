package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val nextSnackbarId = AtomicLong(0L)

/** Custom snackbar visuals carrying optional error styling and unique id for replacement animations. */
data class AppSnackbarVisuals(
  override val message: String,
  override val actionLabel: String? = null,
  override val withDismissAction: Boolean = false,
  override val duration: SnackbarDuration = SnackbarDuration.Short,
  val isError: Boolean = false,
  val id: Long = nextSnackbarId.incrementAndGet(),
) : SnackbarVisuals

/**
 * Coordinates snackbars so any new snackbar immediately dismisses and replaces
 * the currently visible or pending snackbar instead of queuing behind its timeout.
 */
@Stable
class ReplacingSnackbarController(
  val hostState: SnackbarHostState,
  private val scope: CoroutineScope,
) {
  private var activeJob: Job? = null

  fun show(
    message: String,
    actionLabel: String? = null,
    duration: SnackbarDuration = SnackbarDuration.Short,
    isError: Boolean = false,
    onAction: (suspend () -> Unit)? = null,
  ) {
    activeJob?.cancel()
    hostState.currentSnackbarData?.dismiss()
    val visuals = AppSnackbarVisuals(
      message = message,
      actionLabel = actionLabel,
      duration = duration,
      isError = isError,
    )
    activeJob = scope.launch {
      val result = hostState.showSnackbar(visuals)
      if (result == SnackbarResult.ActionPerformed && onAction != null) {
        withContext(NonCancellable) {
          onAction()
        }
      }
    }
  }

  fun showError(
    message: String,
    duration: SnackbarDuration = SnackbarDuration.Long,
  ) = show(
    message = message,
    duration = duration,
    isError = true,
  )
}

@Composable
fun rememberReplacingSnackbarController(): ReplacingSnackbarController {
  val hostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  return remember(hostState, scope) { ReplacingSnackbarController(hostState, scope) }
}

/** Displays an error-styled snackbar with error container colors and alert icon. */
suspend fun SnackbarHostState.showErrorSnackbar(
  message: String,
  duration: SnackbarDuration = SnackbarDuration.Long,
): SnackbarResult {
  currentSnackbarData?.dismiss()
  return showSnackbar(
    AppSnackbarVisuals(
      message = message,
      duration = duration,
      isError = true,
    ),
  )
}

/**
 * Swipe-to-dismiss Undo Snackbar (no close × button on Android),
 * replacing blocking confirmation modals on delete.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UndoSnackbarHost(
  hostState: SnackbarHostState,
  modifier: Modifier = Modifier,
) {
  SnackbarHost(
    hostState = hostState,
    modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
  ) { data: SnackbarData ->
    val isError = (data.visuals as? AppSnackbarVisuals)?.isError == true
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
      if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
        data.dismiss()
      }
    }
    val containerColor = if (isError) {
      MaterialTheme.colorScheme.errorContainer
    } else {
      MaterialTheme.colorScheme.inverseSurface
    }
    val contentColor = if (isError) {
      MaterialTheme.colorScheme.onErrorContainer
    } else {
      MaterialTheme.colorScheme.inverseOnSurface
    }
    SwipeToDismissBox(
      state = dismissState,
      backgroundContent = {},
      content = {
        Snackbar(
          shape = RoundedCornerShape(16.dp),
          containerColor = containerColor,
          contentColor = contentColor,
          action = data.visuals.actionLabel?.let { label ->
            {
              TextButton(onClick = { data.performAction() }) {
                Text(
                  text = label,
                  color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.inversePrimary,
                )
              }
            }
          },
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (isError) {
              Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
              )
            }
            Text(
              text = data.visuals.message,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
      },
    )
  }
}
