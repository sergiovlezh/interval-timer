package com.sergiovlezh.intervaltimer.ui.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.SavedItemsFilterState
import com.sergiovlezh.intervaltimer.domain.engine.TreeEvalOptions
import com.sergiovlezh.intervaltimer.domain.engine.computeLibraryItemDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.countActiveSavedFilters
import com.sergiovlezh.intervaltimer.domain.engine.filterLibraryItems
import com.sergiovlezh.intervaltimer.domain.engine.formatEstimatedDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.hasEstimatedLibraryItemDuration
import com.sergiovlezh.intervaltimer.domain.engine.isCompoundGroup
import com.sergiovlezh.intervaltimer.domain.engine.resolveBlockType
import com.sergiovlezh.intervaltimer.domain.engine.resolveGroupIconName
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.LibraryItem
import com.sergiovlezh.intervaltimer.domain.model.TimeBlockV2
import com.sergiovlezh.intervaltimer.domain.model.WorkoutGroup
import com.sergiovlezh.intervaltimer.ui.components.SavedFilterSheet
import com.sergiovlezh.intervaltimer.ui.components.resolveLibraryItemDisplayName
import com.sergiovlezh.intervaltimer.ui.components.visualTokens
import com.sergiovlezh.intervaltimer.ui.groups.BlockVisualBadge

/** Full-screen 1-tap picker inserting an independent clone from Saved into a Routine zone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickFromSavedScreen(
  library: List<LibraryItem>,
  tags: List<GroupTypeDefinition>,
  evalOpts: TreeEvalOptions,
  onBack: () -> Unit,
  onPickItem: (LibraryItem) -> Unit,
) {
  val resources = LocalResources.current
  val configuration = LocalConfiguration.current
  var query by remember { mutableStateOf("") }
  var filters by remember { mutableStateOf(SavedItemsFilterState()) }
  var showFilterSheet by remember { mutableStateOf(false) }

  val getDisplayName: (LibraryItem) -> String = remember(resources, configuration) {
    { item -> resolveLibraryItemDisplayName(resources, item) }
  }

  val filtered = remember(library, filters, query, getDisplayName) {
    filterLibraryItems(library, filters, query, getDisplayName)
  }
  val activeCount = countActiveSavedFilters(filters)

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
            text = stringResource(R.string.pick_from_saved_title),
            style = MaterialTheme.typography.titleLarge,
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
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = stringResource(R.string.pick_from_saved_desc),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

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
          color = if (activeCount > 0) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          modifier = Modifier.size(52.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            BadgedBox(
              badge = {
                if (activeCount > 0) Badge { Text(activeCount.toString()) }
              },
            ) {
              Icon(
                Icons.Rounded.FilterList,
                contentDescription = stringResource(R.string.library_filter_cd),
              )
            }
          }
        }
      }

      if (filtered.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
          Text(
            text = stringResource(R.string.library_empty_title),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize(),
          contentPadding = PaddingValues(bottom = 32.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(filtered, key = { it.id }) { item ->
            val label = getDisplayName(item).ifBlank { stringResource(R.string.phase_time_block) }
            val dur = computeLibraryItemDurationSeconds(item, evalOpts)
            val est = hasEstimatedLibraryItemDuration(item, evalOpts)
            val kind = stringResource(
              when (item) {
                is TimeBlockV2 -> R.string.item_kind_block
                is WorkoutGroup -> if (isCompoundGroup(item)) R.string.item_kind_compound else R.string.item_kind_group
              },
            )
            Surface(
              onClick = { onPickItem(item) },
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                  val badgeTint = when (item) {
                    is TimeBlockV2 -> resolveBlockType(item.typeId).colorKey.visualTokens().accent
                    is WorkoutGroup -> MaterialTheme.colorScheme.onSurface
                  }
                  Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(38.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      BlockVisualBadge(badgeIconName, badgeIconEmoji, tint = badgeTint, iconSize = 18.dp)
                    }
                  }
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "$kind • ${formatEstimatedDurationSeconds(dur, est)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Icon(
                  Icons.Rounded.Add,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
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
}
