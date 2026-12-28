package com.sergiovlezh.intervaltimer.ui.editors

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.MAX_DURATION_SECONDS
import com.sergiovlezh.intervaltimer.domain.engine.TreeEvalOptions
import com.sergiovlezh.intervaltimer.domain.engine.computeGroupDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.formatEstimatedDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.hasEstimatedGroupDuration
import com.sergiovlezh.intervaltimer.domain.engine.isCompoundGroup
import com.sergiovlezh.intervaltimer.domain.engine.isManualBlock
import com.sergiovlezh.intervaltimer.domain.engine.resolveBlockType
import com.sergiovlezh.intervaltimer.domain.engine.resolveGroupIconName
import com.sergiovlezh.intervaltimer.domain.engine.validateWorkoutGroup
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_COOLDOWN
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_PREP
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_COMPOUND_ICON
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_GROUP_ICON
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import com.sergiovlezh.intervaltimer.ui.components.BlockEditorDialog
import com.sergiovlezh.intervaltimer.ui.components.BlockIconPicker
import com.sergiovlezh.intervaltimer.ui.components.BlockIconSelection
import com.sergiovlezh.intervaltimer.ui.components.CompactTagSelector
import com.sergiovlezh.intervaltimer.ui.components.DurationPickerDialog
import com.sergiovlezh.intervaltimer.ui.components.EditorSavePillButton
import com.sergiovlezh.intervaltimer.ui.components.EditorSummaryHeader
import com.sergiovlezh.intervaltimer.ui.components.ReorderableColumn
import com.sergiovlezh.intervaltimer.ui.components.blockTypeLabelRes
import com.sergiovlezh.intervaltimer.ui.components.visualTokens
import com.sergiovlezh.intervaltimer.ui.groups.BlockVisualBadge
import java.util.UUID

/**
 * Full-screen editor for Level-1 Group, Level-1 Compound Group, and Level-2 Subgroup.
 * Shows parent name as TopAppBar subtitle at depth 2 (no breadcrumb).
 * Places Preparation ABOVE Sets, supports drag-and-drop from the left handle,
 * and hides Level-2 start/end blocks when `skipNestedPrepAndCooldown` is enabled.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupNodeEditorScreen(
  group: WorkoutGroup,
  depth: Int,
  parentName: String?,
  allTags: List<GroupTypeDefinition>,
  skipFinalRestOnLastSet: Boolean,
  skipNestedPrepAndCooldown: Boolean,
  onChange: (WorkoutGroup) -> Unit,
  onBack: () -> Unit,
  onSave: () -> Unit,
  onDrillIntoSubGroup: (String) -> Unit,
  onAddSubGroup: () -> Unit,
  showTags: Boolean = depth == 1,
  onCreateTag: (GroupTypeDefinition) -> Unit = {},
) {
  val evalOpts = remember(skipFinalRestOnLastSet, skipNestedPrepAndCooldown) {
    TreeEvalOptions(
      skipFinalRestOnLastSet = skipFinalRestOnLastSet,
      skipNestedPrepAndCooldown = skipNestedPrepAndCooldown,
    )
  }
  val compound = depth == 1 && isCompoundGroup(group)
  val hideStartEnd = depth == 2 && skipNestedPrepAndCooldown
  val totalSec = remember(group, evalOpts, depth) {
    computeGroupDurationSeconds(group, evalOpts, depth)
  }
  val isEst = remember(group, evalOpts, depth) {
    hasEstimatedGroupDuration(group, evalOpts, depth)
  }
  val validationErr = validateWorkoutGroup(group, depth)
  val kindLabel = stringResource(
    when {
      depth == 2 -> R.string.item_kind_subgroup
      compound -> R.string.item_kind_compound
      else -> R.string.item_kind_group
    },
  )
  val description = stringResource(
    when {
      depth == 2 -> R.string.subgroup_editor_desc
      compound -> R.string.compound_editor_desc
      else -> R.string.group_editor_desc
    },
  )

  var editingBlock by remember { mutableStateOf<Pair<TimeBlockV2, Boolean>?>(null) }
  var pickingStartOrEnd by remember { mutableStateOf<String?>(null) } // "START" | "END"

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(
              Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
            )
          }
        },
        title = {
          Column {
            Text(
              text = group.name.trim().ifEmpty { kindLabel },
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (depth == 2 && !parentName.isNullOrBlank()) {
              Text(
                text = parentName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        },
        actions = {
          EditorSavePillButton(enabled = validationErr == null, onClick = onSave)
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
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      EditorSummaryHeader(
        kindLabel = kindLabel,
        durationText = formatEstimatedDurationSeconds(totalSec, isEst),
        description = description,
      )

      // Name field
      OutlinedTextField(
        value = group.name,
        onValueChange = { onChange(group.copy(name = it)) },
        label = { Text(stringResource(R.string.group_name_editor_label)) },
        placeholder = { Text(stringResource(R.string.group_name_editor_placeholder)) },
        isError = group.name.trim().isEmpty(),
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      // Compact Multi-select Tags (standalone root groups only, hidden at depth 2 or inside routines)
      if (depth == 1 && showTags) {
        CompactTagSelector(
          allTags = allTags,
          selectedTagIds = group.tagIds,
          onChangeSelected = { next -> onChange(group.copy(tagIds = next)) },
          onCreateTag = onCreateTag,
        )
      }

      // Collapsible Icon Picker (Group, Compound Group, and Subgroup)
      BlockIconPicker(
        value = BlockIconSelection(resolveGroupIconName(group), group.iconEmoji),
        defaultIconName = if (compound) DEFAULT_COMPOUND_ICON else DEFAULT_GROUP_ICON,
        onChange = { sel -> onChange(group.copy(iconName = sel.iconName, iconEmoji = sel.iconEmoji)) },
      )

      // Preparation (startBlock) ABOVE Sets (hidden at Level 2 when skipNestedPrepAndCooldown is on)
      if (!hideStartEnd) {
        OptionalBoundaryBlockCard(
          label = stringResource(R.string.group_prep_title),
          addLabel = stringResource(R.string.add_group_prep_cta),
          block = group.startBlock,
          onAdd = {
            onChange(
              group.copy(
                startBlock = TimeBlockV2(
                  id = UUID.randomUUID().toString(),
                  name = "",
                  typeId = BUILTIN_BLOCK_TYPE_PREP,
                  durationSeconds = 5,
                ),
              ),
            )
          },
          onPickDuration = { pickingStartOrEnd = "START" },
          onRemove = { onChange(group.copy(startBlock = null)) },
        )
      }

      // Sets Stepper
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column {
            Text(
              text = stringResource(R.string.sets_title),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.sets_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalIconButton(
              onClick = { onChange(group.copy(sets = (group.sets - 1).coerceAtLeast(1))) },
              enabled = group.sets > 1,
              colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              ),
            ) {
              Icon(Icons.Rounded.Remove, contentDescription = null)
            }
            Text(
              text = group.sets.toString(),
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 8.dp),
            )
            FilledTonalIconButton(
              onClick = { onChange(group.copy(sets = (group.sets + 1).coerceAtMost(99))) },
              enabled = group.sets < 99,
              colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              ),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null)
            }
          }
        }
      }

      // Sequence header + Drag-and-drop list
      Text(
        text = stringResource(R.string.sequence_header, group.items.size),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (group.items.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(R.string.group_validation_empty),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        ReorderableColumn(
          items = group.items,
          key = { it.id },
          onMove = { from, to ->
            val mutable = group.items.toMutableList()
            val moved = mutable.removeAt(from)
            mutable.add(to, moved)
            onChange(group.copy(items = mutable))
          },
        ) { child, _, dragHandle ->
          when (child) {
            is TimeBlockV2 -> {
              val bt = resolveBlockType(child.typeId)
              val tokens = bt.colorKey.visualTokens()
              val label = child.name.ifBlank { stringResource(blockTypeLabelRes(bt.id)) }
              val durText = formatEstimatedDurationSeconds(
                if (isManualBlock(child)) child.targetReps!! * 6 else child.durationSeconds,
                isManualBlock(child),
              )
              Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { editingBlock = child to false }
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  dragHandle()
                  if (!child.iconEmoji.isNullOrBlank() || child.iconName != "none") {
                    BlockVisualBadge(
                      iconName = child.iconName,
                      iconEmoji = child.iconEmoji,
                      tint = tokens.accent,
                      iconSize = 18.dp,
                      emojiSize = 16.sp,
                    )
                  } else {
                    Box(
                      modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(tokens.accent),
                    )
                  }
                  Spacer(Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = label,
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    val meta = if (child.targetReps != null && child.targetReps >= 1) {
                      "${stringResource(R.string.reps_badge, child.targetReps)} • $durText"
                    } else {
                      durText
                    }
                    Text(
                      text = meta,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(
                    onClick = { onChange(group.copy(items = group.items.filterNot { it.id == child.id })) },
                  ) {
                    Icon(
                      Icons.Rounded.Delete,
                      contentDescription = stringResource(R.string.remove_item_cd, label),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }

            is WorkoutGroup -> {
              val subDur = computeGroupDurationSeconds(child, evalOpts, depth = 2)
              val subEst = hasEstimatedGroupDuration(child, evalOpts, depth = 2)
              val subErr = validateWorkoutGroup(child, depth = 2)
              val title = child.name.ifBlank { stringResource(R.string.group_name_editor_placeholder) }
              Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onDrillIntoSubGroup(child.id) }
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  dragHandle()
                  val subIcon = resolveGroupIconName(child)
                  if (!child.iconEmoji.isNullOrBlank() || subIcon != "none") {
                    BlockVisualBadge(
                      iconName = subIcon,
                      iconEmoji = child.iconEmoji,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      iconSize = 18.dp,
                      emojiSize = 16.sp,
                    )
                    Spacer(Modifier.width(8.dp))
                  }
                  Column(modifier = Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                      text = title,
                      style = MaterialTheme.typography.titleSmall,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    val meta = if (subErr != null) {
                      stringResource(
                        if (subErr.name == "EMPTY_NAME") R.string.group_validation_name
                        else R.string.group_validation_empty,
                      )
                    } else {
                      "${stringResource(R.string.chip_sets_count, child.sets)} • ${stringResource(R.string.groups_zone_meta_items, child.items.size)} • ${formatEstimatedDurationSeconds(subDur, subEst)}"
                    }
                    Text(
                      text = meta,
                      style = MaterialTheme.typography.bodySmall,
                      color = if (subErr != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(
                    onClick = { onChange(group.copy(items = group.items.filterNot { it.id == child.id })) },
                  ) {
                    Icon(
                      Icons.Rounded.Delete,
                      contentDescription = stringResource(R.string.remove_item_cd, title),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Add block (always) & Add subgroup (only compound groups at Level 1)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = {
            editingBlock = TimeBlockV2(
              id = UUID.randomUUID().toString(),
              name = "",
              typeId = BUILTIN_BLOCK_TYPE_WORK,
              durationSeconds = 45,
              iconName = "none",
            ) to true
          },
          shape = CircleShape,
          modifier = Modifier.weight(1f),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.add_block_cta), maxLines = 1)
        }
        if (compound) {
          FilledTonalButton(
            onClick = onAddSubGroup,
            shape = CircleShape,
            modifier = Modifier.weight(1f),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.add_subgroup_cta), maxLines = 1)
          }
        }
      }

      // Cool Down (endBlock) below sequence
      if (!hideStartEnd) {
        OptionalBoundaryBlockCard(
          label = stringResource(R.string.group_end_title),
          addLabel = stringResource(R.string.add_group_end_cta),
          block = group.endBlock,
          onAdd = {
            onChange(
              group.copy(
                endBlock = TimeBlockV2(
                  id = UUID.randomUUID().toString(),
                  name = "",
                  typeId = BUILTIN_BLOCK_TYPE_COOLDOWN,
                  durationSeconds = 30,
                ),
              ),
            )
          },
          onPickDuration = { pickingStartOrEnd = "END" },
          onRemove = { onChange(group.copy(endBlock = null)) },
        )
      }
    }
  }

  editingBlock?.let { (block, isNew) ->
    BlockEditorDialog(
      initialBlock = block,
      isNew = isNew,
      requireName = false,
      onDismiss = { editingBlock = null },
      onSave = { saved ->
        val nextItems = if (isNew) {
          group.items + saved
        } else {
          group.items.map { if (it.id == saved.id) saved else it }
        }
        onChange(group.copy(items = nextItems))
        editingBlock = null
      },
    )
  }

  pickingStartOrEnd?.let { target ->
    val currentBlock = if (target == "START") group.startBlock else group.endBlock
    if (currentBlock != null) {
      DurationPickerDialog(
        title = stringResource(if (target == "START") R.string.preparation_title else R.string.cool_down_title),
        initialSeconds = currentBlock.durationSeconds,
        minSeconds = 1,
        onDismiss = { pickingStartOrEnd = null },
        onConfirm = { sec ->
          val updated = currentBlock.copy(durationSeconds = sec.coerceIn(1, MAX_DURATION_SECONDS))
          onChange(if (target == "START") group.copy(startBlock = updated) else group.copy(endBlock = updated))
          pickingStartOrEnd = null
        },
      )
    }
  }
}

@Composable
private fun OptionalBoundaryBlockCard(
  label: String,
  addLabel: String,
  block: TimeBlockV2?,
  onAdd: () -> Unit,
  onPickDuration: () -> Unit,
  onRemove: () -> Unit,
) {
  if (block == null) {
    OutlinedButton(
      onClick = onAdd,
      shape = RoundedCornerShape(20.dp),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text(addLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  } else {
    val accent = resolveBlockType(block.typeId).colorKey.visualTokens().accent
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accent))
          Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            onClick = onPickDuration,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
          ) {
            Text(
              text = formatEstimatedDurationSeconds(block.durationSeconds, false),
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
          }
          IconButton(onClick = onRemove) {
            Icon(
              Icons.Rounded.Delete,
              contentDescription = stringResource(R.string.action_delete),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
