package com.sergiovlezh.intervaltimer.ui.groups

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector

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
)

fun timeBlockIconFor(key: String): ImageVector =
  timeBlockIconOptions.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Timer
