import type { SemanticColorKey } from './models.ts';

export interface SemanticColorVars {
  accentVar: string;
  containerVar: string;
  onContainerVar: string;
}

const TOKEN_BASE_BY_KEY: Record<SemanticColorKey, string> = {
  MINT_TEAL: 'work',
  SKY_BLUE: 'rest',
  AMBER: 'prep',
  LAVENDER: 'cooldown',
  SLATE: 'block',
  CORAL: 'coral',
  CYAN: 'cyan',
  MONO: 'mono',
};

/** Maps a closed SemanticColorKey to its adaptive Dark/Light CSS custom properties in theme.css. */
export function getSemanticColorVars(colorKey: SemanticColorKey): SemanticColorVars {
  const token = TOKEN_BASE_BY_KEY[colorKey] ?? 'block';
  return {
    accentVar: `var(--color-phase-${token})`,
    containerVar: `var(--color-phase-${token}-container)`,
    onContainerVar: `var(--color-phase-on-${token}-container)`,
  };
}
