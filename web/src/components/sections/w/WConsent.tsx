"use client";

import { wConsent } from "@/lib/content-women";
import { Band, Chip, Eyebrow, Heading, Panel } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";

export function WConsent() {
  return (
    <PhaseZone phase="resolved">
      <Band id="consent">
        <Reveal>
          <Eyebrow>{wConsent.eyebrow}</Eyebrow>
        </Reveal>

        <Reveal delay={0.06}>
          <Heading className="mt-5 max-w-3xl">{wConsent.headline}</Heading>
        </Reveal>

        <Reveal delay={0.12}>
          <p className="mt-6 max-w-2xl text-[17px] leading-relaxed text-ink-dim">
            {wConsent.lede}
          </p>
        </Reveal>

        <Reveal delay={0.16}>
          <Panel className="mt-12 p-6 md:p-8">
            <Chip tone="safe">Design rules</Chip>
            <ul className="mt-6 divide-y divide-line/60">
              {wConsent.rules.map((rule, i) => (
                <li key={rule} className="flex items-baseline gap-4 py-4">
                  <span className="font-mono text-[11px] text-safe" aria-hidden>
                    {String(i + 1).padStart(2, "0")}
                  </span>
                  <span className="text-[15px] leading-snug text-ink-dim">
                    {rule}
                  </span>
                </li>
              ))}
            </ul>
          </Panel>
        </Reveal>

        <Reveal delay={0.2}>
          <p className="mt-10 max-w-2xl text-xl font-medium leading-snug text-ink md:text-2xl">
            {wConsent.close}
          </p>
        </Reveal>
      </Band>
    </PhaseZone>
  );
}
