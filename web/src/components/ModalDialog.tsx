import { useEffect, useRef, type ReactNode } from 'react';

interface ModalDialogProps {
  open: boolean;
  onClose: () => void;
  ariaLabelledBy?: string;
  ariaLabel?: string;
  lightDismiss?: boolean;
  className?: string;
  children: ReactNode;
}

/**
 * Accessible native `<dialog>` wrapper following Modern Web Guidance:
 * - Opened via `showModal()` for top-layer inertness, focus trap, Escape, and focus return.
 * - Uses `closedby="any"` when lightDismiss is true, with pointerdown/pointerup fallback for Safari.
 * - Never adds redundant `role="dialog"` or `aria-modal`.
 */
export function ModalDialog({
  open,
  onClose,
  ariaLabelledBy,
  ariaLabel,
  lightDismiss = true,
  className = '',
  children,
}: ModalDialogProps) {
  const ref = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = ref.current;
    if (!dialog) return;
    if (open && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  // Safari fallback for `closedby="any"` using bounding-rect press+release check.
  useEffect(() => {
    const dialog = ref.current;
    if (!dialog || !lightDismiss) return;
    if ('closedBy' in HTMLDialogElement.prototype) return;

    const isOutside = (e: PointerEvent) => {
      const r = dialog.getBoundingClientRect();
      return e.clientX < r.left || e.clientX > r.right || e.clientY < r.top || e.clientY > r.bottom;
    };

    let pressedOutside = false;
    const onDown = (e: PointerEvent) => {
      pressedOutside = isOutside(e);
    };
    const onUp = (e: PointerEvent) => {
      if (pressedOutside && isOutside(e)) {
        dialog.close();
      }
      pressedOutside = false;
    };

    dialog.addEventListener('pointerdown', onDown);
    dialog.addEventListener('pointerup', onUp);
    return () => {
      dialog.removeEventListener('pointerdown', onDown);
      dialog.removeEventListener('pointerup', onUp);
    };
  }, [lightDismiss]);

  return (
    <dialog
      ref={ref}
      aria-labelledby={ariaLabelledBy}
      aria-label={ariaLabel}
      onClose={() => {
        if (ref.current) ref.current.returnValue = '';
        onClose();
      }}
      {...(lightDismiss ? ({ closedby: 'any' } as Record<string, string>) : {})}
      className={`m-auto w-[calc(100%-2rem)] max-w-[440px] rounded-[28px] border border-outline-variant bg-surface-container-high p-0 text-on-surface shadow-none ${className}`}
    >
      {open ? children : null}
    </dialog>
  );
}
