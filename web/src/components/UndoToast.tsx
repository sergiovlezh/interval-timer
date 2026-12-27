import { useCallback, useEffect, useRef, useState } from 'react';
import { useI18n } from '../i18n/index.tsx';
import { CloseIcon, ErrorOutlineIcon } from './Icons.tsx';
import { useMediaQuery } from './useIsDesktopPointer.ts';

export interface ToastState {
  message: string;
  onUndo?: () => void;
  variant?: 'default' | 'error';
}

/** Shared toast state with auto-dismiss that can be paused (pointer down / focus inside). */
export function useUndoToast(durationMs = 5000) {
  const [toast, setToast] = useState<ToastState | null>(null);
  const timerRef = useRef<number | null>(null);

  const clearTimer = useCallback(() => {
    if (timerRef.current !== null) {
      window.clearTimeout(timerRef.current);
      timerRef.current = null;
    }
  }, []);

  const dismissToast = useCallback(() => {
    clearTimer();
    setToast(null);
  }, [clearTimer]);

  const startTimer = useCallback(() => {
    clearTimer();
    timerRef.current = window.setTimeout(() => {
      timerRef.current = null;
      setToast(null);
    }, durationMs);
  }, [clearTimer, durationMs]);

  const showToast = useCallback(
    (next: ToastState) => {
      setToast(next);
      startTimer();
    },
    [startTimer],
  );

  useEffect(() => clearTimer, [clearTimer]);

  return { toast, showToast, dismissToast, pauseToast: clearTimer, resumeToast: startTimer };
}

interface UndoToastProps {
  toast: ToastState | null;
  onDismiss: () => void;
  onPause?: () => void;
  onResume?: () => void;
  bottomClass?: string;
}

const SWIPE_DISMISS_PX = 72;
const DESKTOP_CLOSE_QUERY = '(min-width: 768px) and (hover: hover) and (pointer: fine)';

export function UndoToast({
  toast,
  onDismiss,
  onPause,
  onResume,
  bottomClass = 'bottom-[calc(5.5rem+env(safe-area-inset-bottom,0px))]',
}: UndoToastProps) {
  const { t } = useI18n();
  const showCloseButton = useMediaQuery(DESKTOP_CLOSE_QUERY);
  const [dx, setDx] = useState(0);
  const dragRef = useRef<{ id: number; startX: number } | null>(null);

  if (!toast) return null;

  const onPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if ((e.target as HTMLElement).closest('button')) return;
    dragRef.current = { id: e.pointerId, startX: e.clientX };
    e.currentTarget.setPointerCapture(e.pointerId);
    onPause?.();
  };
  const onPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    const d = dragRef.current;
    if (!d || d.id !== e.pointerId) return;
    setDx(e.clientX - d.startX);
  };
  const endDrag = (e: React.PointerEvent<HTMLDivElement>, cancelled: boolean) => {
    const d = dragRef.current;
    if (!d || d.id !== e.pointerId) return;
    dragRef.current = null;
    const finalDx = e.clientX - d.startX;
    setDx(0);
    if (!cancelled && Math.abs(finalDx) >= SWIPE_DISMISS_PX) {
      onDismiss();
    } else {
      onResume?.();
    }
  };

  const isError = toast.variant === 'error';

  return (
    <div
      role={isError ? 'alert' : 'status'}
      aria-live={isError ? 'assertive' : 'polite'}
      onPointerDown={onPointerDown}
      onPointerMove={onPointerMove}
      onPointerUp={(e) => endDrag(e, false)}
      onPointerCancel={(e) => endDrag(e, true)}
      onFocusCapture={onPause}
      onBlurCapture={onResume}
      style={{
        transform: dx !== 0 ? `translateX(${dx}px)` : undefined,
        opacity: dx !== 0 ? Math.max(0.2, 1 - Math.abs(dx) / 240) : undefined,
        touchAction: 'pan-y',
      }}
      className={`fixed inset-x-4 ${bottomClass} z-50 mx-auto flex max-w-[480px] items-center justify-between gap-2 rounded-2xl py-2 pl-4 ${showCloseButton ? 'pr-2' : 'pr-4'} text-sm font-medium shadow-lg ${
        isError
          ? 'border border-error/40 bg-error-container text-on-error-container'
          : 'bg-surface-container-highest text-on-surface'
      }`}
    >
      {isError ? (
        <ErrorOutlineIcon className="h-5 w-5 shrink-0 text-error" aria-hidden="true" />
      ) : null}
      <span className="min-w-0 flex-1 py-1">{toast.message}</span>
      {toast.onUndo ? (
        <button
          type="button"
          onClick={() => {
            const undo = toast.onUndo;
            onDismiss();
            undo?.();
          }}
          className={`shrink-0 rounded-full px-2.5 py-1 text-sm font-semibold ${
            isError ? 'text-error hover:bg-error/10' : 'text-primary hover:bg-primary/10'
          }`}
        >
          {t('action_undo')}
        </button>
      ) : null}
      {showCloseButton ? (
        <button
          type="button"
          aria-label={t('action_dismiss')}
          onClick={onDismiss}
          className={`flex h-8 w-8 shrink-0 items-center justify-center rounded-full ${
            isError
              ? 'text-on-error-container/80 hover:bg-error/15'
              : 'text-on-surface-variant hover:bg-surface-container-high'
          }`}
        >
          <CloseIcon className="h-4 w-4" />
        </button>
      ) : null}
    </div>
  );
}
