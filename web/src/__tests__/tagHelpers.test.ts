import { describe, expect, it } from 'vitest';
import { DEFAULT_GROUP_TYPES, type GroupTypeDefinition } from '../domain/models.ts';
import {
  filterAndMatchTags,
  normalizeTagSearch,
  pickNextSemanticColor,
} from '../domain/tagHelpers.ts';

const ES_SEED_LABELS: Record<string, string> = {
  group_type_exercise: 'Ejercicio',
  group_type_warmup: 'Calentamiento',
  group_type_stretch: 'Estiramiento',
  group_type_superset: 'Superserie',
};

function labelOf(tag: GroupTypeDefinition): string {
  if (tag.defaultNameKey) return ES_SEED_LABELS[tag.defaultNameKey] ?? tag.name;
  return tag.name;
}

describe('tagHelpers', () => {
  it('normalizes accents, case, and whitespace', () => {
    expect(normalizeTagSearch('  Músculo & Aérobico  ')).toBe('musculo & aerobico');
  });

  it('filters accent-insensitively and blocks duplicate creation including translated seed tags', () => {
    const tags: GroupTypeDefinition[] = [
      ...DEFAULT_GROUP_TYPES,
      { id: 'gt-1', name: 'Movilidad torácica', colorKey: 'SKY_BLUE' },
    ];

    const sub = filterAndMatchTags(tags, 'toracica', labelOf);
    expect(sub.filteredTags.map((t) => t.id)).toEqual(['gt-1']);
    expect(sub.hasExactMatch).toBe(false);
    expect(sub.canCreate).toBe(true);

    const exactCustom = filterAndMatchTags(tags, '  movilidad TORACICA ', labelOf);
    expect(exactCustom.hasExactMatch).toBe(true);
    expect(exactCustom.canCreate).toBe(false);

    const exactSeed = filterAndMatchTags(tags, 'calentamiento', labelOf);
    expect(exactSeed.filteredTags.map((t) => t.id)).toEqual(['gt-warmup']);
    expect(exactSeed.hasExactMatch).toBe(true);
    expect(exactSeed.canCreate).toBe(false);
  });

  it('auto-picks the first unused semantic color and cycles least-used when all 8 are taken', () => {
    // DEFAULT_GROUP_TYPES uses MINT_TEAL, AMBER, LAVENDER, CORAL -> next unused is SKY_BLUE
    expect(pickNextSemanticColor(DEFAULT_GROUP_TYPES)).toBe('SKY_BLUE');

    const allEight: Array<Pick<GroupTypeDefinition, 'colorKey'>> = [
      { colorKey: 'MINT_TEAL' },
      { colorKey: 'SKY_BLUE' },
      { colorKey: 'AMBER' },
      { colorKey: 'LAVENDER' },
      { colorKey: 'SLATE' },
      { colorKey: 'CORAL' },
      { colorKey: 'CYAN' },
      { colorKey: 'MONO' },
      { colorKey: 'MINT_TEAL' },
    ];
    expect(pickNextSemanticColor(allEight)).toBe('SKY_BLUE');
  });
});
