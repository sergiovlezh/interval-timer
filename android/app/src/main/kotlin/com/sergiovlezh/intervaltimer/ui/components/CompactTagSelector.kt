package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.MAX_TAG_NAME_LENGTH
import com.sergiovlezh.intervaltimer.domain.engine.MAX_VISIBLE_TAG_CHIPS
import com.sergiovlezh.intervaltimer.domain.engine.filterAndMatchTags
import com.sergiovlezh.intervaltimer.domain.engine.pickNextSemanticColor
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey
import java.util.UUID

/** Material Design `label` icon matching Web's `LabelIcon`. */
val LabelIconVector: ImageVector by lazy {
  ImageVector.Builder(
    name = "Label",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).addPath(
    pathData = PathParser()
      .parsePathString(
        "M17.63 5.84C17.27 5.33 16.67 5 16 5L5 5.01C3.9 5.01 3 5.9 3 7v10c0 1.1.9 1.99 2 1.99L16 19c.67 0 1.27-.33 1.63-.84L22 12l-4.37-6.16z",
      )
      .toNodes(),
    fill = SolidColor(Color.Black),
  ).build()
}

/** Material Design `new_label` (`🏷️+`) icon matching Web's `NewLabelIcon`. */
val NewLabelIconVector: ImageVector by lazy {
  ImageVector.Builder(
    name = "NewLabel",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
  ).addPath(
    pathData = PathParser()
      .parsePathString(
        "M21 12l-4.37 6.16c-.37.52-.98.84-1.63.84h-3v-2h3l3.55-5L15 7H5v3H3V7c0-1.1.9-2 2-2h10c.65 0 1.26.31 1.63.84L21 12zm-11 3H7v-3H5v3H2v2h3v3h2v-3h3v-2z",
      )
      .toNodes(),
    fill = SolidColor(Color.Black),
  ).build()
}

/**
 * Compact Quick-Access-style tag strip with ModalBottomSheet Combobox selector:
 * - 0 selected tags: single `[ 🏷️ Add tags ]` button (no chevron).
 * - 1+ selected tags: `[ 🏷️+ ]` button + horizontal/expandable strip of selected chips
 *   (visual cap of 10 + `+N` overflow chip) + right chevron (`⌄`/`⌃`).
 * - Inside ModalBottomSheet: accent-insensitive live search + inline `+ Create "<text>"`
 *   with 8 semantic color dots and auto-preselected next available color.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CompactTagSelector(
  allTags: List<GroupTypeDefinition>,
  selectedTagIds: List<String>,
  onChangeSelected: (List<String>) -> Unit,
  onCreateTag: (GroupTypeDefinition) -> Unit,
  modifier: Modifier = Modifier,
) {
  val resources = LocalResources.current
  val configuration = LocalConfiguration.current

  var expanded by remember { mutableStateOf(false) }
  var showSheet by remember { mutableStateOf(false) }

  val selectedTags = remember(allTags, selectedTagIds) {
    val byId = allTags.associateBy { it.id }
    selectedTagIds.mapNotNull { byId[it] }
  }

  val visibleTags = remember(selectedTags) { selectedTags.take(MAX_VISIBLE_TAG_CHIPS) }
  val hiddenCount = (selectedTags.size - MAX_VISIBLE_TAG_CHIPS).coerceAtLeast(0)

  if (selectedTags.isEmpty()) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      Surface(
        onClick = { showSheet = true },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = LabelIconVector,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = stringResource(R.string.tags_add_cta),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  } else {
    Row(
      modifier = modifier.fillMaxWidth(),
      verticalAlignment = if (expanded) Alignment.Top else Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Surface(
        onClick = { showSheet = true },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.size(36.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = NewLabelIconVector,
            contentDescription = stringResource(R.string.tags_add_cta),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
      }

      if (expanded) {
        FlowRow(
          modifier = Modifier.weight(1f).padding(vertical = 2.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          visibleTags.forEach { tag ->
            SelectedTagChip(
              tag = tag,
              label = resolveGroupTypeLabel(resources, tag),
              onRemove = { onChangeSelected(selectedTagIds.filterNot { it == tag.id }) },
            )
          }
          if (hiddenCount > 0) {
            MoreTagsChip(
              hiddenCount = hiddenCount,
              onClick = { showSheet = true },
            )
          }
        }
      } else {
        LazyRow(
          modifier = Modifier.weight(1f),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
          contentPadding = PaddingValues(vertical = 2.dp),
        ) {
          items(visibleTags, key = { it.id }) { tag ->
            SelectedTagChip(
              tag = tag,
              label = resolveGroupTypeLabel(resources, tag),
              onRemove = { onChangeSelected(selectedTagIds.filterNot { it == tag.id }) },
            )
          }
          if (hiddenCount > 0) {
            item(key = "more_tags") {
              MoreTagsChip(
                hiddenCount = hiddenCount,
                onClick = { showSheet = true },
              )
            }
          }
        }
      }

      IconButton(
        onClick = { expanded = !expanded },
        modifier = Modifier.size(36.dp),
      ) {
        Icon(
          imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = stringResource(
            if (expanded) R.string.tags_collapse_cd else R.string.tags_expand_cd,
          ),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }

  if (showSheet) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var customColor by remember { mutableStateOf<SemanticColorKey?>(null) }

    val autoColor = remember(allTags) { pickNextSemanticColor(allTags) }
    val activeNewColor = customColor ?: autoColor

    val matchResult = remember(allTags, query, resources, configuration) {
      filterAndMatchTags(allTags, query) { tag -> resolveGroupTypeLabel(resources, tag) }
    }

    fun createInlineTag() {
      if (!matchResult.canCreate || matchResult.trimmedQuery.isEmpty()) return
      val newTag = GroupTypeDefinition(
        id = "gt-${UUID.randomUUID()}",
        name = matchResult.trimmedQuery,
        colorKey = activeNewColor,
      )
      onCreateTag(newTag)
      if (newTag.id !in selectedTagIds) {
        onChangeSelected(selectedTagIds + newTag.id)
      }
      query = ""
      customColor = null
    }

    val maxSheetHeight = (configuration.screenHeightDp * 0.85f).dp

    ModalBottomSheet(
      onDismissRequest = { showSheet = false },
      sheetState = sheetState,
      shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = maxSheetHeight)
          .imePadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Pinned top search / quick-create input
        OutlinedTextField(
          value = query,
          onValueChange = { query = it.take(MAX_TAG_NAME_LENGTH) },
          placeholder = { Text(stringResource(R.string.tags_search_or_create_placeholder)) },
          leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
          trailingIcon = if (query.isNotEmpty()) {
            {
              IconButton(
                onClick = {
                  query = ""
                  customColor = null
                },
              ) {
                Icon(
                  Icons.Rounded.Close,
                  contentDescription = stringResource(R.string.action_clear),
                )
              }
            }
          } else {
            null
          },
          singleLine = true,
          shape = CircleShape,
          keyboardOptions = KeyboardOptions(
            imeAction = if (matchResult.canCreate) ImeAction.Done else ImeAction.Search,
          ),
          keyboardActions = KeyboardActions(
            onDone = { if (matchResult.canCreate) createInlineTag() },
            onSearch = { if (matchResult.canCreate) createInlineTag() },
          ),
          modifier = Modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
              if (
                event.type == KeyEventType.KeyDown &&
                (event.key == Key.Enter || event.key == Key.NumPadEnter)
              ) {
                if (matchResult.canCreate) {
                  createInlineTag()
                }
                true
              } else {
                false
              }
            },
        )

        // Inline Quick Create card when query does not match an existing tag
        if (matchResult.canCreate) {
          val newColorTokens = activeNewColor.visualTokens()
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Surface(
                onClick = ::createInlineTag,
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(12.dp)
                      .clip(CircleShape)
                      .background(newColorTokens.accent),
                  )
                  Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = stringResource(R.string.tags_create_inline_cta, matchResult.trimmedQuery),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                SemanticColorKey.entries.forEach { colorKey ->
                  val tokens = colorKey.visualTokens()
                  val isSelected = activeNewColor == colorKey
                  Box(
                    modifier = Modifier
                      .size(28.dp)
                      .clip(CircleShape)
                      .background(tokens.accent)
                      .then(
                        if (isSelected) {
                          Modifier.border(
                            BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
                            CircleShape,
                          )
                        } else {
                          Modifier
                        },
                      )
                      .clickable { customColor = colorKey },
                    contentAlignment = Alignment.Center,
                  ) {
                    if (isSelected) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.background,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }

        // Scrollable existing tags list (no visible vertical scrollbar)
        if (matchResult.filteredTags.isEmpty()) {
          if (!matchResult.canCreate) {
            Box(
              modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = stringResource(
                  if (allTags.isEmpty()) R.string.filter_no_tags else R.string.tags_no_matches_hint,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            items(matchResult.filteredTags, key = { it.id }) { tag ->
              val selected = tag.id in selectedTagIds
              val tokens = tag.colorKey.visualTokens()
              val label = resolveGroupTypeLabel(resources, tag)
              Surface(
                onClick = {
                  val next = if (selected) {
                    selectedTagIds.filterNot { it == tag.id }
                  } else {
                    selectedTagIds + tag.id
                  }
                  onChangeSelected(next)
                },
                shape = RoundedCornerShape(14.dp),
                color = if (selected) {
                  MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                } else {
                  Color.Transparent
                },
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(12.dp)
                      .clip(CircleShape)
                      .background(tokens.accent),
                  )
                  Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                  )
                  if (selected) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SelectedTagChip(
  tag: GroupTypeDefinition,
  label: String,
  onRemove: () -> Unit,
) {
  val tokens = tag.colorKey.visualTokens()
  Surface(
    shape = CircleShape,
    color = tokens.container,
  ) {
    Row(
      modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .size(7.dp)
          .clip(CircleShape)
          .background(tokens.accent),
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = tokens.onContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 160.dp),
      )
      Spacer(Modifier.width(2.dp))
      Box(
        modifier = Modifier
          .size(22.dp)
          .clip(CircleShape)
          .clickable(onClick = onRemove),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = stringResource(R.string.tags_remove_chip_cd, label),
          tint = tokens.onContainer.copy(alpha = 0.8f),
          modifier = Modifier.size(14.dp),
        )
      }
    }
  }
}

@Composable
private fun MoreTagsChip(
  hiddenCount: Int,
  onClick: () -> Unit,
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Text(
      text = "+$hiddenCount",
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
    )
  }
}
