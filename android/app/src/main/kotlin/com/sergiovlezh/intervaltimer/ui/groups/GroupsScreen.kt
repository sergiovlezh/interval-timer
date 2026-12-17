package com.sergiovlezh.intervaltimer.ui.groups

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepository
import com.sergiovlezh.intervaltimer.domain.engine.StartResult
import com.sergiovlezh.intervaltimer.domain.engine.WorkoutExpander
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.model.ExerciseTimer
import com.sergiovlezh.intervaltimer.domain.model.ExpandedWorkout
import com.sergiovlezh.intervaltimer.domain.model.RoutineGroup
import com.sergiovlezh.intervaltimer.domain.model.TimeBlock
import com.sergiovlezh.intervaltimer.service.TimerSessionController
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerTheme
import com.sergiovlezh.intervaltimer.ui.theme.IntervalTimerThemeTokens
import kotlinx.coroutines.launch

@Composable
fun GroupsScreen(
  groups: List<RoutineGroup>,
  skipFinalRestOnLastSet: Boolean,
  workoutRepository: WorkoutRepository,
  sessionController: TimerSessionController,
  onNavigateToActiveTimer: () -> Unit,
  onCreateGroup: () -> Unit,
  onEditGroup: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val copySuffix = stringResource(R.string.groups_copy_suffix)

  var pendingDeleteGroup by remember { mutableStateOf<RoutineGroup?>(null) }
  var pendingReplaceWorkout by remember { mutableStateOf<ExpandedWorkout?>(null) }
  var pendingPermissionWorkout by remember { mutableStateOf<ExpandedWorkout?>(null) }
  var requestedNotificationsOnce by remember { mutableStateOf(false) }

  fun launchGroupWorkout(workout: ExpandedWorkout) {
    when (sessionController.startWorkout(workout, forceReplace = false)) {
      is StartResult.Started -> onNavigateToActiveTimer()
      is StartResult.ActiveSessionConflict -> pendingReplaceWorkout = workout
    }
  }

  val notificationLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) {
    pendingPermissionWorkout?.let { workout ->
      pendingPermissionWorkout = null
      launchGroupWorkout(workout)
    }
  }

  fun startGroup(group: RoutineGroup) {
    val workout = WorkoutExpander.expand(group, skipFinalRestOnLastSet = skipFinalRestOnLastSet)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !requestedNotificationsOnce) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        requestedNotificationsOnce = true
        pendingPermissionWorkout = workout
        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        return
      }
    }
    launchGroupWorkout(workout)
  }

  GroupsScreenContent(
    groups = groups,
    skipFinalRestOnLastSet = skipFinalRestOnLastSet,
    onPlayGroup = ::startGroup,
    onCreateGroup = onCreateGroup,
    onEditGroup = onEditGroup,
    onDuplicateGroup = { group ->
      scope.launch {
        workoutRepository.duplicateGroup(group.id, copySuffix = copySuffix)
      }
    },
    onTogglePin = { group ->
      scope.launch {
        workoutRepository.setGroupPinned(group.id, !group.pinnedToQuickAccess)
      }
    },
    onDeleteGroupRequest = { group -> pendingDeleteGroup = group },
    modifier = modifier,
  )

  val deleteTarget = pendingDeleteGroup
  if (deleteTarget != null) {
    AlertDialog(
      onDismissRequest = { pendingDeleteGroup = null },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = { Text(stringResource(R.string.groups_delete_title)) },
      text = { Text(stringResource(R.string.groups_delete_message, deleteTarget.name)) },
      dismissButton = {
        TextButton(onClick = { pendingDeleteGroup = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
      confirmButton = {
        Button(
          onClick = {
            pendingDeleteGroup = null
            scope.launch { workoutRepository.deleteGroup(deleteTarget.id) }
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
          ),
        ) {
          Text(stringResource(R.string.action_delete))
        }
      },
    )
  }

  val replaceWorkout = pendingReplaceWorkout
  if (replaceWorkout != null) {
    val activeTitle = sessionController.state.collectAsStateWithLifecycle().value.workout?.title
      ?.takeIf { it.isNotBlank() } ?: stringResource(R.string.quick_timer_default_name)
    AlertDialog(
      onDismissRequest = { pendingReplaceWorkout = null },
      containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      title = { Text(stringResource(R.string.replace_timer_title)) },
      text = { Text(stringResource(R.string.replace_timer_message, activeTitle)) },
      dismissButton = {
        TextButton(onClick = { pendingReplaceWorkout = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
      confirmButton = {
        Button(
          onClick = {
            pendingReplaceWorkout = null
            if (sessionController.startWorkout(replaceWorkout, forceReplace = true) is StartResult.Started) {
              onNavigateToActiveTimer()
            }
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
        ) {
          Text(stringResource(R.string.replace_timer_confirm))
        }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GroupsScreenContent(
  groups: List<RoutineGroup>,
  skipFinalRestOnLastSet: Boolean,
  onPlayGroup: (RoutineGroup) -> Unit,
  onCreateGroup: () -> Unit,
  onEditGroup: (String) -> Unit,
  onDuplicateGroup: (RoutineGroup) -> Unit,
  onTogglePin: (RoutineGroup) -> Unit,
  onDeleteGroupRequest: (RoutineGroup) -> Unit,
  modifier: Modifier = Modifier,
) {
  var searchVisible by remember { mutableStateOf(false) }
  var searchQuery by remember { mutableStateOf("") }
  var expandedGroupId by remember { mutableStateOf<String?>(null) }

  val filteredGroups = remember(groups, searchQuery) {
    val q = searchQuery.trim()
    if (q.isEmpty()) {
      groups
    } else {
      groups.filter { group ->
        group.name.contains(q, ignoreCase = true) ||
          group.items.any { it.name.contains(q, ignoreCase = true) }
      }
    }
  }
  val expandedGroup = filteredGroups.firstOrNull { it.id == expandedGroupId }

  Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      TopAppBar(
        title = {
          Text(
            text = stringResource(R.string.tab_groups),
            style = MaterialTheme.typography.headlineSmall,
          )
        },
        actions = {
          FilledTonalIconButton(
            onClick = {
              if (searchVisible) {
                searchVisible = false
                searchQuery = ""
              } else {
                searchVisible = true
              }
            },
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              contentColor = MaterialTheme.colorScheme.onSurface,
            ),
          ) {
            Icon(
              imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
              contentDescription = stringResource(R.string.groups_search_cd),
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.background,
          titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
      )

      AnimatedVisibility(visible = searchVisible) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text(stringResource(R.string.groups_search_placeholder)) },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = if (searchQuery.isNotEmpty()) {
            {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear))
              }
            }
          } else {
            null
          },
          singleLine = true,
          shape = CircleShape,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        )
      }

      if (filteredGroups.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
          ) {
            Column(
              modifier = Modifier.padding(24.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = if (groups.isEmpty()) {
                  stringResource(R.string.groups_empty_title)
                } else {
                  stringResource(R.string.groups_no_matches, searchQuery.trim())
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
              if (groups.isEmpty()) {
                Text(
                  text = stringResource(R.string.groups_empty_subtitle),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          items(filteredGroups, key = { it.id }) { group ->
            val totalSeconds = remember(group, skipFinalRestOnLastSet) {
              WorkoutExpander.expand(group, skipFinalRestOnLastSet).totalDurationSeconds
            }
            val isExpanded = expandedGroupId == group.id
            GroupAccordionCard(
              group = group,
              totalSeconds = totalSeconds,
              expanded = isExpanded,
              onToggleExpand = {
                expandedGroupId = if (isExpanded) null else group.id
              },
              onPlay = { onPlayGroup(group) },
              onEdit = { onEditGroup(group.id) },
              onDuplicate = { onDuplicateGroup(group) },
              onTogglePin = { onTogglePin(group) },
              onDelete = { onDeleteGroupRequest(group) },
            )
          }
        }
      }
    }

    ExtendedFloatingActionButton(
      onClick = {
        if (expandedGroup != null) {
          onPlayGroup(expandedGroup)
        } else {
          onCreateGroup()
        }
      },
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(16.dp),
      shape = CircleShape,
      containerColor = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      icon = {
        Icon(
          imageVector = if (expandedGroup != null) Icons.Rounded.PlayArrow else Icons.Rounded.Add,
          contentDescription = null,
        )
      },
      text = {
        if (expandedGroup != null) {
          val totalSec = WorkoutExpander.expand(expandedGroup, skipFinalRestOnLastSet).totalDurationSeconds
          Text(
            text = stringResource(R.string.start_with_duration, formatDurationSeconds(totalSec)),
            style = MaterialTheme.typography.labelLarge,
          )
        } else {
          Text(
            text = stringResource(R.string.action_new_group),
            style = MaterialTheme.typography.labelLarge,
          )
        }
      },
    )
  }
}

@Composable
private fun GroupAccordionCard(
  group: RoutineGroup,
  totalSeconds: Int,
  expanded: Boolean,
  onToggleExpand: () -> Unit,
  onPlay: () -> Unit,
  onEdit: () -> Unit,
  onDuplicate: () -> Unit,
  onTogglePin: () -> Unit,
  onDelete: () -> Unit,
) {
  val phaseColors = IntervalTimerThemeTokens.phaseColors
  val mono = IntervalTimerThemeTokens.monoTypography
  val exerciseCount = group.items.count { it is ExerciseTimer }
  val blockCount = group.items.count { it is TimeBlock }
  var menuOpen by remember { mutableStateOf(false) }

  Card(
    onClick = onToggleExpand,
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    border = if (expanded) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)) else null,
    colors = CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = group.name,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (group.pinnedToQuickAccess) {
              Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
              )
            }
          }

          val meta = if (blockCount > 0) {
            stringResource(R.string.groups_card_meta_mixed, group.rounds, exerciseCount, blockCount)
          } else {
            stringResource(R.string.groups_card_meta_exercises, group.rounds, exerciseCount)
          }
          Text(
            text = meta,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(top = 4.dp),
          ) {
            Text(
              text = formatDurationSeconds(totalSeconds),
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              style = mono.monoSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }

        Row(
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          FilledTonalIconButton(
            onClick = onPlay,
            modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledTonalIconButtonColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          ) {
            Icon(
              imageVector = Icons.Rounded.PlayArrow,
              contentDescription = stringResource(R.string.groups_play_cd, group.name),
            )
          }

          Box {
            IconButton(onClick = { menuOpen = true }) {
              Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.groups_more_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            DropdownMenu(
              expanded = menuOpen,
              onDismissRequest = { menuOpen = false },
            ) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.action_edit)) },
                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                onClick = {
                  menuOpen = false
                  onEdit()
                },
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.action_duplicate)) },
                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                onClick = {
                  menuOpen = false
                  onDuplicate()
                },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    stringResource(
                      if (group.pinnedToQuickAccess) R.string.groups_unpin else R.string.groups_pin
                    )
                  )
                },
                leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                onClick = {
                  menuOpen = false
                  onTogglePin()
                },
              )
              DropdownMenuItem(
                text = {
                  Text(
                    text = stringResource(R.string.action_delete),
                    color = MaterialTheme.colorScheme.error,
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                  )
                },
                onClick = {
                  menuOpen = false
                  onDelete()
                },
              )
            }
          }
        }
      }

      AnimatedVisibility(visible = expanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHigh)
          var exNum = 0
          group.items.take(4).forEach { item ->
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                when (item) {
                  is TimeBlock -> {
                    Row(
                      modifier = Modifier.weight(1f),
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Box(
                        modifier = Modifier
                          .size(8.dp)
                          .clip(CircleShape)
                          .background(phaseColors.timeBlock),
                      )
                      Text(
                        text = item.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Text(
                      text = formatDurationSeconds(item.durationSeconds),
                      style = mono.monoSmall,
                      color = phaseColors.timeBlock,
                    )
                  }
                  is ExerciseTimer -> {
                    exNum += 1
                    Text(
                      text = "$exNum. ${item.name}",
                      modifier = Modifier.weight(1f),
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = stringResource(
                        R.string.group_item_sets_summary,
                        item.sets,
                        formatDurationSeconds(item.workSeconds),
                        formatDurationSeconds(item.restSeconds),
                      ),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (group.items.size > 4) {
              Text(
                text = stringResource(R.string.group_more_items, group.items.size - 4),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              Spacer(Modifier.size(1.dp))
            }
            FilledTonalButton(
              onClick = onEdit,
              shape = CircleShape,
            ) {
              Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.size(6.dp))
              Text(stringResource(R.string.groups_edit_cta))
            }
          }
        }
      }
    }
  }
}

@Preview(showBackground = true)
@Composable
private fun GroupsScreenPreview() {
  IntervalTimerTheme {
    GroupsScreenContent(
      groups = listOf(
        RoutineGroup(
          id = "g-1",
          name = "Full Body A",
          rounds = 1,
          pinnedToQuickAccess = true,
          items = listOf(
            TimeBlock(id = "b-1", name = "Warm-up", durationSeconds = 180),
            ExerciseTimer(id = "e-1", name = "Barbell Squat", sets = 3, workSeconds = 60, restSeconds = 60),
          ),
        )
      ),
      skipFinalRestOnLastSet = true,
      onPlayGroup = {},
      onCreateGroup = {},
      onEditGroup = {},
      onDuplicateGroup = {},
      onTogglePin = {},
      onDeleteGroupRequest = {},
    )
  }
}
