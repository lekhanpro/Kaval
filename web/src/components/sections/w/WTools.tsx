"use client";

import { wTools } from "@/lib/content-women";
import { Band, Chip, Eyebrow, Heading, Panel } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";
import type { Tone } from "@/components/ui";

const statusTone: Record<string, Tone> = {
  Implemented: "safe",
  "Partial real": "warn",
  "Planned detail": "off",
  Planned: "off",
};

export function WTools() {
  return (
    <PhaseZone phase="branching">
      <Band id="tools">
        <Reveal>
          <Eyebrow>{wTools.eyebrow}</Eyebrow>
        </Reveal>

        <Reveal delay={0.06}>
          <Heading className="mt-5 max-w-3xl">{wTools.headline}</Heading>
        </Reveal>

        <Reveal delay={0.12}>
          <p className="mt-6 max-w-2xl text-[17px] leading-relaxed text-ink-dim">
            {wTools.lede}
          </p>
        </Reveal>

        <div className="mt-14 grid gap-4 md:grid-cols-2">
          {wTools.items.map((item, i) => (
            <Reveal key={item.title} delay={0.04 * i}>
              <Panel className="flex h-full flex-col p-6">
                <div className="flex items-start justify-between gap-4">
                  <h3 className="text-lg font-semibold leading-snug text-ink">
                    {item.title}
                  </h3>
                  <Chip tone={statusTone[item.status] ?? "off"}>
                    {item.status}
                  </Chip>
                </div>
                <p className="mt-4 text-[15px] leading-relaxed text-ink-dim">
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
