import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * BibleTime Variable-Speed Auto-Scroll Teleprompter Hook (`BT.8`):
 * - `Shift+ArrowDown`: start / accelerate scrolling down
 * - `Shift+ArrowUp`: decelerate or reverse scroll upward
 * - `Space`: pause / resume while active
 * - `Escape`: stop auto-scroll
 */
export function useAutoScroll(enabled = true) {
  const [speed, setSpeed] = useState(0); // px per tick (-5..+5)
  const [paused, setPaused] = useState(false);
  const rafRef = useRef<number | null>(null);

  const stop = useCallback(() => {
    setSpeed(0);
    setPaused(false);
  }, []);

  const accelerate = useCallback((delta: number) => {
    setPaused(false);
    setSpeed((prev) => Math.max(-5, Math.min(5, +(prev + delta).toFixed(1))));
  }, []);

  const togglePause = useCallback(() => {
    setPaused((p) => !p);
  }, []);

  useEffect(() => {
    if (!enabled || speed === 0 || paused) {
      if (rafRef.current !== null) {
        cancelAnimationFrame(rafRef.current);
        rafRef.current = null;
      }
      return;
    }

    let last = performance.now();
    const tick = (now: number) => {
      const dt = (now - last) / 16.67;
      last = now;
      window.scrollBy(0, speed * 0.9 * dt);
      rafRef.current = requestAnimationFrame(tick);
    };
    rafRef.current = requestAnimationFrame(tick);

    return () => {
      if (rafRef.current !== null) {
        cancelAnimationFrame(rafRef.current);
        rafRef.current = null;
      }
    };
  }, [enabled, speed, paused]);

  useEffect(() => {
    if (!enabled) return;
    const onKey = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement | null)?.tagName;
      if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;

      if (e.shiftKey && e.key === 'ArrowDown') {
        e.preventDefault();
        accelerate(0.5);
      } else if (e.shiftKey && e.key === 'ArrowUp') {
        e.preventDefault();
        accelerate(-0.5);
      } else if (speed !== 0 && e.key === ' ') {
        e.preventDefault();
        togglePause();
      } else if (speed !== 0 && e.key === 'Escape') {
        stop();
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [enabled, speed, accelerate, togglePause, stop]);

  return { speed, paused, accelerate, togglePause, stop, setSpeed };
}
