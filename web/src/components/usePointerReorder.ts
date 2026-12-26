import { useCallback, useEffect, useRef, useState } from 'react';

interface Options {
  count: number;
  onReorder: (from: number, to: number) => void;
  /** Announcements for assistive tech (polite live region). */
  announce?: {
    grabbed: (index: number) => string;
    moved: (index: number) => string;
    cancelled: () => string;
  };
}

/**
 * Single-axis (vertical) drag-and-drop reordering via a dedicated handle.
 * Pointer: capture + layout midpoints + drop marker, one move on release, auto-scroll near edges.
 * Keyboard: Space/Enter to grab, arrows to move, Space/Enter to drop, Escape to cancel.
 */
export function usePointerReorder({ count, onReorder, announce }: Options) {
  const itemEls = useRef<Array<HTMLElement | null>>([]);
  const handleEls = useRef<Array<HTMLElement | null>>([]);
  const [drag, setDrag] = useState<{ from: number; to: number; dy: number } | null>(null);
  const [grabbed, setGrabbed] = useState<number | null>(null);
  const [announcement, setAnnouncement] = useState('');
  const grabOrigin = useRef<number | null>(null);
  const refocus = useRef<number | null>(null);

  const session = useRef<{
    pointerId: number;
    from: number;
    startY: number;
    startScroll: number;
    mids: number[];
    lastClientY: number;
    raf: number | null;
    to: number;
  } | null>(null);

  const computeTarget = useCallback((clientY: number): number => {
    const s = session.current;
    if (!s) return 0;
    const docY = clientY + (window.scrollY - s.startScroll);
    let to = 0;
    s.mids.forEach((mid, j) => {
      if (j !== s.from && mid < docY) to += 1;
    });
    return to;
  }, []);

  const endSession = useCallback(() => {
    const s = session.current;
    if (s?.raf != null) cancelAnimationFrame(s.raf);
    session.current = null;
    document.documentElement.classList.remove('is-dragging');
    setDrag(null);
  }, []);

  useEffect(() => endSession, [endSession]);

  const refresh = useCallback(() => {
    const s = session.current;
    if (!s) return;
    s.to = computeTarget(s.lastClientY);
    setDrag({ from: s.from, to: s.to, dy: s.lastClientY - s.startY + (window.scrollY - s.startScroll) });
  }, [computeTarget]);

  const tick = useCallback(() => {
    const s = session.current;
    if (!s) return;
    const edge = 64;
    const y = s.lastClientY;
    let speed = 0;
    if (y < edge) speed = -Math.ceil((edge - Math.max(y, 0)) / 4);
    else if (y > window.innerHeight - edge) {
      speed = Math.ceil((Math.min(y, window.innerHeight) - (window.innerHeight - edge)) / 4);
    }
    if (speed !== 0) {
      window.scrollBy(0, speed);
      refresh();
    }
    s.raf = requestAnimationFrame(tick);
  }, [refresh]);

  // Escape cancels an active pointer drag.
  useEffect(() => {
    if (!drag) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        endSession();
        if (announce) setAnnouncement(announce.cancelled());
      }
    };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [drag, endSession, announce]);

  // Keep focus on the moved handle after keyboard moves.
  useEffect(() => {
    if (refocus.current !== null) {
      handleEls.current[refocus.current]?.focus({ preventScroll: true });
      refocus.current = null;
    }
  });

  const moveByKeyboard = (from: number, to: number) => {
    if (to < 0 || to >= count) return;
    refocus.current = to;
    setGrabbed(to);
    onReorder(from, to);
    if (announce) setAnnouncement(announce.moved(to));
  };

  const itemRef = (i: number) => (el: HTMLElement | null) => {
    itemEls.current[i] = el;
  };

  const handleProps = (i: number) => ({
    ref: (el: HTMLElement | null) => {
      handleEls.current[i] = el;
    },
    'aria-pressed': grabbed === i,
    onPointerDown: (e: React.PointerEvent<HTMLElement>) => {
      if (e.button !== 0 && e.pointerType === 'mouse') return;
      if (session.current) return;
      const mids = itemEls.current
        .slice(0, count)
        .map((el) => (el ? el.getBoundingClientRect().top + el.offsetHeight / 2 : 0));
      session.current = {
        pointerId: e.pointerId,
        from: i,
        startY: e.clientY,
        startScroll: window.scrollY,
        mids,
        lastClientY: e.clientY,
        raf: null,
        to: i,
      };
      e.currentTarget.setPointerCapture(e.pointerId);
      document.documentElement.classList.add('is-dragging');
      session.current.raf = requestAnimationFrame(tick);
      setDrag({ from: i, to: i, dy: 0 });
    },
    onPointerMove: (e: React.PointerEvent<HTMLElement>) => {
      const s = session.current;
      if (!s || s.pointerId !== e.pointerId) return;
      s.lastClientY = e.clientY;
      refresh();
    },
    onPointerUp: (e: React.PointerEvent<HTMLElement>) => {
      const s = session.current;
      if (!s || s.pointerId !== e.pointerId) return;
      s.lastClientY = e.clientY;
      const to = computeTarget(e.clientY);
      const from = s.from;
      endSession();
      if (to !== from) {
        onReorder(from, to);
        refocus.current = to;
        if (announce) setAnnouncement(announce.moved(to));
      }
    },
    onPointerCancel: (e: React.PointerEvent<HTMLElement>) => {
      if (session.current?.pointerId === e.pointerId) endSession();
    },
    onKeyDown: (e: React.KeyboardEvent<HTMLElement>) => {
      if (e.key === ' ' || e.key === 'Enter') {
        e.preventDefault();
        if (grabbed === i) {
          setGrabbed(null);
          grabOrigin.current = null;
        } else {
          setGrabbed(i);
          grabOrigin.current = i;
          if (announce) setAnnouncement(announce.grabbed(i));
        }
        return;
      }
      if (grabbed !== i) return;
      if (e.key === 'ArrowUp') {
        e.preventDefault();
        moveByKeyboard(i, i - 1);
      } else if (e.key === 'ArrowDown') {
        e.preventDefault();
        moveByKeyboard(i, i + 1);
      } else if (e.key === 'Escape') {
        e.preventDefault();
        const origin = grabOrigin.current;
        if (origin !== null && origin !== i) {
          refocus.current = origin;
          onReorder(i, origin);
        }
        setGrabbed(null);
        grabOrigin.current = null;
        if (announce) setAnnouncement(announce.cancelled());
      }
    },
    onBlur: () => {
      if (refocus.current === null) setGrabbed(null);
    },
  });

  /** Inline style for an item while a pointer drag is active. */
  const itemStyle = (i: number): React.CSSProperties | undefined => {
    if (!drag || drag.from !== i) return undefined;
    return {
      transform: `translateY(${drag.dy}px) scale(1.015)`,
      zIndex: 20,
      position: 'relative',
      pointerEvents: 'none',
      boxShadow: '0 8px 24px rgba(0,0,0,0.35)',
    };
  };

  /** 'before' | 'after' drop marker position for an item, or null. */
  const dropMarker = (i: number): 'before' | 'after' | null => {
    if (!drag || drag.to === drag.from || drag.to !== i) return null;
    return drag.to < drag.from ? 'before' : 'after';
  };

  return {
    itemRef,
    handleProps,
    itemStyle,
    dropMarker,
    announcement,
    isDragging: drag !== null,
    grabbedIndex: grabbed,
  };
}
