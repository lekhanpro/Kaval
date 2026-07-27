"use client";

import { failure } from "@/lib/content";
import { Band, Chip, Eyebrow, Heading, Panel } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";

export function Problem() {
  return (
    <PhaseZone phase="degraded">
      <Band id="problem">
        <Reveal>
          <Eyebrow>{failure.eyebrow}</Eyebrow>
        </Reveal>

        <Reveal delay={0.06}>
          <Heading className="mt-5 max-w-3xl">{failure.headline}</Heading>
        </Reveal>

        <Reveal delay={0.12}>
          <p className="mt-6 max-w-2xl text-[17px] leading-relaxed text-ink-dim">
            {failure.lede}
          </p>
        </Reveal>

        <div className="mt-12 grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {failure.modes.map((mode, i) => (
            <Reveal key={mode.label} delay={0.05 * i}>
              <Panel className="h-full p-5">
                <Chip tone={mode.tone === "warn" ? "warn" : "emergency"}>
                  {mode.tone === "warn" ? "degraded" : "failure"}
                </Chip>
                <p className="mt-4 text-[15px] leading-snug text-ink">
                  {mode.label}
                </p>
              </Panel>
            </Reveal>
          ))}
        </div>

        <Reveal delay={0.1}>
          <p className="mt-12 max-w-3xl text-xl font-medium leading-snug text-ink md:text-2xl">
            {failure.close}
          </p>
        </Reveal>
      </Band>
    </PhaseZone>
  );
}
