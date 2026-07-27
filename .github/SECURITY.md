# Security Policy

Kaval is safety-critical software that handles emergency data: location, trusted
contact details, incident logs, audio evidence, and guardian tracking tokens. A
security bug here can put a person in physical danger, not just leak data.

## Project status

Kaval is a **functional prototype under validation**. It has not completed a
production security review, and it is not production-ready until the
physical-device safety test matrix passes. Do not deploy it as a real emergency
service for real users in its current state.

## Reporting a vulnerability

**Please do not open a public GitHub issue for a security problem.**

Report privately through one of these:

1. GitHub's private vulnerability reporting — open the
   [Security tab](https://github.com/manasvi-0523/Kaval/security) and choose
   **Report a vulnerability**. This is preferred.
2. If that is unavailable, contact the repository maintainer directly through
   their GitHub profile.

Please include:

- What the issue is and where it is (file and line, if you have it).
- How to reproduce it.
- What an attacker could obtain or do.
- Whether it is already publicly known.

You should expect an acknowledgement within 7 days. Because this is a
student-scale project rather than a funded product, please treat that as a
best-effort target rather than a guarantee.

Please give the maintainer a reasonable window to fix the issue before
disclosing it publicly.

## Security-sensitive areas

Findings in these areas are especially valuable:

| Area | Why it matters |
|---|---|
| Guardian tracking tokens | A leaked token exposes a person's live location |
| Supabase access rules | RLS or RPC gaps could expose all active sessions |
| Location sharing | Sessions must expire and must stop on "I am safe" |
| Incident logs | Contain emergency history and contact details |
| Audio evidence files | Must stay local and user-controlled |
| SMS alert behavior | Must not leak contacts or send silently |
| API key handling | Keys must not ship in the APK or the guardian site |

## Out of scope

- Missing hardening that the docs already record as pending. See
  [docs/PHASE_GATE_STATUS.md](../docs/PHASE_GATE_STATUS.md).
- The absence of a production permission-education flow, release signing, or a
  privacy policy. These are known and tracked.
- Reports that a feature is unvalidated. That is documented, not a vulnerability.

## A note on honest failure states

Kaval's core rule is that it must never claim help is active unless it can prove
it. If you find a case where the app reports success for an action that did not
actually succeed — an SMS shown as sent when it failed, a tracking session shown
as live when it is not — that is a **safety defect**, and we want to hear about
it. Report it as a
[safety behaviour report](https://github.com/manasvi-0523/Kaval/issues/new?template=safety_report.yml)
rather than through this security process, unless it also has a security impact.
