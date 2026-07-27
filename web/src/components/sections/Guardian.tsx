"use client";

import { guardian } from "@/lib/content";
import { Band, Chip, Eyebrow, Heading, Panel } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";

export function Guardian() {
  return (
    <PhaseZone phase="branching">
      <Band id="guardian">
        <Reveal>
          <Eyebrow>{guardian.eyebrow}</Eyebrow>
        </Reveal>

        <Reveal delay={0.06}>
          <Heading className="mt-5 max-w-3xl">{guardian.headline}</Heading>
        </Reveal>

        <Reveal delay={0.12}>
          <p className="mt-6 max-w-2xl text-[17px] leading-relaxed text-ink-dim">
            {guardian.lede}
          </p>
        </Reveal>

        <div className="mt-14 grid gap-10 lg:grid-cols-2">
          <div>
            <Chip tone="trust">Session lifecycle</Chip>
            <ol className="mt-6 space-y-0 divide-y divide-line/60 border-y border-line/60">
              {guardian.flow.map((step, i) => (
                <Reveal key={step} delay={0.04 * i}>
                  <li className="flex items-baseline gap-4 py-4">
                    <span className="font-mono text-[11px] text-trust" aria-hidden>
                      {String(i + 1).padStart(2, "0")}
                    </span>
                    <span className="text-[15px] leading-snug text-ink-dim">
                      {step}
                    </span>
                  </li>
                </Reveal>
              ))}
            </ol>
          </div>

          <div className="grid gap-4 sm:grid-cols-2">
            {guardian.security.map((item, i) => (
              <Reveal key={item.k} delay={0.05 * i}>
                <Panel className="h-full p-5">
                  <h3 className="text-[15px] font-semibold text-ink">{item.k}</h3>
                  <p className="mt-3 text-[13px] leading-relaxed text-ink-dim">
                    {item.v}
                  </p>
                </Panel>
              </Reveal>
            ))}
          </div>
        </div>

        <Reveal>
          <p className="mt-12 border-l-2 border-warn/60 pl-5 text-lg leading-snug text-ink md:text-xl">
            {guardian.quote}
          </p>
        </Reveal>
      </Band>
    </PhaseZone>
  );
}
