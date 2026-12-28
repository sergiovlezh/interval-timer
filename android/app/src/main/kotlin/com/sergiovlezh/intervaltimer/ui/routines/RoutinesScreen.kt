package com.sergiovlezh.intervaltimer.ui.routines

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepositoryV2
import com.sergiovlezh.intervaltimer.domain.engine.ExpanderOptions
import com.sergiovlezh.intervaltimer.domain.engine.SavedItemsFilterState
import com.sergiovlezh.intervaltimer.domain.engine.StartResultV2
import com.sergiovlezh.intervaltimer.domain.engine.TreeEvalOptions
import com.sergiovlezh.intervaltimer.domain.engine.computeLibraryItemDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.computeRoutineDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.expandRoutine
import com.sergiovlezh.intervaltimer.domain.engine.formatEstimatedDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.hasEstimatedLibraryItemDuration
import com.sergiovlezh.intervaltimer.domain.engine.hasEstimatedRoutineDuration
import com.sergiovlezh.intervaltimer.domain.engine.resolveBlockType
import com.sergiovlezh.intervaltimer.domain.engine.resolveGroupIconName
import com.sergiovlezh.intervaltimer.domain.engine.resolveRoutineIconName
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.MAX_EXPANDED_STEPS
import com.sergiovlezh.intervaltimer.domain.model.Routine
import com.sergiovlezh.intervaltimer.domain.model.RoutineEntry
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import com.sergiovlezh.intervaltimer.service.TimerSessionController
import com.sergiovlezh.intervaltimer.ui.components.SavedFilterSheet
import com.sergiovlezh.intervaltimer.ui.components.UndoSnackbarHost
import com.sergiovlezh.intervaltimer.ui.components.rememberReplacingSnackbarController
import com.sergiovlezh.intervaltimer.ui.components.resolveDefaultNameKey
import com.sergiovlezh.intervaltimer.ui.components.resolveGroupTypeLabel
import com.sergiovlezh.intervaltimer.ui.components.resolveLibraryItemDisplayName
import com.sergiovlezh.intervaltimer.ui.components.visualTokens
import com.sergiovlezh.intervaltimer.ui.groups.BlockVisualBadge
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private fun entryMatchesQuery(entry: LibraryItem, q: String): Boolean {
  if (entry.name.lowercase().contains(q)) return true
  if (entry is WorkoutGroup) {
    if (entry.startBlock?.name?.lowercase()?.contains(q) == true) return true
    if (entry.endBlock?.name?.lowercase()?.contains(q) == true) return true
    return entry.items.any { entryMatchesQuery(it, q) }
  }
  return false
}

/**
 * Tab 3 — Routines screen with always-visible search, tag filter sheet,
 * zone-by-zone accordion summary, tap-to-edit on card/accordion, Undo Snackbar,
 * and dynamic FAB ("New Routine" / "Start routine" when expanded).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutinesScreen(
  repository: WorkoutRepositoryV2,
  settings: TimerSettings,
  sessionController: TimerSessionController,
  onNavigateToActiveTimer: () -> Unit,
  onCreateRoutine: () -> Unit,
  onEditRoutine: (String) -> Unit,
) {
  val routines by repository.routines.collectAsStateWithLifecycle(initialValue = emptyList())
  val tags by repository.groupTypes.collectAsStateWithLifecycle(initialValue = emptyList())
  val scope = rememberCoroutineScope()
  val resources = LocalResources.current
  val snackbar = rememberReplacingSnackbarController()

  var query by remember { mutableStateOf("") }
  var filters by remember { mutableStateOf(SavedItemsFilterState()) }
  var showFilterSheet by remember { mutableStateOf(false) }
  var expandedRoutineId by remember { mutableStateOf<String?>(null) }

  val evalOpts = remember(settings.skipFinalRestOnLastSet, settings.skipNestedPrepAndCooldown) {
    TreeEvalOptions(
      skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
      skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
    )
  }

  val filtered = remember(routines, query, filters.tagIds) {
    val q = query.trim().lowercase()
    routines.filter { r ->
      if (filters.tagIds.isNotEmpty()) {
        val rTags = r.tagIds.orEmpty()
        if (rTags.none { it in filters.tagIds }) return@filter false
      }
      if (q.isEmpty()) return@filter true
      r.name.lowercase().contains(q) ||
        (r.startItems + r.mainItems + r.endItems).any { entryMatchesQuery(it, q) }
    }
  }

  LaunchedEffect(filtered, expandedRoutineId) {
    if (expandedRoutineId != null && filtered.none { it.id == expandedRoutineId }) {
      expandedRoutineId = null
    }
  }

  val expandedRoutine = filtered.firstOrNull { it.id == expandedRoutineId }

  fun playRoutine(routine: Routine) {
    scope.launch {
      runCatching {
        expandRoutine(
          routine,
          ExpanderOptions(
            skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
            skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
            resolveName = { k -> resolveDefaultNameKey(resources, k) },
          ),
        )
      }.onSuccess { workout ->
        if (sessionController.startWorkout(workout, forceReplace = true) is StartResultV2.Started) {
          onNavigateToActiveTimer()
        }
      }.onFailure {
        snackbar.showError(
          resources.getString(R.string.routine_max_steps_error, MAX_EXPANDED_STEPS),
        )
      }
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { UndoSnackbarHost(snackbar.hostState) },
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.tab_groups),
            style = MaterialTheme.typography.headlineSmall,
          )
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
        ),
      )
    },
    floatingActionButton = {
      ExtendedFloatingActionButton(
        onClick = {
          if (expandedRoutine != null) playRoutine(expandedRoutine) else onCreateRoutine()
        },
        icon = {
          Icon(
            if (expandedRoutine != null) Icons.Rounded.PlayArrow else Icons.Rounded.Add,
            contentDescription = null,
          )
        },
        text = {
          Text(
            stringResource(
              if (expandedRoutine != null) R.string.start_routine_cta else R.string.action_new_group,
            ),
          )
        },
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Always-visible search + tag filter button
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text(stringResource(R.string.groups_search_placeholder)) },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = if (query.isNotEmpty()) {
            {
              IconButton(onClick = { query = "" }) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear))
              }
            }
          } else {
            null
          },
          singleLine = true,
          shape = CircleShape,
          modifier = Modifier.weight(1f),
        )
        Surface(
          onClick = { showFilterSheet = true },
          shape = CircleShape,
          color = if (filters.tagIds.isNotEmpty()) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          modifier = Modifier.size(52.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            BadgedBox(
              badge = {
                if (filters.tagIds.isNotEmpty()) {
                  Badge { Text(filters.tagIds.size.toString()) }
                }
              },
            ) {
              Icon(
                Icons.Rounded.FilterList,
                contentDescription = stringResource(R.string.routines_filter_cd),
                tint = if (filters.tagIds.isNotEmpty()) {
                  MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                  MaterialTheme.colorScheme.onSurface
                },
              )
            }
          }
        }
      }

      if (filtered.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxSize().padding(32.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = if (query.isNotBlank() || filters.tagIds.isNotEmpty()) {
                stringResource(R.string.groups_no_matches, query)
              } else {
                stringResource(R.string.groups_empty_title)
              },
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (query.isBlank() && filters.tagIds.isEmpty()) {
              Text(
                text = stringResource(R.string.groups_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 96.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(filtered, key = { it.id }) { routine ->
            val expanded = expandedRoutineId == routine.id
            RoutineCard(
              routine = routine,
              allTags = tags,
              evalOpts = evalOpts,
              expanded = expanded,
              onToggleExpand = { expandedRoutineId = if (expanded) null else routine.id },
              onEdit = { onEditRoutine(routine.id) },
              onPlay = { playRoutine(routine) },
              onDuplicate = {
                val suffix = resources.getString(R.string.groups_copy_suffix)
                scope.launch {
                  val created = repository.duplicateRoutine(routine.id, suffix)
                  if (created != null) {
                    snackbar.show(
                      message = resources.getString(R.string.item_duplicated_snackbar, routine.name),
                      actionLabel = resources.getString(R.string.action_undo),
                      duration = SnackbarDuration.Short,
                    ) {
                      repository.deleteRoutine(created.id)
                      if (expandedRoutineId == created.id) expandedRoutineId = null
                    }
                  }
                }
              },
              onDelete = {
                scope.launch {
                  repository.deleteRoutine(routine.id)
                  if (expandedRoutineId == routine.id) expandedRoutineId = null
                  snackbar.show(
                    message = resources.getString(R.string.routine_deleted_snackbar, routine.name),
                    actionLabel = resources.getString(R.string.action_undo),
                    duration = SnackbarDuration.Short,
                  ) {
                    repository.saveRoutine(routine)
                  }
                }
              },
            )
          }
        }
      }
    }
  }

  if (showFilterSheet) {
    SavedFilterSheet(
      title = stringResource(R.string.routines_filter_title),
      tags = tags,
      state = filters,
      resultCount = filtered.size,
      tagsOnly = true,
      onStateChange = { filters = it },
      onDismiss = { showFilterSheet = false },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineCard(
  routine: Routine,
  allTags: List<GroupTypeDefinition>,
  evalOpts: TreeEvalOptions,
  expanded: Boolean,
  onToggleExpand: () -> Unit,
  onEdit: () -> Unit,
  onPlay: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
) {
  val totalSec = remember(routine, evalOpts) { computeRoutineDurationSeconds(routine, evalOpts) }
  val isEst = remember(routine, evalOpts) { hasEstimatedRoutineDuration(routine, evalOpts) }
  val totalItems = routine.startItems.size + routine.mainItems.size + routine.endItems.size
  val routineTags = allTags.filter { it.id in routine.tagIds.orEmpty() }

  Surface(
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = Modifier.fillMaxWidth().clickable { onEdit() },
  ) {
    Column(
      modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        val routineIcon = resolveRoutineIconName(routine)
        if (!routine.iconEmoji.isNullOrBlank() || routineIcon != "none") {
          val firstTagTokens = routineTags.firstOrNull()?.colorKey?.visualTokens()
          val badgeBg = firstTagTokens?.container ?: MaterialTheme.colorScheme.surfaceContainerHigh
          val badgeTint = firstTagTokens?.onContainer ?: MaterialTheme.colorScheme.onSurface
          Surface(
            shape = CircleShape,
            color = badgeBg,
            modifier = Modifier.size(40.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              BlockVisualBadge(routineIcon, routine.iconEmoji, tint = badgeTint, iconSize = 20.dp)
            }
          }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = routine.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val meta = buildString {
            if (routine.rounds > 1) {
              append("${stringResource(R.string.groups_zone_meta_rounds, routine.rounds)} • ")
            }
            append("${stringResource(R.string.groups_zone_meta_items, totalItems)} • ")
            append(formatEstimatedDurationSeconds(totalSec, isEst))
          }
          Text(
            text = meta,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onPlay) {
          Icon(
            Icons.Rounded.PlayArrow,
            contentDescription = stringResource(R.string.groups_play_cd, routine.name),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
        // Large 48dp chevron for accordion summary
        IconButton(
          onClick = onToggleExpand,
          modifier = Modifier.size(48.dp),
        ) {
          Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = stringResource(
              if (expanded) R.string.routine_collapse_cd else R.string.routine_expand_cd,
              routine.name,
            ),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(26.dp),
          )
        }
      }

      if (routineTags.isNotEmpty()) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          routineTags.forEach { tag ->
            val tokens = tag.colorKey.visualTokens()
            Surface(shape = CircleShape, color = tokens.container) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(tokens.accent))
                Text(
                  text = resolveGroupTypeLabel(tag),
                  style = MaterialTheme.typography.labelSmall,
                  color = tokens.onContainer,
                )
              }
            }
          }
        }
      }

      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(end = 8.dp, top = 4.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
          ZoneSummary(stringResource(R.string.zone_start_title), routine.startItems, evalOpts)
          ZoneSummary(
            if (routine.rounds > 1) stringResource(R.string.zone_main_title, routine.rounds)
            else stringResource(R.string.zone_main_title_single),
            routine.mainItems,
            evalOpts,
          )
          ZoneSummary(stringResource(R.string.zone_end_title), routine.endItems, evalOpts)
        }
      }

      // Bottom-right actions: duplicate, delete
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        IconButton(onClick = onDuplicate, modifier = Modifier.size(38.dp)) {
          Icon(
            Icons.Rounded.ContentCopy,
            contentDescription = stringResource(R.string.action_duplicate),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(38.dp)) {
          Icon(
            Icons.Rounded.Delete,
            contentDescription = stringResource(R.string.action_delete),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ZoneSummary(
  title: String,
  items: List<RoutineEntry>,
  evalOpts: TreeEvalOptions,
) {
  if (items.isEmpty()) return
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(
      text = title,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.primary,
    )
    items.forEach { entry ->
      val dur = computeLibraryItemDurationSeconds(entry, evalOpts)
      val est = hasEstimatedLibraryItemDuration(entry, evalOpts)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          val entryIconName = when (entry) {
            is TimeBlockV2 -> entry.iconName
            is WorkoutGroup -> resolveGroupIconName(entry)
          }
          val entryIconEmoji = when (entry) {
            is TimeBlockV2 -> entry.iconEmoji
            is WorkoutGroup -> entry.iconEmoji
          }
          if (!entryIconEmoji.isNullOrBlank() || entryIconName != "none") {
            val tint = when (entry) {
              is TimeBlockV2 -> resolveBlockType(entry.typeId).colorKey.visualTokens().accent
              is WorkoutGroup -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            BlockVisualBadge(entryIconName, entryIconEmoji, tint = tint, iconSize = 15.dp, emojiSize = 13.sp)
          }
          Text(
            text = resolveLibraryItemDisplayName(entry).ifBlank { stringResource(R.string.phase_time_block) },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = buildString {
            if (entry is WorkoutGroup && entry.sets > 1) append("×${entry.sets} • ")
            if (entry is TimeBlockV2 && entry.targetReps != null) {
              append("${entry.targetReps} reps • ")
            }
            append(formatEstimatedDurationSeconds(dur, est))
          },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
