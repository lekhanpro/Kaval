"use client";

import { meta, stack } from "@/lib/content";
import { Chip, Eyebrow } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";

export function Footer() {
  return (
    <PhaseZone phase="idle">
      <footer className="relative border-t border-line/60">
        <div className="mx-auto w-full max-w-6xl px-5 py-20 md:px-8 md:py-28">
          <Reveal>
            <p className="max-w-3xl text-balance text-2xl font-medium leading-snug tracking-[-0.02em] md:text-4xl">
              {meta.principle}
            </p>
          </Reveal>

          <Reveal delay={0.08}>
            <div className="mt-16">
              <Eyebrow>{stack.eyebrow}</Eyebrow>
              <dl className="mt-6 grid gap-6 md:grid-cols-3">
                {stack.groups.map((group) => (
                  <div key={group.k} className="border-t border-line/60 pt-4">
                    <dt className="font-mono text-[11px] uppercase tracking-wider text-trust">
                      {group.k}
                    </dt>
                    <dd className="mt-2 text-[13px] leading-relaxed text-ink-dim">
                      {group.v}
                    </dd>
                  </div>
                ))}
              </dl>
            </div>
          </Reveal>

          <Reveal delay={0.12}>
            <div className="mt-16 flex flex-col gap-6 border-t border-line/60 pt-8 sm:flex-row sm:items-center sm:justify-between">
              <div className="flex flex-wrap items-center gap-2.5">
                <Chip tone="warn">{meta.status}</Chip>
                <Chip tone="off">Not a replacement for emergency services</Chip>
              </div>
              <div className="flex items-center gap-6">
                <a
                  href={meta.repo}
                  target="_blank"
                  rel="noreferrer noopener"
                  className="text-[13px] text-ink-dim transition-colors hover:text-ink"
                >
                  GitHub
                </a>
                <span className="font-mono text-[13px] text-off">
                  Emergency: {meta.emergencyNumber}
                </span>
              </div>
            </div>
          </Reveal>
        </div>
      </footer>
    </PhaseZone>
  );
}
