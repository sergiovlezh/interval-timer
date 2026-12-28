package com.sergiovlezh.intervaltimer.ui.active

import com.sergiovlezh.intervaltimer.domain.engine.StepSubtitleFormatters
import com.sergiovlezh.intervaltimer.domain.engine.formatStepSubtitle
import com.sergiovlezh.intervaltimer.domain.engine.formatStepTitle
import com.sergiovlezh.intervaltimer.domain.engine.resolveUpNextTitle
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_PREP
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_REST
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.BlockRole
import com.sergiovlezh.intervaltimer.domain.model.IntervalStepV2
import com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey
import com.sergiovlezh.intervaltimer.domain.model.SoundCueProfile
import com.sergiovlezh.intervaltimer.domain.model.StepOrigin
import org.junit.Assert.assertEquals
import org.junit.Test

class ActiveTimerUpNextTest {

  private fun step(
    origin: StepOrigin = StepOrigin.GROUP_STEP,
    blockTypeId: String = BUILTIN_BLOCK_TYPE_WORK,
    role: BlockRole = BlockRole.WORK,
    groupName: String = "Squats",
    subGroupName: String? = null,
    blockName: String = "",
    setIndex: Int? = 1,
    totalSets: Int? = 3,
    outerSetIndex: Int? = null,
    outerTotalSets: Int? = null,
    stepUnitIndex: Int? = 1,
    totalStepUnits: Int? = 1,
    outerStepUnitIndex: Int? = null,
    outerTotalStepUnits: Int? = null,
  ) = IntervalStepV2(
    index = 0,
    durationSeconds = 30,
    durationMs = 30_000L,
    origin = origin,
    blockTypeId = blockTypeId,
    customBadgeLabel = null,
    role = role,
    soundProfile = SoundCueProfile.WORK,
    colorKey = SemanticColorKey.MINT_TEAL,
    groupName = groupName,
    subGroupName = subGroupName,
    blockName = blockName,
    setIndex = setIndex,
    totalSets = totalSets,
    outerSetIndex = outerSetIndex,
    outerTotalSets = outerTotalSets,
    stepUnitIndex = stepUnitIndex,
    totalStepUnits = totalStepUnits,
    outerStepUnitIndex = outerStepUnitIndex,
    outerTotalStepUnits = outerTotalStepUnits,
    zone = null,
    roundIndex = null,
    totalRounds = null,
    activityItemId = "a1",
    queueSectionIndex = null,
    queueSubItemIndex = null,
  )

  @Test
  fun formatStepTitleHandlesAllNestingLevels() {
    assertEquals("Water", formatStepTitle(step(groupName = "", blockName = "Water"), "Fallback"))
    assertEquals("Squats", formatStepTitle(step(groupName = "Squats", blockName = ""), "Fallback"))
    assertEquals("Warmup - Jacks", formatStepTitle(step(groupName = "Warmup", blockName = "Jacks"), "Fallback"))
    assertEquals(
      "Superset - Press (Tempo)",
      formatStepTitle(step(groupName = "Superset", subGroupName = "Press", blockName = "Tempo"), "Fallback"),
    )
  }

  @Test
  fun resolveUpNextTitleHandlesNamedPrepAndUnnamedRest() {
    val namedPrep = step(origin = StepOrigin.GROUP_START, blockTypeId = BUILTIN_BLOCK_TYPE_PREP, role = BlockRole.TRANSITION, groupName = "Deadlift")
    assertEquals(
      "Preparation - Deadlift",
      resolveUpNextTitle(namedPrep, "PREPARATION") { "Preparation - $it" },
    )

    val unnamedRest = step(blockTypeId = BUILTIN_BLOCK_TYPE_REST, role = BlockRole.REST, groupName = "Squats", blockName = "")
    assertEquals(
      "REST",
      resolveUpNextTitle(unnamedRest, "REST") { "Preparation - $it" },
    )
  }

  @Test
  fun formatStepSubtitleAdaptsForOuterAndInnerCounters() {
    val fmts = StepSubtitleFormatters(
      standaloneBlock = "Standalone Time Block",
      setOf = { i, t -> "Set $i of $t" },
      stepOf = { i, t -> "Step $i of $t" },
    )
    assertEquals("Standalone Time Block", formatStepSubtitle(step(origin = StepOrigin.STANDALONE_BLOCK), "GENERAL", fmts))
    assertEquals("Set 2 of 3", formatStepSubtitle(step(setIndex = 2, totalSets = 3, stepUnitIndex = 1, totalStepUnits = 1), "WORK", fmts))
    assertEquals(
      "Set 1 of 2 • Step 2 of 3 • Set 1 of 4",
      formatStepSubtitle(
        step(
          outerSetIndex = 1,
          outerTotalSets = 2,
          outerStepUnitIndex = 2,
          outerTotalStepUnits = 3,
          setIndex = 1,
          totalSets = 4,
          stepUnitIndex = 1,
          totalStepUnits = 1,
        ),
        "WORK",
        fmts,
      ),
    )
  }
}
