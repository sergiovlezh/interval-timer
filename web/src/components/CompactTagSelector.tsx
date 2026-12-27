import { useCallback, useEffect, useId, useMemo, useRef, useState } from 'react';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import {
  VALID_SEMANTIC_COLORS,
  type GroupTypeDefinition,
  type SemanticColorKey,
} from '../domain/models.ts';
import {
  filterAndMatchTags,
  MAX_TAG_NAME_LENGTH,
  MAX_VISIBLE_TAG_CHIPS,
  pickNextSemanticColor,
} from '../domain/tagHelpers.ts';
import { useI18n } from '../i18n/index.tsx';
import { generateId } from '../services/storage.ts';
import { resolveGroupTypeLabel } from './GroupNodeEditor.tsx';
import {
  AddIcon,
  CheckIcon,
  CloseIcon,
  ExpandLessIcon,
  ExpandMoreIcon,
  LabelIcon,
  NewLabelIcon,
  SearchIcon,
} from './Icons.tsx';

interface CompactTagSelectorProps {
  allTags: readonly GroupTypeDefinition[];
  selectedTagIds: readonly string[];
  onChangeSelected: (nextTagIds: string[]) => void;
  onCreateTag: (newTag: GroupTypeDefinition) => void;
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

/**
 * Compact Quick-Access-style tag strip with responsive Combobox selector:
 * - 0 selected tags: single `[ 🏷️ Add tags ]` button.
 * - 1+ selected tags: `[ 🏷️+ ]` button + horizontal/expandable strip of selected chips
 *   (visual cap of 10 + `+N` overflow chip) + right chevron (`⌄`/`⌃`).
 * - Surface: Anchored Popover on Web desktop (>= 768px), Modal Bottom Sheet on Web mobile (< 768px).
 * - Inside selector: accent-insensitive live search + inline `+ Create "<text>"` with 8 semantic color dots.
 */
export function CompactTagSelector({
  allTags,
  selectedTagIds,
  onChangeSelected,
  onCreateTag,
}: CompactTagSelectorProps) {
  const { t } = useI18n();
  const rawId = useId();
  const anchorVarName = `--tag-anchor-${rawId.replace(/[^a-zA-Z0-9_-]/g, '')}`;
  const isDesktopViewport = useIsDesktopViewport();

  const [expanded, setExpanded] = useState(false);
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState('');
  const [customColor, setCustomColor] = useState<SemanticColorKey | null>(null);
  const [mobileMaxHeightPx, setMobileMaxHeightPx] = useState<number | null>(null);

  const triggerRef = useRef<HTMLButtonElement>(null);
  const popoverRef = useRef<HTMLDivElement>(null);
  const dialogRef = useRef<HTMLDialogElement>(null);
  const sheetRef = useRef<HTMLDivElement>(null);
  const mobileListRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const wasOpenOnPointerDownRef = useRef(false);
  const dismissingRef = useRef(false);

  const selectedTags = useMemo(() => {
    const byId = new Map(allTags.map((gt) => [gt.id, gt]));
    const resolved: GroupTypeDefinition[] = [];
    for (const id of selectedTagIds) {
      const found = byId.get(id);
      if (found) resolved.push(found);
    }
    return resolved;
  }, [allTags, selectedTagIds]);

  const autoColor = useMemo(() => pickNextSemanticColor(allTags), [allTags]);
  const activeNewColor: SemanticColorKey = customColor ?? autoColor;

  const getLabel = useCallback(
    (tag: GroupTypeDefinition) => resolveGroupTypeLabel(tag, t),
    [t],
  );

  const { trimmedQuery, filteredTags, canCreate } = useMemo(
    () => filterAndMatchTags(allTags, query, getLabel),
    [allTags, query, getLabel],
  );

  // Reset search & temporary state when closing selector.
  useEffect(() => {
    if (!open) {
      setQuery('');
      setCustomColor(null);
    }
  }, [open]);

  const closeSelector = useCallback(() => {
    setOpen(false);
  }, []);

  const toggleTag = useCallback(
    (tagId: string) => {
      const exists = selectedTagIds.includes(tagId);
      const next = exists
        ? selectedTagIds.filter((id) => id !== tagId)
        : [...selectedTagIds, tagId];
      onChangeSelected(next);
    },
    [selectedTagIds, onChangeSelected],
  );

  const removeTag = useCallback(
    (tagId: string) => {
      onChangeSelected(selectedTagIds.filter((id) => id !== tagId));
    },
    [selectedTagIds, onChangeSelected],
  );

  const handleCreateTag = useCallback(() => {
    if (!canCreate || !trimmedQuery) return;
    const newTag: GroupTypeDefinition = {
      id: `gt-${generateId()}`,
      name: trimmedQuery,
      colorKey: activeNewColor,
    };
    onCreateTag(newTag);
    if (!selectedTagIds.includes(newTag.id)) {
      onChangeSelected([...selectedTagIds, newTag.id]);
    }
    setQuery('');
    setCustomColor(null);
    inputRef.current?.focus();
  }, [canCreate, trimmedQuery, activeNewColor, onCreateTag, selectedTagIds, onChangeSelected]);

  // --- Desktop Anchored Popover management (>= 768px) ---
  useEffect(() => {
    const pop = popoverRef.current;
    if (!pop || typeof pop.showPopover !== 'function') return;
    const isCurrentlyOpen = pop.matches(':popover-open');
    if (open && isDesktopViewport) {
      if (!isCurrentlyOpen) {
        pop.showPopover();
      }
      requestAnimationFrame(() => {
        inputRef.current?.focus();
      });
    } else if (isCurrentlyOpen) {
      pop.hidePopover();
    }
  }, [open, isDesktopViewport]);

  useEffect(() => {
    const pop = popoverRef.current;
    if (!pop) return;
    const onToggle = (e: Event) => {
      const te = e as ToggleEvent;
      if (te.newState === 'closed' && isDesktopViewport) {
        setOpen(false);
      }
    };
    pop.addEventListener('toggle', onToggle);
    return () => pop.removeEventListener('toggle', onToggle);
  }, [isDesktopViewport]);

  // Fallback viewport-clamped positioning for desktop browsers without CSS Anchor Positioning.
  useEffect(() => {
    if (!open || !isDesktopViewport) return;
    if (typeof CSS !== 'undefined' && CSS.supports('position-area', 'block-end')) return;

    const updatePosition = () => {
      const trigger = triggerRef.current;
      const pop = popoverRef.current;
      if (!trigger || !pop) return;
      const tr = trigger.getBoundingClientRect();
      const popWidth = Math.min(320, window.innerWidth - 24);
      const popHeight = pop.offsetHeight || 300;
      let top = tr.bottom + 6;
      if (top + popHeight > window.innerHeight - 12 && tr.top - 6 - popHeight >= 12) {
        top = tr.top - 6 - popHeight;
      }
      const left = Math.min(
        Math.max(12, tr.left),
        Math.max(12, window.innerWidth - popWidth - 12),
      );
      pop.style.position = 'fixed';
      pop.style.inset = 'auto';
      pop.style.margin = '0';
      pop.style.top = `${Math.max(12, top)}px`;
      pop.style.left = `${left}px`;
    };

    updatePosition();
    const raf = requestAnimationFrame(updatePosition);
    window.addEventListener('resize', updatePosition);
    window.addEventListener('scroll', updatePosition, true);
    return () => {
      cancelAnimationFrame(raf);
      window.removeEventListener('resize', updatePosition);
      window.removeEventListener('scroll', updatePosition, true);
    };
  }, [open, isDesktopViewport, filteredTags.length, canCreate]);

  // --- Mobile Modal Bottom Sheet management (< 768px) ---
  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open && !isDesktopViewport) {
      if (!dialog.open) dialog.showModal();
    } else if (dialog.open) {
      dialog.close();
    }
  }, [open, isDesktopViewport]);

  // Keep bottom sheet above virtual keyboard on mobile via visualViewport.
  useEffect(() => {
    if (!open || isDesktopViewport || typeof window === 'undefined') {
      setMobileMaxHeightPx(null);
      return;
    }
    const vv = window.visualViewport;
    if (!vv) return;
    const syncHeight = () => {
      const cap = Math.floor(Math.min(window.innerHeight * 0.85, vv.height - 12));
      setMobileMaxHeightPx(Math.max(220, cap));
    };
    syncHeight();
    vv.addEventListener('resize', syncHeight);
    vv.addEventListener('scroll', syncHeight);
    return () => {
      vv.removeEventListener('resize', syncHeight);
      vv.removeEventListener('scroll', syncHeight);
    };
  }, [open, isDesktopViewport]);

  const dragStateRef = useRef<{
    active: boolean;
    pointerId: number | null;
    startY: number;
    startTime: number;
    lastDy: number;
  }>({ active: false, pointerId: null, startY: 0, startTime: 0, lastDy: 0 });

  useEffect(() => {
    dismissingRef.current = false;
    dragStateRef.current = { active: false, pointerId: null, startY: 0, startTime: 0, lastDy: 0 };
    if (sheetRef.current) {
      sheetRef.current.style.transform = '';
      sheetRef.current.style.transition = '';
    }
  }, [open, isDesktopViewport]);

  // Light-dismiss outside sheet on mobile <dialog> (requires press + release outside).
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
      if (pressedOutside && isOutside(e.target)) closeSelector();
      pressedOutside = false;
    };
    const onClick = (e: MouseEvent) => {
      if (e.detail === 0 && isOutside(e.target)) closeSelector();
    };
    dialog.addEventListener('pointerdown', onPointerDown);
    dialog.addEventListener('pointerup', onPointerUp);
    dialog.addEventListener('click', onClick);
    return () => {
      dialog.removeEventListener('pointerdown', onPointerDown);
      dialog.removeEventListener('pointerup', onPointerUp);
      dialog.removeEventListener('click', onClick);
    };
  }, [closeSelector]);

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
          closeSelector();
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
    [closeSelector],
  );

  const handleHeaderPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (isDesktopViewport || dismissingRef.current || e.button !== 0 || !sheetRef.current) return;
    dragStateRef.current = {
      active: true,
      pointerId: e.pointerId,
      startY: e.clientY,
      startTime: performance.now(),
      lastDy: 0,
    };
    e.currentTarget.setPointerCapture(e.pointerId);
    sheetRef.current.style.transition = 'none';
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

  const touchStateRef = useRef<{
    tracking: boolean;
    dragging: boolean;
    startY: number;
    startTime: number;
    lastDy: number;
  }>({ tracking: false, dragging: false, startY: 0, startTime: 0, lastDy: 0 });

  const handleListTouchStart = (e: React.TouchEvent<HTMLDivElement>) => {
    if (isDesktopViewport || dismissingRef.current || e.touches.length !== 1) return;
    const el = mobileListRef.current;
    if (!el || el.scrollTop > 0) return;
    touchStateRef.current = {
      tracking: true,
      dragging: false,
      startY: e.touches[0].clientY,
      startTime: performance.now(),
      lastDy: 0,
    };
  };

  const handleListTouchMove = (e: React.TouchEvent<HTMLDivElement>) => {
    const state = touchStateRef.current;
    if (!state.tracking || e.touches.length !== 1 || !sheetRef.current) return;
    const dy = e.touches[0].clientY - state.startY;
    if (!state.dragging) {
      const el = mobileListRef.current;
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

  const handleListTouchEnd = () => {
    const state = touchStateRef.current;
    if (!state.tracking) return;
    const wasDragging = state.dragging;
    const { lastDy, startTime } = state;
    state.tracking = false;
    state.dragging = false;
    if (wasDragging) finishDrag(lastDy, startTime);
  };

  const handleTriggerPointerDownCapture = () => {
    wasOpenOnPointerDownRef.current = open;
  };

  const handleTriggerClick = () => {
    if (wasOpenOnPointerDownRef.current) {
      wasOpenOnPointerDownRef.current = false;
      setOpen(false);
      return;
    }
    setOpen(true);
  };

  const visibleTags = selectedTags.slice(0, MAX_VISIBLE_TAG_CHIPS);
  const hiddenCount = Math.max(0, selectedTags.length - MAX_VISIBLE_TAG_CHIPS);

  const renderComboboxBody = (isMobileSheet: boolean) => {
    const newColorVars = getSemanticColorVars(activeNewColor);
    return (
      <>
        {/* Top Combobox search / create input */}
        <div className="relative flex shrink-0 items-center">
          <SearchIcon className="pointer-events-none absolute left-3.5 h-4 w-4 text-on-surface-variant" />
          <input
            ref={isMobileSheet === !isDesktopViewport ? inputRef : undefined}
            type="text"
            value={query}
            maxLength={MAX_TAG_NAME_LENGTH}
            onChange={(e) => setQuery(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                e.preventDefault();
                if (canCreate) {
                  handleCreateTag();
                }
              }
            }}
            placeholder={t('tags_search_or_create_placeholder')}
            aria-label={t('tags_search_or_create_placeholder')}
            className="min-h-11 w-full rounded-full border border-outline-variant bg-surface-container pl-10 pr-9 text-sm text-on-surface placeholder:text-on-surface-variant/70 focus:border-primary focus:outline-none"
          />
          {query.length > 0 ? (
            <button
              type="button"
              aria-label={t('action_clear')}
              onClick={() => {
                setQuery('');
                setCustomColor(null);
                inputRef.current?.focus();
              }}
              className="absolute right-1.5 flex h-7 w-7 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-highest"
            >
              <CloseIcon className="h-4 w-4" />
            </button>
          ) : null}
        </div>

        {/* Inline Quick Create block when query has no exact match */}
        {canCreate ? (
          <div className="flex shrink-0 flex-col gap-2.5 rounded-2xl border border-primary/30 bg-surface-container p-2.5">
            <button
              type="button"
              onClick={handleCreateTag}
              className="flex min-h-10 w-full items-center gap-2 rounded-xl px-2.5 text-left text-sm font-semibold text-primary transition-colors hover:bg-primary/10"
            >
              <span
                className="h-3 w-3 shrink-0 rounded-full"
                style={{ backgroundColor: newColorVars.accentVar }}
                aria-hidden="true"
              />
              <AddIcon className="h-4 w-4 shrink-0" />
              <span className="truncate">{t('tags_create_inline_cta', trimmedQuery)}</span>
            </button>

            <div className="flex items-center justify-between gap-1 px-1">
              {VALID_SEMANTIC_COLORS.map((colorKey) => {
                const vars = getSemanticColorVars(colorKey);
                const isSelected = activeNewColor === colorKey;
                return (
                  <button
                    key={colorKey}
                    type="button"
                    aria-label={colorKey}
                    aria-pressed={isSelected}
                    onClick={() => setCustomColor(colorKey)}
                    style={{ backgroundColor: vars.accentVar }}
                    className={`flex h-7 w-7 items-center justify-center rounded-full transition-transform ${
                      isSelected
                        ? 'scale-110 ring-2 ring-on-surface ring-offset-2 ring-offset-surface-container'
                        : 'opacity-85 hover:opacity-100'
                    }`}
                  >
                    {isSelected ? (
                      <CheckIcon className="h-3.5 w-3.5 text-background" />
                    ) : null}
                  </button>
                );
              })}
            </div>
          </div>
        ) : null}

        {/* Existing tags multi-select list */}
        <div
          ref={isMobileSheet ? mobileListRef : undefined}
          onTouchStart={isMobileSheet ? handleListTouchStart : undefined}
          onTouchMove={isMobileSheet ? handleListTouchMove : undefined}
          onTouchEnd={isMobileSheet ? handleListTouchEnd : undefined}
          onTouchCancel={isMobileSheet ? handleListTouchEnd : undefined}
          role="listbox"
          aria-multiselectable="true"
          aria-label={t('tags_section_title')}
          className={
            isMobileSheet
              ? 'no-scrollbar flex min-h-0 flex-1 flex-col gap-1 overflow-y-auto overscroll-contain'
              : 'desktop-scrollbar flex max-h-60 flex-col gap-1 overflow-y-auto pr-0.5'
          }
        >
          {filteredTags.length === 0 ? (
            !canCreate ? (
              <p className="px-2 py-4 text-center text-xs text-on-surface-variant">
                {allTags.length === 0 ? t('filter_no_tags') : t('tags_no_matches_hint')}
              </p>
            ) : null
          ) : (
            filteredTags.map((tag) => {
              const selected = selectedTagIds.includes(tag.id);
              const colors = getSemanticColorVars(tag.colorKey);
              const label = getLabel(tag);
              return (
                <button
                  key={tag.id}
                  type="button"
                  role="option"
                  aria-selected={selected}
                  onClick={() => toggleTag(tag.id)}
                  className={`flex min-h-10 w-full shrink-0 items-center gap-3 rounded-xl px-3 text-left text-sm transition-colors ${
                    selected
                      ? 'bg-primary-container/35 font-semibold text-on-surface'
                      : 'font-medium text-on-surface hover:bg-surface-container'
                  }`}
                >
                  <span
                    className="h-3 w-3 shrink-0 rounded-full"
                    style={{ backgroundColor: colors.accentVar }}
                    aria-hidden="true"
                  />
                  <span className="min-w-0 flex-1 truncate">{label}</span>
                  {selected ? (
                    <CheckIcon className="h-4 w-4 shrink-0 text-primary" />
                  ) : null}
                </button>
              );
            })
          )}
        </div>
      </>
    );
  };

  return (
    <div className="flex flex-col">
      {/* 1. Compact Quick-Access-style strip */}
      {selectedTags.length === 0 ? (
        <div className="flex items-center">
          <button
            ref={triggerRef}
            type="button"
            aria-expanded={open}
            onPointerDownCapture={handleTriggerPointerDownCapture}
            onClick={handleTriggerClick}
            style={{ anchorName: anchorVarName } as React.CSSProperties}
            className="flex min-h-9 items-center gap-2 rounded-full border border-outline-variant bg-surface-container px-3.5 text-xs font-semibold text-on-surface-variant transition-colors hover:bg-surface-container-high hover:text-on-surface"
          >
            <LabelIcon className="h-4 w-4 text-primary" />
            <span>{t('tags_add_cta')}</span>
          </button>
        </div>
      ) : (
        <div className={`flex gap-1.5 ${expanded ? 'items-start' : 'items-center'}`}>
          <button
            ref={triggerRef}
            type="button"
            aria-label={t('tags_add_cta')}
            aria-expanded={open}
            onPointerDownCapture={handleTriggerPointerDownCapture}
            onClick={handleTriggerClick}
            style={{ anchorName: anchorVarName } as React.CSSProperties}
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full border border-outline-variant bg-surface-container text-primary transition-colors hover:bg-surface-container-high"
          >
            <NewLabelIcon className="h-4 w-4" />
          </button>

          <div
            className={
              expanded
                ? 'flex min-w-0 flex-1 flex-wrap items-center gap-1.5 py-0.5'
                : 'desktop-scrollbar flex min-w-0 flex-1 items-center gap-1.5 overflow-x-auto py-0.5'
            }
          >
            {visibleTags.map((tag) => {
              const colors = getSemanticColorVars(tag.colorKey);
              const label = getLabel(tag);
              return (
                <span
                  key={tag.id}
                  style={{
                    backgroundColor: colors.containerVar,
                    color: colors.onContainerVar,
                  }}
                  className="flex min-h-8 shrink-0 items-center gap-1.5 rounded-full pl-2.5 pr-1 text-xs font-semibold"
                >
                  <span
                    className="h-2 w-2 shrink-0 rounded-full"
                    style={{ backgroundColor: colors.accentVar }}
                    aria-hidden="true"
                  />
                  <span className="max-w-[160px] truncate">{label}</span>
                  <button
                    type="button"
                    aria-label={t('tags_remove_chip_cd', label)}
                    onClick={() => removeTag(tag.id)}
                    className="flex h-6 w-6 shrink-0 items-center justify-center rounded-full opacity-75 transition-opacity hover:bg-black/10 hover:opacity-100"
                  >
                    <CloseIcon className="h-3.5 w-3.5" />
                  </button>
                </span>
              );
            })}

            {hiddenCount > 0 ? (
              <button
                type="button"
                aria-label={t('tags_more_cd')}
                onPointerDownCapture={handleTriggerPointerDownCapture}
                onClick={handleTriggerClick}
                className="flex min-h-8 shrink-0 items-center justify-center rounded-full border border-dashed border-outline-variant bg-surface-container px-2.5 text-xs font-semibold text-on-surface-variant transition-colors hover:bg-surface-container-high hover:text-on-surface"
              >
                +{hiddenCount}
              </button>
            ) : null}
          </div>

          <button
            type="button"
            aria-expanded={expanded}
            aria-label={expanded ? t('tags_collapse_cd') : t('tags_expand_cd')}
            onClick={() => setExpanded((v) => !v)}
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-on-surface-variant transition-colors hover:bg-surface-container-high hover:text-on-surface"
          >
            {expanded ? (
              <ExpandLessIcon className="h-5 w-5" />
            ) : (
              <ExpandMoreIcon className="h-5 w-5" />
            )}
          </button>
        </div>
      )}

      {/* 2A. Desktop Anchored Popover (>= 768px) */}
      <div
        ref={popoverRef}
        {...({ popover: 'auto' } as Record<string, string>)}
        style={{ positionAnchor: anchorVarName } as React.CSSProperties}
        className="tag-anchored-popover w-80 max-w-[calc(100vw-1.5rem)] rounded-2xl border border-outline-variant bg-surface-container-high p-3 text-on-surface shadow-xl"
      >
        {open && isDesktopViewport ? (
          <div className="flex flex-col gap-2.5">{renderComboboxBody(false)}</div>
        ) : null}
      </div>

      {/* 2B. Mobile Modal Bottom Sheet (< 768px) */}
      <dialog
        ref={dialogRef}
        aria-label={t('tags_section_title')}
        onClose={closeSelector}
        className="fixed inset-0 m-0 h-dvh max-h-none w-screen max-w-none bg-transparent p-0"
      >
        {open && !isDesktopViewport ? (
          <div className="flex h-full w-full items-end justify-center">
            <div
              ref={sheetRef}
              style={mobileMaxHeightPx ? { maxHeight: `${mobileMaxHeightPx}px` } : undefined}
              className="animate-sheet-up flex max-h-[85dvh] w-full flex-col gap-3 rounded-t-[28px] border-x border-t border-outline-variant bg-surface-container-high px-5 pt-2 pb-[calc(1.25rem+env(safe-area-inset-bottom,0px))] text-on-surface"
            >
              <div
                onPointerDown={handleHeaderPointerDown}
                onPointerMove={handleHeaderPointerMove}
                onPointerUp={handleHeaderPointerEnd}
                onPointerCancel={handleHeaderPointerEnd}
                className="flex shrink-0 cursor-grab touch-none justify-center py-2 active:cursor-grabbing"
              >
                <span
                  className="h-1 w-9 rounded-full bg-on-surface-variant/40"
                  aria-hidden="true"
                />
              </div>

              {renderComboboxBody(true)}
            </div>
          </div>
        ) : null}
      </dialog>
    </div>
  );
}
