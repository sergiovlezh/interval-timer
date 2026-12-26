import { useId, useState } from 'react';
import { ModalDialog } from '../components/ModalDialog.tsx';
import { resolveGroupTypeLabel } from '../components/GroupNodeEditor.tsx';
import { AddIcon, ArrowBackIcon, DeleteIcon, EditIcon } from '../components/Icons.tsx';
import { UndoToast, useUndoToast } from '../components/UndoToast.tsx';
import { useIsDesktopPointer } from '../components/useIsDesktopPointer.ts';
import { useApp } from '../context/AppContext.tsx';
import { getSemanticColorVars } from '../domain/colorTokens.ts';
import { VALID_SEMANTIC_COLORS, type GroupTypeDefinition, type SemanticColorKey } from '../domain/models.ts';
import { useI18n } from '../i18n/index.tsx';
import { generateId } from '../services/storage.ts';

const COLOR_LABEL_KEYS = {
  MINT_TEAL: 'color_mint_teal',
  SKY_BLUE: 'color_sky_blue',
  AMBER: 'color_amber',
  LAVENDER: 'color_lavender',
  SLATE: 'color_slate',
  CORAL: 'color_coral',
  CYAN: 'color_cyan',
  MONO: 'color_mono',
} as const;

export function TagsScreen({ onBack }: { onBack: () => void }) {
  const { t } = useI18n();
  const { groupTypes, library, routines, saveGroupType, deleteGroupType, restoreCatalogSnapshot } =
    useApp();
  const isDesktop = useIsDesktopPointer();
  const { toast, showToast, dismissToast, pauseToast, resumeToast } = useUndoToast();
  const [editing, setEditing] = useState<GroupTypeDefinition | null>(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [name, setName] = useState('');
  const [color, setColor] = useState<SemanticColorKey>('CORAL');
  const titleId = useId();
  const nameId = useId();

  const openCreate = () => {
    setEditing(null);
    setName('');
    setColor('CORAL');
    setModalOpen(true);
  };
  const openEdit = (gt: GroupTypeDefinition) => {
    setEditing(gt);
    setName(resolveGroupTypeLabel(gt, t));
    setColor(gt.colorKey);
    setModalOpen(true);
  };

  const handleSave = () => {
    const trimmed = name.trim();
    if (!trimmed) return;
    saveGroupType({
      id: editing?.id ?? `gt-${generateId()}`,
      name: trimmed.slice(0, 32),
      colorKey: color,
      defaultNameKey: undefined,
    });
    setModalOpen(false);
    setEditing(null);
  };

  const handleDelete = (gt: GroupTypeDefinition) => {
    const snapshot = {
      library: structuredClone(library),
      routines: structuredClone(routines),
      groupTypes: structuredClone(groupTypes),
    };
    const label = resolveGroupTypeLabel(gt, t);
    deleteGroupType(gt.id);
    showToast({
      message: t('tag_deleted_snackbar', label),
      onUndo: () => restoreCatalogSnapshot(snapshot),
    });
  };

  return (
    <div className="flex flex-1 flex-col">
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center justify-between gap-1 bg-background px-2">
        <div className="flex min-w-0 items-center gap-1">
          <button
            type="button"
            aria-label={t('action_back')}
            onClick={onBack}
            className="flex h-12 w-12 items-center justify-center rounded-full text-on-surface hover:bg-surface-container"
          >
            <ArrowBackIcon className="h-6 w-6" />
          </button>
          <h1 className="truncate text-2xl font-normal text-on-surface">
            {t('tags_section_title')}
          </h1>
        </div>
        <button
          type="button"
          onClick={openCreate}
          className="mr-2 flex min-h-10 items-center gap-1 rounded-full bg-primary-container px-3.5 text-sm font-semibold text-on-primary-container"
        >
          <AddIcon className="h-4 w-4" />
          <span>{t('add_tag_cta')}</span>
        </button>
      </header>

      <div className="pb-safe flex flex-1 flex-col gap-2 px-4 pb-24 pt-2">
        {groupTypes.length === 0 ? (
          <p className="py-12 text-center text-sm text-on-surface-variant">{t('tags_empty_hint')}</p>
        ) : null}
        {groupTypes.map((gt) => {
          const label = resolveGroupTypeLabel(gt, t);
          const colors = getSemanticColorVars(gt.colorKey);
          return (
            <div
              key={gt.id}
              onClick={!isDesktop ? () => openEdit(gt) : undefined}
              className={`flex items-center justify-between gap-3 rounded-2xl bg-surface-container px-4 py-3 ${
                !isDesktop ? 'cursor-pointer active:bg-surface-container-high' : ''
              }`}
            >
              <div className="flex min-w-0 items-center gap-3">
                <span
                  className="h-4 w-4 shrink-0 rounded-full"
                  style={{ backgroundColor: colors.accentVar }}
                  aria-hidden="true"
                />
                <span className="truncate text-sm font-semibold text-on-surface">{label}</span>
              </div>
              <div className="flex shrink-0 items-center gap-1">
                {isDesktop ? (
                  <button
                    type="button"
                    aria-label={`${t('action_edit')} ${label}`}
                    onClick={() => openEdit(gt)}
                    className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high hover:text-on-surface"
                  >
                    <EditIcon className="h-4 w-4" />
                  </button>
                ) : null}
                <button
                  type="button"
                  aria-label={`${t('action_delete')} ${label}`}
                  onClick={(e) => {
                    e.stopPropagation();
                    handleDelete(gt);
                  }}
                  className="flex h-9 w-9 items-center justify-center rounded-full text-on-surface-variant hover:bg-error/15 hover:text-error"
                >
                  <DeleteIcon className="h-4 w-4" />
                </button>
              </div>
            </div>
          );
        })}
      </div>

      <ModalDialog open={modalOpen} onClose={() => setModalOpen(false)} ariaLabelledBy={titleId}>
        <div className="flex flex-col gap-4 p-5">
          <h1 id={titleId} className="text-xl font-semibold text-on-surface">
            {editing ? t('edit_tag_title') : t('new_tag_title')}
          </h1>
          <label htmlFor={nameId} className="flex flex-col gap-1.5">
            <span className="text-xs font-medium text-on-surface-variant">
              {t('tag_name_label')}
            </span>
            <input
              id={nameId}
              type="text"
              autoFocus
              maxLength={32}
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={t('tag_name_placeholder')}
              className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
            />
          </label>

          <div className="flex flex-col gap-2">
            <span className="text-xs font-medium text-on-surface-variant">{t('color_label')}</span>
            <div className="grid grid-cols-4 gap-2">
              {VALID_SEMANTIC_COLORS.map((key) => {
                const colors = getSemanticColorVars(key);
                const selected = key === color;
                return (
                  <button
                    key={key}
                    type="button"
                    aria-pressed={selected}
                    onClick={() => setColor(key)}
                    className={`flex min-h-10 items-center justify-center gap-1.5 rounded-xl border px-2 text-[11px] font-semibold transition-colors ${
                      selected
                        ? 'border-primary bg-surface-container-high text-on-surface'
                        : 'border-outline-variant bg-surface-container text-on-surface-variant'
                    }`}
                  >
                    <span
                      className="h-3.5 w-3.5 shrink-0 rounded-full"
                      style={{ backgroundColor: colors.accentVar }}
                      aria-hidden="true"
                    />
                    <span className="truncate">{t(COLOR_LABEL_KEYS[key])}</span>
                  </button>
                );
              })}
            </div>
          </div>

          <div className="flex items-center justify-end gap-2 pt-1">
            <button
              type="button"
              onClick={() => setModalOpen(false)}
              className="min-h-11 rounded-full px-5 text-sm font-semibold text-primary hover:bg-primary/10"
            >
              {t('action_cancel')}
            </button>
            <button
              type="button"
              disabled={name.trim().length === 0}
              onClick={handleSave}
              className="min-h-11 rounded-full bg-primary px-6 text-sm font-semibold text-on-primary disabled:opacity-40"
            >
              {t('action_save')}
            </button>
          </div>
        </div>
      </ModalDialog>

      <UndoToast
        toast={toast}
        onDismiss={dismissToast}
        onPause={pauseToast}
        onResume={resumeToast}
        bottomClass="bottom-6"
      />
    </div>
  );
}
