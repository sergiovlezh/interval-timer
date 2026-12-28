package com.sergiovlezh.intervaltimer.ui.groups

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size

data class TimeBlockIconOption(
  val key: String,
  val icon: ImageVector,
)

val timeBlockIconOptions = listOf(
  TimeBlockIconOption("timer", Icons.Rounded.Timer),
  TimeBlockIconOption("water_drop", Icons.Rounded.WaterDrop),
  TimeBlockIconOption("self_improvement", Icons.Rounded.SelfImprovement),
  TimeBlockIconOption("fitness_center", Icons.Rounded.FitnessCenter),
  TimeBlockIconOption("bolt", Icons.Rounded.Bolt),
  TimeBlockIconOption("pause_circle", Icons.Rounded.PauseCircle),
  TimeBlockIconOption("layers", Icons.Rounded.Layers),
)

fun timeBlockIconFor(key: String): ImageVector =
  timeBlockIconOptions.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Timer

fun timeBlockIconForOrNull(key: String): ImageVector? =
  if (key == "none") null else timeBlockIconFor(key)

/** Renders an optional custom emoji, nothing for `"none"`, or a Material rounded vector icon. */
@Composable
fun BlockVisualBadge(
  iconName: String,
  iconEmoji: String? = null,
  tint: Color = LocalContentColor.current,
  iconSize: Dp = 20.dp,
  emojiSize: TextUnit = 18.sp,
  modifier: Modifier = Modifier,
) {
  val cleanEmoji = iconEmoji?.trim()?.takeIf { it.isNotEmpty() }
  if (cleanEmoji != null) {
    Text(
      text = cleanEmoji,
      fontSize = emojiSize,
      modifier = modifier,
    )
    return
  }
  val vector = timeBlockIconForOrNull(iconName) ?: return
  Icon(
    imageVector = vector,
    contentDescription = null,
    tint = tint,
    modifier = modifier.size(iconSize),
  )
}
