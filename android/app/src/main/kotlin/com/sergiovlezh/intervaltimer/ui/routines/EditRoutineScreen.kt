package com.sergiovlezh.intervaltimer.ui.routines

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepositoryV2
import com.sergiovlezh.intervaltimer.domain.engine.RoutineValidationError
import com.sergiovlezh.intervaltimer.domain.engine.TreeEvalOptions
import com.sergiovlezh.intervaltimer.domain.engine.cloneTreeWithFreshIds
import com.sergiovlezh.intervaltimer.domain.engine.computeLibraryItemDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.computeRoutineDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.formatEstimatedDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.hasEstimatedLibraryItemDuration
import com.sergiovlezh.intervaltimer.domain.engine.hasEstimatedRoutineDuration
import com.sergiovlezh.intervaltimer.domain.engine.resolveBlockType
import com.sergiovlezh.intervaltimer.domain.engine.resolveGroupIconName
import com.sergiovlezh.intervaltimer.domain.engine.resolveRoutineIconName
import com.sergiovlezh.intervaltimer.domain.engine.validateRoutine
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_REST
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_TRANSITION
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPE_WORK
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_ROUTINE_ICON
import com.sergiovlezh.intervaltimer.domain.model.MAX_EXPANDED_STEPS
import com.sergiovlezh.intervaltimer.domain.model.Routine
import com.sergiovlezh.intervaltimer.domain.model.RoutineEntry
import com.sergiovlezh.intervaltimer.domain.model.RoutineZone
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.TimerSettings
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import com.sergiovlezh.intervaltimer.ui.components.BlockEditorDialog
import com.sergiovlezh.intervaltimer.ui.components.BlockIconPicker
import com.sergiovlezh.intervaltimer.ui.components.BlockIconSelection
import com.sergiovlezh.intervaltimer.ui.components.CompactTagSelector
import com.sergiovlezh.intervaltimer.ui.components.EditorSavePillButton
import com.sergiovlezh.intervaltimer.ui.components.EditorSummaryHeader
import com.sergiovlezh.intervaltimer.ui.components.ReorderableColumn
import com.sergiovlezh.intervaltimer.ui.components.resolveLibraryItemDisplayName
import com.sergiovlezh.intervaltimer.ui.components.visualTokens
import com.sergiovlezh.intervaltimer.ui.editors.GroupNodeEditorScreen
import com.sergiovlezh.intervaltimer.ui.groups.BlockVisualBadge
import java.util.UUID
import kotlinx.coroutines.launch

private sealed interface RoutineDrill {
  data object Root : RoutineDrill
  data class L1(val zone: RoutineZone, val groupId: String) : RoutineDrill
  data class L2(val zone: RoutineZone, val l1Id: String, val l2Id: String) : RoutineDrill
}

/**
 * Full-screen 3-zone Routine Editor with multi-select tags, unlocked Rounds stepper,
 * drag-and-drop in all 3 zones (with duplicate/delete), 4-option Add modal including
 * full-screen 1-tap "Add from Saved", and nested L1/L2 GroupNodeEditorScreen drill-down.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditRoutineScreen(
  routineId: String?,
  repository: WorkoutRepositoryV2,
  settings: TimerSettings,
  onBack: () -> Unit,
) {
  val library by repository.library.collectAsStateWithLifecycle(initialValue = emptyList())
  val tags by repository.groupTypes.collectAsStateWithLifecycle(initialValue = emptyList())
  val scope = rememberCoroutineScope()

  var initialized by remember { mutableStateOf(routineId == null) }
  var resolvedId by remember { mutableStateOf(routineId ?: UUID.randomUUID().toString()) }
  var name by remember { mutableStateOf("") }
  var rounds by remember { mutableIntStateOf(1) }
  var tagIds by remember { mutableStateOf<List<String>>(emptyList()) }
  var icon by remember { mutableStateOf(BlockIconSelection(DEFAULT_ROUTINE_ICON, null)) }
  var startItems by remember { mutableStateOf<List<RoutineEntry>>(emptyList()) }
  var mainItems by remember { mutableStateOf<List<RoutineEntry>>(emptyList()) }
  var endItems by remember { mutableStateOf<List<RoutineEntry>>(emptyList()) }

  var drill by remember { mutableStateOf<RoutineDrill>(RoutineDrill.Root) }
  var addSheetZone by remember { mutableStateOf<RoutineZone?>(null) }
  var pickSavedZone by remember { mutableStateOf<RoutineZone?>(null) }
  var editingBlock by remember { mutableStateOf<Triple<RoutineZone, TimeBlockV2, Boolean>?>(null) }

  LaunchedEffect(routineId) {
    if (routineId != null && !initialized) {
      val existing = repository.getRoutine(routineId)
      if (existing != null) {
        resolvedId = existing.id
        name = existing.name
        rounds = existing.rounds
        tagIds = existing.tagIds.orEmpty()
        icon = BlockIconSelection(resolveRoutineIconName(existing), existing.iconEmoji)
        startItems = existing.startItems
        mainItems = existing.mainItems
        endItems = existing.endItems
      }
      initialized = true
    }
  }

  val evalOpts = remember(settings.skipFinalRestOnLastSet, settings.skipNestedPrepAndCooldown) {
    TreeEvalOptions(
      skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
      skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
    )
  }

  fun listFor(zone: RoutineZone): List<RoutineEntry> = when (zone) {
    RoutineZone.START -> startItems
    RoutineZone.MAIN -> mainItems
    RoutineZone.END -> endItems
  }

  fun setListFor(zone: RoutineZone, next: List<RoutineEntry>) {
    when (zone) {
      RoutineZone.START -> startItems = next
      RoutineZone.MAIN -> mainItems = next
      RoutineZone.END -> endItems = next
    }
  }

  BackHandler {
    when {
      pickSavedZone != null -> pickSavedZone = null
      drill is RoutineDrill.L2 -> {
        val d = drill as RoutineDrill.L2
        drill = RoutineDrill.L1(d.zone, d.l1Id)
      }
      drill is RoutineDrill.L1 -> drill = RoutineDrill.Root
      else -> onBack()
    }
  }

  // Full-screen "Add from Saved" 1-tap picker
  pickSavedZone?.let { targetZone ->
    PickFromSavedScreen(
      library = library,
      tags = tags,
      evalOpts = evalOpts,
      onBack = { pickSavedZone = null },
      onPickItem = { picked ->
        val clone = cloneTreeWithFreshIds(picked) { UUID.randomUUID().toString() }
        setListFor(targetZone, listFor(targetZone) + clone)
        pickSavedZone = null
      },
    )
    return
  }

  // Drill-down to L1 / L2 GroupNodeEditorScreen
  when (val d = drill) {
    is RoutineDrill.L1 -> {
      val group = listFor(d.zone).firstOrNull { it.id == d.groupId } as? WorkoutGroup
      if (group != null) {
        GroupNodeEditorScreen(
          group = group,
          depth = 1,
          parentName = null,
          allTags = tags,
          skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
          skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
          onChange = { updated ->
            setListFor(d.zone, listFor(d.zone).map { if (it.id == updated.id) updated else it })
          },
          onBack = { drill = RoutineDrill.Root },
          onSave = { drill = RoutineDrill.Root },
          showTags = false,
          onDrillIntoSubGroup = { subId -> drill = RoutineDrill.L2(d.zone, d.groupId, subId) },
          onAddSubGroup = {
            val newSub = WorkoutGroup(
              id = UUID.randomUUID().toString(),
              name = "",
              sets = 1,
              items = listOf(
                TimeBlockV2(
                  id = UUID.randomUUID().toString(),
                  name = "",
                  typeId = BUILTIN_BLOCK_TYPE_WORK,
                  durationSeconds = 30,
                ),
              ),
            )
            val nextParent = group.copy(items = group.items + newSub)
            setListFor(d.zone, listFor(d.zone).map { if (it.id == nextParent.id) nextParent else it })
            drill = RoutineDrill.L2(d.zone, d.groupId, newSub.id)
          },
        )
        return
      } else {
        drill = RoutineDrill.Root
      }
    }

    is RoutineDrill.L2 -> {
      val parent = listFor(d.zone).firstOrNull { it.id == d.l1Id } as? WorkoutGroup
      val sub = parent?.items?.firstOrNull { it.id == d.l2Id } as? WorkoutGroup
      if (parent != null && sub != null) {
        GroupNodeEditorScreen(
          group = sub,
          depth = 2,
          parentName = parent.name,
          allTags = tags,
          skipFinalRestOnLastSet = settings.skipFinalRestOnLastSet,
          skipNestedPrepAndCooldown = settings.skipNestedPrepAndCooldown,
          onChange = { updatedSub ->
            val nextParent = parent.copy(
              items = parent.items.map { if (it.id == updatedSub.id) updatedSub else it },
            )
            setListFor(d.zone, listFor(d.zone).map { if (it.id == nextParent.id) nextParent else it })
          },
          onBack = { drill = RoutineDrill.L1(d.zone, d.l1Id) },
          onSave = { drill = RoutineDrill.L1(d.zone, d.l1Id) },
          onDrillIntoSubGroup = {},
          onAddSubGroup = {},
        )
        return
      } else {
        drill = RoutineDrill.Root
      }
    }

    RoutineDrill.Root -> Unit
  }

  val draft = Routine(
    id = resolvedId,
    name = name,
    rounds = if (mainItems.isEmpty()) 1 else rounds,
    tagIds = tagIds,
    iconName = icon.iconName,
    iconEmoji = icon.iconEmoji?.takeIf { it.isNotBlank() },
    startItems = startItems,
    mainItems = mainItems,
    endItems = endItems,
  )
  val totalSec = computeRoutineDurationSeconds(draft, evalOpts)
  val isEst = hasEstimatedRoutineDuration(draft, evalOpts)
  val validationErr = validateRoutine(draft, evalOpts)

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
          Text(
            text = name.trim().ifEmpty { stringResource(R.string.item_kind_routine) },
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        actions = {
          EditorSavePillButton(
            enabled = validationErr == null,
            onClick = {
              scope.launch {
                repository.saveRoutine(draft.copy(name = draft.name.trim()))
                onBack()
              }
            },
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
        .navigationBarsPadding()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      EditorSummaryHeader(
        kindLabel = stringResource(R.string.item_kind_routine),
        durationText = formatEstimatedDurationSeconds(totalSec, isEst),
        description = stringResource(R.string.routine_editor_desc),
      )

      if (validationErr == RoutineValidationError.MAX_STEPS_EXCEEDED) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(R.string.routine_max_steps_error, MAX_EXPANDED_STEPS),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text(stringResource(R.string.group_name_label)) },
        placeholder = { Text(stringResource(R.string.group_name_placeholder)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      CompactTagSelector(
        allTags = tags,
        selectedTagIds = tagIds,
        onChangeSelected = { tagIds = it },
        onCreateTag = { newTag -> scope.launch { repository.saveGroupType(newTag) } },
      )

      BlockIconPicker(
        value = icon,
        defaultIconName = DEFAULT_ROUTINE_ICON,
        onChange = { icon = it },
      )

      // Unlocked Rounds Stepper ("Main sequence repetitions")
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
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = stringResource(R.string.rounds_title),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = stringResource(R.string.rounds_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalIconButton(
              onClick = { rounds = (rounds - 1).coerceAtLeast(1) },
              enabled = rounds > 1,
              colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              ),
            ) {
              Icon(Icons.Rounded.Remove, contentDescription = null)
            }
            Text(
              text = rounds.toString(),
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 8.dp),
            )
            FilledTonalIconButton(
              onClick = { rounds = (rounds + 1).coerceAtMost(99) },
              enabled = rounds < 99,
              colors = IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              ),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null)
            }
          }
        }
      }

      // 3 Zones
      RoutineZoneSection(
        title = stringResource(R.string.zone_start_title),
        entries = startItems,
        multiplier = 1,
        evalOpts = evalOpts,
        onReorder = { from, to ->
          val m = startItems.toMutableList()
          m.add(to, m.removeAt(from))
          startItems = m
        },
        onEdit = { entry ->
          when (entry) {
            is TimeBlockV2 -> editingBlock = Triple(RoutineZone.START, entry, false)
            is WorkoutGroup -> drill = RoutineDrill.L1(RoutineZone.START, entry.id)
          }
        },
        onDuplicate = { entry, idx ->
          val clone = cloneTreeWithFreshIds(entry) { UUID.randomUUID().toString() }
          val m = startItems.toMutableList()
          m.add(idx + 1, clone)
          startItems = m
        },
        onRemove = { id -> startItems = startItems.filterNot { it.id == id } },
        onAddClick = { addSheetZone = RoutineZone.START },
      )

      RoutineZoneSection(
        title = if (draft.rounds > 1) {
          stringResource(R.string.zone_main_title, draft.rounds)
        } else {
          stringResource(R.string.zone_main_title_single)
        },
        entries = mainItems,
        multiplier = draft.rounds,
        evalOpts = evalOpts,
        onReorder = { from, to ->
          val m = mainItems.toMutableList()
          m.add(to, m.removeAt(from))
          mainItems = m
        },
        onEdit = { entry ->
          when (entry) {
            is TimeBlockV2 -> editingBlock = Triple(RoutineZone.MAIN, entry, false)
            is WorkoutGroup -> drill = RoutineDrill.L1(RoutineZone.MAIN, entry.id)
          }
        },
        onDuplicate = { entry, idx ->
          val clone = cloneTreeWithFreshIds(entry) { UUID.randomUUID().toString() }
          val m = mainItems.toMutableList()
          m.add(idx + 1, clone)
          mainItems = m
        },
        onRemove = { id -> mainItems = mainItems.filterNot { it.id == id } },
        onAddClick = { addSheetZone = RoutineZone.MAIN },
      )

      RoutineZoneSection(
        title = stringResource(R.string.zone_end_title),
        entries = endItems,
        multiplier = 1,
        evalOpts = evalOpts,
        onReorder = { from, to ->
          val m = endItems.toMutableList()
          m.add(to, m.removeAt(from))
          endItems = m
        },
        onEdit = { entry ->
          when (entry) {
            is TimeBlockV2 -> editingBlock = Triple(RoutineZone.END, entry, false)
            is WorkoutGroup -> drill = RoutineDrill.L1(RoutineZone.END, entry.id)
          }
        },
        onDuplicate = { entry, idx ->
          val clone = cloneTreeWithFreshIds(entry) { UUID.randomUUID().toString() }
          val m = endItems.toMutableList()
          m.add(idx + 1, clone)
          endItems = m
        },
        onRemove = { id -> endItems = endItems.filterNot { it.id == id } },
        onAddClick = { addSheetZone = RoutineZone.END },
      )
    }
  }

  // 4-option Quick Add modal sheet including "Add from Saved"
  addSheetZone?.let { targetZone ->
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { addSheetZone = null },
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
          text = stringResource(R.string.quick_add_title),
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.padding(bottom = 4.dp),
        )
        AddOptionRow(
          icon = Icons.Rounded.Timer,
          title = stringResource(R.string.template_block_title),
          desc = stringResource(R.string.template_block_desc),
          onClick = {
            addSheetZone = null
            editingBlock = Triple(
              targetZone,
              TimeBlockV2(
                id = UUID.randomUUID().toString(),
                name = "",
                typeId = BUILTIN_BLOCK_TYPE_TRANSITION,
                durationSeconds = 60,
              ),
              true,
            )
          },
        )
        AddOptionRow(
          icon = Icons.Rounded.FitnessCenter,
          title = stringResource(R.string.template_exercise_title),
          desc = stringResource(R.string.template_exercise_desc),
          onClick = {
            val newGroup = WorkoutGroup(
              id = UUID.randomUUID().toString(),
              name = "",
              sets = 3,
              items = listOf(
                TimeBlockV2(id = UUID.randomUUID().toString(), name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 45, iconName = "none"),
                TimeBlockV2(id = UUID.randomUUID().toString(), name = "", typeId = BUILTIN_BLOCK_TYPE_REST, durationSeconds = 15, iconName = "none"),
              ),
            )
            setListFor(targetZone, listFor(targetZone) + newGroup)
            addSheetZone = null
            drill = RoutineDrill.L1(targetZone, newGroup.id)
          },
        )
        AddOptionRow(
          icon = Icons.Rounded.Layers,
          title = stringResource(R.string.template_compound_title),
          desc = stringResource(R.string.template_compound_desc),
          onClick = {
            val newGroup = WorkoutGroup(
              id = UUID.randomUUID().toString(),
              name = "",
              isCompound = true,
              sets = 1,
              items = listOf(
                TimeBlockV2(id = UUID.randomUUID().toString(), name = "", typeId = BUILTIN_BLOCK_TYPE_WORK, durationSeconds = 45, iconName = "none"),
              ),
            )
            setListFor(targetZone, listFor(targetZone) + newGroup)
            addSheetZone = null
            drill = RoutineDrill.L1(targetZone, newGroup.id)
          },
        )
        AddOptionRow(
          icon = Icons.Rounded.Bookmarks,
          title = stringResource(R.string.template_from_saved_title),
          desc = stringResource(R.string.template_from_saved_desc),
          onClick = {
            addSheetZone = null
            pickSavedZone = targetZone
          },
        )
      }
    }
  }

  editingBlock?.let { (zone, block, isNew) ->
    BlockEditorDialog(
      initialBlock = block,
      isNew = isNew,
      requireName = true,
      onDismiss = { editingBlock = null },
      onSave = { saved ->
        val current = listFor(zone)
        setListFor(zone, if (isNew) current + saved else current.map { if (it.id == saved.id) saved else it })
        editingBlock = null
      },
    )
  }
}

@Composable
private fun RoutineZoneSection(
  title: String,
  entries: List<RoutineEntry>,
  multiplier: Int,
  evalOpts: TreeEvalOptions,
  onReorder: (Int, Int) -> Unit,
  onEdit: (RoutineEntry) -> Unit,
  onDuplicate: (RoutineEntry, Int) -> Unit,
  onRemove: (String) -> Unit,
  onAddClick: () -> Unit,
) {
  val zoneDur = entries.sumOf { computeLibraryItemDurationSeconds(it, evalOpts) } * multiplier
  val zoneEst = entries.any { hasEstimatedLibraryItemDuration(it, evalOpts) }

  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      if (entries.isNotEmpty()) {
        Text(
          text = formatEstimatedDurationSeconds(zoneDur, zoneEst),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }

    if (entries.isNotEmpty()) {
      ReorderableColumn(
        items = entries,
        key = { it.id },
        onMove = onReorder,
      ) { entry, idx, dragHandle ->
        val dur = computeLibraryItemDurationSeconds(entry, evalOpts)
        val est = hasEstimatedLibraryItemDuration(entry, evalOpts)
        val accent = when (entry) {
          is TimeBlockV2 -> resolveBlockType(entry.typeId).colorKey.visualTokens().accent
          is WorkoutGroup -> {
            val firstBlock = entry.items.filterIsInstance<TimeBlockV2>().firstOrNull()
            (firstBlock?.let { resolveBlockType(it.typeId).colorKey } ?: com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey.MINT_TEAL)
              .visualTokens().accent
          }
        }
        val label = resolveLibraryItemDisplayName(entry).ifBlank { stringResource(R.string.group_name_editor_placeholder) }

        Surface(
          shape = RoundedCornerShape(18.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onEdit(entry) }
              .padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            dragHandle()
            val entryIconName = when (entry) {
              is TimeBlockV2 -> entry.iconName
              is WorkoutGroup -> resolveGroupIconName(entry)
            }
            val entryIconEmoji = when (entry) {
              is TimeBlockV2 -> entry.iconEmoji
              is WorkoutGroup -> entry.iconEmoji
            }
            if (!entryIconEmoji.isNullOrBlank() || entryIconName != "none") {
              BlockVisualBadge(
                iconName = entryIconName,
                iconEmoji = entryIconEmoji,
                tint = accent,
                iconSize = 18.dp,
                emojiSize = 16.sp,
              )
              Spacer(Modifier.width(10.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val meta = buildString {
                if (entry is WorkoutGroup && entry.sets > 1) {
                  append("${stringResource(R.string.chip_sets_count, entry.sets)} • ")
                }
                if (entry is TimeBlockV2 && entry.targetReps != null && entry.targetReps >= 1) {
                  append("${stringResource(R.string.reps_badge, entry.targetReps)} • ")
                }
                append(formatEstimatedDurationSeconds(dur, est))
              }
              Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(
              onClick = { onDuplicate(entry, idx) },
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                Icons.Rounded.ContentCopy,
                contentDescription = stringResource(R.string.action_duplicate),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp),
              )
            }
            IconButton(
              onClick = { onRemove(entry.id) },
              modifier = Modifier.size(36.dp),
            ) {
              Icon(
                Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.remove_item_cd, label),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }

    OutlinedButton(
      onClick = onAddClick,
      shape = CircleShape,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text(stringResource(R.string.add_item_cta))
    }
  }
}

@Composable
private fun AddOptionRow(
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
