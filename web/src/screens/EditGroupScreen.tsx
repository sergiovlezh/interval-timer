import { useMemo, useRef, useState } from 'react';
import { AddTimeBlockModal, EditExerciseModal } from '../components/EditGroupModals.tsx';
import {
  AddIcon,
  ArrowBackIcon,
  CheckIcon,
  DeleteIcon,
  DragIndicatorIcon,
  ExpandLessIcon,
  ExpandMoreIcon,
  RemoveIcon,
  TimeBlockIcon,
} from '../components/Icons.tsx';
import { useApp } from '../context/AppContext.tsx';
import { formatDurationSeconds } from '../domain/formatters.ts';
import type { ExerciseTimer, RoutineItem, TimeBlock } from '../domain/models.ts';
import { expandGroup } from '../domain/workoutExpander.ts';
import { useI18n } from '../i18n/index.tsx';
import { generateId } from '../services/storage.ts';

interface EditGroupScreenProps {
  groupId: string | null;
  onBack: () => void;
}

export function EditGroupScreen({ groupId, onBack }: EditGroupScreenProps) {
  const { t } = useI18n();
  const { groups, savedTimers, settings, saveGroup } = useApp();

  const existing = useMemo(
    () => (groupId ? groups.find((g) => g.id === groupId) ?? null : null),
    [groupId, groups],
  );

  const [resolvedId] = useState(() => existing?.id ?? generateId());
  const [name, setName] = useState(() => existing?.name ?? '');
  const [rounds, setRounds] = useState(() => existing?.rounds ?? 1);
  const [items, setItems] = useState<RoutineItem[]>(() => existing?.items ?? []);

  const [editingExercise, setEditingExercise] = useState<ExerciseTimer | null>(null);
  const [isNewExercise, setIsNewExercise] = useState(false);
  const [editingBlock, setEditingBlock] = useState<TimeBlock | null>(null);
  const [isNewBlock, setIsNewBlock] = useState(false);

  const [draggingIndex, setDraggingIndex] = useState<number | null>(null);
  const itemRefs = useRef<Array<HTMLDivElement | null>>([]);
  const draggingIdxRef = useRef<number | null>(null);

  const totalDurationSeconds = useMemo(() => {
    if (items.length === 0) return 0;
    return expandGroup(
      {
        id: resolvedId,
        name: name.trim() || 'Preview',
        rounds,
        pinnedToQuickAccess: existing?.pinnedToQuickAccess ?? false,
        items,
      },
      settings.skipFinalRestOnLastSet,
    ).totalDurationSeconds;
  }, [items, resolvedId, name, rounds, existing, settings.skipFinalRestOnLastSet]);

  const canSave = name.trim().length > 0 && items.length > 0;

  const moveItem = (from: number, to: number) => {
    if (from === to || to < 0 || to >= items.length) return;
    setItems((prev) => {
      const next = [...prev];
      const [moved] = next.splice(from, 1);
      next.splice(to, 0, moved);
      return next;
    });
  };

  const handleDragStart = (index: number, e: React.PointerEvent<HTMLButtonElement>) => {
    e.currentTarget.setPointerCapture(e.pointerId);
    draggingIdxRef.current = index;
    setDraggingIndex(index);
  };

  const handleDragMove = (e: React.PointerEvent<HTMLButtonElement>) => {
    const activeIdx = draggingIdxRef.current;
    if (activeIdx === null) return;

    const pointerY = e.clientY;
    for (let i = 0; i < itemRefs.current.length; i += 1) {
      if (i === activeIdx) continue;
      const el = itemRefs.current[i];
      if (!el) continue;
      const rect = el.getBoundingClientRect();
      const midY = rect.top + rect.height / 2;
      if ((i < activeIdx && pointerY < midY) || (i > activeIdx && pointerY > midY)) {
        moveItem(activeIdx, i);
        draggingIdxRef.current = i;
        setDraggingIndex(i);
        break;
      }
    }
  };

  const handleDragEnd = () => {
    draggingIdxRef.current = null;
    setDraggingIndex(null);
  };

  const handleSaveGroup = () => {
    if (!canSave) return;
    saveGroup({
      id: resolvedId,
      name: name.trim(),
      rounds,
      pinnedToQuickAccess: existing?.pinnedToQuickAccess ?? false,
      items,
    });
    onBack();
  };

  return (
    <div className="flex flex-1 flex-col">
      <header className="pt-safe sticky top-0 z-10 flex min-h-16 items-center justify-between gap-2 bg-background px-2">
        <div className="flex min-w-0 items-center gap-1">
          <button
            type="button"
            aria-label={t('action_back')}
            onClick={onBack}
            className="flex h-12 w-12 items-center justify-center rounded-full text-on-surface hover:bg-surface-container"
          >
            <ArrowBackIcon className="h-6 w-6" />
          </button>
          <h1 className="truncate text-xl font-normal text-on-surface">
            {existing ? t('edit_group_title') : t('new_group_title')}
          </h1>
        </div>

        <button
          type="button"
          disabled={!canSave}
          onClick={handleSaveGroup}
          className="mr-2 flex min-h-10 items-center gap-1.5 rounded-full bg-primary-container px-4 text-sm font-semibold text-on-primary-container disabled:opacity-40"
        >
          <CheckIcon className="h-4 w-4" />
          <span>{t('action_save')}</span>
        </button>
      </header>

      <div className="pb-safe flex flex-1 flex-col gap-4 px-4 pb-8 pt-2">
        {/* Name Input */}
        <label className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-on-surface-variant">
            {t('group_name_label')}
          </span>
          <input
            type="text"
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder={t('group_name_placeholder')}
            className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
          />
        </label>

        {/* Rounds Card */}
        <div className="flex items-center justify-between rounded-3xl bg-surface-container p-4">
          <div>
            <p className="text-base font-semibold text-on-surface">{t('rounds_title')}</p>
            <p className="text-xs text-on-surface-variant">{t('rounds_subtitle')}</p>
          </div>
          <div className="flex items-center gap-2">
            <button
              type="button"
              aria-label={t('decrease_cd', t('rounds_title'))}
              disabled={rounds <= 1}
              onClick={() => setRounds((r) => Math.max(1, r - 1))}
              className="flex h-11 w-11 items-center justify-center rounded-full bg-surface-container-high text-on-surface disabled:opacity-35"
            >
              <RemoveIcon className="h-5 w-5" />
            </button>
            <span className="font-mono-tnum min-w-10 text-center text-2xl font-bold text-on-surface">
              {rounds}
            </span>
            <button
              type="button"
              aria-label={t('increase_cd', t('rounds_title'))}
              disabled={rounds >= 99}
              onClick={() => setRounds((r) => Math.min(99, r + 1))}
              className="flex h-11 w-11 items-center justify-center rounded-full bg-surface-container-high text-on-surface disabled:opacity-35"
            >
              <AddIcon className="h-5 w-5" />
            </button>
          </div>
        </div>

        {/* Sequence Section */}
        <section className="flex flex-col gap-2">
          <div className="flex items-center justify-between gap-2">
            <div>
              <h2 className="text-sm font-semibold text-on-surface">
                {t('sequence_header', items.length)}
              </h2>
              <p className="text-xs text-on-surface-variant">{t('sequence_hint')}</p>
            </div>
            <span className="font-mono-tnum rounded-full bg-surface-container-high px-3 py-1 text-xs font-semibold text-primary">
              {formatDurationSeconds(totalDurationSeconds)}
            </span>
          </div>

          {items.length === 0 ? (
            <div className="rounded-3xl border border-dashed border-outline-variant p-6 text-center text-sm text-on-surface-variant">
              {t('sequence_empty_hint')}
            </div>
          ) : (
            <div className="flex flex-col gap-2">
              {items.map((item, index) => {
                const isDragging = draggingIndex === index;
                return (
                  <div
                    key={item.id}
                    ref={(el) => {
                      itemRefs.current[index] = el;
                    }}
                    className={`flex items-center gap-2 rounded-2xl bg-surface-container p-3 transition-shadow ${
                      isDragging ? 'ring-2 ring-primary' : ''
                    }`}
                  >
                    <button
                      type="button"
                      aria-label={t('drag_handle_cd')}
                      onPointerDown={(e) => handleDragStart(index, e)}
                      onPointerMove={handleDragMove}
                      onPointerUp={handleDragEnd}
                      onPointerCancel={handleDragEnd}
                      className="flex h-10 w-8 shrink-0 cursor-grab touch-none items-center justify-center text-on-surface-variant active:cursor-grabbing"
                    >
                      <DragIndicatorIcon className="h-5 w-5" />
                    </button>

                    <button
                      type="button"
                      onClick={() => {
                        if (item.kind === 'exercise') {
                          setEditingExercise(item);
                          setIsNewExercise(false);
                        } else {
                          setEditingBlock(item);
                          setIsNewBlock(false);
                        }
                      }}
                      className="flex min-w-0 flex-1 flex-col gap-1.5 text-left"
                    >
                      <div className="flex items-center gap-2">
                        {item.kind === 'block' ? (
                          <TimeBlockIcon
                            iconKey={item.iconName}
                            className="h-4 w-4 shrink-0 text-phase-block"
                          />
                        ) : (
                          <span className="h-2.5 w-2.5 shrink-0 rounded-full bg-phase-work" />
                        )}
                        <span className="truncate text-sm font-semibold text-on-surface">
                          {item.name}
                        </span>
                      </div>

                      {item.kind === 'block' ? (
                        <span className="font-mono-tnum text-xs text-phase-block">
                          {formatDurationSeconds(item.durationSeconds)}
                        </span>
                      ) : (
                        <div className="flex flex-wrap gap-1.5 text-[11px] font-medium">
                          <span className="rounded-full bg-surface-container-high px-2 py-0.5 text-on-surface">
                            {t('chip_sets_count', item.sets)}
                          </span>
                          <span className="font-mono-tnum rounded-full bg-phase-work-container/40 px-2 py-0.5 text-phase-work">
                            {t('chip_work_duration', formatDurationSeconds(item.workSeconds))}
                          </span>
                          <span className="font-mono-tnum rounded-full bg-phase-rest-container/40 px-2 py-0.5 text-phase-rest">
                            {t('chip_rest_duration', formatDurationSeconds(item.restSeconds))}
                          </span>
                          {item.prepSeconds > 0 ? (
                            <span className="font-mono-tnum rounded-full bg-phase-prep-container/40 px-2 py-0.5 text-phase-prep">
                              {t('chip_prep_duration', formatDurationSeconds(item.prepSeconds))}
                            </span>
                          ) : null}
                          {item.coolDownSeconds > 0 ? (
                            <span className="font-mono-tnum rounded-full bg-phase-cooldown-container/40 px-2 py-0.5 text-phase-cooldown">
                              {t(
                                'chip_cooldown_duration',
                                formatDurationSeconds(item.coolDownSeconds),
                              )}
                            </span>
                          ) : null}
                        </div>
                      )}
                    </button>

                    <div className="flex shrink-0 flex-col">
                      <button
                        type="button"
                        aria-label={t('move_up_cd')}
                        disabled={index === 0}
                        onClick={() => moveItem(index, index - 1)}
                        className="flex h-7 w-7 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high disabled:opacity-25"
                      >
                        <ExpandLessIcon className="h-4 w-4" />
                      </button>
                      <button
                        type="button"
                        aria-label={t('move_down_cd')}
                        disabled={index === items.length - 1}
                        onClick={() => moveItem(index, index + 1)}
                        className="flex h-7 w-7 items-center justify-center rounded-full text-on-surface-variant hover:bg-surface-container-high disabled:opacity-25"
                      >
                        <ExpandMoreIcon className="h-4 w-4" />
                      </button>
                    </div>

                    <button
                      type="button"
                      aria-label={t('remove_item_cd', item.name)}
                      onClick={() => setItems((prev) => prev.filter((it) => it.id !== item.id))}
                      className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-on-surface-variant hover:bg-error/10 hover:text-error"
                    >
                      <DeleteIcon className="h-4 w-4" />
                    </button>
                  </div>
                );
              })}
            </div>
          )}

          {/* Add Exercise / Add Time Block Actions */}
          <div className="grid grid-cols-2 gap-2 pt-2">
            <button
              type="button"
              onClick={() => {
                setEditingExercise({
                  kind: 'exercise',
                  id: generateId(),
                  name: '',
                  sets: 3,
                  workSeconds: 60,
                  restSeconds: 60,
                  prepSeconds: 0,
                  coolDownSeconds: 0,
                  pinnedToQuickAccess: false,
                });
                setIsNewExercise(true);
              }}
              className="flex min-h-12 items-center justify-center gap-2 rounded-full bg-primary-container px-4 text-sm font-semibold text-on-primary-container"
            >
              <AddIcon className="h-5 w-5" />
              <span>{t('add_exercise_cta')}</span>
            </button>

            <button
              type="button"
              onClick={() => {
                setEditingBlock({
                  kind: 'block',
                  id: generateId(),
                  name: t('preset_hydration_name'),
                  durationSeconds: 90,
                  iconName: 'timer',
                });
                setIsNewBlock(true);
              }}
              className="flex min-h-12 items-center justify-center gap-2 rounded-full bg-surface-container-high px-4 text-sm font-semibold text-on-surface hover:bg-surface-container-highest"
            >
              <AddIcon className="h-5 w-5" />
              <span>{t('add_time_block_cta')}</span>
            </button>
          </div>
        </section>
      </div>

      <EditExerciseModal
        open={editingExercise !== null}
        initialExercise={editingExercise}
        isNew={isNewExercise}
        savedTimers={savedTimers}
        skipFinalRestOnLastSet={settings.skipFinalRestOnLastSet}
        onDismiss={() => setEditingExercise(null)}
        onSave={(saved) => {
          setItems((prev) =>
            isNewExercise
              ? [...prev, saved]
              : prev.map((it) => (it.id === saved.id ? saved : it)),
          );
          setEditingExercise(null);
        }}
      />

      <AddTimeBlockModal
        open={editingBlock !== null}
        initialBlock={editingBlock}
        isNew={isNewBlock}
        onDismiss={() => setEditingBlock(null)}
        onSave={(saved) => {
          setItems((prev) =>
            isNewBlock ? [...prev, saved] : prev.map((it) => (it.id === saved.id ? saved : it)),
          );
          setEditingBlock(null);
        }}
      />
    </div>
  );
}
