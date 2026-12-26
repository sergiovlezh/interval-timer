package com.sergiovlezh.intervaltimer.ui.menu

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.data.repository.WorkoutRepositoryV2
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey
import com.sergiovlezh.intervaltimer.ui.components.UndoSnackbarHost
import com.sergiovlezh.intervaltimer.ui.components.resolveGroupTypeLabel
import com.sergiovlezh.intervaltimer.ui.components.visualTokens
import java.util.UUID
import kotlinx.coroutines.launch

/**
 * Menu -> Tags CRUD screen with circular 8-color swatches (no text color names, matching Settings)
 * and cascade deletion with Undo restoring both tag and references.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsScreen(
  repository: WorkoutRepositoryV2,
  onBack: () -> Unit,
) {
  val tags by repository.groupTypes.collectAsStateWithLifecycle(initialValue = emptyList())
  val scope = rememberCoroutineScope()
  val resources = LocalResources.current
  val snackbarHostState = remember { SnackbarHostState() }

  var dialogTag by remember { mutableStateOf<GroupTypeDefinition?>(null) }
  var isCreating by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    snackbarHost = { UndoSnackbarHost(snackbarHostState) },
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
            text = stringResource(R.string.tags_section_title),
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
          isCreating = true
          dialogTag = GroupTypeDefinition(
            id = "gt-${UUID.randomUUID()}",
            name = "",
            colorKey = SemanticColorKey.MINT_TEAL,
          )
        },
        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
        text = { Text(stringResource(R.string.add_tag_cta)) },
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.navigationBarsPadding(),
      )
    },
  ) { innerPadding ->
    if (tags.isEmpty()) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .padding(32.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = stringResource(R.string.tags_empty_hint),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(tags, key = { it.id }) { tag ->
          val label = resolveGroupTypeLabel(tag)
          val accent = tag.colorKey.visualTokens().accent
          Surface(
            onClick = {
              isCreating = false
              dialogTag = tag
            },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(16.dp)
                  .clip(CircleShape)
                  .background(accent),
              )
              Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              IconButton(
                onClick = {
                  scope.launch {
                    val snapshot = repository.deleteGroupTypeWithUndoSnapshot(tag.id)
                    if (snapshot != null) {
                      val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.tag_deleted_snackbar, label),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short,
                      )
                      if (result == SnackbarResult.ActionPerformed) {
                        repository.restoreTagDeleteSnapshot(snapshot)
                      }
                    }
                  }
                },
              ) {
                Icon(
                  Icons.Rounded.Delete,
                  contentDescription = "${stringResource(R.string.action_delete)} $label",
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }

  dialogTag?.let { editing ->
    val initialText = if (!isCreating && editing.name.isBlank() && editing.defaultNameKey != null) {
      resolveGroupTypeLabel(editing)
    } else {
      editing.name
    }
    var name by remember(editing.id) { mutableStateOf(initialText) }
    var color by remember(editing.id) { mutableStateOf(editing.colorKey) }

    AlertDialog(
      onDismissRequest = { dialogTag = null },
      title = {
        Text(
          stringResource(if (isCreating) R.string.new_tag_title else R.string.edit_tag_title),
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
          OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(32) },
            label = { Text(stringResource(R.string.tag_name_label)) },
            placeholder = { Text(stringResource(R.string.tag_name_placeholder)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )

          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = stringResource(R.string.color_label),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // Circular 4x2 color swatch grid — NO color name labels, matching Settings
            val allColors = SemanticColorKey.entries
            allColors.chunked(4).forEach { rowColors ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
              ) {
                rowColors.forEach { key ->
                  val tokens = key.visualTokens()
                  val selected = color == key
                  Box(
                    modifier = Modifier
                      .size(44.dp)
                      .clip(CircleShape)
                      .background(tokens.accent)
                      .then(
                        if (selected) {
                          Modifier.border(
                            BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface),
                            CircleShape,
                          )
                        } else {
                          Modifier
                        },
                      )
                      .clickable { color = key },
                    contentAlignment = Alignment.Center,
                  ) {
                    if (selected) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.background,
                        modifier = Modifier.size(20.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      },
      dismissButton = {
        TextButton(onClick = { dialogTag = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
      confirmButton = {
        Button(
          enabled = name.trim().isNotEmpty(),
          onClick = {
            val saved = editing.copy(
              name = name.trim(),
              defaultNameKey = null,
              colorKey = color,
            )
            dialogTag = null
            scope.launch { repository.saveGroupType(saved) }
          },
        ) {
          Text(stringResource(R.string.action_save))
        }
      },
    )
  }
}
