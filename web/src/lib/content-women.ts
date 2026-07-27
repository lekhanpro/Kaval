/**
 * Draft 2 — women's and girls' safety framing.
 *
 * NOTE ON POSITIONING: this contradicts a recorded product decision.
 * docs/PROJECT_STATUS.md:35 logs "Updated product positioning from 'women's
 * safety app' to 'personal safety companion app'", and
 * docs/KAVAL_CODEX_MASTER_PROMPT.md:5 states the positioning is
 * gender-neutral. This draft exists because it was explicitly requested.
 * Draft 1 (/) keeps the documented gender-neutral framing.
 *
 * The honesty rules still bind this file (README.md:268-270):
 *   - Do not show fake success states.
 *   - Do not market rule-based guidance as true AI.
 *   - Do not claim production readiness without physical safety validation.
 *
 * Every feature named below is a real entry in docs/FEATURE_ROADMAP.md or
 * README.md. No invented capabilities, and no invented statistics.
 */

export const wMeta = {
  status: "Functional prototype under validation",
  repo: "https://github.com/manasvi-0523/Kaval",
} as const;

export const wHero = {
  eyebrow: "Safety companion for women and girls · Android",
  headline: "Built for the walk home,",
  headlineAccent: "the cab ride, and the room you want to leave.",
  sub:
    "Kaval is a safety-first Android app for trusted guardian alerts, live location visibility, and truthful SOS state handling — designed around the situations women actually describe.",
  note:
    "It will never tell you help is active unless it can prove it. If SMS fails, it says SMS failed.",
  primaryCta: { label: "See the safety tools", href: "#tools" },
  secondaryCta: { label: "Read the source", href: wMeta.repo },
} as const;

/**
 * Scenarios drawn from the features the roadmap actually specifies:
 * Late Night Mode, Cab/Auto Verification, journey phases with "I've boarded"
 * and "I've reached", Quick Exit Script, Fake Call, Decoy Screen.
 */
export const wScenarios = {
  eyebrow: "The situations",
  headline: "Most unsafe moments are not emergencies yet.",
  lede:
    "They are the twenty minutes before one. Kaval is built for that window — when you do not want sirens, you want someone to know where you are.",
  items: [
    {
      title: "The late walk home",
      body:
        "Late Night Mode is a visible monitoring state you can turn on from Home, with user-configurable quiet hours. No hidden background tracking.",
      tool: "Late Night Mode",
    },
    {
      title: "Getting into a cab or auto",
      body:
        "Enter the vehicle number before you board, preview the message, and share it with a trusted contact. The number is out of your phone before the door closes.",
      tool: "Cab / Auto verification",
    },
    {
      title: "A journey someone should watch",
      body:
        "Start Safe Journey has Before, During, and After phases, with quick updates like \"I've boarded\" and \"I've reached\" so a guardian is not left guessing.",
      tool: "Start Safe Journey",
    },
    {
      title: "A conversation you need out of",
      body:
        "Fake Call simulates an incoming call with a ringtone, giving you a reason to step away without explaining yourself to anyone.",
      tool: "Fake Call",
    },
    {
      title: "Needing an excuse, fast",
      body:
        "Quick Exit Script prepares a pre-typed message so a trusted contact can call you out of a situation on cue.",
      tool: "Quick Exit Script",
    },
    {
      title: "Someone watching your screen",
      body:
        "The Decoy Screen looks minimal or locked while keeping Kaval's controls reachable. Nothing on screen announces what you are doing.",
      tool: "Decoy Screen",
    },
  ],
} as const;

export const wTools = {
  eyebrow: "The safety tools",
  headline: "Quiet by design, honest about what worked.",
  lede:
    "Every tool reports its own outcome. A prepared message that never sent is shown as never sent.",
  items: [
    {
      title: "Hold for SOS",
      body:
        "A two-second hold, then a cancellable countdown. One accidental tap must not terminate an active SOS, and one tap must not close the emergency.",
      status: "Partial real",
    },
    {
      title: "Trusted contacts",
      body:
        "Your own people, added and managed by you. SMS alerts are attempted when Demo Mode is off, with the best available location included.",
      status: "Partial real",
    },
    {
      title: "Live guardian tracking",
      body:
        "An expiring, token-scoped link a guardian can open in a browser. It keeps moving after the SMS is sent, unlike a coordinate snapshot.",
      status: "Partial real",
    },
    {
      title: "Fake Call",
      body:
        "A simulated incoming call with ringtone, to create a socially normal reason to leave.",
      status: "Implemented",
    },
    {
      title: "Quick Exit Script",
      body:
        "A pre-typed excuse message prepared for a trusted contact. Configurable delivery is still to come.",
      status: "Planned detail",
    },
    {
      title: "Decoy Screen",
      body:
        "A screen that reads as minimal or locked while Kaval stays usable underneath.",
      status: "Planned",
    },
    {
      title: "Audio evidence",
      body:
        "Optional, visible, and stored locally. Secret recording is intentionally not part of the plan and would need consent handling and legal review.",
      status: "Partial real",
    },
    {
      title: "I am safe",
      body:
        "Ends the session, stops tracking and recording, and expires the guardian link.",
      status: "Partial real",
    },
  ],
} as const;

export const wConsent = {
  eyebrow: "Consent and control",
  headline: "A safety app should not become the thing watching you.",
  lede:
    "Tools aimed at women are often the ones most easily turned into surveillance. Kaval's design rules refuse that outright.",
  rules: [
    "Do not implement hidden surveillance, secret recording, or continuous tracking outside an explicitly active safety session.",
    "Secret audio recording is intentionally not part of the current plan. Any future recording feature must require explicit action, informed consent, visible status, and legal review.",
    "No hidden background tracking. Monitoring states have a clear visible status.",
    "Tracking links are private, time-limited, and sent directly by you.",
    "Keep audio local unless upload behavior is explicitly designed later.",
    "Expire emergency tracking sessions after a safe or completed state.",
  ],
  close:
    "You choose who sees you, and for how long. Marking yourself safe ends it.",
} as const;

/**
 * From docs/HELPLINE_SOURCES.md, verified against the India.gov.in helpline
 * directory. Review date and caveats are published alongside the numbers
 * because the doc treats helpline data as safety-critical.
 */
export const wHelplines = {
  eyebrow: "Helplines",
  headline: "Numbers that are checked, dated, and dialled by you.",
  lede:
    "Kaval treats helpline data as safety-critical. Dial actions open the Android dialer rather than placing calls without your confirmation.",
  reviewed: "Last reviewed June 21, 2026",
  source: "India.gov.in helpline directory",
  numbers: [
    { n: "112", label: "Integrated Emergency Response Support System", tone: "emergency" },
    { n: "181", label: "Women Helpline", tone: "trust" },
    { n: "1091", label: "Obscene, harassing, or threatening calls", tone: "trust" },
    { n: "1098", label: "Child Helpline", tone: "trust" },
    { n: "100", label: "Police", tone: "emergency" },
    { n: "102", label: "National Ambulance Service", tone: "emergency" },
    { n: "1930", label: "Cyber Crime", tone: "trust" },
    { n: "14416", label: "Tele-MANAS mental-health support", tone: "safe" },
  ],
  caveats: [
    "108 is an emergency ambulance service, but availability varies by state.",
    "Some numbers were deliberately left out until a current official owner could be confirmed.",
  ],
} as const;

export const wNav = [
  { label: "Situations", href: "#scenarios" },
  { label: "State machine", href: "#state-machine" },
  { label: "Tools", href: "#tools" },
  { label: "Consent", href: "#consent" },
  { label: "Guardian", href: "#guardian" },
  { label: "Helplines", href: "#helplines" },
  { label: "Status", href: "#status" },
] as const;
