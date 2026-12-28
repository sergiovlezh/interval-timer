package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.SavedItemKindFilter
import com.sergiovlezh.intervaltimer.domain.engine.SavedItemsFilterState
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition

/** Filter bottom sheet shared by Saved tab, Routines tab (tags-only), and Pick from Saved. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SavedFilterSheet(
  title: String,
  tags: List<GroupTypeDefinition>,
  state: SavedItemsFilterState,
  resultCount: Int,
  tagsOnly: Boolean = false,
  onStateChange: (SavedItemsFilterState) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )

      if (!tagsOnly) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.filter_section_item_type),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            listOf(
              SavedItemKindFilter.BLOCK to R.string.item_kind_block,
              SavedItemKindFilter.GROUP to R.string.item_kind_group,
              SavedItemKindFilter.COMPOUND to R.string.item_kind_compound,
            ).forEach { (kind, labelRes) ->
              val selected = kind in state.itemTypes
              FilterChip(
                selected = selected,
                onClick = {
                  val next = if (selected) state.itemTypes - kind else state.itemTypes + kind
                  onStateChange(state.copy(itemTypes = next))
                },
                shape = CircleShape,
                label = { Text(stringResource(labelRes)) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                  selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
              )
            }
          }
        }
      }

      if (tags.isEmpty()) {
        Text(
          text = stringResource(R.string.filter_no_tags),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        TagMultiSelector(
          allTags = tags,
          selectedTagIds = state.tagIds,
          label = stringResource(R.string.filter_section_tags),
          onToggle = { id ->
            val next = if (id in state.tagIds) state.tagIds - id else state.tagIds + id
            onStateChange(state.copy(tagIds = next))
          },
        )
      }

      if (!tagsOnly) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = stringResource(R.string.filter_section_quick_access),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FilterChip(
            selected = state.pinnedOnly,
            onClick = { onStateChange(state.copy(pinnedOnly = !state.pinnedOnly)) },
            shape = CircleShape,
            label = { Text(stringResource(R.string.filter_pinned_quick_access)) },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TextButton(onClick = { onStateChange(SavedItemsFilterState()) }) {
          Text(stringResource(R.string.filter_clear_all))
        }
        Button(onClick = onDismiss, shape = CircleShape) {
          Text(stringResource(R.string.filter_apply_results, resultCount))
        }
      }
    }
  }
}
