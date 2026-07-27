/**
 * All site copy lives here, and every claim is traceable to a repo doc.
 *
 * Kaval's own rules constrain this file (README.md:268-270):
 *   - Do not show fake success states.
 *   - Do not market rule-based guidance as true AI.
 *   - Do not claim production readiness without physical safety validation.
 *
 * So: no "AI", no "guaranteed", no "help is on the way", no "production ready".
 * Hedged verbs only — attempts, designed to, under validation.
 */

export const meta = {
  name: "Kaval",
  tagline:
    "A safety-first Android emergency response app built for trusted guardian alerts, live location visibility, and truthful SOS state handling.",
  principle:
    "Never tell the user or guardian that help is active unless the app can prove it.",
  status: "Functional prototype under validation",
  repo: "https://github.com/manasvi-0523/Kaval",
  emergencyNumber: "112",
} as const;

export const hero = {
  eyebrow: "Personal safety companion · Android",
  headline: "Never tell the user help is active",
  headlineAccent: "unless the app can prove it.",
  sub: meta.tagline,
  note:
    "Kaval does not treat UI success as safety success. Every safety-critical action must be logged, verified, or clearly marked as unavailable.",
  primaryCta: { label: "See how it behaves", href: "#state-machine" },
  secondaryCta: { label: "Read the source", href: meta.repo },
} as const;

/** README.md:35-46 — why most safety apps fail. */
export const failure = {
  eyebrow: "The problem",
  headline:
    "Many safety apps look complete in normal conditions but fail silently when real Android conditions interfere.",
  lede:
    "During unsafe situations, users may not have time to call someone, explain where they are, or describe what is happening.",
  modes: [
    { label: "SMS permission may be denied.", tone: "emergency" },
    { label: "GPS may be stale or unavailable.", tone: "warn" },
    { label: "Network may be weak.", tone: "warn" },
    { label: "Background services may stop.", tone: "emergency" },
    { label: "Guardian links may fail.", tone: "emergency" },
    { label: "Users may believe help is active when it is not.", tone: "emergency" },
  ],
  close:
    "Kaval focuses on truthful emergency behavior, guardian visibility, and failure-aware safety design.",
} as const;

/**
 * The emergency state model from README.md:122-147.
 * `phase` maps to the 3D scene's visual state — motion here explains
 * safety state rather than decorating it (docs/UI_DESIGN_SYSTEM.md).
 */
export type Phase =
  | "idle"
  | "countdown"
  | "active"
  | "branching"
  | "degraded"
  | "resolved";

export type StateStep = {
  id: string;
  phase: Phase;
  state: string;
  trigger: string;
  detail: string;
  tone: "trust" | "warn" | "emergency" | "safe";
};

export const stateMachine: {
  eyebrow: string;
  headline: string;
  lede: string;
  steps: StateStep[];
  footnote: string;
} = {
  eyebrow: "The state machine",
  headline: "Every branch has an honest exit.",
  lede:
    "Failure states are not error toasts bolted on at the end. TrackingUnavailable and SMS failed are first-class states in the model, rendered as plainly as success.",
  steps: [
    {
      id: "idle",
      phase: "idle",
      state: "Idle",
      trigger: "Waiting",
      detail:
        "No session. Nothing is tracked, nothing is recorded, nothing is shared.",
      tone: "trust",
    },
    {
      id: "countdown",
      phase: "countdown",
      state: "Countdown",
      trigger: "User holds SOS",
      detail:
        "A cancellable countdown. One accidental tap must not terminate an active SOS, and one tap must not close the emergency.",
      tone: "warn",
    },
    {
      id: "active",
      phase: "active",
      state: "EmergencyActive",
      trigger: "Countdown completes",
      detail:
        "Automatic protection starts before any situational question is asked. GUARD questions must never delay guardian alert attempts or location acquisition.",
      tone: "emergency",
    },
    {
      id: "branching",
      phase: "branching",
      state: "SMSAttempted · TrackingAttempted · GuidanceAvailable",
      trigger: "Three branches run in parallel",
      detail:
        "Alert attempts, the live session attempt, and rule-based guidance proceed at the same time. Each reports its own outcome independently.",
      tone: "warn",
    },
    {
      id: "degraded",
      phase: "degraded",
      state: "SMSLogged · TrackingUnavailable · Stale",
      trigger: "Sent, failed, or unknown",
      detail:
        "SENT does not mean DELIVERED. DELIVERED does not mean ACKNOWLEDGED. ACKNOWLEDGED does not mean the user is safe.",
      tone: "emergency",
    },
    {
      id: "resolved",
      phase: "resolved",
      state: "SafeResolved",
      trigger: "User taps I am safe",
      detail:
        "Closure requires positive evidence. Guardian acknowledgement, SMS delivery, dialer opening, silence, or location loss cannot close the session.",
      tone: "safe",
    },
  ],
  footnote:
    "Escalation to UNRESPONSIVE is a signal-state transition, not a medical diagnosis.",
} as const;

/** README.md:56-66 — verbatim capability list, kept hedged. */
export const capabilities = {
  eyebrow: "What Kaval does",
  headline: "Intended capabilities, stated at their real strength.",
  items: [
    {
      title: "SOS flow",
      body:
        "Trigger an SOS flow from the Android app, and open emergency mode immediately after the countdown.",
      status: "Partial real",
    },
    {
      title: "Trusted contacts",
      body:
        "Attempt SMS alerts to trusted contacts when Demo Mode is OFF, including the best available location in the alert.",
      status: "Partial real",
    },
    {
      title: "Live guardian tracking",
      body:
        "Start live location sharing when backend configuration succeeds, and provide a guardian web link when a real tracking session exists.",
      status: "Partial real",
    },
    {
      title: "Honest tracking states",
      body:
        "Show live, stale, unavailable, safe, or expired tracking states rather than a single optimistic indicator.",
      status: "Partial real",
    },
    {
      title: "Situation guidance",
      body:
        "Rule-based guidance from a deterministic, version-controlled playbook library. Not true AI yet, and not described as such.",
      status: "Rule-based",
    },
    {
      title: "Audio evidence",
      body:
        "Optional, visible, local recording only. Secret audio recording is intentionally not part of the current plan.",
      status: "Partial real",
    },
    {
      title: "Incident log",
      body:
        "Save emergency incident details locally, so what happened can be reviewed rather than inferred.",
      status: "Partial real",
    },
    {
      title: "Mark safe",
      body:
        "Let the user mark themselves safe and stop emergency tracking and recording.",
      status: "Partial real",
    },
  ],
} as const;

/** README.md:74-85 — the honesty contract, near-verbatim. */
export const honesty = {
  eyebrow: "The honesty contract",
  headline: "Kaval must never show fake emergency success.",
  rules: [
    "If SMS fails, the app must say SMS failed.",
    "If SMS is attempted but delivery is unknown, the app must say delivery is unknown.",
    "If GPS is unavailable, the app must say location is unavailable.",
    "If live tracking cannot start, the app must not show fake live tracking.",
    "If a guardian link cannot be created, the app must not include a fake link.",
    "If audio evidence is disabled or permission is missing, the app must skip it honestly.",
    "If the user marks themselves safe, tracking and recording must stop.",
    "If a feature needs physical validation, it must be marked as under validation.",
  ],
  neverClaims: [
    "Police have been notified",
    "An ambulance is coming",
    "Help is on the way",
  ],
  neverClaimsNote:
    "The app must not claim any of these unless a verified integration or explicit confirmation proves it.",
  invariants: [
    "Silence must never be interpreted as safety.",
    "Guardian acknowledgement must not automatically mean the user is safe.",
    "A stale or low-accuracy location must not be represented as exact or current.",
    "A failed network request must not close or reset the emergency session.",
    "Reaching a public location must not automatically close an incident.",
    "Never interpret Not sure as No.",
  ],
} as const;

export const guardian = {
  eyebrow: "Guardian web",
  headline: "A link that keeps moving after the SMS is sent.",
  lede:
    "A Google Maps coordinate link is only a snapshot and cannot move after the SMS is sent. Kaval issues an expiring, token-scoped session instead.",
  flow: [
    "Kaval anonymously authenticates the installation with Supabase.",
    "SOS creates an expiring session row with a random token.",
    "The SMS contains a private tracking link.",
    "The foreground service updates the session location every 10-15 seconds.",
    "The guardian page requests only the row matching that token.",
    "Marking safe completes the session, after which the link stops returning location data.",
  ],
  security: [
    {
      k: "Token-scoped access",
      v: "48 hex characters from 24 random bytes. The table stays private; access goes through two token-scoped functions.",
    },
    {
      k: "Expiring by default",
      v: "Sessions expire, and only active or emergency sessions resolve. Completed means the link stops answering.",
    },
    {
      k: "No indexing, no referrer",
      v: "The tracking page is noindex, nofollow and sends no referrer, so the token does not leak onward.",
    },
    {
      k: "Least privilege",
      v: "Anonymous access is revoked from the underlying tables outright. The service role key never leaves server-side secrets.",
    },
  ],
  quote: "This page shows an expiring safety session. Do not forward this link.",
} as const;

export const status = {
  eyebrow: "Status",
  headline: "A phase is not complete unless the device tests pass.",
  lede:
    "A successful build only proves that the project compiles. It does not prove that SOS, SMS, GPS, live tracking, or guardian alerts work in real conditions.",
  phases: [
    { name: "Phase 0 — Buildable polished scaffold", state: "Complete" },
    { name: "Phase 1 — Accurate live location core", state: "Accepted" },
    { name: "Phase 2 — Guardian contacts and live sharing", state: "In validation" },
    { name: "Phase 3-12 — Service upload through final hardening", state: "Not started" },
  ],
  known: [
    "SOS SMS is still failing on the real test phone, reported as FAILED rather than hidden.",
    "Audio recording exists, but rotation makes the recording experience unreliable.",
    "MapLibre tile check is pending because the MapTiler key is absent locally.",
  ],
  matrix: [
    ["Device", "Physical Android phone"],
    ["SIM", "Real SIM"],
    ["Demo Mode", "OFF"],
    ["Trusted contacts", "At least 2 real numbers"],
    ["Network", "Wi-Fi and mobile data"],
    ["Guardian device", "Separate phone or browser"],
  ],
  disclaimer:
    "Kaval does not send guaranteed emergency messages and does not replace official emergency services. It is not production-ready until the physical-device safety test matrix passes.",
} as const;

export const stack = {
  eyebrow: "Built with",
  groups: [
    {
      k: "Android",
      v: "Kotlin · Jetpack Compose · Material 3 · Room · DataStore · WorkManager · Play Services Location · MapLibre · SmsManager · ForegroundService",
    },
    {
      k: "Backend",
      v: "Supabase · PostgreSQL migrations · token-scoped RPC · Edge Functions",
    },
    {
      k: "Guardian web",
      v: "Static HTML · MapLibre GL · RPC polling · Vercel",
    },
  ],
} as const;

export const nav = [
  { label: "Problem", href: "#problem" },
  { label: "State machine", href: "#state-machine" },
  { label: "Capabilities", href: "#capabilities" },
  { label: "Honesty", href: "#honesty" },
  { label: "Guardian", href: "#guardian" },
  { label: "Status", href: "#status" },
] as const;
