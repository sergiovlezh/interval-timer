package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Material Design crossed-out push pin matching Web's `UnpinIcon`. */
val UnpinIconVector: ImageVector by lazy {
  ImageVector.Builder(
    name = "Unpin",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).addPath(
    pathData = PathParser()
      .parsePathString(
        "m2.27 2.27-1.41 1.41L8.18 11C7.07 11.49 6.22 12.63 6 14h4.97v7l1 1 1-1v-7h1.18l5.17 5.17 1.41-1.41L2.27 2.27zM16 9V4h1c.55 0 1-.45 1-1s-.45-1-1-1H7c-.45 0-.82.3-.95.71L16 12.66V12c1.66 0 3 1.34 3 3h-1.66L16 13.66V9z",
      )
      .toNodes(),
    fill = SolidColor(Color.Black),
  ).build()
}

/**
 * Circular pin/unpin toggle button showing a distinct crossed-out unpin icon and active border
 * when [pinned] is true.
 */
@Composable
fun PinToggleIconButton(
  pinned: Boolean,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  buttonSize: Dp = 40.dp,
  iconSize: Dp = 20.dp,
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = if (pinned) {
      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
      Color.Transparent
    },
    border = if (pinned) {
      BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
    } else {
      null
    },
    modifier = modifier
      .size(buttonSize)
      .semantics {
        role = Role.Button
        selected = pinned
      },
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = if (pinned) UnpinIconVector else Icons.Rounded.PushPin,
        contentDescription = contentDescription,
        tint = if (pinned) {
          MaterialTheme.colorScheme.primary
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = Modifier.size(iconSize),
      )
    }
  }
}
