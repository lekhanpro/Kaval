"use client";

import { honesty } from "@/lib/content";
import { Band, Chip, Eyebrow, Heading, Panel } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";

export function Honesty() {
  return (
    <PhaseZone phase="degraded">
      <Band id="honesty">
        <Reveal>
          <Eyebrow>{honesty.eyebrow}</Eyebrow>
        </Reveal>

        <Reveal delay={0.06}>
          <Heading className="mt-5 max-w-3xl">{honesty.headline}</Heading>
        </Reveal>

        <div className="mt-14 grid gap-10 lg:grid-cols-[1.25fr_1fr]">
          <div>
            <ul className="space-y-0 divide-y divide-line/60 border-y border-line/60">
              {honesty.rules.map((rule, i) => (
                <Reveal key={rule} delay={0.03 * i}>
                  <li className="flex items-baseline gap-4 py-4">
                    <span className="font-mono text-[11px] text-off" aria-hidden>
                      {String(i + 1).padStart(2, "0")}
                    </span>
                    <span className="text-[15px] leading-snug text-ink">
                      {rule}
                    </span>
                  </li>
                </Reveal>
              ))}
            </ul>
          </div>

          <div className="space-y-4">
            <Reveal>
              <Panel className="border-emergency/35 p-6">
                <Chip tone="emergency">Never claimed</Chip>
                <ul className="mt-5 space-y-2.5">
                  {honesty.neverClaims.map((claim) => (
                    <li
                      key={claim}
                      className="font-mono text-[14px] leading-snug text-ink line-through decoration-emergency/70 decoration-1"
                    >
                      {claim}
                    </li>
                  ))}
                </ul>
                <p className="mt-5 text-[13px] leading-relaxed text-ink-dim">
                  {honesty.neverClaimsNote}
                </p>
              </Panel>
            </Reveal>

            <Reveal delay={0.08}>
              <Panel className="p-6">
                <Chip tone="trust">Safety invariants</Chip>
                <ul className="mt-5 space-y-3">
                  {honesty.invariants.map((line) => (
                    <li
                      key={line}
                      className="text-[14px] leading-snug text-ink-dim"
                    >
                      {line}
                    </li>
                  ))}
                </ul>
              </Panel>
            </Reveal>
          </div>
        </div>
      </Band>
    </PhaseZone>
  );
}
