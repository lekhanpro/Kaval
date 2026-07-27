import type { Metadata } from "next";
import { Nav } from "@/components/Nav";
import { SceneStage } from "@/components/SceneStage";
import { SmoothScroll } from "@/components/SmoothScroll";
import { SessionPhaseProvider } from "@/lib/session-phase";
import { wNav } from "@/lib/content-women";
import { WHero } from "@/components/sections/w/WHero";
import { WScenarios } from "@/components/sections/w/WScenarios";
import { WTools } from "@/components/sections/w/WTools";
import { WConsent } from "@/components/sections/w/WConsent";
import { WHelplines } from "@/components/sections/w/WHelplines";
import { StateMachine } from "@/components/sections/StateMachine";
import { Guardian } from "@/components/sections/Guardian";
import { Status } from "@/components/sections/Status";
import { Footer } from "@/components/sections/Footer";

export const metadata: Metadata = {
  title: "Kaval — a safety companion for women and girls",
  description:
    "Kaval is a safety-first Android app for trusted guardian alerts, live location visibility, and truthful SOS state handling. Functional prototype under validation.",
};

export default function WomenPage() {
  return (
    <SessionPhaseProvider>
      <SmoothScroll />
      <SceneStage />
      <Nav items={wNav} />

      <a
        href="#scenarios"
        className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-50 focus:rounded focus:bg-trust focus:px-4 focus:py-2 focus:text-void"
      >
        Skip to content
      </a>

      <main className="relative z-10">
        <WHero />
        <WScenarios />
        <StateMachine />
        <WTools />
        <WConsent />
        <Guardian />
        <WHelplines />
        <Status />
      </main>

      <Footer />
    </SessionPhaseProvider>
  );
}
