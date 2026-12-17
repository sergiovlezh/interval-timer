package com.sergiovlezh.intervaltimer.domain

import com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.IntervalPhase
import com.sergiovlezh.intervaltimer.domain.model.IntervalTimerExportBundle
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutExpanderTestVectorsTest {

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  @Serializable
  private data class TestVectorsFile(
    val schemaVersion: Int,
    val vectors: List<VectorCase>,
  )

  @Serializable
  private data class VectorCase(
    val id: String,
    val description: String,
    val settings: VectorSettings,
    val input: VectorInput,
    val expected: VectorExpected,
  )

  @Serializable
  private data class VectorSettings(
    val skipFinalRestOnLastSet: Boolean,
  )

  @Serializable
  private data class VectorInput(
    val type: String,
    val timer: ExerciseTimer? = null,
    val group: RoutineGroup? = null,
  )

  @Serializable
  private data class VectorExpected(
    val totalDurationSeconds: Int,
    val stepCount: Int,
    val phases: List<ExpectedPhase>,
  )

  @Serializable
  private data class ExpectedPhase(
    val phase: String,
    val durationSeconds: Int,
    val setIndex: Int? = null,
    val roundIndex: Int? = null,
  )

  @Test
  fun allSharedSpecTestVectorsMatchExactly() {
    val file = listOf(
      File("../../spec/test-vectors.json"),
      File("../spec/test-vectors.json"),
      File("spec/test-vectors.json"),
    ).firstOrNull { it.exists() }
      ?: error("Could not locate spec/test-vectors.json from working dir ${File(".").absolutePath}")

    val parsed = json.decodeFromString<TestVectorsFile>(file.readText())
    assertEquals(1, parsed.schemaVersion)
    assertTrue(parsed.vectors.isNotEmpty())

    for (vector in parsed.vectors) {
      val expanded = when (vector.input.type) {
        "timer" -> WorkoutExpander.expand(
          timer = requireNotNull(vector.input.timer),
          skipFinalRestOnLastSet = vector.settings.skipFinalRestOnLastSet,
        )
        "group" -> WorkoutExpander.expand(
          group = requireNotNull(vector.input.group),
          skipFinalRestOnLastSet = vector.settings.skipFinalRestOnLastSet,
        )
        else -> error("Unknown vector input type: ${vector.input.type}")
      }

      assertEquals("${vector.id}: totalDurationSeconds", vector.expected.totalDurationSeconds, expanded.totalDurationSeconds)
      assertEquals("${vector.id}: stepCount", vector.expected.stepCount, expanded.steps.size)

      vector.expected.phases.forEachIndexed { index, expectedPhase ->
        val actual = expanded.steps[index]
        assertEquals("${vector.id}[$index] index", index, actual.index)
        assertEquals("${vector.id}[$index] phase", IntervalPhase.valueOf(expectedPhase.phase), actual.phase)
        assertEquals("${vector.id}[$index] durationSeconds", expectedPhase.durationSeconds, actual.durationSeconds)
        assertEquals("${vector.id}[$index] setIndex", expectedPhase.setIndex, actual.setIndex)
        assertEquals("${vector.id}[$index] roundIndex", expectedPhase.roundIndex, actual.roundIndex)
      }
    }
  }

  @Test
  fun zeroRestOmitsAllRestSteps() {
    val timer = ExerciseTimer(
      id = "t-plank",
      name = "Plank",
      sets = 3,
      workSeconds = 45,
      restSeconds = 0,
    )
    val expanded = WorkoutExpander.expand(timer, skipFinalRestOnLastSet = false)
    assertEquals(3, expanded.steps.size)
    assertTrue(expanded.steps.all { it.phase == IntervalPhase.WORK })
    assertEquals(135, expanded.totalDurationSeconds)
    assertFalse(expanded.isGroup)
  }

  @Test
  fun singleSetHonorsSkipFinalRestSetting() {
    val timer = ExerciseTimer(
      id = "t-single",
      name = "Single Set",
      sets = 1,
      workSeconds = 30,
      restSeconds = 15,
    )
    val skipped = WorkoutExpander.expand(timer, skipFinalRestOnLastSet = true)
    assertEquals(listOf(IntervalPhase.WORK), skipped.steps.map { it.phase })
    assertEquals(30, skipped.totalDurationSeconds)

    val kept = WorkoutExpander.expand(timer, skipFinalRestOnLastSet = false)
    assertEquals(listOf(IntervalPhase.WORK, IntervalPhase.REST), kept.steps.map { it.phase })
    assertEquals(45, kept.totalDurationSeconds)
  }

  @Test
  fun exportBundleSerializationRoundTripPreservesKindDiscriminator() {
    val bundle = IntervalTimerExportBundle(
      schemaVersion = 1,
      timers = listOf(
        ExerciseTimer(
          id = "t-1",
          name = "Kettlebell Swings",
          sets = 3,
          workSeconds = 60,
          restSeconds = 60,
          pinnedToQuickAccess = true,
        )
      ),
      groups = listOf(
        RoutineGroup(
          id = "g-1",
          name = "Full Body A",
          rounds = 1,
          pinnedToQuickAccess = true,
          items = listOf(
            TimeBlock(id = "b-1", name = "Warm-up", durationSeconds = 180),
            ExerciseTimer(id = "e-1", name = "Squat", sets = 3, workSeconds = 60, restSeconds = 60),
          ),
        )
      ),
    )

    val encoded = json.encodeToString(bundle)
    assertTrue(encoded.contains("\"kind\":\"exercise\""))
    assertTrue(encoded.contains("\"kind\":\"block\""))

    val decoded = json.decodeFromString<IntervalTimerExportBundle>(encoded)
    assertEquals(bundle, decoded)
  }

  @Test(expected = IllegalArgumentException::class)
  fun rejectsInvalidZeroSets() {
    ExerciseTimer(id = "bad", sets = 0, workSeconds = 30, restSeconds = 10)
  }

  @Test(expected = IllegalArgumentException::class)
  fun rejectsInvalidZeroWorkSeconds() {
    ExerciseTimer(id = "bad", sets = 1, workSeconds = 0, restSeconds = 10)
  }

  @Test(expected = IllegalArgumentException::class)
  fun rejectsEmptyRoutineGroup() {
    RoutineGroup(id = "bad-group", name = "Empty", items = emptyList())
  }
}
