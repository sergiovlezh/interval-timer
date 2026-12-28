package com.sergiovlezh.intervaltimer.ui.saved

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.data.repository.PinResult
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepositoryV2
import com.sergiovlezh.intervaltimer.domain.engine.ExpanderOptions
import com.sergiovlezh.intervaltimer.domain.engine.SavedItemsFilterState
import com.sergiovlezh.intervaltimer.domain.engine.StartResultV2
import com.sergiovlezh.intervaltimer.domain.engine.TreeEvalOptions
import com.sergiovlezh.intervaltimer.domain.engine.computeLibraryItemDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.countActiveSavedFilters
import com.sergiovlezh.intervaltimer.domain.engine.expandLibraryItem
import com.sergiovlezh.intervaltimer.domain.engine.filterLibraryItems
import com.sergiovlezh.intervaltimer.domain.engine.formatEstimatedDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.hasEstimatedLibraryItemDuration
import com.sergiovlezh.intervaltimer.domain.engine.isCompoundGroup
import com.sergiovlezh.intervaltimer.domain.engine.isQuickBuilderCompatible
import com.sergiovlezh.intervaltimer.domain.engine.resolveBlockType
import com.sergiovlezh.intervaltimer.domain.engine.resolveGroupIconName
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.MAX_EXPANDED_STEPS
import com.sergiovlezh.intervaltimer.domain.model.MAX_QUICK_ACCESS_TIMERS
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import com.sergiovlezh.intervaltimer.service.TimerSessionController
import com.sergiovlezh.intervaltimer.ui.components.PinToggleIconButton
import com.sergiovlezh.intervaltimer.ui.components.SavedFilterSheet
import com.sergiovlezh.intervaltimer.ui.components.UndoSnackbarHost
import com.sergiovlezh.intervaltimer.ui.components.rememberReplacingSnackbarController
import com.sergiovlezh.intervaltimer.ui.components.resolveDefaultNameKey
import com.sergiovlezh.intervaltimer.ui.components.resolveGroupTypeLabel
import com.sergiovlezh.intervaltimer.ui.components.resolveLibraryItemDisplayName
import com.sergiovlezh.intervaltimer.ui.components.visualTokens
import com.sergiovlezh.intervaltimer.ui.groups.BlockVisualBadge
import kotlinx.coroutines.launch

/** Tab 2 — Unified Saved catalog (no sub-tabs), search + filter sheet, tap-to-edit, Undo Snackbar. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SavedScreen(
  repository: WorkoutRepositoryV2,
  settings: TimerSettings,
  sessionController: TimerSessionController,
  onNavigateToActiveTimer: () -> Unit,
  onCreateSimpleBlock: () -> Unit,
  onEditSimpleBlock: (String) -> Unit,
  onCreateGroup: (isCompound: Boolean) -> Unit,
  onEditGroup: (String) -> Unit,
) {
  val library by repository.library.collectAsStateWithLifecycle(initialValue = emptyList())
  val tags by repository.groupTypes.collectAsStateWithLifecycle(initialValue = emptyList())
  val scope = rememberCoroutineScope()
  val resources = LocalResources.current
  val configuration = LocalConfiguration.current
  val snackbar = rememberReplacingSnackbarController()

  var query by remember { mutableStateOf("") }
  var filters by remember { mutableStateOf(SavedItemsFilterState()) }
  var showFilterSheet by remember { mutableStateOf(false) }
  var showNewSheet by remember { mutableStateOf(false) }

  val evalOpts = remember(settings.skipFinalRestOnLastSet, settings.skipNestedPrepAndCooldown) {
    TreeEvalOptions(
      skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
      skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
    )
  }

  val getDisplayName: (LibraryItem) -> String = remember(resources, configuration) {
    { item -> resolveLibraryItemDisplayName(resources, item) }
  }

  val filtered = remember(library, filters, query, getDisplayName) {
    filterLibraryItems(library, filters, query, getDisplayName)
  }
  val activeFilterCount = countActiveSavedFilters(filters)

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { UndoSnackbarHost(snackbar.hostState) },
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.tab_saved),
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
        onClick = { showNewSheet = true },
        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
        text = { Text(stringResource(R.string.library_new_cta)) },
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
      // Search + inline Filter button
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text(stringResource(R.string.library_search_placeholder)) },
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
          color = if (activeFilterCount > 0) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          modifier = Modifier.size(52.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            BadgedBox(
              badge = {
                if (activeFilterCount > 0) {
                  Badge { Text(activeFilterCount.toString()) }
                }
              },
            ) {
              Icon(
                Icons.Rounded.FilterList,
                contentDescription = stringResource(R.string.library_filter_cd),
                tint = if (activeFilterCount > 0) {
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
              text = stringResource(R.string.library_empty_title),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.library_empty_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 96.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(filtered, key = { it.id }) { item ->
            SavedItemCard(
              item = item,
              displayName = getDisplayName(item).ifBlank { stringResource(R.string.phase_time_block) },
              allTags = tags,
              evalOpts = evalOpts,
              onEdit = {
                when (item) {
                  is TimeBlockV2 -> onEditSimpleBlock(item.id)
                  is WorkoutGroup -> onEditGroup(item.id)
                }
              },
              onPlay = {
                scope.launch {
                  runCatching {
                    expandLibraryItem(
                      item,
                      ExpanderOptions(
                        skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
                        skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
                        resolveName = { k -> resolveDefaultNameKey(resources, k) },
                      ),
                    )
                  }.onSuccess { workout ->
                    repository.touchLibraryItemUsed(item.id)
                    if (sessionController.startWorkout(workout, forceReplace = true) is StartResultV2.Started) {
                      onNavigateToActiveTimer()
                    }
                  }.onFailure {
                    snackbar.showError(
                      resources.getString(R.string.routine_max_steps_error, MAX_EXPANDED_STEPS),
                    )
                  }
                }
              },
              onTogglePin = if (item is WorkoutGroup && (item.pinnedToQuickAccess || isQuickBuilderCompatible(item))) {
                {
                  val label = getDisplayName(item)
                  val nextPinned = !item.pinnedToQuickAccess
                  scope.launch {
                    when (repository.setLibraryItemPinned(item.id, nextPinned)) {
                      PinResult.Ok -> {
                        snackbar.show(
                          message = resources.getString(
                            if (nextPinned) R.string.timer_pinned_snackbar else R.string.timer_unpinned_snackbar,
                            label,
                          ),
                          actionLabel = resources.getString(R.string.action_undo),
                          duration = SnackbarDuration.Short,
                        ) {
                          repository.setLibraryItemPinned(item.id, !nextPinned)
                        }
                      }
                      PinResult.LimitReached -> {
                        snackbar.showError(
                          resources.getString(R.string.timer_pin_limit_snackbar, MAX_QUICK_ACCESS_TIMERS),
                        )
                      }
                      else -> Unit
                    }
                  }
                }
              } else {
                null
              },
              onDuplicate = {
                val baseName = getDisplayName(item)
                val label = baseName.ifBlank { resources.getString(R.string.phase_time_block) }
                val copySuffix = resources.getString(R.string.groups_copy_suffix)
                scope.launch {
                  val created = repository.duplicateLibraryItem(item.id, baseName, copySuffix)
                  if (created != null) {
                    snackbar.show(
                      message = resources.getString(R.string.item_duplicated_snackbar, label),
                      actionLabel = resources.getString(R.string.action_undo),
                      duration = SnackbarDuration.Short,
                    ) {
                      repository.deleteLibraryItem(created.id)
                    }
                  }
                }
              },
              onDelete = {
                val label = getDisplayName(item).ifBlank { resources.getString(R.string.phase_time_block) }
                scope.launch {
                  repository.deleteLibraryItem(item.id)
                  snackbar.show(
                    message = resources.getString(R.string.timer_deleted_snackbar, label),
                    actionLabel = resources.getString(R.string.action_undo),
                    duration = SnackbarDuration.Short,
                  ) {
                    repository.saveLibraryItem(item)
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
      title = stringResource(R.string.filter_drawer_title),
      tags = tags,
      state = filters,
      resultCount = filtered.size,
      onStateChange = { filters = it },
      onDismiss = { showFilterSheet = false },
    )
  }

  if (showNewSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { showNewSheet = false },
      sheetState = sheetState,
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = stringResource(R.string.library_new_cta),
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.padding(bottom = 4.dp),
        )
        // Exact required order: Simple block, Group, Compound group
        NewItemOptionCard(
          icon = Icons.Rounded.Timer,
          title = stringResource(R.string.item_kind_block),
          desc = stringResource(R.string.template_block_desc),
          onClick = {
            showNewSheet = false
            onCreateSimpleBlock()
          },
        )
        NewItemOptionCard(
          icon = Icons.Rounded.FitnessCenter,
          title = stringResource(R.string.item_kind_group),
          desc = stringResource(R.string.template_exercise_desc),
          onClick = {
            showNewSheet = false
            onCreateGroup(false)
          },
        )
        NewItemOptionCard(
          icon = Icons.Rounded.Layers,
          title = stringResource(R.string.item_kind_compound),
          desc = stringResource(R.string.template_compound_desc),
          onClick = {
            showNewSheet = false
            onCreateGroup(true)
          },
        )
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedItemCard(
  item: LibraryItem,
  displayName: String,
  allTags: List<GroupTypeDefinition>,
  evalOpts: TreeEvalOptions,
  onEdit: () -> Unit,
  onPlay: () -> Unit,
  onTogglePin: (() -> Unit)?,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
) {
  val durationSec = remember(item, evalOpts) { computeLibraryItemDurationSeconds(item, evalOpts) }
  val isEst = remember(item, evalOpts) { hasEstimatedLibraryItemDuration(item, evalOpts) }
  val kindLabel = stringResource(
    when (item) {
      is TimeBlockV2 -> R.string.item_kind_block
      is WorkoutGroup -> if (isCompoundGroup(item)) R.string.item_kind_compound else R.string.item_kind_group
    },
  )
  val itemTags = when (item) {
    is WorkoutGroup -> allTags.filter { it.id in item.tagIds }
    is TimeBlockV2 -> allTags.filter { it.id in item.tagIds }
  }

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
        val badgeIconName = when (item) {
          is TimeBlockV2 -> item.iconName
          is WorkoutGroup -> resolveGroupIconName(item)
        }
        val badgeIconEmoji = when (item) {
          is TimeBlockV2 -> item.iconEmoji
          is WorkoutGroup -> item.iconEmoji
        }
        if (!badgeIconEmoji.isNullOrBlank() || badgeIconName != "none") {
          val firstTagTokens = itemTags.firstOrNull()?.colorKey?.visualTokens()
          val badgeBg = firstTagTokens?.container ?: MaterialTheme.colorScheme.surfaceContainerHigh
          val badgeTint = when {
            item is TimeBlockV2 -> resolveBlockType(item.typeId).colorKey.visualTokens().accent
            firstTagTokens != null -> firstTagTokens.onContainer
            else -> MaterialTheme.colorScheme.onSurface
          }
          Surface(
            shape = CircleShape,
            color = badgeBg,
            modifier = Modifier.size(40.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              BlockVisualBadge(badgeIconName, badgeIconEmoji, tint = badgeTint, iconSize = 20.dp)
            }
          }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = displayName,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          val meta = buildString {
            if (item is WorkoutGroup && item.sets > 1) {
              append("${stringResource(R.string.chip_sets_count, item.sets)} • ")
            }
            if (item is TimeBlockV2 && item.targetReps != null && item.targetReps >= 1) {
              append("${stringResource(R.string.reps_badge, item.targetReps)} • ")
            }
            append(formatEstimatedDurationSeconds(durationSec, isEst))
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
            contentDescription = stringResource(R.string.groups_play_cd, displayName),
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }

      // Chips row: structural kind + tags
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = kindLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
        itemTags.forEach { tag ->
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

      // Bottom-right actions: pin/unpin, duplicate, delete
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        if (onTogglePin != null && item is WorkoutGroup) {
          PinToggleIconButton(
            pinned = item.pinnedToQuickAccess,
            contentDescription = stringResource(
              if (item.pinnedToQuickAccess) R.string.library_unpin_cd else R.string.library_pin_cd,
              displayName,
            ),
            onClick = onTogglePin,
            buttonSize = 38.dp,
            iconSize = 18.dp,
          )
        }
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
private fun NewItemOptionCard(
  icon: ImageVector,
  title: String,
  desc: String,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(40.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}
