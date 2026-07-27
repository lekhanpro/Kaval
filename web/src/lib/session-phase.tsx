"use client";

import {
  createContext,
  useCallback,
  useContext,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import type { Phase } from "@/lib/content";

/**
 * The 3D scene and the DOM sections share one phase value, so the visual
 * always corresponds to a real state in the documented model. Motion that
 * does not explain safety state is not wanted here.
 */
type PhaseContext = {
  phase: Phase;
  setPhase: (phase: Phase) => void;
};

const Ctx = createContext<PhaseContext>({ phase: "idle", setPhase: () => {} });

export function SessionPhaseProvider({ children }: { children: ReactNode }) {
  const [phase, setPhaseState] = useState<Phase>("idle");
  const setPhase = useCallback((next: Phase) => setPhaseState(next), []);
  const value = useMemo(() => ({ phase, setPhase }), [phase, setPhase]);
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}

export function useSessionPhase() {
  return useContext(Ctx);
}

/** Per-phase visual language, keyed to the documented colour logic. */
export const phaseVisual: Record<
  Phase,
  { color: string; ring: string; label: string; agitation: number; pulse: number }
> = {
  idle: {
    color: "#83b7d8",
    ring: "#2d4656",
    label: "Idle",
    agitation: 0.06,
    pulse: 0.4,
  },
  countdown: {
    color: "#ffc15a",
    ring: "#ffc15a",
    label: "Countdown",
    agitation: 0.35,
    pulse: 1.6,
  },
  active: {
    color: "#ff5a5f",
    ring: "#ff5a5f",
    label: "EmergencyActive",
    agitation: 0.85,
    pulse: 2.6,
  },
  branching: {
    color: "#ff8a5f",
    ring: "#ffc15a",
    label: "Attempting",
    agitation: 0.62,
    pulse: 2.0,
  },
  degraded: {
    color: "#ff5a5f",
    ring: "#61727b",
    label: "Unavailable / stale",
    agitation: 0.5,
    pulse: 1.1,
  },
  resolved: {
    color: "#55d19f",
    ring: "#55d19f",
    label: "SafeResolved",
    agitation: 0.08,
    pulse: 0.5,
  },
};
