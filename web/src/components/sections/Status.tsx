"use client";

import { status } from "@/lib/content";
import { Band, Chip, Eyebrow, Heading, Panel } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";
import type { Tone } from "@/components/ui";

const stateTone: Record<string, Tone> = {
  Complete: "safe",
  Accepted: "safe",
  "In validation": "warn",
  "Not started": "off",
};

export function Status() {
  return (
    <PhaseZone phase="resolved">
      <Band id="status">
        <Reveal>
          <Eyebrow>{status.eyebrow}</Eyebrow>
        </Reveal>

        <Reveal delay={0.06}>
          <Heading className="mt-5 max-w-3xl">{status.headline}</Heading>
        </Reveal>

        <Reveal delay={0.12}>
          <p className="mt-6 max-w-2xl text-[17px] leading-relaxed text-ink-dim">
            {status.lede}
          </p>
        </Reveal>

        <div className="mt-14 grid gap-4 md:grid-cols-2">
          <Reveal>
            <Panel className="h-full p-6">
              <Chip tone="trust">Phase gates</Chip>
              <ul className="mt-5 divide-y divide-line/60">
                {status.phases.map((phase) => (
                  <li
                    key={phase.name}
                    className="flex items-start justify-between gap-4 py-3.5"
                  >
                    <span className="text-[14px] leading-snug text-ink-dim">
                      {phase.name}
                    </span>
                    <Chip tone={stateTone[phase.state] ?? "off"}>
                      {phase.state}
                    </Chip>
                  </li>
                ))}
              </ul>
            </Panel>
          </Reveal>

          <Reveal delay={0.08}>
            <Panel className="h-full p-6">
              <Chip tone="emergency">Known open issues</Chip>
              <ul className="mt-5 space-y-3.5">
                {status.known.map((item) => (
                  <li
                    key={item}
                    className="text-[14px] leading-relaxed text-ink-dim"
                  >
                    {item}
                  </li>
                ))}
              </ul>
            </Panel>
          </Reveal>
        </div>

        <Reveal delay={0.1}>
          <Panel className="mt-4 p-6">
            <Chip tone="warn">Validation matrix</Chip>
            <dl className="mt-5 grid gap-x-8 gap-y-3.5 sm:grid-cols-2 lg:grid-cols-3">
              {status.matrix.map(([k, v]) => (
                <div key={k} className="border-t border-line/60 pt-3">
                  <dt className="font-mono text-[11px] uppercase tracking-wider text-off">
                    {k}
                  </dt>
                  <dd className="mt-1 text-[14px] text-ink">{v}</dd>
                </div>
              ))}
            </dl>
          </Panel>
        </Reveal>

        <Reveal delay={0.12}>
          <p className="mt-10 max-w-3xl border-l-2 border-emergency/50 pl-5 text-[15px] leading-relaxed text-ink-dim">
            {status.disclaimer}
          </p>
        </Reveal>
      </Band>
    </PhaseZone>
  );
}
