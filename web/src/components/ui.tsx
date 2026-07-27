import clsx from "clsx";
import type { ReactNode } from "react";

const toneStyles = {
  trust: "border-trust/40 text-trust",
  safe: "border-safe/40 text-safe",
  warn: "border-warn/40 text-warn",
  emergency: "border-emergency/45 text-emergency",
  off: "border-line text-off",
} as const;

export type Tone = keyof typeof toneStyles;

/**
 * Status chip. Always carries a text label — colour alone never conveys
 * state (docs/UI_DESIGN_SYSTEM.md accessibility-first rule).
 */
export function Chip({
  children,
  tone = "trust",
  className,
}: {
  children: ReactNode;
  tone?: Tone;
  className?: string;
}) {
  return (
    <span
      className={clsx(
        "inline-flex items-center gap-1.5 rounded-full border bg-void/50 px-2.5 py-1 font-mono text-[11px] leading-none tracking-wide",
        toneStyles[tone],
        className,
      )}
    >
      <span className="h-1 w-1 rounded-full bg-current" aria-hidden />
      {children}
    </span>
  );
}

export function Eyebrow({ children }: { children: ReactNode }) {
  return (
    <p className="font-mono text-[11px] uppercase tracking-[0.22em] text-trust">
      {children}
    </p>
  );
}

export function Band({
  id,
  children,
  className,
}: {
  id?: string;
  children: ReactNode;
  className?: string;
}) {
  return (
    <section
      id={id}
      className={clsx("relative mx-auto w-full max-w-6xl px-5 py-24 md:px-8 md:py-36", className)}
    >
      {children}
    </section>
  );
}

/** Glass panel — the "Protective Glass UI" surface from the design doc. */
export function Panel({
  children,
  className,
}: {
  children: ReactNode;
  className?: string;
}) {
  return (
    <div
      className={clsx(
        "rounded-2xl border border-line/70 bg-surface/60 backdrop-blur-md",
        className,
      )}
    >
      {children}
    </div>
  );
}

export function Heading({
  children,
  className,
}: {
  children: ReactNode;
  className?: string;
}) {
  return (
    <h2
      className={clsx(
        "text-balance text-3xl font-semibold leading-[1.12] tracking-[-0.02em] md:text-5xl",
        className,
      )}
    >
      {children}
    </h2>
  );
}
