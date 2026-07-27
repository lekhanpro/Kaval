"use client";

import dynamic from "next/dynamic";
import { useSessionPhase, phaseVisual } from "@/lib/session-phase";

// WebGL cannot render on the server, and we do not want the bundle on first paint.
const Scene = dynamic(() => import("@/components/Scene").then((m) => m.Scene), {
  ssr: false,
  loading: () => <div className="h-full w-full bg-void" />,
});

/**
 * Fixed canvas behind all content. It is `aria-hidden` because it carries no
 * information a screen reader needs — every state it shows is also written
 * out in text nearby (docs: important status is not communicated through
 * colour alone).
 */
export function SceneStage() {
  const { phase } = useSessionPhase();
  const visual = phaseVisual[phase];

  return (
    <>
      <div
        aria-hidden
        className="pointer-events-none fixed inset-0 z-0 h-screen w-full"
      >
        <Scene />
      </div>

      {/* Live phase readout: the accessible equivalent of the 3D state. */}
      <div
        className="pointer-events-none fixed bottom-4 right-4 z-30 hidden items-center gap-2 rounded-full border border-line/70 bg-void/80 px-3 py-1.5 font-mono text-[11px] tracking-wide backdrop-blur md:flex"
        role="status"
        aria-live="polite"
      >
        <span
          className="h-1.5 w-1.5 rounded-full"
          style={{ backgroundColor: visual.color }}
        />
        <span className="text-ink-dim">session state</span>
        <span className="text-ink">{visual.label}</span>
      </div>
    </>
  );
}
