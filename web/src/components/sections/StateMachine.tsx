"use client";

import { stateMachine } from "@/lib/content";
import { Band, Chip, Eyebrow, Heading, Panel } from "@/components/ui";
import { PhaseZone } from "@/components/PhaseZone";
import { Reveal } from "@/components/Reveal";

/**
 * The centrepiece. Each step is its own PhaseZone, so scrolling through the
 * documented state model drives the 3D core through the same states.
 * Failure branches are rendered at the same visual weight as success.
 */
export function StateMachine() {
  return (
    <Band id="state-machine">
      <Reveal>
        <Eyebrow>{stateMachine.eyebrow}</Eyebrow>
      </Reveal>

      <Reveal delay={0.06}>
        <Heading className="mt-5 max-w-3xl">{stateMachine.headline}</Heading>
      </Reveal>

      <Reveal delay={0.12}>
        <p className="mt-6 max-w-2xl text-[17px] leading-relaxed text-ink-dim">
          {stateMachine.lede}
        </p>
      </Reveal>

      <ol className="mt-16 space-y-4">
        {stateMachine.steps.map((step, i) => (
          <PhaseZone key={step.id} phase={step.phase}>
            <li>
              <Reveal>
                <Panel className="grid gap-5 p-6 md:grid-cols-[auto_1fr] md:gap-8 md:p-8">
                  <div className="flex items-start gap-4 md:w-52">
                    <span
                      className="mt-1 font-mono text-xs text-off"
                      aria-hidden
                    >
                      {String(i + 1).padStart(2, "0")}
                    </span>
                    <div>
                      <Chip tone={step.tone}>{step.trigger}</Chip>
                    </div>
                  </div>

                  <div>
                    <h3 className="font-mono text-[15px] leading-snug text-ink md:text-base">
                      {step.state}
                    </h3>
                    <p className="mt-3 max-w-2xl text-[15px] leading-relaxed text-ink-dim">
                      {step.detail}
                    </p>
                  </div>
                </Panel>
              </Reveal>
            </li>
          </PhaseZone>
        ))}
      </ol>

      <Reveal>
        <p className="mt-10 font-mono text-[13px] leading-relaxed text-off">
          {stateMachine.footnote}
        </p>
      </Reveal>
    </Band>
  );
}
