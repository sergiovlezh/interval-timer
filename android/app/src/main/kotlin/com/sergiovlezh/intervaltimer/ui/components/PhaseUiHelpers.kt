package com.sergiovlezh.intervaltimer.ui.components

import android.content.Context
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_COOLDOWN
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_PREP
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_REST
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.BlockTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import com.sergiovlezh.intervaltimer.domain.model.IntervalStepV2
import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens

data class PhaseVisualTokens(
  val accent: Color,
  val onAccent: Color,
  val container: Color,
  val onContainer: Color,
  @param:StringRes val labelRes: Int,
)

@Composable
fun SemanticColorKey.visualTokens(
  @StringRes labelRes: Int = R.string.phase_transition,
): PhaseVisualTokens {
  val tokens = IntervalTimerThemeTokens.phaseColors.forKey(this)
  return PhaseVisualTokens(
    accent = tokens.accent,
    onAccent = tokens.onAccent,
    container = tokens.container,
    onContainer = tokens.onContainer,
    labelRes = labelRes,
  )
}

@StringRes
fun blockTypeLabelRes(blockTypeId: String): Int = when (blockTypeId) {
  BUILTIN_BLOCK_TYPE_WORK -> R.string.phase_work
  BUILTIN_BLOCK_TYPE_REST -> R.string.phase_rest
  BUILTIN_BLOCK_TYPE_PREP -> R.string.phase_preparation
  BUILTIN_BLOCK_TYPE_COOLDOWN -> R.string.phase_cool_down
  BUILTIN_BLOCK_TYPE_TRANSITION -> R.string.phase_transition
  else -> R.string.phase_transition
}

@StringRes
fun defaultNameKeyToRes(key: String?): Int? = when (key) {
  "group_type_exercise" -> R.string.group_type_exercise
  "group_type_warmup" -> R.string.group_type_warmup
  "group_type_stretch" -> R.string.group_type_stretch
  "group_type_superset" -> R.string.group_type_superset
  "preset_hydration_name" -> R.string.preset_hydration_name
  "preset_transition_name" -> R.string.preset_transition_name
  else -> null
}

@Composable
fun resolveDefaultNameKey(key: String?): String =
  defaultNameKeyToRes(key)?.let { stringResource(it) }.orEmpty()

fun resolveDefaultNameKey(context: Context, key: String?): String =
  defaultNameKeyToRes(key)?.let { context.getString(it) }.orEmpty()

fun resolveDefaultNameKey(resources: Resources, key: String?): String =
  defaultNameKeyToRes(key)?.let { resources.getString(it) }.orEmpty()

fun resolveLibraryItemDisplayName(
  item: LibraryItem,
  resolveKey: (String) -> String,
): String {
  val trimmed = item.name.trim()
  if (trimmed.isNotEmpty()) return trimmed
  return if (item is TimeBlockV2 && !item.defaultNameKey.isNullOrBlank()) {
    resolveKey(item.defaultNameKey)
  } else {
    ""
  }
}

fun resolveLibraryItemDisplayName(resources: Resources, item: LibraryItem): String =
  resolveLibraryItemDisplayName(item) { resolveDefaultNameKey(resources, it) }

@Composable
fun resolveLibraryItemDisplayName(item: LibraryItem): String =
  resolveLibraryItemDisplayName(LocalResources.current, item)

@Composable
fun resolveGroupTypeLabel(tag: GroupTypeDefinition): String {
  val trimmed = tag.name.trim()
  if (trimmed.isNotEmpty()) return trimmed
  return resolveDefaultNameKey(tag.defaultNameKey)
}

fun resolveGroupTypeLabel(resources: Resources, tag: GroupTypeDefinition): String {
  val trimmed = tag.name.trim()
  if (trimmed.isNotEmpty()) return trimmed
  return resolveDefaultNameKey(resources, tag.defaultNameKey)
}

fun resolveGroupTypeLabel(context: Context, tag: GroupTypeDefinition): String {
  val trimmed = tag.name.trim()
  if (trimmed.isNotEmpty()) return trimmed
  return resolveDefaultNameKey(context, tag.defaultNameKey)
}

@Composable
fun resolveBlockTypeLabel(bt: BlockTypeDefinition): String =
  if (!bt.isBuiltIn && bt.name.isNotBlank()) {
    bt.name.uppercase()
  } else {
    stringResource(blockTypeLabelRes(bt.id))
  }

@Composable
fun resolveStepBadgeLabel(step: IntervalStepV2): String =
  step.customBadgeLabel?.takeIf { it.isNotBlank() }?.uppercase()
    ?: stringResource(blockTypeLabelRes(step.blockTypeId))

fun resolveStepBadgeLabel(context: Context, step: IntervalStepV2): String =
  step.customBadgeLabel?.takeIf { it.isNotBlank() }?.uppercase()
    ?: context.getString(blockTypeLabelRes(step.blockTypeId))

@Composable
fun IntervalPhase.visualTokens(): PhaseVisualTokens {
  val phaseColors = IntervalTimerThemeTokens.phaseColors
  return when (this) {
    IntervalPhase.PREP -> PhaseVisualTokens(
      accent = phaseColors.preparation,
      onAccent = phaseColors.onPreparation,
      container = phaseColors.preparationContainer,
      onContainer = phaseColors.onPreparationContainer,
      labelRes = R.string.phase_preparation,
    )
    IntervalPhase.WORK -> PhaseVisualTokens(
      accent = phaseColors.work,
      onAccent = phaseColors.onWork,
      container = phaseColors.workContainer,
      onContainer = phaseColors.onWorkContainer,
      labelRes = R.string.phase_work,
    )
    IntervalPhase.REST -> PhaseVisualTokens(
      accent = phaseColors.rest,
      onAccent = phaseColors.onRest,
      container = phaseColors.restContainer,
      onContainer = phaseColors.onRestContainer,
      labelRes = R.string.phase_rest,
    )
    IntervalPhase.COOL_DOWN -> PhaseVisualTokens(
      accent = phaseColors.coolDown,
      onAccent = phaseColors.onCoolDown,
      container = phaseColors.coolDownContainer,
      onContainer = phaseColors.onCoolDownContainer,
      labelRes = R.string.phase_cool_down,
    )
    IntervalPhase.BLOCK -> PhaseVisualTokens(
      accent = phaseColors.timeBlock,
      onAccent = phaseColors.onTimeBlock,
      container = phaseColors.timeBlockContainer,
      onContainer = phaseColors.onTimeBlockContainer,
      labelRes = R.string.phase_time_block,
    )
  }
}
