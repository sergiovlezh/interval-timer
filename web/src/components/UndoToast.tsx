import { useI18n } from '../i18n/index.tsx';

export interface ToastState {
  message: string;
  onUndo?: () => void;
}

interface UndoToastProps {
  toast: ToastState | null;
  onDismiss: () => void;
  bottomClass?: string;
}

export function UndoToast({
  toast,
  onDismiss,
  bottomClass = 'bottom-[calc(5.5rem+env(safe-area-inset-bottom,0px))]',
}: UndoToastProps) {
  const { t } = useI18n();

  if (!toast) return null;

  return (
    <div
      role="status"
      aria-live="polite"
      className={`fixed inset-x-4 ${bottomClass} z-50 mx-auto flex max-w-[480px] items-center justify-between gap-3 rounded-2xl bg-surface-container-highest px-4 py-3 text-sm font-medium text-on-surface shadow-lg`}
    >
      <span className="min-w-0 flex-1">{toast.message}</span>
      {toast.onUndo ? (
        <button
          type="button"
          onClick={() => {
            const undo = toast.onUndo;
            onDismiss();
            undo?.();
          }}
          className="shrink-0 rounded-full px-2.5 py-1 text-sm font-semibold text-primary hover:bg-primary/10"
        >
          {t('action_undo')}
        </button>
      ) : null}
    </div>
  );
}
