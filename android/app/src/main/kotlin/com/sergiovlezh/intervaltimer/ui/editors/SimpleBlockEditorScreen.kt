package com.sergiovlezh.intervaltimer.ui.editors

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.MAX_DURATION_SECONDS
import com.sergiovlezh.intervaltimer.domain.engine.formatEstimatedDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.resolveBlockType
import com.sergiovlezh.intervaltimer.domain.engine.supportsRepsBlockType
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_BLOCK_ICON
import com.sergiovlezh.intervaltimer.domain.model.ESTIMATED_SECONDS_PER_REP
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.ui.components.BlockIconPicker
import com.sergiovlezh.intervaltimer.ui.components.BlockIconSelection
import com.sergiovlezh.intervaltimer.ui.components.BlockTypeSelector
import com.sergiovlezh.intervaltimer.ui.components.CompactTagSelector
import com.sergiovlezh.intervaltimer.ui.components.DurationCard
import com.sergiovlezh.intervaltimer.ui.components.DurationPickerDialog
import com.sergiovlezh.intervaltimer.ui.components.EditorSavePillButton
import com.sergiovlezh.intervaltimer.ui.components.EditorSummaryHeader
import com.sergiovlezh.intervaltimer.ui.components.RepsConfigSection
import com.sergiovlezh.intervaltimer.ui.components.resolveDefaultNameKey
import com.sergiovlezh.intervaltimer.ui.components.visualTokens

/** Full-screen editor for standalone Saved `TimeBlockV2` items. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleBlockEditorScreen(
  initialBlock: TimeBlockV2,
  isNew: Boolean,
  allTags: List<GroupTypeDefinition>,
  onCreateTag: (GroupTypeDefinition) -> Unit,
  onBack: () -> Unit,
  onSave: (TimeBlockV2) -> Unit,
) {
  val initialResolvedName = if (initialBlock.name.isBlank() && initialBlock.defaultNameKey != null) {
    resolveDefaultNameKey(initialBlock.defaultNameKey)
  } else {
    initialBlock.name
  }

  var name by remember(initialBlock.id) { mutableStateOf(initialResolvedName) }
  var tagIds by remember(initialBlock.id) { mutableStateOf(initialBlock.tagIds) }
  var typeId by remember(initialBlock.id) { mutableStateOf(initialBlock.typeId) }
  var durationSeconds by remember(initialBlock.id) {
    mutableIntStateOf(initialBlock.durationSeconds.coerceIn(1, MAX_DURATION_SECONDS))
  }
  var icon by remember(initialBlock.id) {
    mutableStateOf(BlockIconSelection(initialBlock.iconName, initialBlock.iconEmoji))
  }
  var targetReps by remember(initialBlock.id) { mutableStateOf(initialBlock.targetReps) }
  var manualAdvance by remember(initialBlock.id) {
    mutableStateOf(initialBlock.manualAdvance == true && (initialBlock.targetReps ?: 0) >= 1)
  }
  var showPicker by remember { mutableStateOf(false) }

  val repsAllowed = supportsRepsBlockType(typeId)
  val isManual = repsAllowed && manualAdvance
  val missingReps = isManual && (targetReps == null || targetReps!! < 1)
  val canSave = name.trim().isNotEmpty() && !missingReps
  val accentColor = resolveBlockType(typeId).colorKey.visualTokens().accent
  val effectiveDurationSec = if (isManual && targetReps != null) {
    targetReps!! * ESTIMATED_SECONDS_PER_REP
  } else {
    durationSeconds
  }

  fun commitSave() {
    if (!canSave) return
    onSave(
      TimeBlockV2(
        id = initialBlock.id,
        name = name.trim(),
        defaultNameKey = null,
        tagIds = tagIds,
        typeId = typeId,
        durationSeconds = durationSeconds.coerceIn(1, MAX_DURATION_SECONDS),
        iconName = icon.iconName,
        iconEmoji = icon.iconEmoji?.takeIf { it.isNotBlank() },
        targetReps = if (repsAllowed) targetReps?.takeIf { it >= 1 } else null,
        manualAdvance = if (isManual && (targetReps ?: 0) >= 1) true else null,
        lastUsedAt = System.currentTimeMillis(),
      ),
    )
  }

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
            text = name.trim().ifEmpty { stringResource(R.string.item_kind_block) },
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        },
        actions = {
          EditorSavePillButton(enabled = canSave, onClick = ::commitSave)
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
        kindLabel = stringResource(R.string.item_kind_block),
        durationText = formatEstimatedDurationSeconds(effectiveDurationSec, isManual),
        description = stringResource(R.string.simple_block_editor_desc),
      )

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text(stringResource(R.string.block_name_label)) },
        placeholder = { Text(stringResource(R.string.block_name_placeholder)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      CompactTagSelector(
        allTags = allTags,
        selectedTagIds = tagIds,
        onChangeSelected = { tagIds = it },
        onCreateTag = onCreateTag,
      )

      BlockTypeSelector(selectedTypeId = typeId, onSelect = { typeId = it })

      BlockIconPicker(
        value = icon,
        defaultIconName = DEFAULT_BLOCK_ICON,
        onChange = { icon = it },
      )

      if (repsAllowed) {
        RepsConfigSection(
          targetReps = targetReps,
          manualAdvance = manualAdvance,
          onChangeReps = { targetReps = it },
          onChangeManual = { manualAdvance = it },
        )
      }

      DurationCard(
        accentColor = accentColor,
        seconds = durationSeconds,
        disabled = isManual,
        estimatedSeconds = if (isManual && targetReps != null) {
          targetReps!! * ESTIMATED_SECONDS_PER_REP
        } else {
          null
        },
        onDecrease = { durationSeconds = (durationSeconds - 5).coerceAtLeast(1) },
        onIncrease = { durationSeconds = (durationSeconds + 5).coerceAtMost(MAX_DURATION_SECONDS) },
        onPick = { showPicker = true },
      )
    }
  }

  if (showPicker) {
    DurationPickerDialog(
      title = stringResource(R.string.duration_label),
      initialSeconds = durationSeconds,
      minSeconds = 1,
      onDismiss = { showPicker = false },
      onConfirm = { sec ->
        durationSeconds = sec.coerceIn(1, MAX_DURATION_SECONDS)
        showPicker = false
      },
    )
  }
}
