import { useEffect, useId, useRef } from 'react';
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

const chipBase =
  'flex min-h-9 items-center gap-1.5 rounded-full border px-3.5 text-xs font-semibold transition-colors';
const chipOn = 'border-transparent bg-primary-container text-on-primary-container';
const chipOff = 'border-outline-variant bg-surface-container text-on-surface-variant hover:text-on-surface';

function toggle<T>(list: readonly T[], value: T): T[] {
  return list.includes(value) ? list.filter((x) => x !== value) : [...list, value];
}

/** Right-side modal drawer with Saved filters (item type, tags, Quick Access). */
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
  const dialogRef = useRef<HTMLDialogElement>(null);
  const sheetRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    if (open && !dialog.open) dialog.showModal();
    else if (!open && dialog.open) dialog.close();
  }, [open]);

  // Light-dismiss: a click on the dimmed area outside the sheet.
  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) return;
    const onClick = (e: MouseEvent) => {
      if (sheetRef.current && !sheetRef.current.contains(e.target as Node)) onDismiss();
    };
    dialog.addEventListener('click', onClick);
    return () => dialog.removeEventListener('click', onClick);
  }, [onDismiss]);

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
        <div className="flex h-full w-full justify-end">
          <div
            ref={sheetRef}
            className="animate-drawer-in pt-safe pb-safe flex h-full w-[84vw] max-w-[368px] flex-col gap-4 rounded-l-[28px] border-y border-l border-outline-variant bg-surface-container-high p-4 text-on-surface"
          >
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

            <div className="flex flex-1 flex-col gap-5 overflow-y-auto">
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
