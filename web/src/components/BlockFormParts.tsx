import { useState } from 'react';
import { formatDurationSeconds } from '../domain/formatters.ts';
import { VALID_BLOCK_ICONS, type TimeBlockIconKey } from '../domain/models.ts';
import { useI18n } from '../i18n/index.tsx';
import { AddIcon, RemoveIcon, TimeBlockIcon } from './Icons.tsx';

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

export function IconPicker({
  value,
  onChange,
}: {
  value: IconValue;
  onChange: (next: IconValue) => void;
}) {
  const { t } = useI18n();
  const [tab, setTab] = useState<IconTab>(() =>
    value.iconEmoji ? 'emoji' : value.iconName === 'none' ? 'none' : 'icons',
  );

  const tabs: Array<{ id: IconTab; label: string }> = [
    { id: 'icons', label: t('icon_tab_icons') },
    { id: 'emoji', label: t('icon_tab_emoji') },
    { id: 'none', label: t('icon_tab_none') },
  ];

  const selectTab = (next: IconTab) => {
    setTab(next);
    if (next === 'none') onChange({ iconName: 'none' });
    else if (next === 'icons' && (value.iconName === 'none' || value.iconEmoji)) {
      onChange({ iconName: 'timer' });
    }
  };

  return (
    <div className="flex flex-col gap-2">
      <span className="text-xs font-medium text-on-surface-variant">{t('icon_label')}</span>
      <div role="tablist" className="flex rounded-full bg-surface-container p-1">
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
        <div className="flex items-center justify-between gap-2">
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
                    : 'bg-surface-container text-on-surface hover:bg-surface-container-highest'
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
                  onChange(picked ? { iconName: 'timer', iconEmoji: picked } : { iconName: 'timer' });
                }}
                className="min-h-11 min-w-0 flex-1 rounded-xl border border-outline bg-surface-container px-3.5 text-sm text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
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
                  onClick={() => onChange({ iconName: 'timer', iconEmoji: emoji })}
                  className={`flex h-11 items-center justify-center rounded-2xl text-xl transition-colors ${
                    active
                      ? 'bg-primary-container ring-2 ring-primary'
                      : 'bg-surface-container hover:bg-surface-container-highest'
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
        <p className="rounded-2xl bg-surface-container px-3.5 py-3 text-xs text-on-surface-variant">
          {t('icon_none_hint')}
        </p>
      ) : null}
    </div>
  );
}

/** Duration card: centered title and a full-width `- time +` stepper. */
export function DurationCard({
  colorVar,
  seconds,
  onDecrease,
  onIncrease,
  onPick,
}: {
  colorVar: string;
  seconds: number;
  onDecrease: () => void;
  onIncrease: () => void;
  onPick: () => void;
}) {
  const { t } = useI18n();
  return (
    <div className="flex flex-col items-center gap-3 rounded-3xl bg-surface-container p-4">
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
          aria-label={t('decrease_cd', t('duration_label'))}
          onClick={onDecrease}
          className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-surface-container-high text-on-surface hover:bg-surface-container-highest active:scale-95"
        >
          <RemoveIcon className="h-5 w-5" />
        </button>
        <button
          type="button"
          onClick={onPick}
          style={{ color: colorVar }}
          className="font-mono-tnum min-h-12 flex-1 rounded-full bg-surface-container-high text-center text-2xl font-bold hover:bg-surface-container-highest"
        >
          {formatDurationSeconds(seconds)}
        </button>
        <button
          type="button"
          aria-label={t('increase_cd', t('duration_label'))}
          onClick={onIncrease}
          className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-surface-container-high text-on-surface hover:bg-surface-container-highest active:scale-95"
        >
          <AddIcon className="h-5 w-5" />
        </button>
      </div>
    </div>
  );
}
