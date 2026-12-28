package com.sergiovlezh.intervaltimer.domain

import com.sergiovlezh.intervaltimer.domain.engine.ExpanderOptions
import com.sergiovlezh.intervaltimer.domain.engine.computeWorkoutSummaryCounts
import com.sergiovlezh.intervaltimer.domain.engine.expandLibraryItem
import com.sergiovlezh.intervaltimer.domain.engine.expandRoutine
import com.sergiovlezh.intervaltimer.domain.engine.formatStepTitle
import com.sergiovlezh.intervaltimer.domain.engine.resolveBlockType
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_COOLDOWN
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_PREP
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_REST
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.BlockRole
import com.sergiovlezh.intervaltimer.domain.model.BlockTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_TYPES
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_SEED_LIBRARY_BLOCKS
import com.sergiovlezh.intervaltimer.domain.model.IntervalTimerExportBundleV2
import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.MAX_EXPANDED_STEPS
import com.sergiovlezh.intervaltimer.domain.model.Routine
import com.sergiovlezh.intervaltimer.domain.model.RoutineZone
import com.sergiovlezh.intervaltimer.domain.model.SoundCueProfile
import com.sergiovlezh.intervaltimer.domain.model.StepOrigin
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.V2Json
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import java.io.File
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutExpanderV2TestVectorsTest {

  @Serializable
  private data class TestVectorsV2File(
    val schemaVersion: Int,
    val vectors: List<VectorCase>,
  )

  @Serializable
  private data class VectorCase(
    val id: String,
    val description: String,
    val settings: VectorSettings,
    val blockTypes: List<BlockTypeDefinition>? = null,
    val input: VectorInput,
    val expected: VectorExpected,
  )

  @Serializable
  private data class VectorSettings(
    val skipFinalRestOnLastSet: Boolean,
    val skipNestedPrepAndCooldown: Boolean = true,
  )

  @Serializable
  private data class VectorInput(
    val type: String,
    val item: LibraryItem? = null,
    val routine: Routine? = null,
  )

  @Serializable
  private data class VectorExpected(
    val totalDurationSeconds: Int,
    val stepCount: Int,
    val distinctElements: Int,
    val workSets: Int,
    val hasEstimatedDuration: Boolean? = null,
    val steps: List<ExpectedStep>,
  )

  @Serializable
  private data class ExpectedStep(
    val blockTypeId: String,
    val role: BlockRole,
    val soundProfile: SoundCueProfile,
    val origin: StepOrigin,
    val durationSeconds: Int,
    val title: String,
    val setIndex: Int? = null,
    val outerSetIndex: Int? = null,
    val stepUnitIndex: Int? = null,
    val outerStepUnitIndex: Int? = null,
    val zone: RoutineZone? = null,
    val roundIndex: Int? = null,
    val targetReps: Int? = null,
    val manualAdvance: Boolean? = null,
  )

  @Test
  fun allSharedSpecV2TestVectorsMatchExactly() {
    val file = listOf(
      File("../../spec/test-vectors.v2.json"),
      File("../spec/test-vectors.v2.json"),
      File("spec/test-vectors.v2.json"),
    ).firstOrNull { it.exists() }
      ?: error("Could not locate spec/test-vectors.v2.json from ${File(".").absolutePath}")

    val parsed = V2Json.decodeFromString<TestVectorsV2File>(file.readText())
    assertEquals(2, parsed.schemaVersion)
    assertTrue(parsed.vectors.isNotEmpty())

    for (vector in parsed.vectors) {
      val opts = ExpanderOptions(
        skipFinalRestOnLastSet = vector.settings.skipFinalRestOnLastSet,
        skipNestedPrepAndCooldown = vector.settings.skipNestedPrepAndCooldown,
        blockTypes = vector.blockTypes.orEmpty(),
      )
      val expanded = when (vector.input.type) {
        "libraryItem" -> expandLibraryItem(requireNotNull(vector.input.item), opts)
        "routine" -> expandRoutine(requireNotNull(vector.input.routine), opts)
        else -> error("Unknown vector input type: ${vector.input.type}")
      }

      assertEquals("${vector.id}: totalDurationSeconds", vector.expected.totalDurationSeconds, expanded.totalDurationSeconds)
      assertEquals("${vector.id}: stepCount", vector.expected.stepCount, expanded.steps.size)
      if (vector.expected.hasEstimatedDuration != null) {
        assertEquals(
          "${vector.id}: hasEstimatedDuration",
          vector.expected.hasEstimatedDuration,
          expanded.hasEstimatedDuration,
        )
      }

      val summary = computeWorkoutSummaryCounts(expanded)
      assertEquals("${vector.id}: distinctElements", vector.expected.distinctElements, summary.distinctElements)
      assertEquals("${vector.id}: workSets", vector.expected.workSets, summary.workSets)

      vector.expected.steps.forEachIndexed { idx, expected ->
        val actual = expanded.steps[idx]
        assertEquals("${vector.id}[$idx] index", idx, actual.index)
        assertEquals("${vector.id}[$idx] blockTypeId", expected.blockTypeId, actual.blockTypeId)
        assertEquals("${vector.id}[$idx] role", expected.role, actual.role)
        assertEquals("${vector.id}[$idx] soundProfile", expected.soundProfile, actual.soundProfile)
        assertEquals("${vector.id}[$idx] origin", expected.origin, actual.origin)
        assertEquals("${vector.id}[$idx] durationSeconds", expected.durationSeconds, actual.durationSeconds)
        assertEquals("${vector.id}[$idx] title", expected.title, formatStepTitle(actual, ""))
        if (expected.setIndex != null) {
          assertEquals("${vector.id}[$idx] setIndex", expected.setIndex, actual.setIndex)
        }
        if (expected.outerSetIndex != null) {
          assertEquals("${vector.id}[$idx] outerSetIndex", expected.outerSetIndex, actual.outerSetIndex)
        }
        if (expected.stepUnitIndex != null) {
          assertEquals("${vector.id}[$idx] stepUnitIndex", expected.stepUnitIndex, actual.stepUnitIndex)
        }
        if (expected.outerStepUnitIndex != null) {
          assertEquals("${vector.id}[$idx] outerStepUnitIndex", expected.outerStepUnitIndex, actual.outerStepUnitIndex)
        }
        if (expected.zone != null) {
          assertEquals("${vector.id}[$idx] zone", expected.zone, actual.zone)
        }
        if (expected.roundIndex != null) {
          assertEquals("${vector.id}[$idx] roundIndex", expected.roundIndex, actual.roundIndex)
        }
        if (expected.targetReps != null) {
          assertEquals("${vector.id}[$idx] targetReps", expected.targetReps, actual.targetReps)
        }
        if (expected.manualAdvance != null) {
          assertEquals("${vector.id}[$idx] manualAdvance", expected.manualAdvance, actual.manualAdvance)
        }
      }
    }
  }

  @Test
  fun orphanBlockTypeIdsFallbackDeterministicallyByPrefix() {
    assertEquals(BUILTIN_BLOCK_TYPE_WORK, resolveBlockType("bt:work:deleted-id").id)
    assertEquals(BUILTIN_BLOCK_TYPE_REST, resolveBlockType("bt:rest:deleted-id").id)
    assertEquals(BUILTIN_BLOCK_TYPE_TRANSITION, resolveBlockType("bt:transition:deleted-id").id)
    assertEquals(BUILTIN_BLOCK_TYPE_TRANSITION, resolveBlockType("unknown:legacy:id").id)
  }

  @Test(expected = IllegalArgumentException::class)
  fun rejectsWorkoutsExceedingMaxExpandedSteps() {
    val hugeGroup = WorkoutGroup(
      id = "g-huge",
      name = "Huge",
      sets = 99,
      items = (1..60).map {
        TimeBlockV2(id = "b-$it", name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 10)
      },
    )
    assertTrue(99 * 60 > MAX_EXPANDED_STEPS)
    expandLibraryItem(hugeGroup)
  }

  @Test
  fun v2ExportBundleRoundTripMatchesSchemaConventions() {
    val bundle = IntervalTimerExportBundleV2(
      schemaVersion = 2,
      groupTypes = DEFAULT_GROUP_TYPES,
      library = listOf(
        DEFAULT_SEED_LIBRARY_BLOCKS.first(),
        WorkoutGroup(
          id = "g-1",
          name = "Squats",
          tagIds = listOf("gt-exercise"),
          sets = 3,
          startBlock = TimeBlockV2(id = "p-1", name = "", typeId = BUILTIN_BLOCK_TYPE_PREP, durationSeconds = 5),
          items = listOf(
            TimeBlockV2(
              id = "w-1",
              name = "",
              typeId = BUILTIN_BLOCK_TYPE_WORK,
              durationSeconds = 45,
              targetReps = 12,
              manualAdvance = true,
            ),
            TimeBlockV2(id = "r-1", name = "", typeId = BUILTIN_BLOCK_TYPE_REST, durationSeconds = 60),
          ),
          endBlock = null,
          pinnedToQuickAccess = false,
        ),
      ),
      routines = listOf(
        Routine(
          id = "rt-1",
          name = "Full Body",
          rounds = 2,
          tagIds = listOf("gt-exercise"),
          startItems = emptyList(),
          mainItems = listOf(
            TimeBlockV2(id = "m-1", name = "Warmup", typeId = BUILTIN_BLOCK_TYPE_COOLDOWN, durationSeconds = 30, iconName = "none"),
          ),
          endItems = emptyList(),
        ),
      ),
    )

    val encoded = V2Json.encodeToString(bundle)
    assertTrue(encoded.contains("\"schemaVersion\":2"))
    assertTrue(encoded.contains("\"kind\":\"block\""))
    assertTrue(encoded.contains("\"kind\":\"group\""))
    // Optional null fields on TimeBlockV2 must be omitted
    assertFalse(encoded.contains("\"iconEmoji\":null"))
    assertFalse(encoded.contains("\"lastUsedAt\":null"))

    val decoded = V2Json.decodeFromString<IntervalTimerExportBundleV2>(encoded)
    assertEquals(bundle, decoded)
  }
}
