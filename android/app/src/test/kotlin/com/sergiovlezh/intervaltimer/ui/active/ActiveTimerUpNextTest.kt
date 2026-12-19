package com.sergiovlezh.intervaltimer.ui.active

import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import com.sergiovlezh.intervaltimer.domain.model.IntervalStep
import org.junit.Assert.assertEquals
import org.junit.Test

class ActiveTimerUpNextTest {

  private fun step(phase: IntervalPhase, label: String) = IntervalStep(
    index = 0,
    phase = phase,
    durationSeconds = 60,
    label = label,
    sourceItemId = "src-1",
  )

  @Test
  fun workWithNameReturnsTrimmedExerciseName() {
    val result = resolveUpNextTitle(
      nextStep = step(IntervalPhase.WORK, "  Plancha  "),
      phaseLabel = "TRABAJO",
      namedPrepLabel = "Preparación - Plancha",
    )
    assertEquals("Plancha", result)
  }

  @Test
  fun workWithoutNameReturnsPhaseLabel() {
    val result = resolveUpNextTitle(
      nextStep = step(IntervalPhase.WORK, "   "),
      phaseLabel = "TRABAJO",
      namedPrepLabel = "PREPARACIÓN",
    )
    assertEquals("TRABAJO", result)
  }

  @Test
  fun prepWithNameReturnsNamedPrepLabel() {
    val result = resolveUpNextTitle(
      nextStep = step(IntervalPhase.PREP, "Sentadilla"),
      phaseLabel = "PREPARACIÓN",
      namedPrepLabel = "Preparación - Sentadilla",
    )
    assertEquals("Preparación - Sentadilla", result)
  }

  @Test
  fun prepWithoutNameReturnsPhaseLabel() {
    val result = resolveUpNextTitle(
      nextStep = step(IntervalPhase.PREP, ""),
      phaseLabel = "PREPARACIÓN",
      namedPrepLabel = "PREPARACIÓN",
    )
    assertEquals("PREPARACIÓN", result)
  }

  @Test
  fun blockReturnsTrimmedBlockName() {
    val result = resolveUpNextTitle(
      nextStep = step(IntervalPhase.BLOCK, " Hidratación "),
      phaseLabel = "BLOQUE",
      namedPrepLabel = "Preparación - Hidratación",
    )
    assertEquals("Hidratación", result)
  }

  @Test
  fun restAndCoolDownAlwaysReturnPhaseLabel() {
    assertEquals(
      "DESCANSO",
      resolveUpNextTitle(
        nextStep = step(IntervalPhase.REST, "Sentadilla"),
        phaseLabel = "DESCANSO",
        namedPrepLabel = "Preparación - Sentadilla",
      ),
    )
    assertEquals(
      "ENFRIAMIENTO",
      resolveUpNextTitle(
        nextStep = step(IntervalPhase.COOL_DOWN, "Sentadilla"),
        phaseLabel = "ENFRIAMIENTO",
        namedPrepLabel = "Preparación - Sentadilla",
      ),
    )
  }
}
