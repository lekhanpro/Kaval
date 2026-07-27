<div align="center">

<img src=".github/assets/kaval-mark.svg" width="128" height="128" alt="Kaval">

<h1>Kaval</h1>

<p><strong>A safety-first Android emergency response app built for trusted guardian alerts, live location visibility, and truthful SOS state handling.</strong></p>

<p>
  <a href="https://github.com/manasvi-0523/Kaval/actions/workflows/ci.yml"><img alt="Build" src="https://img.shields.io/github/actions/workflow/status/manasvi-0523/Kaval/ci.yml?branch=main&style=flat-square&label=build"></a>
  <a href="https://kotlinlang.org"><img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.0.20-7F52FF?style=flat-square&logo=kotlin&logoColor=white"></a>
  <a href="https://developer.android.com/jetpack/compose"><img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=android&logoColor=white"></a>
  <a href="https://developer.android.com"><img alt="Android" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white"></a>
  <a href="LICENSE"><img alt="License" src="https://img.shields.io/github/license/manasvi-0523/Kaval?style=flat-square"></a>
  <a href="#current-feature-status"><img alt="Status" src="https://img.shields.io/badge/status-prototype%20under%20validation-orange?style=flat-square"></a>
</p>

</div>

---

Kaval is built around one principle:

> Never tell the user or guardian that help is active unless the app can prove it.

The project is currently a **functional prototype under validation**. It contains real implementation pieces for SOS, trusted contacts, SMS alert attempts, location tracking, foreground emergency service behavior, Supabase-backed live tracking, guardian web tracking, local incident storage, and rule-based emergency guidance.

It is **not production-ready** until the physical-device safety test matrix passes.

---

## Preview

Screenshots and demo media will be added after the UI and emergency flow validation pass.

Planned preview assets:

| Home | Emergency Mode | Guardian Tracking |
|---|---|---|
| Coming soon | Coming soon | Coming soon |

---

## Problem

During unsafe situations, users may not have time to call someone, explain where they are, or describe what is happening.

Many safety apps look complete in normal conditions but fail silently when real Android conditions interfere:

- SMS permission may be denied.
- GPS may be stale or unavailable.
- Network may be weak.
- Background services may stop.
- Guardian links may fail.
- Users may believe help is active when it is not.

Kaval focuses on **truthful emergency behavior**, **guardian visibility**, and **failure-aware safety design**.

---

## What Kaval Does

Kaval is designed to support the emergency path from user trigger to guardian awareness.

Current intended capabilities:

- Trigger an SOS flow from the Android app.
- Open emergency mode immediately after SOS countdown.
- Save emergency incident details locally.
- Attempt SMS alerts to trusted contacts when Demo Mode is OFF.
- Include the best available location in the emergency alert.
- Start live location sharing when backend configuration succeeds.
- Provide a guardian web tracking link when a real tracking session exists.
- Show live, stale, unavailable, safe, or expired tracking states.
- Provide rule-based situation guidance after the emergency flow starts.
- Support optional, visible, local audio evidence recording.
- Let the user mark themselves safe and stop emergency tracking.

Kaval does not treat UI success as safety success. Every safety-critical action must be logged, verified, or clearly marked as unavailable.

---

## Safety-First Design Principles

Kaval must never show fake emergency success.

Design rules:

- If SMS fails, the app must say SMS failed.
- If SMS is attempted but delivery is unknown, the app must say delivery is unknown.
- If GPS is unavailable, the app must say location is unavailable.
- If live tracking cannot start, the app must not show fake live tracking.
- If a guardian link cannot be created, the app must not include a fake link.
- If audio evidence is disabled or permission is missing, the app must skip it honestly.
- If the user marks themselves safe, tracking and recording must stop.
- If a feature needs physical validation, it must be marked as under validation.

The goal is not to look complete.
The goal is to be reliable, truthful, and testable during real emergency conditions.

---

## System Architecture

```mermaid
flowchart LR
    User[User on Android phone] --> App[Kaval Android App]

    App --> SOS[SOS emergency flow]
    App --> Contacts[Trusted contacts]
    App --> LocalDB[(Room local database)]
    App --> Settings[DataStore preferences]

    SOS --> SMS[SMS alert attempt]
    SOS --> Location[Location tracker]
    SOS --> Service[Foreground emergency service]
    SOS --> Guidance[Rule-based situation guidance]

    Location --> MapsLink[Google Maps location link]
    Service --> Supabase[(Supabase live tracking)]
    Supabase --> GuardianWeb[Guardian web tracking page]

    SMS --> Guardian[Trusted guardian]
    GuardianWeb --> Guardian

    Service --> Audio[Optional local audio evidence]
    Guardian --> Action[Call user / verify / emergency action]
```

---

## Emergency State Model

```mermaid
stateDiagram-v2
    [*] --> Idle

    Idle --> Countdown: User holds SOS
    Countdown --> Idle: User cancels
    Countdown --> EmergencyActive: Countdown completes

    EmergencyActive --> SMSAttempted: Alert flow starts
    EmergencyActive --> TrackingAttempted: Live session attempt
    EmergencyActive --> GuidanceAvailable: Situation questions available

    SMSAttempted --> SMSLogged: Sent / failed / unknown
    TrackingAttempted --> TrackingLive: Session created
    TrackingAttempted --> TrackingUnavailable: Backend / permission / network failure
    GuidanceAvailable --> GuidanceLogged: Rule-based classification saved

    TrackingLive --> Stale: Updates stop
    Stale --> TrackingLive: Updates resume

    EmergencyActive --> SafeResolved: User taps I am safe
    TrackingLive --> SafeResolved: Session completed
    TrackingUnavailable --> SafeResolved: Local emergency resolved

    SafeResolved --> [*]
```

---

## Tech Stack

### Android App

- Kotlin
- Jetpack Compose
- Material 3
- Navigation Compose
- Room
- DataStore Preferences
- WorkManager
- Google Play Services Location
- MapLibre Android SDK
- Android `SmsManager`
- ForegroundService
- MediaRecorder

### Backend and Guardian Tracking

- Supabase
- PostgreSQL migrations
- RPC-based token-scoped guardian access
- Supabase REST/RPC client logic

### Guardian Web

- HTML
- JavaScript
- MapLibre
- Supabase RPC polling
- Vercel-compatible deployment structure

---

## Current Feature Status

| Feature | Status | Notes |
|---|---:|---|
| Native Android app | Functional prototype | Kotlin and Jetpack Compose app structure |
| SOS flow | Partial real | Requires physical-device validation |
| Trusted contacts | Partial real | Needs contact-state and guardian-tier validation |
| SMS alert attempt | Partial real | Depends on permission, SIM, and valid contacts |
| Location acquisition | Partial real | Needs stale/current location validation |
| Live tracking | Partial real | Requires Supabase configuration and second-phone test |
| Guardian web | Partial real | Needs decision-dashboard polish |
| Audio evidence | Partial real | Must remain optional, visible, and local |
| Situation guidance | Rule-based | Not true AI yet |
| Journey mode | Partial/mock unless fully wired | Must not show fake ETA as real |
| UI polish | In progress | Must not break emergency reliability |
| Production readiness | Not ready | Requires physical safety test matrix |

---

## Setup

### Required Tools

- Android Studio
- JDK compatible with the Android Gradle Plugin
- Android SDK
- Physical Android phone for safety testing
- Real SIM card for SMS validation
- Supabase project for live tracking
- Guardian web deployment target

### Clone and Build

```bash
git clone https://github.com/manasvi-0523/Kaval.git
cd Kaval
./gradlew assembleDebug --no-daemon
```

On Windows:

```powershell
.\gradlew.bat assembleDebug --no-daemon
```

A successful build only proves that the project compiles.
It does not prove that SOS, SMS, GPS, live tracking, or guardian alerts work in real conditions.

### Environment Configuration

Depending on the current implementation, the project may require:

```text
SUPABASE_URL
SUPABASE_ANON_KEY
GUARDIAN_WEB_BASE_URL
MAPTILER_KEY
```

<details>
<summary>Where these values go</summary>

These belong in the repository's uncommitted `local.properties`, never in version control.
See [docs/LIVE_TRACKING_SETUP.md](docs/LIVE_TRACKING_SETUP.md) for the full Supabase and
guardian-web deployment procedure.

Never place the Supabase `service_role` key in the Android app, `local.properties`, the
guardian website, or GitHub. It belongs only in server-side secrets.

</details>

---

## Safety Validation

A safety feature is not considered complete until it passes a physical-device test.

### Minimum Test Setup

```text
Device: Physical Android phone
SIM: Real SIM
Demo Mode: OFF
Trusted contacts: At least 2 real numbers
Network: Wi-Fi and mobile data
Guardian device: Separate phone or browser
```

---

## Documentation

| Document | Contents |
|---|---|
| [docs/PROJECT_STATUS.md](docs/PROJECT_STATUS.md) | What is implemented, simulated, and pending |
| [docs/PHASE_GATE_STATUS.md](docs/PHASE_GATE_STATUS.md) | Which phases have actually passed their gates |
| [docs/state-machine.md](docs/state-machine.md) | Full GUARD emergency state machine |
| [docs/LIVE_TRACKING_SETUP.md](docs/LIVE_TRACKING_SETUP.md) | Supabase and guardian web deployment |
| [docs/UI_DESIGN_SYSTEM.md](docs/UI_DESIGN_SYSTEM.md) | Visual language and colour logic |
| [docs/HELPLINE_SOURCES.md](docs/HELPLINE_SOURCES.md) | Helpline numbers and their verification record |
| [AGENTS.md](AGENTS.md) | Engineering rules for contributors and agents |

---

## Privacy and Ethics

Kaval handles sensitive emergency data.

Design expectations:

- Store only what is necessary.
- Do not expose private user data unnecessarily.
- Use token-scoped guardian access.
- Expire emergency tracking sessions after safe/completed state.
- Keep audio recording visible and user-controlled.
- Keep audio local unless upload behavior is explicitly designed later.
- Do not show fake success states.
- Do not market rule-based guidance as true AI.
- Do not claim production readiness without physical safety validation.

---

## Security

Please do not publicly disclose security issues through GitHub issues.

If you find a vulnerability, report it privately through the project maintainer contact channel.
See [SECURITY.md](.github/SECURITY.md) for the reporting process.

Security-sensitive areas include:

- Guardian tracking tokens
- Supabase access rules
- Location sharing
- Incident logs
- Audio evidence files
- SMS alert behavior
- API key handling

---

## Contributing

Kaval is safety-critical software. Read [AGENTS.md](AGENTS.md) and
[.github/CONTRIBUTING.md](.github/CONTRIBUTING.md) before opening a pull request —
they define rules that a normal app would not need, such as never presenting an
unverified state as success.

- [Report a bug](https://github.com/manasvi-0523/Kaval/issues/new?template=bug_report.yml)
- [Report a safety-behaviour failure](https://github.com/manasvi-0523/Kaval/issues/new?template=safety_report.yml)
- [Request a feature](https://github.com/manasvi-0523/Kaval/issues/new?template=feature_request.yml)

---

## License

[MIT](LICENSE) © 2026 Kaval

Kaval is not a replacement for official emergency services. In an emergency, call your
local emergency number directly.
