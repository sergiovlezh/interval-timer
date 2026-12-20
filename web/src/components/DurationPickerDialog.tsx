import { useEffect, useId, useRef, useState } from 'react';
import {
  combineDurationSeconds,
  sanitizeTimeFieldDigits,
  splitDurationSeconds,
  TIME_UNIT_COUNT,
  wrapTimeUnit,
} from '../domain/durationPickerLogic.ts';
import { formatDurationSeconds } from '../domain/formatters.ts';
import { useI18n } from '../i18n/index.tsx';
import { ModalDialog } from './ModalDialog.tsx';

const ITEM_HEIGHT = 56;
const CYCLES = 5;
const MIDDLE_CYCLE = 2;
const TOTAL_ITEMS = TIME_UNIT_COUNT * CYCLES;
const BASE_OFFSET = TIME_UNIT_COUNT * MIDDLE_CYCLE;

interface WheelColumnProps {
  value: number;
  label: string;
  editing: boolean;
  onStartEdit: () => void;
  onStopEdit: () => void;
  onChange: (nextValue: number) => void;
}

function WheelColumn({
  value,
  label,
  editing,
  onStartEdit,
  onStopEdit,
  onChange,
}: WheelColumnProps) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const settleTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  const ignoreScroll = useRef(false);
  const [draftDigits, setDraftDigits] = useState(() => String(value).padStart(2, '0'));
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    setDraftDigits(String(value).padStart(2, '0'));
  }, [value]);

  useEffect(() => {
    if (editing) {
      inputRef.current?.focus();
      inputRef.current?.select();
    }
  }, [editing]);

  // Center wheel on initial mount and when value changes externally (e.g. direct input)
  useEffect(() => {
    const el = scrollRef.current;
    if (!el || editing) return;
    const targetTop = (BASE_OFFSET + value) * ITEM_HEIGHT;
    if (Math.abs(el.scrollTop - targetTop) > 2) {
      ignoreScroll.current = true;
      el.scrollTop = targetTop;
      requestAnimationFrame(() => {
        ignoreScroll.current = false;
      });
    }
  }, [value, editing]);

  const commitDraft = () => {
    const parsed = Number.parseInt(draftDigits, 10);
    if (!Number.isNaN(parsed)) {
      onChange(Math.min(59, Math.max(0, parsed)));
    }
    onStopEdit();
  };

  const handleScroll = () => {
    if (ignoreScroll.current) return;
    const el = scrollRef.current;
    if (!el) return;

    const rawIndex = Math.round(el.scrollTop / ITEM_HEIGHT);
    const wrapped = wrapTimeUnit(rawIndex);
    if (wrapped !== value) {
      onChange(wrapped);
    }

    if (settleTimer.current) clearTimeout(settleTimer.current);
    settleTimer.current = setTimeout(() => {
      // Re-center silently into the middle cycle so scrolling stays effectively infinite
      const middleTop = (BASE_OFFSET + wrapped) * ITEM_HEIGHT;
      if (Math.abs(el.scrollTop - middleTop) > TIME_UNIT_COUNT * ITEM_HEIGHT * 0.8) {
        ignoreScroll.current = true;
        el.scrollTop = middleTop;
        requestAnimationFrame(() => {
          ignoreScroll.current = false;
        });
      }
    }, 120);
  };

  const stepToIndex = (idx: number) => {
    const el = scrollRef.current;
    const wrapped = wrapTimeUnit(idx);
    onChange(wrapped);
    if (el) {
      el.scrollTo({ top: idx * ITEM_HEIGHT, behavior: 'smooth' });
    }
  };

  return (
    <div className="flex flex-col items-center gap-1.5">
      <span className="text-xs font-medium text-on-surface-variant">{label}</span>
      <div className="relative h-[168px] w-24 overflow-hidden rounded-2xl bg-surface-container">
        {/* Highlight band for centered row */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-x-1 top-[56px] h-[56px] rounded-xl bg-surface-container-highest/70"
        />

        {editing ? (
          <div className="relative z-10 flex h-full items-center justify-center">
            <input
              ref={inputRef}
              type="text"
              inputMode="numeric"
              maxLength={2}
              aria-label={label}
              value={draftDigits}
              onChange={(e) => setDraftDigits(sanitizeTimeFieldDigits(e.target.value))}
              onBlur={commitDraft}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  commitDraft();
                } else if (e.key === 'Escape') {
                  e.stopPropagation();
                  setDraftDigits(String(value).padStart(2, '0'));
                  onStopEdit();
                }
              }}
              className="font-mono-tnum h-[56px] w-20 rounded-xl bg-primary-container/25 text-center text-[32px] font-bold text-primary outline-none ring-2 ring-primary"
            />
          </div>
        ) : (
          <div
            ref={scrollRef}
            onScroll={handleScroll}
            className="wheel-scroller relative z-10 h-full overflow-y-auto py-[56px]"
          >
            {Array.from({ length: TOTAL_ITEMS }, (_, idx) => {
              const unit = idx % TIME_UNIT_COUNT;
              const isCentered = unit === value && Math.abs(idx - (BASE_OFFSET + value)) < TIME_UNIT_COUNT;
              return (
                <button
                  key={idx}
                  type="button"
                  onClick={() => {
                    if (isCentered) {
                      onStartEdit();
                    } else {
                      stepToIndex(idx);
                    }
                  }}
                  style={{ scrollSnapAlign: 'center', height: ITEM_HEIGHT }}
                  className={`font-mono-tnum flex w-full items-center justify-center text-[28px] transition-opacity ${
                    isCentered
                      ? 'font-bold text-primary opacity-100'
                      : 'font-semibold text-on-surface-variant opacity-45 hover:opacity-75'
                  }`}
                >
                  {String(unit).padStart(2, '0')}
                </button>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}

interface DurationPickerDialogProps {
  open: boolean;
  title: string;
  initialSeconds: number;
  minSeconds: number;
  accentColor?: string;
  onDismiss: () => void;
  onConfirm: (totalSeconds: number) => void;
}

export function DurationPickerDialog({
  open,
  title,
  initialSeconds,
  minSeconds,
  onDismiss,
  onConfirm,
}: DurationPickerDialogProps) {
  const { t } = useI18n();
  const titleId = useId();
  const [minutes, setMinutes] = useState(0);
  const [seconds, setSeconds] = useState(0);
  const [editingField, setEditingField] = useState<'min' | 'sec' | null>(null);

  useEffect(() => {
    if (open) {
      const [m, s] = splitDurationSeconds(initialSeconds);
      setMinutes(m);
      setSeconds(s);
      setEditingField(null);
    }
  }, [open, initialSeconds]);

  const totalSeconds = combineDurationSeconds(minutes, seconds);
  const isValid = totalSeconds >= minSeconds;

  const handleConfirm = () => {
    if (!isValid) return;
    onConfirm(totalSeconds);
  };

  return (
    <ModalDialog open={open} onClose={onDismiss} ariaLabelledBy={titleId}>
      <div className="flex flex-col gap-4 p-6">
        <div className="text-center">
          <h1 id={titleId} className="text-lg font-semibold text-on-surface">
            {title}
          </h1>
          <p className="mt-0.5 text-xs text-on-surface-variant">{t('duration_picker_hint')}</p>
        </div>

        <div className="flex items-center justify-center gap-3 py-1">
          <WheelColumn
            value={minutes}
            label={t('duration_picker_minutes')}
            editing={editingField === 'min'}
            onStartEdit={() => setEditingField('min')}
            onStopEdit={() => setEditingField(null)}
            onChange={setMinutes}
          />
          <span className="font-mono-tnum mt-5 text-3xl font-bold text-on-surface-variant">:</span>
          <WheelColumn
            value={seconds}
            label={t('duration_picker_seconds')}
            editing={editingField === 'sec'}
            onStartEdit={() => setEditingField('sec')}
            onStopEdit={() => setEditingField(null)}
            onChange={setSeconds}
          />
        </div>

        {!isValid ? (
          <p className="text-center text-xs font-medium text-error">
            {t('duration_picker_min_error', formatDurationSeconds(minSeconds))}
          </p>
        ) : (
          <div className="h-4" aria-hidden="true" />
        )}

        <div className="flex items-center justify-end gap-2">
          <button
            type="button"
            onClick={onDismiss}
            className="min-h-12 rounded-full px-5 text-sm font-semibold text-primary transition-colors hover:bg-primary/10"
          >
            {t('action_cancel')}
          </button>
          <button
            type="button"
            disabled={!isValid}
            onClick={handleConfirm}
            className="min-h-12 rounded-full bg-primary-container px-6 text-sm font-semibold text-on-primary-container transition-opacity disabled:opacity-40"
          >
            {t('action_ok')}
          </button>
        </div>
      </div>
    </ModalDialog>
  );
}
