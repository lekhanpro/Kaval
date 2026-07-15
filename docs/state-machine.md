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

## Location Evidence

Emergency location evidence is represented by `EmergencyLocation`. Missing location evidence must be represented as unavailable evidence, not as fake coordinates and not as `0.0,0.0`.

Location observations include:

- latitude and longitude, when available;
- accuracy in meters, when supplied by the provider;
- capture timestamp;
- typed `LocationEvidenceSource`;
- whether the fix is last-known or current;
- derived `EvidenceCondition`;
- coarse `EmergencyLocationStatus` for existing GUARD state display.

Legal latitude and longitude ranges are validated by `EmergencyLocation.observed(...)`.

## Evidence Policy

`EvidencePolicy.Default` centralises the provisional Stage 2 thresholds:

- location freshness threshold: `120_000ms`;
- acceptable location accuracy: `50m`;
- inferred-fact freshness threshold: `60_000ms`;
- minimum inferred-fact confidence: `MEDIUM`.

These values are provisional product assumptions for Stage 2 and are defined in one domain policy object.

Freshness boundary semantics are strict:

- evidence is stale only when `age > threshold`;
- evidence exactly at the threshold is still treated as fresh.

## Inferred Facts

Sensor-inferred facts are represented by `InferredFact<T>`.

An inferred fact can represent:

- a supported value;
- unavailable evidence;
- stale evidence;
- low-confidence evidence;
- contradictory evidence.

Freshness and confidence are independent. High-confidence evidence can be stale, and fresh evidence can still be low-confidence.

## Question Gating

`mayAskAboutInferredFact(...)` permits a question only when both conditions hold:

- the evidence condition is unavailable, stale, low-confidence, or contradictory;
- the answer can affect at least one documented behaviour, such as next action, route or state transition, button set, guardian payload, responder payload, or escalation decision.

Unreliable evidence alone is not enough to ask a question. Behavioural impact alone is not enough when evidence is reliable.
