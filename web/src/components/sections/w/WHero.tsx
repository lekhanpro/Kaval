"use client";

import { wHero, wMeta } from "@/lib/content-women";
import { Chip, Eyebrow } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";

export function WHero() {
  return (
    <PhaseZone phase="idle" id="top">
      <section className="relative mx-auto flex min-h-screen w-full max-w-6xl flex-col justify-center px-5 pb-24 pt-28 md:px-8">
        <div
          aria-hidden
          className="grid-veil pointer-events-none absolute inset-0 -z-10 opacity-40"
        />

        <Reveal>
          <Eyebrow>{wHero.eyebrow}</Eyebrow>
        </Reveal>

        <Reveal delay={0.06}>
          <h1 className="mt-6 max-w-4xl text-balance text-4xl font-semibold leading-[1.06] tracking-[-0.03em] sm:text-6xl lg:text-[4.25rem]">
            {wHero.headline}{" "}
            <span className="text-trust">{wHero.headlineAccent}</span>
          </h1>
        </Reveal>

        <Reveal delay={0.12}>
          <p className="mt-7 max-w-2xl text-[17px] leading-relaxed text-ink-dim md:text-lg">
            {wHero.sub}
          </p>
        </Reveal>

        <Reveal delay={0.18}>
          <div className="mt-9 flex flex-wrap items-center gap-3">
            <a
              href={wHero.primaryCta.href}
              className="rounded-full bg-trust px-5 py-3 text-sm font-semibold text-void transition-opacity hover:opacity-90"
            >
              {wHero.primaryCta.label}
            </a>
            <a
              href={wHero.secondaryCta.href}
              target="_blank"
              rel="noreferrer noopener"
              className="rounded-full border border-line px-5 py-3 text-sm text-ink-dim transition-colors hover:border-trust/60 hover:text-ink"
            >
              {wHero.secondaryCta.label}
            </a>
          </div>
        </Reveal>

        <Reveal delay={0.24}>
          <div className="mt-14 flex flex-wrap items-center gap-2.5">
            <Chip tone="warn">{wMeta.status}</Chip>
            <Chip tone="off">Not production-ready</Chip>
            <Chip tone="trust">Android · Kotlin · Compose</Chip>
          </div>
        </Reveal>

        <Reveal delay={0.3}>
          <p className="mt-10 max-w-xl border-l border-line/80 pl-4 text-sm leading-relaxed text-ink-dim">
            {wHero.note}
          </p>
        </Reveal>
      </section>
    </PhaseZone>
  );
}
