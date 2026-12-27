package com.sergiovlezh.intervaltimer.domain.engine

import com.sergiovlezh.intervaltimer.domain.model.GroupTypeDefinition
import com.sergiovlezh.intervaltimer.domain.model.SemanticColorKey
import java.text.Normalizer

const val MAX_VISIBLE_TAG_CHIPS = 10
const val MAX_TAG_NAME_LENGTH = 32

private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

/** Case- and accent-insensitive normalization for tag filtering and duplicate checks. */
fun normalizeTagSearch(text: String): String {
  val decomposed = Normalizer.normalize(text, Normalizer.Form.NFD)
  return decomposed.replace(DIACRITICS_REGEX, "").lowercase().trim()
}

data class TagFilterMatchResult(
  val trimmedQuery: String,
  val filteredTags: List<GroupTypeDefinition>,
  val hasExactMatch: Boolean,
  val canCreate: Boolean,
)

fun filterAndMatchTags(
  tags: List<GroupTypeDefinition>,
  rawQuery: String,
  getLabel: (GroupTypeDefinition) -> String,
): TagFilterMatchResult {
  val trimmedQuery = rawQuery.trim().take(MAX_TAG_NAME_LENGTH)
  val normQuery = normalizeTagSearch(trimmedQuery)

  if (normQuery.isEmpty()) {
    return TagFilterMatchResult(
      trimmedQuery = "",
      filteredTags = tags,
      hasExactMatch = false,
      canCreate = false,
    )
  }

  val filtered = mutableListOf<GroupTypeDefinition>()
  var hasExactMatch = false

  for (tag in tags) {
    val normLabel = normalizeTagSearch(getLabel(tag))
    if (normLabel == normQuery) {
      hasExactMatch = true
    }
    if (normLabel.contains(normQuery)) {
      filtered.add(tag)
    }
  }

  return TagFilterMatchResult(
    trimmedQuery = trimmedQuery,
    filteredTags = filtered,
    hasExactMatch = hasExactMatch,
    canCreate = trimmedQuery.isNotEmpty() && !hasExactMatch,
  )
}

/**
 * Picks the next available semantic color in palette order (first unused color,
 * or least-used color when all 8 are already assigned).
 */
fun pickNextSemanticColor(existingTags: List<GroupTypeDefinition>): SemanticColorKey {
  val allColors = SemanticColorKey.entries
  val counts = IntArray(allColors.size)
  for (tag in existingTags) {
    counts[tag.colorKey.ordinal]++
  }

  var bestIdx = 0
  var bestCount = Int.MAX_VALUE
  for (i in allColors.indices) {
    val c = counts[i]
    if (c < bestCount) {
      bestCount = c
      bestIdx = i
      if (c == 0) break
    }
  }
  return allColors[bestIdx]
}
