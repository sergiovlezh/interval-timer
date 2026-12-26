import { useEffect, useId, useState, type FormEvent } from 'react';
import { formatDurationSeconds, formatEstimatedDurationSeconds } from '../domain/formatters.ts';
import { ESTIMATED_SECONDS_PER_REP } from '../domain/models.ts';
import { useI18n } from '../i18n/index.tsx';
import { ModalDialog } from './ModalDialog.tsx';

interface SaveTimerModalProps {
  open: boolean;
  initialName: string;
  sets: number;
  workSeconds: number;
  restSeconds: number;
  workTargetReps?: number;
  workManualAdvance?: boolean;
  onDismiss: () => void;
  onSave: (name: string) => void;
}

export function SaveTimerModal({
  open,
  initialName,
  sets,
  workSeconds,
  restSeconds,
  workTargetReps,
  workManualAdvance = false,
  onDismiss,
  onSave,
}: SaveTimerModalProps) {
  const { t } = useI18n();
  const titleId = useId();
  const inputId = useId();
  const [name, setName] = useState(initialName);

  useEffect(() => {
    if (open) setName(initialName);
  }, [open, initialName]);

  const canSave = name.trim().length > 0;

  const handleSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!canSave) return;
    onSave(name.trim());
  };

  return (
    <ModalDialog open={open} onClose={onDismiss} ariaLabelledBy={titleId}>
      <form onSubmit={handleSubmit} className="flex flex-col gap-4 p-6">
        <div className="flex flex-col gap-1">
          <h1 id={titleId} className="text-xl font-semibold text-on-surface">
            {t('save_timer_title')}
          </h1>
          <p className="text-sm text-on-surface-variant">
            {workTargetReps && workTargetReps >= 1
              ? t(
                  'save_timer_summary_reps',
                  sets,
                  workTargetReps,
                  formatEstimatedDurationSeconds(
                    workManualAdvance ? workTargetReps * ESTIMATED_SECONDS_PER_REP : workSeconds,
                    workManualAdvance,
                  ),
                  formatDurationSeconds(restSeconds),
                )
              : t(
                  'save_timer_summary',
                  sets,
                  formatDurationSeconds(workSeconds),
                  formatDurationSeconds(restSeconds),
                )}
          </p>
        </div>

        <label htmlFor={inputId} className="flex flex-col gap-1.5">
          <span className="text-xs font-medium text-on-surface-variant">
            {t('timer_name_label')}
          </span>
          <input
            id={inputId}
            type="text"
            autoFocus
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder={t('timer_name_placeholder')}
            className="min-h-12 w-full rounded-xl border border-outline bg-surface-container px-3.5 text-base text-on-surface placeholder:text-on-surface-variant/60 focus:border-primary focus:outline-none"
          />
        </label>

        <div className="flex items-center justify-end gap-2 pt-1">
          <button
            type="button"
            onClick={onDismiss}
            className="min-h-12 rounded-full px-5 text-sm font-semibold text-primary transition-colors hover:bg-primary/10"
          >
            {t('action_cancel')}
          </button>
          <button
            type="submit"
            disabled={!canSave}
            className="min-h-12 rounded-full bg-primary-container px-6 text-sm font-semibold text-on-primary-container transition-opacity disabled:opacity-40"
          >
            {t('action_save')}
          </button>
        </div>
      </form>
    </ModalDialog>
  );
}
