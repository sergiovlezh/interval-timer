package com.sergiovlezh.intervaltimer.ui.timers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.data.repository.PinResult
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepositoryV2
import com.sergiovlezh.intervaltimer.domain.engine.MAX_DURATION_SECONDS
import com.sergiovlezh.intervaltimer.domain.engine.QuickBuilderValues
import com.sergiovlezh.intervaltimer.domain.engine.StartResultV2
import com.sergiovlezh.intervaltimer.domain.engine.TreeEvalOptions
import com.sergiovlezh.intervaltimer.domain.engine.computeGroupDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.expandLibraryItem
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.formatEstimatedDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.groupToQuickBuilderValues
import com.sergiovlezh.intervaltimer.domain.engine.quickBuilderValuesToGroup
import com.sergiovlezh.intervaltimer.domain.engine.selectQuickAccessTimers
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_TYPE_EXERCISE
import com.sergiovlezh.intervaltimer.domain.model.ESTIMATED_SECONDS_PER_REP
import com.sergiovlezh.intervaltimer.domain.model.MAX_QUICK_ACCESS_TIMERS
import com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import com.sergiovlezh.intervaltimer.service.TimerSessionController
import com.sergiovlezh.intervaltimer.ui.components.DurationPickerDialog
import com.sergiovlezh.intervaltimer.ui.components.PinToggleIconButton
import com.sergiovlezh.intervaltimer.ui.components.RepsConfigSection
import com.sergiovlezh.intervaltimer.ui.components.UndoSnackbarHost
import com.sergiovlezh.intervaltimer.ui.components.showErrorSnackbar
import com.sergiovlezh.intervaltimer.ui.components.visualTokens
import java.util.UUID
import kotlinx.coroutines.launch

private enum class TimerField { PREP, WORK, REST, COOL_DOWN }

/** Tab 1 — Timer Quick Builder with Quick Access (max 10 pinned/recent) and collapsible Reps options. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TimersScreenV2(
  repository: WorkoutRepositoryV2,
  settings: TimerSettings,
  sessionController: TimerSessionController,
  onNavigateToActiveTimer: () -> Unit,
  onNavigateToSaved: () -> Unit,
) {
  val library by repository.library.collectAsStateWithLifecycle(initialValue = emptyList())
  val tags by repository.groupTypes.collectAsStateWithLifecycle(initialValue = emptyList())
  val scope = rememberCoroutineScope()
  val resources = LocalResources.current
  val snackbarHostState = remember { SnackbarHostState() }

  var sets by remember { mutableIntStateOf(3) }
  var prepSeconds by remember { mutableIntStateOf(5) }
  var workSeconds by remember { mutableIntStateOf(60) }
  var restSeconds by remember { mutableIntStateOf(60) }
  var coolDownSeconds by remember { mutableIntStateOf(0) }
  var workTargetReps by remember { mutableStateOf<Int?>(null) }
  var workManualAdvance by remember { mutableStateOf(false) }

  var selectedTimerId by remember { mutableStateOf<String?>(null) }
  var pendingSelectedTimerId by remember { mutableStateOf<String?>(null) }
  val quickRowState = rememberLazyListState()
  var quickExpanded by remember { mutableStateOf(false) }
  var showSaveModal by remember { mutableStateOf(false) }
  var editingField by remember { mutableStateOf<TimerField?>(null) }

  val quickAccess = remember(library) { selectQuickAccessTimers(library, MAX_QUICK_ACCESS_TIMERS) }
  val selectedTimer = remember(quickAccess.visible, selectedTimerId) {
    quickAccess.visible.firstOrNull { it.id == selectedTimerId }
  }

  LaunchedEffect(library, quickAccess.visible, selectedTimerId, pendingSelectedTimerId) {
    val pending = pendingSelectedTimerId
    if (pending != null) {
      if (quickAccess.visible.any { it.id == pending }) {
        selectedTimerId = pending
        pendingSelectedTimerId = null
      } else if (library.any { it.id == pending }) {
        // Persisted into library, but outside the 10-slot Quick Access window (e.g. 10 already pinned)
        pendingSelectedTimerId = null
        if (selectedTimerId == pending) selectedTimerId = null
      }
    } else if (selectedTimerId != null && selectedTimer == null) {
      selectedTimerId = null
    }
  }

  LaunchedEffect(selectedTimerId, quickAccess.visible, quickExpanded) {
    if (!quickExpanded && selectedTimerId != null) {
      val idx = quickAccess.visible.indexOfFirst { it.id == selectedTimerId }
      if (idx >= 0) quickRowState.animateScrollToItem(idx)
    }
  }

  val defaultTagIds = remember(tags) {
    if (tags.any { it.id == DEFAULT_GROUP_TYPE_EXERCISE }) listOf(DEFAULT_GROUP_TYPE_EXERCISE) else emptyList()
  }

  val values = QuickBuilderValues(
    sets = sets,
    prepSeconds = prepSeconds,
    workSeconds = workSeconds,
    restSeconds = restSeconds,
    coolDownSeconds = coolDownSeconds,
    workTargetReps = workTargetReps,
    workManualAdvance = workManualAdvance,
  )

  val previewGroup = remember(values, selectedTimer, defaultTagIds) {
    quickBuilderValuesToGroup(
      values = values,
      name = selectedTimer?.name.orEmpty(),
      genId = { "preview" },
      existing = null,
      defaultTagIds = defaultTagIds,
    )
  }

  val isEstimated = workManualAdvance && (workTargetReps ?: 0) >= 1
  val missingReps = workManualAdvance && (workTargetReps ?: 0) < 1
  val totalSeconds = remember(previewGroup, settings.skipFinalRestOnLastSet, settings.skipNestedPrepAndCooldown) {
    computeGroupDurationSeconds(
      previewGroup,
      TreeEvalOptions(
        skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
        skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
      ),
    )
  }
  val totalDisplay = formatEstimatedDurationSeconds(totalSeconds, isEstimated)

  fun applyTimer(timer: WorkoutGroup) {
    val v = groupToQuickBuilderValues(timer)
    sets = v.sets
    prepSeconds = v.prepSeconds
    workSeconds = v.workSeconds
    restSeconds = v.restSeconds
    coolDownSeconds = v.coolDownSeconds
    workTargetReps = v.workTargetReps
    workManualAdvance = v.workManualAdvance
    selectedTimerId = timer.id
  }

  fun onChipClick(timer: WorkoutGroup) {
    if (selectedTimerId == timer.id) {
      selectedTimerId = null
    } else {
      applyTimer(timer)
    }
  }

  fun clearBuilder() {
    sets = 3
    prepSeconds = 5
    workSeconds = 60
    restSeconds = 60
    coolDownSeconds = 0
    workTargetReps = null
    workManualAdvance = false
    pendingSelectedTimerId = null
    selectedTimerId = null
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { UndoSnackbarHost(snackbarHostState) },
    floatingActionButtonPosition = FabPosition.Center,
    floatingActionButton = {
      Button(
        onClick = {
          if (missingReps) return@Button
          selectedTimer?.let { timer ->
            scope.launch { repository.touchLibraryItemUsed(timer.id) }
          }
          val group = quickBuilderValuesToGroup(
            values = values,
            name = selectedTimer?.name.orEmpty(),
            genId = { UUID.randomUUID().toString() },
            existing = selectedTimer,
            defaultTagIds = defaultTagIds,
          )
          val workout = expandLibraryItem(
            group,
            com.sergiovlezh.intervaltimer.domain.engine.ExpanderOptions(
              skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
              skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
            ),
          )
          if (sessionController.startWorkout(workout, forceReplace = true) is StartResultV2.Started) {
            onNavigateToActiveTimer()
          }
        },
        enabled = !missingReps,
        shape = CircleShape,
        elevation = ButtonDefaults.buttonElevation(
          defaultElevation = 6.dp,
          pressedElevation = 8.dp,
        ),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier.height(56.dp),
      ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.start_with_duration, totalDisplay),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
      }
    },
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.tab_timers),
            style = MaterialTheme.typography.headlineSmall,
          )
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
        ),
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Quick Access section (max 10 compatible: pinned first + recent)
      if (quickAccess.visible.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = stringResource(R.string.quick_access).uppercase(),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(
              onClick = { quickExpanded = !quickExpanded },
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                imageVector = if (quickExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = stringResource(
                  if (quickExpanded) R.string.collapse_saved_timers_cd else R.string.expand_saved_timers_cd,
                ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          if (quickExpanded) {
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              quickAccess.visible.forEach { timer ->
                QuickAccessChip(timer, selectedTimerId == timer.id) { onChipClick(timer) }
              }
              if (quickAccess.hasMore) {
                QuickAccessMoreChip(onNavigateToSaved)
              }
            }
            // Subtle caption shown ONLY when expanded
            Text(
              text = if (quickAccess.hasMore) {
                stringResource(
                  R.string.quick_access_caption_more,
                  quickAccess.visible.size,
                  quickAccess.totalCompatible,
                  MAX_QUICK_ACCESS_TIMERS,
                )
              } else {
                stringResource(
                  R.string.quick_access_caption_all,
                  quickAccess.visible.size,
                  MAX_QUICK_ACCESS_TIMERS,
                )
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            LazyRow(
              state = quickRowState,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              contentPadding = PaddingValues(vertical = 2.dp),
            ) {
              items(quickAccess.visible, key = { it.id }) { timer ->
                QuickAccessChip(timer, selectedTimerId == timer.id) { onChipClick(timer) }
              }
              if (quickAccess.hasMore) {
                item(key = "more") {
                  QuickAccessMoreChip(onNavigateToSaved)
                }
              }
            }
          }
        }
      }

      // Builder section header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = selectedTimer?.name ?: stringResource(R.string.timer_section_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
          ) {
            Text(
              text = totalDisplay,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          if (selectedTimer != null) {
            val isPinned = selectedTimer.pinnedToQuickAccess
            PinToggleIconButton(
              pinned = isPinned,
              contentDescription = stringResource(
                if (isPinned) R.string.unpin_timer_cd else R.string.pin_timer_cd,
              ),
              buttonSize = 40.dp,
              iconSize = 20.dp,
              onClick = {
                val target = selectedTimer
                val nextPinned = !isPinned
                scope.launch {
                  when (repository.setLibraryItemPinned(target.id, nextPinned)) {
                    PinResult.Ok -> {
                      val msg = resources.getString(
                        if (nextPinned) R.string.timer_pinned_snackbar else R.string.timer_unpinned_snackbar,
                        target.name,
                      )
                      val res = snackbarHostState.showSnackbar(
                        message = msg,
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short,
                      )
                      if (res == SnackbarResult.ActionPerformed) {
                        repository.setLibraryItemPinned(target.id, !nextPinned)
                      }
                    }
                    PinResult.LimitReached -> {
                      snackbarHostState.showErrorSnackbar(
                        resources.getString(R.string.timer_pin_limit_snackbar, MAX_QUICK_ACCESS_TIMERS),
                      )
                    }
                    else -> Unit
                  }
                }
              },
            )
          }

          IconButton(
            enabled = !missingReps,
            onClick = {
              val existing = selectedTimer
              if (existing != null) {
                scope.launch {
                  val updated = quickBuilderValuesToGroup(
                    values = values,
                    name = existing.name,
                    genId = { UUID.randomUUID().toString() },
                    existing = existing,
                    defaultTagIds = defaultTagIds,
                  )
                  repository.saveLibraryItem(updated)
                  val res = snackbarHostState.showSnackbar(
                    message = resources.getString(R.string.timer_updated_snackbar, existing.name),
                    actionLabel = resources.getString(R.string.action_undo),
                    duration = SnackbarDuration.Short,
                  )
                  if (res == SnackbarResult.ActionPerformed) {
                    repository.saveLibraryItem(existing)
                    applyTimer(existing)
                  }
                }
              } else {
                showSaveModal = true
              }
            },
          ) {
            Icon(
              imageVector = Icons.Rounded.BookmarkAdd,
              contentDescription = stringResource(R.string.save_timer_cd),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          if (selectedTimer != null) {
            IconButton(
              onClick = {
                val deleted = selectedTimer
                selectedTimerId = null
                scope.launch {
                  repository.deleteLibraryItem(deleted.id)
                  val res = snackbarHostState.showSnackbar(
                    message = resources.getString(R.string.timer_deleted_snackbar, deleted.name),
                    actionLabel = resources.getString(R.string.action_undo),
                    duration = SnackbarDuration.Short,
                  )
                  if (res == SnackbarResult.ActionPerformed) {
                    pendingSelectedTimerId = deleted.id
                    repository.saveLibraryItem(deleted)
                    applyTimer(deleted)
                  }
                }
              },
            ) {
              Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.delete_timer_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          TextButton(
            onClick = ::clearBuilder,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text(
              text = stringResource(R.string.action_clear),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Main 5-part Builder Card
      val compact = settings.compactTimerBuilder
      val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Sets
          BuilderStepperRow(
            title = stringResource(R.string.sets_title),
            subtitle = stringResource(R.string.sets_subtitle),
            accentColor = MaterialTheme.colorScheme.primary,
            displayValue = sets.toString(),
            compact = compact,
            tintValueWithAccent = false,
            canDecrease = sets > 1,
            canIncrease = sets < 99,
            onDecrease = { sets = (sets - 1).coerceAtLeast(1) },
            onIncrease = { sets = (sets + 1).coerceAtMost(99) },
            onValueClick = null,
          )

          HorizontalDivider(color = dividerColor)

          // Preparation (optional)
          if (prepSeconds > 0) {
            BuilderStepperRow(
              title = stringResource(R.string.preparation_title),
              subtitle = stringResource(R.string.preparation_subtitle),
              accentColor = SemanticColorKey.AMBER.visualTokens().accent,
              displayValue = formatDurationSeconds(prepSeconds),
              compact = compact,
              canDecrease = prepSeconds > 0,
              canIncrease = prepSeconds < MAX_DURATION_SECONDS,
              onDecrease = { prepSeconds = (prepSeconds - 5).coerceAtLeast(0) },
              onIncrease = { prepSeconds = (prepSeconds + 5).coerceAtMost(MAX_DURATION_SECONDS) },
              onValueClick = { editingField = TimerField.PREP },
              onRemove = { prepSeconds = 0 },
            )
          } else {
            OutlinedButton(
              onClick = { prepSeconds = 5 },
              shape = CircleShape,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.add_preparation_cta), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }

          HorizontalDivider(color = dividerColor)

          // Work
          val workDisplay = if (isEstimated && workTargetReps != null) {
            formatEstimatedDurationSeconds(workTargetReps!! * ESTIMATED_SECONDS_PER_REP, true)
          } else {
            formatDurationSeconds(workSeconds)
          }
          BuilderStepperRow(
            title = stringResource(R.string.work_title),
            subtitle = stringResource(R.string.work_subtitle),
            accentColor = SemanticColorKey.MINT_TEAL.visualTokens().accent,
            displayValue = workDisplay,
            compact = compact,
            disabled = workManualAdvance,
            canDecrease = !workManualAdvance && workSeconds > 1,
            canIncrease = !workManualAdvance && workSeconds < MAX_DURATION_SECONDS,
            onDecrease = { workSeconds = (workSeconds - 5).coerceAtLeast(1) },
            onIncrease = { workSeconds = (workSeconds + 5).coerceAtMost(MAX_DURATION_SECONDS) },
            onValueClick = { editingField = TimerField.WORK },
          )

          // Collapsible Repetition Options directly under Work
          RepsConfigSection(
            targetReps = workTargetReps,
            manualAdvance = workManualAdvance,
            onChangeReps = { workTargetReps = it },
            onChangeManual = { workManualAdvance = it },
          )

          if (isEstimated) {
            Text(
              text = stringResource(R.string.reps_estimated_hint),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 4.dp),
            )
          }

          HorizontalDivider(color = dividerColor)

          // Rest
          BuilderStepperRow(
            title = stringResource(R.string.rest_title),
            subtitle = stringResource(R.string.rest_subtitle),
            accentColor = SemanticColorKey.SKY_BLUE.visualTokens().accent,
            displayValue = formatDurationSeconds(restSeconds),
            compact = compact,
            canDecrease = restSeconds > 0,
            canIncrease = restSeconds < MAX_DURATION_SECONDS,
            onDecrease = { restSeconds = (restSeconds - 5).coerceAtLeast(0) },
            onIncrease = { restSeconds = (restSeconds + 5).coerceAtMost(MAX_DURATION_SECONDS) },
            onValueClick = { editingField = TimerField.REST },
          )

          HorizontalDivider(color = dividerColor)

          // Cool Down (optional)
          if (coolDownSeconds > 0) {
            BuilderStepperRow(
              title = stringResource(R.string.cool_down_title),
              subtitle = stringResource(R.string.cool_down_subtitle),
              accentColor = SemanticColorKey.LAVENDER.visualTokens().accent,
              displayValue = formatDurationSeconds(coolDownSeconds),
              compact = compact,
              canDecrease = coolDownSeconds > 0,
              canIncrease = coolDownSeconds < MAX_DURATION_SECONDS,
              onDecrease = { coolDownSeconds = (coolDownSeconds - 5).coerceAtLeast(0) },
              onIncrease = { coolDownSeconds = (coolDownSeconds + 5).coerceAtMost(MAX_DURATION_SECONDS) },
              onValueClick = { editingField = TimerField.COOL_DOWN },
              onRemove = { coolDownSeconds = 0 },
            )
          } else {
            OutlinedButton(
              onClick = { coolDownSeconds = 30 },
              shape = CircleShape,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.add_cool_down_cta), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }
    }
  }

  editingField?.let { field ->
    val (titleRes, initial, minSec) = when (field) {
      TimerField.PREP -> Triple(R.string.preparation_title, prepSeconds, 0)
      TimerField.WORK -> Triple(R.string.work_title, workSeconds, 1)
      TimerField.REST -> Triple(R.string.rest_title, restSeconds, 0)
      TimerField.COOL_DOWN -> Triple(R.string.cool_down_title, coolDownSeconds, 0)
    }
    DurationPickerDialog(
      title = stringResource(titleRes),
      initialSeconds = initial,
      minSeconds = minSec,
      onDismiss = { editingField = null },
      onConfirm = { sec ->
        val clamped = sec.coerceIn(minSec, MAX_DURATION_SECONDS)
        when (field) {
          TimerField.PREP -> prepSeconds = clamped
          TimerField.WORK -> workSeconds = clamped
          TimerField.REST -> restSeconds = clamped
          TimerField.COOL_DOWN -> coolDownSeconds = clamped
        }
        editingField = null
      },
    )
  }

  if (showSaveModal) {
    var name by remember { mutableStateOf("") }
    val summaryText = if (workTargetReps != null && workTargetReps!! >= 1) {
      stringResource(
        R.string.save_timer_summary_reps,
        sets,
        workTargetReps!!,
        formatEstimatedDurationSeconds(
          if (workManualAdvance) workTargetReps!! * ESTIMATED_SECONDS_PER_REP else workSeconds,
          workManualAdvance,
        ),
        formatDurationSeconds(restSeconds),
      )
    } else {
      stringResource(
        R.string.save_timer_summary,
        sets,
        formatDurationSeconds(workSeconds),
        formatDurationSeconds(restSeconds),
      )
    }

    AlertDialog(
      onDismissRequest = { showSaveModal = false },
      title = { Text(stringResource(R.string.save_timer_title)) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = summaryText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.timer_name_label)) },
            placeholder = { Text(stringResource(R.string.timer_name_placeholder)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showSaveModal = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
      confirmButton = {
        Button(
          enabled = name.trim().isNotEmpty(),
          onClick = {
            // New timers ALWAYS default to pinnedToQuickAccess = false
            val newGroup = quickBuilderValuesToGroup(
              values = values,
              name = name.trim(),
              genId = { UUID.randomUUID().toString() },
              existing = null,
              defaultTagIds = defaultTagIds,
            )
            showSaveModal = false
            pendingSelectedTimerId = newGroup.id
            selectedTimerId = newGroup.id
            scope.launch {
              repository.saveLibraryItem(newGroup)
              val res = snackbarHostState.showSnackbar(
                message = resources.getString(R.string.timer_created_snackbar, newGroup.name),
                actionLabel = resources.getString(R.string.action_undo),
                duration = SnackbarDuration.Short,
              )
              if (res == SnackbarResult.ActionPerformed) {
                repository.deleteLibraryItem(newGroup.id)
                if (pendingSelectedTimerId == newGroup.id) pendingSelectedTimerId = null
                if (selectedTimerId == newGroup.id) selectedTimerId = null
              }
            }
          },
        ) {
          Text(stringResource(R.string.action_save))
        }
      },
    )
  }
}

@Composable
private fun QuickAccessChip(
  timer: WorkoutGroup,
  selected: Boolean,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = if (selected) {
      MaterialTheme.colorScheme.primaryContainer
    } else {
      MaterialTheme.colorScheme.surfaceContainerLow
    },
    contentColor = if (selected) {
      MaterialTheme.colorScheme.onPrimaryContainer
    } else {
      MaterialTheme.colorScheme.onSurface
    },
    border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      if (timer.pinnedToQuickAccess) {
        Icon(
          Icons.Rounded.PushPin,
          contentDescription = null,
          modifier = Modifier.size(14.dp).alpha(0.75f),
        )
      }
      Text(
        text = timer.name,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (selected) {
        Icon(
          Icons.Rounded.Close,
          contentDescription = stringResource(R.string.deselect_item_cd, timer.name),
          modifier = Modifier.size(15.dp),
        )
      }
    }
  }
}

@Composable
private fun QuickAccessMoreChip(onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Text(
      text = "…",
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
    )
  }
}

@Composable
private fun BuilderStepperRow(
  title: String,
  subtitle: String,
  accentColor: Color,
  displayValue: String,
  canDecrease: Boolean,
  canIncrease: Boolean,
  compact: Boolean = false,
  tintValueWithAccent: Boolean = true,
  disabled: Boolean = false,
  onDecrease: () -> Unit,
  onIncrease: () -> Unit,
  onValueClick: (() -> Unit)?,
  onRemove: (() -> Unit)? = null,
) {
  if (compact) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .alpha(if (disabled) 0.55f else 1f),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(accentColor),
        )
        Column {
          Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        FilledTonalIconButton(
          onClick = onDecrease,
          enabled = canDecrease && !disabled,
          modifier = Modifier.size(40.dp),
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          ),
        ) {
          Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(18.dp))
        }

        Surface(
          onClick = { onValueClick?.invoke() },
          enabled = onValueClick != null && !disabled,
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = displayValue,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (tintValueWithAccent) accentColor else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }

        FilledTonalIconButton(
          onClick = onIncrease,
          enabled = canIncrease && !disabled,
          modifier = Modifier.size(40.dp),
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          ),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        }
      }
    }
  } else {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 2.dp)
        .alpha(if (disabled) 0.55f else 1f),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(accentColor),
          )
          Column {
            Text(
              text = title,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        if (onRemove != null) {
          IconButton(
            onClick = onRemove,
            modifier = Modifier.size(36.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.remove_item_cd, title),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
      ) {
        FilledTonalIconButton(
          onClick = onDecrease,
          enabled = canDecrease && !disabled,
          modifier = Modifier.size(48.dp),
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          ),
        ) {
          Icon(Icons.Rounded.Remove, contentDescription = null, modifier = Modifier.size(20.dp))
        }

        Surface(
          onClick = { onValueClick?.invoke() },
          enabled = onValueClick != null && !disabled,
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Box(
            modifier = Modifier
              .size(width = 96.dp, height = 48.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = displayValue,
              style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
              ),
              color = if (tintValueWithAccent) accentColor else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
          }
        }

        FilledTonalIconButton(
          onClick = onIncrease,
          enabled = canIncrease && !disabled,
          modifier = Modifier.size(48.dp),
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
          ),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
        }
      }
    }
  }
}
