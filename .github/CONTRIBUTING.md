# Contributing to Kaval

Thanks for wanting to help. Kaval is a personal safety app, so it carries rules
that an ordinary Android project would not need. Please read this and
[AGENTS.md](../AGENTS.md) before you write code.

## The one rule that matters most

> Never tell the user or guardian that help is active unless the app can prove it.

Concretely, a change is not acceptable if it:

- Shows a success state for something that was not verified.
- Presents `SENT` as `DELIVERED`, or `DELIVERED` as `ACKNOWLEDGED`.
- Treats silence, a timeout, or a guardian acknowledgement as proof the user is safe.
- Shows a stale or low-accuracy location as exact or current.
- Closes an emergency session on a single tap, a failed network request, or a timeout.
- Claims that police, an ambulance, or any emergency service has been contacted.
- Describes rule-based guidance as AI.

If you are unsure whether something counts as a fake success state, open an issue
and ask before building it.

## Development setup

You need Android Studio, the Android SDK, and a JDK compatible with the Android
Gradle Plugin. The project targets:

| Setting | Value |
|---|---|
| Kotlin | 2.0.20 |
| Android Gradle Plugin | 8.5.2 |
| Gradle | 8.7 |
| `compileSdk` / `targetSdk` | 35 |
| `minSdk` | 26 (Android 8.0) |
| JVM target | 17 |

```bash
git clone https://github.com/manasvi-0523/Kaval.git
cd Kaval
./gradlew assembleDebug --no-daemon
```

On Windows use `.\gradlew.bat`.

Live tracking additionally needs a Supabase project and some keys in an
uncommitted `local.properties`. Follow
[docs/LIVE_TRACKING_SETUP.md](../docs/LIVE_TRACKING_SETUP.md).

Never commit `local.properties`, a keystore, or any Supabase `service_role` key.

## Running checks

```bash
./gradlew assembleDebug --no-daemon   # compiles
./gradlew test --no-daemon            # unit tests
./gradlew lint --no-daemon            # Android lint
```

A green build proves the project compiles. It does not prove that SOS, SMS, GPS,
live tracking, or guardian alerts work. For anything touching those paths, see
the physical-device requirement below.

## Physical-device testing

A safety feature is not complete until it passes a test on real hardware:

```text
Device: Physical Android phone
SIM: Real SIM
Demo Mode: OFF
Trusted contacts: At least 2 real numbers
Network: Wi-Fi and mobile data
Guardian device: Separate phone or browser
```

If your change touches SOS, SMS, location, the foreground service, audio
recording, or guardian tracking, say in the pull request what you tested on real
hardware and what you could not test. "Not tested on a device" is an acceptable
and useful answer — silently implying it was tested is not.

## Branches and commits

- Branch from `main`. Do not commit to `main` directly.
- Name branches by intent: `feat/guardian-ack-state`, `fix/sms-failure-label`,
  `docs/phase-gate-update`.
- Write commit messages in the imperative mood, with a short subject line and a
  body explaining *why* if it is not obvious.
- Keep a pull request to one concern. A UI refactor and a state-machine change
  belong in separate PRs.

## Code style

- Match the surrounding code. Do not reformat files you are not otherwise changing.
- Kotlin official style, four-space indents.
- Screens render state; they do not decide safety outcomes. Keep emergency
  decisions in the state engine and repositories, not in composables.
- Emergency guidance comes from the deterministic, version-controlled playbook
  library. Do not generate it at runtime.
- Add comments where a reader would otherwise misread the safety intent.

## Documentation

If your change alters real behaviour, update the docs that record it:

- [docs/PROJECT_STATUS.md](../docs/PROJECT_STATUS.md) — implemented vs simulated vs pending
- [docs/PHASE_GATE_STATUS.md](../docs/PHASE_GATE_STATUS.md) — what has actually passed a gate
- [docs/state-machine.md](../docs/state-machine.md) — the GUARD state machine

Do not mark a phase gate as passed unless the required device checks passed.

## Reporting issues

- [Bug report](https://github.com/manasvi-0523/Kaval/issues/new?template=bug_report.yml)
- [Safety behaviour report](https://github.com/manasvi-0523/Kaval/issues/new?template=safety_report.yml) —
  for a case where the app claimed something it could not prove
- [Feature request](https://github.com/manasvi-0523/Kaval/issues/new?template=feature_request.yml)
- Security vulnerabilities: privately, via [SECURITY.md](SECURITY.md)

## Code of Conduct

This project follows the [Code of Conduct](CODE_OF_CONDUCT.md). By taking part,
you agree to uphold it.
