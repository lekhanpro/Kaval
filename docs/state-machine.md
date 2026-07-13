# Kaval Emergency State Machine

This document records the current Stage 1 GUARD interaction semantics.

## Interaction Timing

- `SosTriggered(timestamp)` records `createdAtMillis`, `updatedAtMillis`, and `interactionPromptPresentedAtMillis` from the supplied timestamp.
- The reducer is deterministic: timeout decisions use only timestamps carried by `EmergencyInput`.
- `GuardStateMachine.INITIAL_INTERACTION_TIMEOUT_MS` is `15_000`.
- `GuardStateMachine.UNRESPONSIVE_CONFIRMATION_MS` is `45_000`.

## Passive State Semantics

`InteractionMode.SILENT_PASSIVE` can come from different causes. The cause is stored in `EmergencySessionState.passiveModeReason`.

- `USER_SELECTED_SILENCE`: the user explicitly selected silent passive mode.
- `USER_CANNOT_RESPOND`: the user explicitly tapped that they cannot respond safely.
- `INACTIVITY_TIMEOUT`: the first interaction prompt timed out while the user was still `UNKNOWN`.

These causes are intentionally distinct. Explicit silence is not treated as evidence of unresponsiveness.

## Timeout Rules

- Before `interactionPromptPresentedAtMillis + INITIAL_INTERACTION_TIMEOUT_MS`, `NoResponseTimeout` does not change the interaction mode.
- At or after that deadline, `UNKNOWN` becomes `SILENT_PASSIVE` with `INACTIVITY_TIMEOUT`.
- `DISCREET` remains `DISCREET` after interaction inactivity alone.
- User-selected `SILENT_PASSIVE` remains `SILENT_PASSIVE` after interaction inactivity alone.
- Inactivity-derived passive mode can become `UNRESPONSIVE` only after `UNRESPONSIVE_CONFIRMATION_MS` has elapsed from `passiveModeStartedAtMillis`.

## Safety Invariants

- Interaction timeout must not close the incident.
- Interaction timeout must not infer unconsciousness.
- Interaction timeout must not reduce emergency risk.
- Escalation to `UNRESPONSIVE` is a signal-state transition, not a medical diagnosis.
