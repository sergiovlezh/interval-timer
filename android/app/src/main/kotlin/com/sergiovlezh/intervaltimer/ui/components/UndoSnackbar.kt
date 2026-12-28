package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sergiovlezh.intervaltimer.R

/**
 * Swipe-dismissible Undo Snackbar with an explicit × dismiss button,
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
    val dismissState = rememberSwipeToDismissBoxState()
    LaunchedEffect(dismissState.currentValue) {
      if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
        data.dismiss()
      }
    }
    SwipeToDismissBox(
      state = dismissState,
      backgroundContent = {},
      content = {
        Snackbar(
          shape = RoundedCornerShape(16.dp),
          containerColor = MaterialTheme.colorScheme.inverseSurface,
          contentColor = MaterialTheme.colorScheme.inverseOnSurface,
          action = data.visuals.actionLabel?.let { label ->
            {
              TextButton(onClick = { data.performAction() }) {
                Text(
                  text = label,
                  color = MaterialTheme.colorScheme.inversePrimary,
                )
              }
            }
          },
          dismissAction = {
            IconButton(
              onClick = { data.dismiss() },
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_dismiss),
                tint = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.size(18.dp),
              )
            }
          },
        ) {
          Text(
            text = data.visuals.message,
            style = MaterialTheme.typography.bodyMedium,
          )
        }
      },
    )
  }
}
