import { useCallback, useEffect, useId, useRef, useState } from 'react';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import {
  EMPTY_SAVED_FILTERS,
  type SavedItemKindFilter,
  type SavedItemsFilterState,
} from '../domain/libraryFilters.ts';
import type { GroupTypeDefinition } from '../domain/models.ts';
import { useI18n } from '../i18n/index.tsx';
import { resolveGroupTypeLabel } from './GroupNodeEditor.tsx';
import { CloseIcon } from './Icons.tsx';

interface SavedFilterDrawerProps {
  open: boolean;
  filters: SavedItemsFilterState;
  tags: readonly GroupTypeDefinition[];
  resultCount: number;
  title?: string;
  showItemTypes?: boolean;
  showQuickAccess?: boolean;
  onChange: (next: SavedItemsFilterState) => void;
  onDismiss: () => void;
}

const DESKTOP_VIEWPORT_QUERY = '(min-width: 768px)';

function useIsDesktopViewport(): boolean {
  const [matches, setMatches] = useState(() =>
    typeof window !== 'undefined' && typeof window.matchMedia === 'function'
      ? window.matchMedia(DESKTOP_VIEWPORT_QUERY).matches
      : false,
  );
  useEffect(() => {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return;
    const mq = window.matchMedia(DESKTOP_VIEWPORT_QUERY);
    const onChange = () => setMatches(mq.matches);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, []);
  return matches;
}

const chipBase =
  'flex min-h-9 items-center gap-1.5 rounded-full border px-3.5 text-xs font-semibold transition-colors';
const chipOn = 'border-transparent bg-primary-container text-on-primary-container';
const chipOff = 'border-outline-variant bg-surface-container text-on-surface-variant hover:text-on-surface';

function toggle<T>(list: readonly T[], value: T): T[] {
  return list.includes(value) ? list.filter((x) => x !== value) : [...list, value];
}

/**
 * Responsive Saved filters panel:
 * - Desktop (>= 768px): right-side modal drawer with × close button.
 * - Mobile (< 768px): bottom sheet with drag handle, tap-outside, and swipe-down to dismiss.
 */
export function SavedFilterDrawer({
  open,
  filters,
  tags,
  resultCount,
  title,
  showItemTypes = true,
  showQuickAccess = true,
  onChange,
  onDismiss,
}: SavedFilterDrawerProps) {
  const { t } = useI18n();
  const titleId = useId();
  const isDesktopViewport = useIsDesktopViewport();
  const dialogRef = useRef<HTMLDialogElement>(null);
  const sheetRef = useRef<HTMLDivElement>(null);
  const scrollRef = useRef<HTMLDivElement>(null);
  const dragStateRef = useRef<{
    active: boolean;
    pointerId: number | null;
    startY: number;
    startTime: number;
    lastDy: number;
  }>({ active: false, pointerId: null, startY: 0, startTime: 0, lastDy: 0 });
  const dismissingRef = useRef(false);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open && !dialog.open) dialog.showModal();
    else if (!open && dialog.open) dialog.close();
  }, [open]);

  // Reset inline drag transform when opening or switching viewport mode.
  useEffect(() => {
    dismissingRef.current = false;
    dragStateRef.current = {
      active: false,
      pointerId: null,
      startY: 0,
      startTime: 0,
      lastDy: 0,
    };
    const sheet = sheetRef.current;
    if (sheet) {
      sheet.style.transform = '';
      sheet.style.transition = '';
    }
  }, [open, isDesktopViewport]);

  // Light-dismiss: require both press and release outside the sheet so dragging
  // down off the sheet never triggers an accidental backdrop close.
  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    let pressedOutside = false;
    const isOutside = (target: EventTarget | null) =>
      sheetRef.current !== null && !sheetRef.current.contains(target as Node);
    const onPointerDown = (e: PointerEvent) => {
      pressedOutside = isOutside(e.target);
    };
    const onPointerUp = (e: PointerEvent) => {
      if (pressedOutside && isOutside(e.target)) onDismiss();
      pressedOutside = false;
    };
    const onClick = (e: MouseEvent) => {
      if (e.detail === 0 && isOutside(e.target)) onDismiss();
    };
    dialog.addEventListener('pointerdown', onPointerDown);
    dialog.addEventListener('pointerup', onPointerUp);
    dialog.addEventListener('click', onClick);
    return () => {
      dialog.removeEventListener('pointerdown', onPointerDown);
      dialog.removeEventListener('pointerup', onPointerUp);
      dialog.removeEventListener('click', onClick);
    };
  }, [onDismiss]);

  const finishDrag = useCallback(
    (dy: number, startTime: number) => {
      const sheet = sheetRef.current;
      if (!sheet || dismissingRef.current) return;
      const elapsed = Math.max(1, performance.now() - startTime);
      const velocity = dy / elapsed;
      const threshold = Math.min(100, sheet.offsetHeight * 0.28);
      if (dy >= threshold || (dy >= 36 && velocity > 0.45)) {
        dismissingRef.current = true;
        sheet.style.transition = 'transform 180ms cubic-bezier(0.2, 0, 0, 1)';
        sheet.style.transform = 'translateY(100%)';
        let done = false;
        const complete = () => {
          if (done) return;
          done = true;
          sheet.removeEventListener('transitionend', complete);
          onDismiss();
        };
        sheet.addEventListener('transitionend', complete, { once: true });
        window.setTimeout(complete, 220);
      } else {
        sheet.style.transition = 'transform 200ms cubic-bezier(0.2, 0, 0, 1)';
        sheet.style.transform = 'translateY(0px)';
        const cleanup = () => {
          if (sheetRef.current && !dragStateRef.current.active && !dismissingRef.current) {
            sheetRef.current.style.transform = '';
            sheetRef.current.style.transition = '';
          }
        };
        sheet.addEventListener('transitionend', cleanup, { once: true });
        window.setTimeout(cleanup, 240);
      }
    },
    [onDismiss],
  );

  // Pointer drag-to-dismiss on the mobile handle/header area (touch & mouse).
  const handleHeaderPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (isDesktopViewport || dismissingRef.current || e.button !== 0) return;
    const sheet = sheetRef.current;
    if (!sheet) return;
    dragStateRef.current = {
      active: true,
      pointerId: e.pointerId,
      startY: e.clientY,
      startTime: performance.now(),
      lastDy: 0,
    };
    e.currentTarget.setPointerCapture(e.pointerId);
    sheet.style.transition = 'none';
  };

  const handleHeaderPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const state = dragStateRef.current;
    if (!state.active || state.pointerId !== e.pointerId || !sheetRef.current) return;
    const dy = Math.max(0, e.clientY - state.startY);
    state.lastDy = dy;
    sheetRef.current.style.transform = `translateY(${dy}px)`;
  };

  const handleHeaderPointerEnd = (e: React.PointerEvent<HTMLDivElement>) => {
    const state = dragStateRef.current;
    if (!state.active || state.pointerId !== e.pointerId) return;
    state.active = false;
    state.pointerId = null;
    if (e.currentTarget.hasPointerCapture(e.pointerId)) {
      e.currentTarget.releasePointerCapture(e.pointerId);
    }
    finishDrag(state.lastDy, state.startTime);
  };

  // Touch swipe-down from the scrollable chips container when already scrolled to top.
  const touchStateRef = useRef<{
    tracking: boolean;
    dragging: boolean;
    startY: number;
    startTime: number;
    lastDy: number;
  }>({ tracking: false, dragging: false, startY: 0, startTime: 0, lastDy: 0 });

  const handleBodyTouchStart = (e: React.TouchEvent<HTMLDivElement>) => {
    if (isDesktopViewport || dismissingRef.current || e.touches.length !== 1) return;
    const el = scrollRef.current;
    if (!el || el.scrollTop > 0) return;
    touchStateRef.current = {
      tracking: true,
      dragging: false,
      startY: e.touches[0].clientY,
      startTime: performance.now(),
      lastDy: 0,
    };
  };

  const handleBodyTouchMove = (e: React.TouchEvent<HTMLDivElement>) => {
    const state = touchStateRef.current;
    if (!state.tracking || e.touches.length !== 1 || !sheetRef.current) return;
    const dy = e.touches[0].clientY - state.startY;
    if (!state.dragging) {
      const el = scrollRef.current;
      if (dy <= 8 || (el && el.scrollTop > 0)) {
        if (dy < -4) state.tracking = false;
        return;
      }
      state.dragging = true;
      sheetRef.current.style.transition = 'none';
    }
    const clamped = Math.max(0, dy);
    state.lastDy = clamped;
    sheetRef.current.style.transform = `translateY(${clamped}px)`;
  };

  const handleBodyTouchEnd = () => {
    const state = touchStateRef.current;
    if (!state.tracking) return;
    const wasDragging = state.dragging;
    const { lastDy, startTime } = state;
    state.tracking = false;
    state.dragging = false;
    if (wasDragging) finishDrag(lastDy, startTime);
  };

  const kinds: Array<{ id: SavedItemKindFilter; label: string }> = [
    { id: 'block', label: t('item_kind_block') },
    { id: 'group', label: t('item_kind_group') },
    { id: 'compound', label: t('item_kind_compound') },
  ];
  const active =
    (showItemTypes ? filters.itemTypes.length : 0) +
    filters.tagIds.length +
    (showQuickAccess && filters.pinnedOnly ? 1 : 0);

  return (
    <dialog
      ref={dialogRef}
      aria-labelledby={titleId}
      onClose={onDismiss}
      className="fixed inset-0 m-0 h-dvh max-h-none w-screen max-w-none bg-transparent p-0"
    >
      {open ? (
        <div
          className={
            isDesktopViewport
              ? 'flex h-full w-full justify-end'
              : 'flex h-full w-full items-end justify-center'
          }
        >
          <div
            ref={sheetRef}
            className={
              isDesktopViewport
                ? 'animate-drawer-in pt-safe pb-safe flex h-full w-[84vw] max-w-[368px] flex-col gap-4 rounded-l-[28px] border-y border-l border-outline-variant bg-surface-container-high p-4 text-on-surface'
                : 'animate-sheet-up flex max-h-[85dvh] w-full flex-col gap-4 rounded-t-[28px] border-x border-t border-outline-variant bg-surface-container-high px-5 pt-2 pb-[calc(1.25rem+env(safe-area-inset-bottom,0px))] text-on-surface'
            }
          >
            {isDesktopViewport ? (
              <div className="flex items-center justify-between gap-2">
                <h1 id={titleId} className="text-lg font-semibold">
                  {title ?? t('filter_drawer_title')}
                </h1>
                <button
                  type="button"
                  autoFocus
                  aria-label={t('queue_close_cd')}
                  onClick={onDismiss}
                  className="flex h-10 w-10 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-highest"
                >
                  <CloseIcon className="h-5 w-5" />
                </button>
              </div>
            ) : (
              <div
                onPointerDown={handleHeaderPointerDown}
                onPointerMove={handleHeaderPointerMove}
                onPointerUp={handleHeaderPointerEnd}
                onPointerCancel={handleHeaderPointerEnd}
                className="flex cursor-grab touch-none flex-col gap-1 active:cursor-grabbing"
              >
                <div className="flex w-full justify-center py-2.5">
                  <span
                    className="h-1 w-9 rounded-full bg-on-surface-variant/40"
                    aria-hidden="true"
                  />
                </div>
                <h1
                  id={titleId}
                  tabIndex={-1}
                  autoFocus
                  className="text-lg font-semibold focus:outline-none"
                >
                  {title ?? t('filter_drawer_title')}
                </h1>
              </div>
            )}

            <div
              ref={scrollRef}
              onTouchStart={handleBodyTouchStart}
              onTouchMove={handleBodyTouchMove}
              onTouchEnd={handleBodyTouchEnd}
              onTouchCancel={handleBodyTouchEnd}
              className="flex flex-1 flex-col gap-5 overflow-y-auto overscroll-contain"
            >
              {showItemTypes ? (
                <section className="flex flex-col gap-2">
                  <h2 className="text-xs font-medium text-on-surface-variant">
                    {t('filter_section_item_type')}
                  </h2>
                  <div className="flex flex-wrap gap-2">
                    {kinds.map((k) => {
                      const on = filters.itemTypes.includes(k.id);
                      return (
                        <button
                          key={k.id}
                          type="button"
                          aria-pressed={on}
                          onClick={() =>
                            onChange({ ...filters, itemTypes: toggle(filters.itemTypes, k.id) })
                          }
                          className={`${chipBase} ${on ? chipOn : chipOff}`}
                        >
                          {k.label}
                        </button>
                      );
                    })}
                  </div>
                </section>
              ) : null}

              <section className="flex flex-col gap-2">
                <h2 className="text-xs font-medium text-on-surface-variant">
                  {t('filter_section_tags')}
                </h2>
                {tags.length === 0 ? (
                  <p className="text-xs text-on-surface-variant">{t('filter_no_tags')}</p>
                ) : (
                  <div className="flex flex-wrap gap-2">
                    {tags.map((tag) => {
                      const on = filters.tagIds.includes(tag.id);
                      const colors = getSemanticColorVars(tag.colorKey);
                      return (
                        <button
                          key={tag.id}
                          type="button"
                          aria-pressed={on}
                          onClick={() =>
                            onChange({ ...filters, tagIds: toggle(filters.tagIds, tag.id) })
                          }
                          className={`${chipBase} ${on ? chipOn : chipOff}`}
                        >
                          <span
                            className="h-2 w-2 rounded-full"
                            style={{ backgroundColor: on ? 'currentColor' : colors.accentVar }}
                            aria-hidden="true"
                          />
                          <span>{resolveGroupTypeLabel(tag, t)}</span>
                        </button>
                      );
                    })}
                  </div>
                )}
              </section>

              {showQuickAccess ? (
                <section className="flex flex-col gap-2">
                  <h2 className="text-xs font-medium text-on-surface-variant">
                    {t('filter_section_quick_access')}
                  </h2>
                  <div className="flex flex-wrap gap-2">
                    <button
                      type="button"
                      aria-pressed={filters.pinnedOnly}
                      onClick={() => onChange({ ...filters, pinnedOnly: !filters.pinnedOnly })}
                      className={`${chipBase} ${filters.pinnedOnly ? chipOn : chipOff}`}
                    >
                      {t('filter_pinned_quick_access')}
                    </button>
                  </div>
                </section>
              ) : null}
            </div>

            <div className="flex items-center justify-between gap-2">
              <button
                type="button"
                disabled={active === 0}
                onClick={() => onChange(EMPTY_SAVED_FILTERS)}
                className="min-h-11 rounded-full px-4 text-sm font-semibold text-primary hover:bg-primary/10 disabled:opacity-40"
              >
                {t('filter_clear_all')}
              </button>
              <button
                type="button"
                onClick={onDismiss}
                className="min-h-11 rounded-full bg-primary-container px-5 text-sm font-semibold text-on-primary-container"
              >
                {t('filter_apply_results', resultCount)}
              </button>
            </div>
          </div>
        </div>
      ) : null}
    </dialog>
  );
}
