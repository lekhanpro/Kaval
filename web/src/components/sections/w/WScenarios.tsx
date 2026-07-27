"use client";

import { wScenarios } from "@/lib/content-women";
import { Band, Chip, Eyebrow, Heading, Panel } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";

export function WScenarios() {
  return (
    <PhaseZone phase="countdown">
      <Band id="scenarios">
        <Reveal>
          <Eyebrow>{wScenarios.eyebrow}</Eyebrow>
        </Reveal>

        <Reveal delay={0.06}>
          <Heading className="mt-5 max-w-3xl">{wScenarios.headline}</Heading>
        </Reveal>

        <Reveal delay={0.12}>
          <p className="mt-6 max-w-2xl text-[17px] leading-relaxed text-ink-dim">
            {wScenarios.lede}
          </p>
        </Reveal>

        <div className="mt-14 grid gap-4 md:grid-cols-2 lg:grid-cols-3">
          {wScenarios.items.map((item, i) => (
            <Reveal key={item.title} delay={0.04 * i}>
              <Panel className="flex h-full flex-col p-6">
                <Chip tone="trust">{item.tool}</Chip>
                <h3 className="mt-5 text-lg font-semibold leading-snug text-ink">
                  {item.title}
                </h3>
                <p className="mt-3 text-[15px] leading-relaxed text-ink-dim">
                  {item.body}
                </p>
              </Panel>
            </Reveal>
          ))}
        </div>
      </Band>
    </PhaseZone>
  );
}
