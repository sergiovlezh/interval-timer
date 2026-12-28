import {
  VALID_SEMANTIC_COLORS,
  type GroupTypeDefinition,
  type SemanticColorKey,
} from './models.ts';

export const MAX_VISIBLE_TAG_CHIPS = 10;
export const MAX_TAG_NAME_LENGTH = 32;

/** Case- and accent-insensitive normalization for tag filtering and duplicate checks. */
export function normalizeTagSearch(text: string): string {
  return text
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim();
}

export interface TagFilterMatchResult {
  trimmedQuery: string;
  filteredTags: GroupTypeDefinition[];
  hasExactMatch: boolean;
  canCreate: boolean;
}

export function filterAndMatchTags(
  tags: readonly GroupTypeDefinition[],
  rawQuery: string,
  getLabel: (tag: GroupTypeDefinition) => string,
): TagFilterMatchResult {
  const trimmedQuery = rawQuery.trim().slice(0, MAX_TAG_NAME_LENGTH);
  const normQuery = normalizeTagSearch(trimmedQuery);

  if (normQuery.length === 0) {
    return {
      trimmedQuery: '',
      filteredTags: [...tags],
      hasExactMatch: false,
      canCreate: false,
    };
  }

  const filteredTags: GroupTypeDefinition[] = [];
  let hasExactMatch = false;

  for (const tag of tags) {
    const normLabel = normalizeTagSearch(getLabel(tag));
    if (normLabel === normQuery) {
      hasExactMatch = true;
    }
    if (normLabel.includes(normQuery)) {
      filteredTags.push(tag);
    }
  }

  return {
    trimmedQuery,
    filteredTags,
    hasExactMatch,
    canCreate: trimmedQuery.length > 0 && !hasExactMatch,
  };
}

/**
 * Picks the next available semantic color in palette order (first unused color,
 * or least-used color when all 8 are already assigned).
 */
export function pickNextSemanticColor(
  existingTags: readonly Pick<GroupTypeDefinition, 'colorKey'>[],
): SemanticColorKey {
  const counts = new Map<SemanticColorKey, number>();
  for (const key of VALID_SEMANTIC_COLORS) {
    counts.set(key, 0);
  }
  for (const tag of existingTags) {
    counts.set(tag.colorKey, (counts.get(tag.colorKey) ?? 0) + 1);
  }

  let bestKey: SemanticColorKey = VALID_SEMANTIC_COLORS[0];
  let bestCount = Number.POSITIVE_INFINITY;
  for (const key of VALID_SEMANTIC_COLORS) {
    const count = counts.get(key) ?? 0;
    if (count < bestCount) {
      bestCount = count;
      bestKey = key;
      if (count === 0) break;
    }
  }
  return bestKey;
}
