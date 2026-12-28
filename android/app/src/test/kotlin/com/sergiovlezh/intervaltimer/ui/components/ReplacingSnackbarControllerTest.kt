package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.material3.SnackbarHostState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReplacingSnackbarControllerTest {

  @Test
  fun identicalMessagesGetUniqueVisualIds() {
    val first = AppSnackbarVisuals(message = "Same message")
    val second = AppSnackbarVisuals(message = "Same message")
    assertNotEquals(first.id, second.id)
    assertNotEquals(first, second)
  }

  @Test
  fun showImmediatelyReplacesActiveSnackbar() = runTest {
    val hostState = SnackbarHostState()
    val controller = ReplacingSnackbarController(hostState, this)

    controller.show("First")
    runCurrent()
    assertEquals("First", hostState.currentSnackbarData?.visuals?.message)

    controller.show("Second")
    runCurrent()
    assertEquals("Second", hostState.currentSnackbarData?.visuals?.message)

    hostState.currentSnackbarData?.dismiss()
    runCurrent()
  }

  @Test
  fun rapidShowsKeepLatestAndRunOnlyLatestUndoAction() = runTest {
    val hostState = SnackbarHostState()
    val controller = ReplacingSnackbarController(hostState, this)
    val executed = mutableListOf<String>()

    controller.show("A", actionLabel = "Undo") { executed += "A" }
    runCurrent()
    controller.show("B", actionLabel = "Undo") { executed += "B" }
    runCurrent()
    controller.show("C", actionLabel = "Undo") { executed += "C" }
    runCurrent()

    val current = hostState.currentSnackbarData
    assertNotNull(current)
    assertEquals("C", current!!.visuals.message)

    current.performAction()
    runCurrent()
    assertEquals(listOf("C"), executed)
  }
}
