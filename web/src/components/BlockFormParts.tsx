import { useId, useState } from 'react';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { formatDurationSeconds } from '../domain/formatters.ts';
import {
  MAX_TARGET_REPS,
  VALID_BLOCK_ICONS,
  type BlockTypeDefinition,
  type TimeBlockIconKey,
} from '../domain/models.ts';
import { useI18n } from '../i18n/index.tsx';
import { AddIcon, ExpandLessIcon, ExpandMoreIcon, RemoveIcon, TimeBlockIcon } from './Icons.tsx';

const EMOJIS = [
  '⏱️', '💧', '🧘', '🏋️', '⚡', '⏸️', '🏃', '🔥', '💪', '🤸', '🚴', '🥊',
  '🫁', '🧠', '☕', '🍅', '🎯', '🔔', '🎵', '🧊', '🩹', '⭐', '🏁', '✅',
  '🧘‍♀️', '🏊', '🧗', '🚶', '🫀', '🥤', '🍎', '📚', '💻', '✍️', '🌿', '🔄',
];

function extractLastEmojiGrapheme(raw: string): string | null {
  const trimmed = raw.trim();
  if (!trimmed) return null;
  const SegmenterCtor = (Intl as { Segmenter?: new (loc?: string, opts?: { granularity: string }) => { segment: (s: string) => Iterable<{ segment: string }> } }).Segmenter;
  const segments = SegmenterCtor
    ? Array.from(new SegmenterCtor(undefined, { granularity: 'grapheme' }).segment(trimmed), (x) => x.segment)
    : Array.from(trimmed);
  for (let i = segments.length - 1; i >= 0; i -= 1) {
    const seg = segments[i];
    if (seg.trim().length > 0) return seg.slice(0, 8);
  }
  return null;
}

type IconTab = 'icons' | 'emoji' | 'none';

export interface IconValue {
  iconName: TimeBlockIconKey;
  iconEmoji?: string;
}

/** Collapsible Block Type selector accordion (collapsed by default). */
export function BlockTypeAccordion({
  blockTypes,
  selectedTypeId,
  resolveLabel,
  onSelect,
  compact = false,
}: {
  blockTypes: readonly BlockTypeDefinition[];
  selectedTypeId: string;
  resolveLabel: (bt: BlockTypeDefinition) => string;
  onSelect: (typeId: string) => void;
  compact?: boolean;
}) {
  const { t } = useI18n();
  const [expanded, setExpanded] = useState(false);
  const activeType = blockTypes.find((bt) => bt.id === selectedTypeId) ?? blockTypes[0];
  const activeColors = getSemanticColorVars(activeType?.colorKey ?? 'SLATE');

  return (
    <div
      className={`flex flex-col rounded-2xl bg-surface-container ${compact ? 'px-3 py-1.5' : 'px-4 py-2'}`}
    >
      <button
        type="button"
        aria-expanded={expanded}
        onClick={() => setExpanded((prev) => !prev)}
        className="flex min-h-10 w-full items-center justify-between gap-2 text-left"
      >
        <span
          className={`${compact ? 'text-xs' : 'text-sm'} truncate font-semibold text-on-surface-variant`}
        >
          {t('block_type_label')}
        </span>
        <div className="flex shrink-0 items-center gap-1.5">
          {!expanded && activeType ? (
            <span
              style={{
                backgroundColor: activeColors.containerVar,
                color: activeColors.onContainerVar,
              }}
              className="flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold"
            >
              <span
                className="h-2 w-2 rounded-full"
                style={{ backgroundColor: activeColors.accentVar }}
                aria-hidden="true"
              />
              <span>{resolveLabel(activeType)}</span>
            </span>
          ) : null}
          {expanded ? (
            <ExpandLessIcon className="h-5 w-5 text-on-surface-variant" />
          ) : (
            <ExpandMoreIcon className="h-5 w-5 text-on-surface-variant" />
          )}
        </div>
      </button>

      {expanded ? (
        <div className="flex flex-wrap gap-1.5 pb-2 pt-1.5">
          {blockTypes.map((bt) => {
            const selected = bt.id === selectedTypeId;
            const colors = getSemanticColorVars(bt.colorKey);
            return (
              <button
                key={bt.id}
                type="button"
                aria-pressed={selected}
                onClick={() => onSelect(bt.id)}
                className={`flex min-h-9 items-center gap-1.5 rounded-full border px-3 text-xs font-semibold ${
                  selected
                    ? 'border-transparent'
                    : 'border-outline-variant bg-surface-container-low text-on-surface'
                }`}
                style={
                  selected
                    ? { backgroundColor: colors.containerVar, color: colors.onContainerVar }
                    : undefined
                }
              >
                <span
                  className="h-2 w-2 rounded-full"
                  style={{ backgroundColor: colors.accentVar }}
                  aria-hidden="true"
                />
                <span>{resolveLabel(bt)}</span>
              </button>
            );
          })}
        </div>
      ) : null}
    </div>
  );
}

export function IconPicker({
  value,
  onChange,
  defaultIconName = 'timer',
  compact = false,
}: {
  value: IconValue;
  onChange: (next: IconValue) => void;
  defaultIconName?: TimeBlockIconKey;
  compact?: boolean;
}) {
  const { t } = useI18n();
  const [expanded, setExpanded] = useState(false);
  const [tab, setTab] = useState<IconTab>(() =>
    value.iconEmoji ? 'emoji' : value.iconName === 'none' ? 'none' : 'icons',
  );

  const fallbackIcon: TimeBlockIconKey = defaultIconName === 'none' ? 'timer' : defaultIconName;

  const tabs: Array<{ id: IconTab; label: string }> = [
    { id: 'icons', label: t('icon_tab_icons') },
    { id: 'emoji', label: t('icon_tab_emoji') },
    { id: 'none', label: t('icon_tab_none') },
  ];

  const selectTab = (next: IconTab) => {
    setTab(next);
    if (next === 'none') onChange({ iconName: 'none' });
    else if (next === 'icons' && (value.iconName === 'none' || value.iconEmoji)) {
      onChange({ iconName: fallbackIcon });
    }
  };

  return (
    <div
      className={`flex flex-col rounded-2xl bg-surface-container ${compact ? 'px-3 py-1.5' : 'px-4 py-2'}`}
    >
      <button
        type="button"
        aria-expanded={expanded}
        onClick={() => setExpanded((prev) => !prev)}
        className="flex min-h-10 w-full items-center justify-between gap-2 text-left"
      >
        <span
          className={`${compact ? 'text-xs' : 'text-sm'} truncate font-semibold text-on-surface-variant`}
        >
          {t('icon_label')}
        </span>
        <div className="flex shrink-0 items-center gap-1.5">
          {!expanded ? (
            value.iconEmoji ? (
              <span className="flex min-h-7 items-center justify-center rounded-full bg-surface-container-high px-2.5 text-base leading-none">
                {value.iconEmoji}
              </span>
            ) : value.iconName !== 'none' ? (
              <span className="flex h-7 w-7 items-center justify-center rounded-full bg-surface-container-high text-primary">
                <TimeBlockIcon iconKey={value.iconName} className="h-4 w-4" />
              </span>
            ) : (
              <span className="rounded-full bg-surface-container-high px-2.5 py-1 text-xs font-medium text-on-surface-variant">
                {t('icon_tab_none')}
              </span>
            )
          ) : null}
          {expanded ? (
            <ExpandLessIcon className="h-5 w-5 text-on-surface-variant" />
          ) : (
            <ExpandMoreIcon className="h-5 w-5 text-on-surface-variant" />
          )}
        </div>
      </button>

      {expanded ? (
        <div className="flex flex-col gap-3 pb-2 pt-1.5">
          <div role="tablist" className="flex rounded-full bg-surface-container-low p-1">
            {tabs.map((tb) => (
              <button
                key={tb.id}
                type="button"
                role="tab"
                aria-selected={tab === tb.id}
                onClick={() => selectTab(tb.id)}
                className={`min-h-9 flex-1 rounded-full text-xs font-semibold transition-colors ${
                  tab === tb.id
                    ? 'bg-primary-container text-on-primary-container'
                    : 'text-on-surface-variant hover:text-on-surface'
                }`}
              >
                {tb.label}
              </button>
            ))}
          </div>

          {tab === 'icons' ? (
            <div className="flex flex-wrap items-center gap-2">
              {VALID_BLOCK_ICONS.map((key) => {
                const active = !value.iconEmoji && value.iconName === key;
                return (
                  <button
                    key={key}
                    type="button"
                    aria-label={key}
                    aria-pressed={active}
                    onClick={() => onChange({ iconName: key })}
                    className={`flex h-11 w-11 items-center justify-center rounded-full transition-colors ${
                      active
                        ? 'bg-primary-container text-on-primary-container'
                        : 'bg-surface-container-high text-on-surface hover:bg-surface-container-highest'
                    }`}
                  >
                    <TimeBlockIcon iconKey={key} className="h-5 w-5" />
                  </button>
                );
              })}
            </div>
          ) : null}

          {tab === 'emoji' ? (
            <div className="flex flex-col gap-3">
              <div className="flex flex-col gap-1.5">
                <div className="flex items-center gap-2">
                  <span
                    className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-2xl bg-surface-container-high text-2xl ${
                      value.iconEmoji ? '' : 'opacity-50'
                    }`}
                    aria-hidden="true"
                  >
                    {value.iconEmoji || '😀'}
                  </span>
                  <input
                    type="text"
                    aria-label={t('emoji_input_label')}
                    placeholder={t('emoji_input_placeholder')}
                    value={value.iconEmoji ?? ''}
                    onChange={(e) => {
                      const picked = extractLastEmojiGrapheme(e.target.value);
                      onChange(
                        picked
                          ? { iconName: fallbackIcon, iconEmoji: picked }
                          : { iconName: fallbackIcon },
                      );
                    }}
                    className="min-h-11 min-w-0 flex-1 rounded-xl border border-outline bg-surface-container-low px-3.5 text-sm text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
                  />
                </div>
                <p className="text-[11px] text-on-surface-variant">{t('emoji_input_hint')}</p>
              </div>
              <div className="grid grid-cols-6 gap-2">
                {EMOJIS.map((emoji) => {
                  const active = value.iconEmoji === emoji;
                  return (
                    <button
                      key={emoji}
                      type="button"
                      aria-label={emoji}
                      aria-pressed={active}
                      onClick={() => onChange({ iconName: fallbackIcon, iconEmoji: emoji })}
                      className={`flex h-11 items-center justify-center rounded-2xl text-xl transition-colors ${
                        active
                          ? 'bg-primary-container ring-2 ring-primary'
                          : 'bg-surface-container-low hover:bg-surface-container-highest'
                      }`}
                    >
                      {emoji}
                    </button>
                  );
                })}
              </div>
            </div>
          ) : null}

          {tab === 'none' ? (
            <p className="rounded-2xl bg-surface-container-low px-3.5 py-3 text-xs text-on-surface-variant">
              {t('icon_none_hint')}
            </p>
          ) : null}
        </div>
      ) : null}
    </div>
  );
}

/** Target repetitions & manual-advance checkbox (Work and General blocks). */
export function RepsConfigSection({
  targetReps,
  manualAdvance,
  onChangeReps,
  onChangeManual,
  compact = false,
}: {
  targetReps?: number;
  manualAdvance: boolean;
  onChangeReps: (reps?: number) => void;
  onChangeManual: (manual: boolean) => void;
  compact?: boolean;
}) {
  const { t } = useI18n();
  const checkId = useId();
  const repsId = useId();
  const [expanded, setExpanded] = useState<boolean>(
    () => Boolean(manualAdvance || (targetReps && targetReps >= 1)),
  );
  const isOpen = expanded || (manualAdvance && !targetReps);

  const handleInput = (raw: string) => {
    const digits = raw.replace(/\D/g, '');
    if (!digits) {
      onChangeReps(undefined);
      return;
    }
    const parsed = Math.min(MAX_TARGET_REPS, Math.max(1, parseInt(digits, 10)));
    onChangeReps(parsed);
  };

  return (
    <div
      className={`flex flex-col ${
        compact ? 'pt-0.5' : 'rounded-3xl bg-surface-container px-4 py-2'
      }`}
    >
      <button
        type="button"
        aria-expanded={isOpen}
        onClick={() => setExpanded((prev) => !prev)}
        className="flex min-h-10 w-full items-center justify-between gap-2 text-left"
      >
        <div className="flex min-w-0 items-center gap-2">
          <span
            className={`${compact ? 'text-xs' : 'text-sm'} truncate font-semibold text-on-surface-variant`}
          >
            {t('reps_options_title')}
          </span>
          {!isOpen && targetReps && targetReps >= 1 ? (
            <span className="shrink-0 rounded-full bg-surface-container-high px-2 py-0.5 text-[10px] font-semibold text-primary">
              {t('reps_badge', targetReps)}
            </span>
          ) : null}
        </div>
        {isOpen ? (
          <ExpandLessIcon className="h-5 w-5 shrink-0 text-on-surface-variant" />
        ) : (
          <ExpandMoreIcon className="h-5 w-5 shrink-0 text-on-surface-variant" />
        )}
      </button>

      {isOpen ? (
        <div className="flex flex-col gap-2.5 pb-2 pt-1.5">
          <label
            htmlFor={checkId}
            className="flex cursor-pointer items-start gap-2.5 text-left"
          >
            <input
              id={checkId}
              type="checkbox"
              checked={manualAdvance}
              onChange={(e) => onChangeManual(e.target.checked)}
              className="mt-0.5 h-4 w-4 shrink-0 accent-primary"
            />
            <div className="min-w-0 flex-1">
              <p className={`${compact ? 'text-xs' : 'text-sm'} font-semibold text-on-surface`}>
                {t('reps_manual_toggle')}
              </p>
              <p className="text-[11px] leading-snug text-on-surface-variant">
                {t('reps_manual_desc')}
              </p>
            </div>
          </label>

          <div className="flex items-center justify-between gap-2">
            <label htmlFor={repsId} className="min-w-0 text-xs font-medium text-on-surface-variant">
              <span>{t('reps_label')}</span>{' '}
              <span className={manualAdvance && !targetReps ? 'text-error' : 'opacity-75'}>
                ({manualAdvance ? t('reps_required_hint') : t('reps_optional_hint')})
              </span>
            </label>
            <div className="flex shrink-0 items-center gap-1.5">
              <button
                type="button"
                aria-label={t('decrease_cd', t('reps_label'))}
                disabled={!targetReps || targetReps <= 1}
                onClick={() =>
                  onChangeReps(targetReps && targetReps > 1 ? targetReps - 1 : undefined)
                }
                className="flex h-9 w-9 items-center justify-center rounded-full bg-surface-container-high text-on-surface disabled:opacity-35"
              >
                <RemoveIcon className="h-4 w-4" />
              </button>
              <input
                id={repsId}
                type="text"
                inputMode="numeric"
                value={targetReps ?? ''}
                onChange={(e) => handleInput(e.target.value)}
                placeholder={t('reps_placeholder')}
                className={`font-mono-tnum min-h-9 w-16 rounded-full border bg-surface-container-high px-2 text-center text-sm font-bold text-on-surface placeholder:text-xs placeholder:font-normal placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none ${
                  manualAdvance && !targetReps ? 'border-error' : 'border-transparent'
                }`}
              />
              <button
                type="button"
                aria-label={t('increase_cd', t('reps_label'))}
                disabled={(targetReps ?? 0) >= MAX_TARGET_REPS}
                onClick={() =>
                  onChangeReps(Math.min(MAX_TARGET_REPS, (targetReps ?? 0) + 1))
                }
                className="flex h-9 w-9 items-center justify-center rounded-full bg-surface-container-high text-on-surface disabled:opacity-35"
              >
                <AddIcon className="h-4 w-4" />
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  );
}

/** Duration card: centered title and a full-width `- time +` stepper. */
export function DurationCard({
  colorVar,
  seconds,
  disabled = false,
  estimatedSeconds,
  onDecrease,
  onIncrease,
  onPick,
}: {
  colorVar: string;
  seconds: number;
  disabled?: boolean;
  estimatedSeconds?: number;
  onDecrease: () => void;
  onIncrease: () => void;
  onPick: () => void;
}) {
  const { t } = useI18n();
  const display = disabled
    ? estimatedSeconds !== undefined
      ? `~${formatDurationSeconds(estimatedSeconds)}`
      : '--:--'
    : formatDurationSeconds(seconds);

  return (
    <div className="flex flex-col gap-1.5">
      <div
        className={`flex flex-col items-center gap-3 rounded-3xl bg-surface-container p-4 transition-opacity ${
          disabled ? 'pointer-events-none opacity-45' : ''
        }`}
      >
        <div className="flex items-center gap-2">
          <span
            className="h-2.5 w-2.5 rounded-full"
            style={{ backgroundColor: colorVar }}
            aria-hidden="true"
          />
          <p className="text-base font-semibold text-on-surface">{t('duration_label')}</p>
        </div>
        <div className="flex w-full items-center gap-3">
          <button
            type="button"
            disabled={disabled}
            aria-label={t('decrease_cd', t('duration_label'))}
            onClick={onDecrease}
            className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-surface-container-high text-on-surface hover:bg-surface-container-highest active:scale-95"
          >
            <RemoveIcon className="h-5 w-5" />
          </button>
          <button
            type="button"
            disabled={disabled}
            onClick={onPick}
            style={{ color: colorVar }}
            className="font-mono-tnum min-h-12 flex-1 rounded-full bg-surface-container-high text-center text-2xl font-bold hover:bg-surface-container-highest"
          >
            {display}
          </button>
          <button
            type="button"
            disabled={disabled}
            aria-label={t('increase_cd', t('duration_label'))}
            onClick={onIncrease}
            className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-surface-container-high text-on-surface hover:bg-surface-container-highest active:scale-95"
          >
            <AddIcon className="h-5 w-5" />
          </button>
        </div>
      </div>
      {disabled ? (
        <p className="px-1 text-center text-[11px] text-on-surface-variant">
          {t('reps_estimated_hint')}
        </p>
      ) : null}
    </div>
  );
}
