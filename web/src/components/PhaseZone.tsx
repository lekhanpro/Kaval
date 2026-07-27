"use client";

import { useEffect, useRef, type ReactNode } from "react";
import type { Phase } from "@/lib/content";
import { useSessionPhase } from "@/lib/session-phase";

/**
 * Sets the shared session phase while this block is the dominant thing on
 * screen. The 3D core then reflects a real documented state instead of
 * animating for its own sake.
 */
export function PhaseZone({
  phase,
  children,
  className,
  id,
}: {
  phase: Phase;
  children: ReactNode;
  className?: string;
  id?: string;
}) {
  const ref = useRef<HTMLDivElement>(null);
  const { setPhase } = useSessionPhase();

  useEffect(() => {
    const node = ref.current;
    if (!node) return;

    const observer = new IntersectionObserver(
      (entries) => {
        for (const entry of entries) {
          if (entry.isIntersecting) setPhase(phase);
        }
      },
      { rootMargin: "-45% 0px -45% 0px", threshold: 0 },
    );

    observer.observe(node);
    return () => observer.disconnect();
  }, [phase, setPhase]);

  return (
    <div ref={ref} id={id} className={className}>
      {children}
    </div>
  );
}
