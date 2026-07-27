"use client";

import { wHelplines } from "@/lib/content-women";
import { Band, Chip, Eyebrow, Heading, Panel } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";

export function WHelplines() {
  return (
    <PhaseZone phase="idle">
      <Band id="helplines">
        <Reveal>
          <Eyebrow>{wHelplines.eyebrow}</Eyebrow>
        </Reveal>

        <Reveal delay={0.06}>
          <Heading className="mt-5 max-w-3xl">{wHelplines.headline}</Heading>
        </Reveal>

        <Reveal delay={0.12}>
          <p className="mt-6 max-w-2xl text-[17px] leading-relaxed text-ink-dim">
            {wHelplines.lede}
          </p>
        </Reveal>

        <Reveal delay={0.16}>
          <div className="mt-8 flex flex-wrap items-center gap-2.5">
            <Chip tone="safe">{wHelplines.reviewed}</Chip>
            <Chip tone="trust">{wHelplines.source}</Chip>
          </div>
        </Reveal>

        <div className="mt-12 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
          {wHelplines.numbers.map((item, i) => (
            <Reveal key={item.n} delay={0.03 * i}>
              <Panel className="h-full p-5">
                <p
                  className="font-mono text-2xl font-semibold tracking-tight"
                  style={{
                    color:
                      item.tone === "emergency"
                        ? "var(--color-emergency)"
                        : item.tone === "safe"
                          ? "var(--color-safe)"
                          : "var(--color-trust)",
                  }}
                >
                  {item.n}
                </p>
                <p className="mt-2.5 text-[13px] leading-snug text-ink-dim">
                  {item.label}
                </p>
              </Panel>
            </Reveal>
          ))}
        </div>

        <Reveal delay={0.1}>
          <ul className="mt-10 space-y-2.5 border-l-2 border-warn/50 pl-5">
            {wHelplines.caveats.map((caveat) => (
              <li key={caveat} className="text-[14px] leading-relaxed text-ink-dim">
                {caveat}
              </li>
            ))}
          </ul>
        </Reveal>
      </Band>
    </PhaseZone>
  );
}
