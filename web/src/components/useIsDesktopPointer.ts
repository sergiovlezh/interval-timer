import { useEffect, useState } from 'react';

const QUERY = '(hover: hover) and (pointer: fine)';

/** Subscribes to a CSS media query and updates when the viewport or pointer changes. */
export function useMediaQuery(query: string): boolean {
  const [matches, setMatches] = useState(() =>
    typeof window !== 'undefined' && typeof window.matchMedia === 'function'
      ? window.matchMedia(query).matches
      : false,
  );
  useEffect(() => {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return;
    const mq = window.matchMedia(query);
    setMatches(mq.matches);
    const onChange = () => setMatches(mq.matches);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, [query]);
  return matches;
}

/** True on desktop-like devices (mouse). Mobile taps edit the card; desktop shows a pencil. */
export function useIsDesktopPointer(): boolean {
  return useMediaQuery(QUERY);
}
