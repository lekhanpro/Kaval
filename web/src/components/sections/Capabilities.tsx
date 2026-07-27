"use client";

import { capabilities } from "@/lib/content";
import { Band, Chip, Eyebrow, Heading, Panel } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";

export function Capabilities() {
  return (
    <PhaseZone phase="branching">
      <Band id="capabilities">
        <Reveal>
          <Eyebrow>{capabilities.eyebrow}</Eyebrow>
        </Reveal>

        <Reveal delay={0.06}>
          <Heading className="mt-5 max-w-3xl">{capabilities.headline}</Heading>
        </Reveal>

        <div className="mt-14 grid gap-4 md:grid-cols-2">
          {capabilities.items.map((item, i) => (
            <Reveal key={item.title} delay={0.04 * i}>
              <Panel className="flex h-full flex-col p-6">
                <div className="flex items-start justify-between gap-4">
                  <h3 className="text-lg font-semibold leading-snug text-ink">
                    {item.title}
                  </h3>
                  <Chip tone={item.status === "Rule-based" ? "off" : "warn"}>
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
