package com.sergiovlezh.intervaltimer.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sergiovlezh.intervaltimer.R
import com.sergiovlezh.intervaltimer.domain.engine.formatDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.formatEstimatedDurationSeconds
import com.sergiovlezh.intervaltimer.domain.engine.resolveBlockType
import com.sergiovlezh.intervaltimer.domain.model.BUILTIN_BLOCK_TYPES
import com.sergiovlezh.intervaltimer.domain.model.DEFAULT_BLOCK_ICON
import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.MAX_TARGET_REPS
import com.sergiovlezh.intervaltimer.domain.model.VALID_BLOCK_ICONS
import com.sergiovlezh.intervaltimer.ui.groups.timeBlockIconFor
import java.text.BreakIterator

private val QUICK_EMOJIS = listOf(
  "⏱️", "💧", "🧘", "🏋️", "⚡", "⏸️", "🏃", "🔥", "💪", "🤸", "🚴", "🥊",
  "🫁", "🧠", "☕", "🍅", "🎯", "🔔", "🎵", "🧊", "🩹", "⭐", "🏁", "✅",
  "🧘‍♀️", "🏊", "🧗", "🚶", "🫀", "🥤", "🍎", "📚", "💻", "✍️", "🌿", "🔄",
)

data class BlockIconSelection(
  val iconName: String = DEFAULT_BLOCK_ICON,
  val iconEmoji: String? = null,
)

private enum class IconPickerTab { ICONS, EMOJI, NONE }

private fun extractLastEmojiGrapheme(raw: String): String? {
  val trimmed = raw.trim()
  if (trimmed.isEmpty()) return null
  val iterator = BreakIterator.getCharacterInstance()
  iterator.setText(trimmed)
  var last: String? = null
  var start = iterator.first()
  var end = iterator.next()
  while (end != BreakIterator.DONE) {
    val seg = trimmed.substring(start, end)
    if (seg.isNotBlank()) last = seg.take(8)
    start = end
    end = iterator.next()
  }
  return last
}

/** Pill-shaped primary-container Save button for all full-screen editor TopAppBars. */
@Composable
fun EditorSavePillButton(
  enabled: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Button(
    onClick = onClick,
    enabled = enabled,
    shape = CircleShape,
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
    colors = ButtonDefaults.buttonColors(
      containerColor = MaterialTheme.colorScheme.primaryContainer,
      contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
      disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
    ),
    modifier = modifier.padding(end = 8.dp).height(38.dp),
  ) {
    Text(
      text = stringResource(R.string.action_save),
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
  }
}

/** Shared summary row (structural kind chip + total duration chip) and brief description. */
@Composable
fun EditorSummaryHeader(
  kindLabel: String,
  durationText: String,
  description: String,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
      ) {
        Text(
          text = kindLabel,
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
      ) {
        Text(
          text = durationText,
          style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum",
          ),
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
      }
    }
    Text(
      text = description,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

/** Collapsible 3-tab icon picker (collapsed by default): Icons / Emoji / None. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockIconPicker(
  value: BlockIconSelection,
  onChange: (BlockIconSelection) -> Unit,
  defaultIconName: String = DEFAULT_BLOCK_ICON,
  modifier: Modifier = Modifier,
) {
  val fallbackIcon = if (defaultIconName == "none") DEFAULT_BLOCK_ICON else defaultIconName
  var expanded by remember { mutableStateOf(false) }
  var tab by remember {
    mutableStateOf(
      when {
        !value.iconEmoji.isNullOrBlank() -> IconPickerTab.EMOJI
        value.iconName == "none" -> IconPickerTab.NONE
        else -> IconPickerTab.ICONS
      },
    )
  }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { expanded = !expanded }
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.icon_label),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!expanded) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
              Box(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
              ) {
                when {
                  !value.iconEmoji.isNullOrBlank() -> Text(text = value.iconEmoji, fontSize = 15.sp)
                  value.iconName != "none" -> Icon(
                    imageVector = timeBlockIconFor(value.iconName),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  else -> Text(
                    text = stringResource(R.string.icon_tab_none),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
          Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          val tabs = listOf(
            IconPickerTab.ICONS to R.string.icon_tab_icons,
            IconPickerTab.EMOJI to R.string.icon_tab_emoji,
            IconPickerTab.NONE to R.string.icon_tab_none,
          )
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { index, (id, labelRes) ->
              SegmentedButton(
                selected = tab == id,
                onClick = {
                  tab = id
                  when (id) {
                    IconPickerTab.NONE -> onChange(BlockIconSelection(iconName = "none", iconEmoji = null))
                    IconPickerTab.ICONS -> {
                      if (value.iconName == "none" || !value.iconEmoji.isNullOrBlank()) {
                        onChange(BlockIconSelection(iconName = fallbackIcon, iconEmoji = null))
                      }
                    }
                    IconPickerTab.EMOJI -> Unit
                  }
                },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
                label = { Text(stringResource(labelRes), maxLines = 1) },
              )
            }
          }

          when (tab) {
            IconPickerTab.ICONS -> {
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                VALID_BLOCK_ICONS.forEach { key ->
                  val selected = value.iconEmoji.isNullOrBlank() && value.iconName == key
                  Surface(
                    onClick = { onChange(BlockIconSelection(iconName = key, iconEmoji = null)) },
                    shape = CircleShape,
                    color = if (selected) {
                      MaterialTheme.colorScheme.primaryContainer
                    } else {
                      MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                    contentColor = if (selected) {
                      MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                      MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(44.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = timeBlockIconFor(key),
                        contentDescription = key,
                        modifier = Modifier.size(22.dp),
                      )
                    }
                  }
                }
              }
            }

            IconPickerTab.EMOJI -> {
              Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.size(48.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(
                        text = value.iconEmoji?.takeIf { it.isNotBlank() } ?: "😀",
                        fontSize = 24.sp,
                        modifier = Modifier.alpha(if (value.iconEmoji.isNullOrBlank()) 0.45f else 1f),
                      )
                    }
                  }
                  OutlinedTextField(
                    value = value.iconEmoji.orEmpty(),
                    onValueChange = { raw ->
                      val picked = extractLastEmojiGrapheme(raw)
                      onChange(
                        if (picked != null) {
                          BlockIconSelection(iconName = fallbackIcon, iconEmoji = picked)
                        } else {
                          BlockIconSelection(iconName = fallbackIcon, iconEmoji = null)
                        },
                      )
                    },
                    label = { Text(stringResource(R.string.emoji_input_label)) },
                    placeholder = { Text(stringResource(R.string.emoji_input_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                  )
                }

                Text(
                  text = stringResource(R.string.emoji_input_hint),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                FlowRow(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  QUICK_EMOJIS.forEach { emoji ->
                    val selected = value.iconEmoji == emoji
                    Surface(
                      onClick = { onChange(BlockIconSelection(iconName = fallbackIcon, iconEmoji = emoji)) },
                      shape = RoundedCornerShape(12.dp),
                      color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                      } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                      },
                      modifier = Modifier.size(40.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Text(text = emoji, fontSize = 20.sp)
                      }
                    }
                  }
                }
              }
            }

            IconPickerTab.NONE -> {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = stringResource(R.string.icon_none_hint),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(14.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

/**
 * Collapsible "Repetition options" accordion for Work & General blocks and Timer Quick Builder.
 * Collapsed by default when both targetReps and manualAdvance are unset.
 */
@Composable
fun RepsConfigSection(
  targetReps: Int?,
  manualAdvance: Boolean,
  onChangeReps: (Int?) -> Unit,
  onChangeManual: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(targetReps != null || manualAdvance) }
  var text by remember(targetReps) { mutableStateOf(targetReps?.toString().orEmpty()) }

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { expanded = !expanded }
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = stringResource(R.string.reps_options_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (!expanded && targetReps != null && targetReps >= 1) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
            ) {
              Text(
                text = stringResource(R.string.reps_badge, targetReps),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }
        }
        Icon(
          imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      AnimatedVisibility(visible = expanded) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          OutlinedTextField(
            value = text,
            onValueChange = { raw ->
              val digits = raw.filter { it.isDigit() }.take(3)
              text = digits
              val parsed = digits.toIntOrNull()?.coerceIn(1, MAX_TARGET_REPS)
              onChangeReps(parsed)
              if (parsed == null && manualAdvance) {
                onChangeManual(false)
              }
            },
            label = {
              val hint = stringResource(
                if (manualAdvance) R.string.reps_required_hint else R.string.reps_optional_hint,
              )
              Text("${stringResource(R.string.reps_label)} ($hint)")
            },
            placeholder = { Text(stringResource(R.string.reps_placeholder)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            isError = manualAdvance && (targetReps == null || targetReps < 1),
            modifier = Modifier.fillMaxWidth(),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
              Text(
                text = stringResource(R.string.reps_manual_toggle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.reps_manual_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = manualAdvance,
              onCheckedChange = { checked -> onChangeManual(checked) },
            )
          }
        }
      }
    }
  }
}

/** Centered duration card with full-width `− MM:SS +` stepper (disabled with estimate on manual reps). */
@Composable
fun DurationCard(
  accentColor: Color,
  seconds: Int,
  disabled: Boolean = false,
  estimatedSeconds: Int? = null,
  onDecrease: () -> Unit,
  onIncrease: () -> Unit,
  onPick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)
        .alpha(if (disabled) 0.55f else 1f),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accentColor))
        Text(
          text = stringResource(R.string.duration_label),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        FilledTonalIconButton(
          onClick = onDecrease,
          enabled = !disabled && seconds > 1,
          modifier = Modifier.size(52.dp),
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
          ),
        ) {
          Icon(Icons.Rounded.Remove, contentDescription = null)
        }

        Surface(
          onClick = onPick,
          enabled = !disabled,
          shape = CircleShape,
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
          modifier = Modifier.widthIn(min = 132.dp),
        ) {
          Text(
            text = if (disabled && estimatedSeconds != null) {
              formatEstimatedDurationSeconds(estimatedSeconds, isEstimated = true)
            } else {
              formatDurationSeconds(seconds)
            },
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
          )
        }

        FilledTonalIconButton(
          onClick = onIncrease,
          enabled = !disabled && seconds < 3599,
          modifier = Modifier.size(52.dp),
          colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
          ),
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null)
        }
      }

      if (disabled) {
        Text(
          text = stringResource(R.string.reps_estimated_hint),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

/** Collapsible 5 built-in block type selector accordion (collapsed by default). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockTypeSelector(
  selectedTypeId: String,
  onSelect: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var expanded by remember { mutableStateOf(false) }
  val activeType = resolveBlockType(selectedTypeId)
  val activeTokens = activeType.colorKey.visualTokens()

  Surface(
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { expanded = !expanded }
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.block_type_label),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (!expanded) {
            Surface(shape = CircleShape, color = activeTokens.container) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(activeTokens.accent),
                )
                Text(
                  text = resolveBlockTypeLabel(activeType),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = activeTokens.onContainer,
                )
              }
            }
          }
          Icon(
            imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      AnimatedVisibility(visible = expanded) {
        FlowRow(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          BUILTIN_BLOCK_TYPES.forEach { bt ->
            val selected = bt.id == selectedTypeId
            val tokens = bt.colorKey.visualTokens()
            FilterChip(
              selected = selected,
              onClick = { onSelect(bt.id) },
              shape = CircleShape,
              label = { Text(resolveBlockTypeLabel(bt)) },
              leadingIcon = {
                Box(
                  modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(tokens.accent),
                )
              },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = tokens.container,
                selectedLabelColor = tokens.onContainer,
              ),
            )
          }
        }
      }
    }
  }
}

/** Multi-select tag chip row (no "None" option — empty selection means no tags). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagMultiSelector(
  allTags: List<GroupTypeDefinition>,
  selectedTagIds: List<String>,
  onToggle: (String) -> Unit,
  label: String = stringResource(R.string.group_tags_label),
  modifier: Modifier = Modifier,
) {
  if (allTags.isEmpty()) return
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      allTags.forEach { tag ->
        val selected = tag.id in selectedTagIds
        val tokens = tag.colorKey.visualTokens()
        FilterChip(
          selected = selected,
          onClick = { onToggle(tag.id) },
          shape = CircleShape,
          label = { Text(resolveGroupTypeLabel(tag)) },
          leadingIcon = {
            Box(
              modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(tokens.accent),
            )
          },
          colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
          ),
          border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        )
      }
    }
  }
}
