import { Nav } from "@/components/Nav";
import { SceneStage } from "@/components/SceneStage";
import { SmoothScroll } from "@/components/SmoothScroll";
import { SessionPhaseProvider } from "@/lib/session-phase";
import { Hero } from "@/components/sections/Hero";
import { Problem } from "@/components/sections/Problem";
import { StateMachine } from "@/components/sections/StateMachine";
import { Capabilities } from "@/components/sections/Capabilities";
import { Honesty } from "@/components/sections/Honesty";
import { Guardian } from "@/components/sections/Guardian";
import { Status } from "@/components/sections/Status";
import { Footer } from "@/components/sections/Footer";

export default function Page() {
  return (
    <SessionPhaseProvider>
      <SmoothScroll />
      <SceneStage />
      <Nav />

      <a
        href="#problem"
        className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-50 focus:rounded focus:bg-trust focus:px-4 focus:py-2 focus:text-void"
      >
        Skip to content
      </a>

      <main className="relative z-10">
        <Hero />
        <Problem />
        <StateMachine />
        <Capabilities />
        <Honesty />
        <Guardian />
        <Status />
      </main>

      <Footer />
    </SessionPhaseProvider>
  );
}
