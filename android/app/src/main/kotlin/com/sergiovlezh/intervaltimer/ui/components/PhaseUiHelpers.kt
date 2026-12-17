package com.sergiovlezh.intervaltimer.ui.components

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens

data class PhaseVisualTokens(
  val accent: Color,
  val onAccent: Color,
  val container: Color,
  val onContainer: Color,
  @param:StringRes val labelRes: Int,
)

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
