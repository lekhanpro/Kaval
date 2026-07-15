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

## Communication, Delivery And Acknowledgement

Communication capability, guardian delivery, guardian acknowledgement, emergency-service contact, and user safety are independent axes.

- `ConnectivityStatus` describes device communication conditions only. It does not prove that any guardian was contacted.
- `GuardianDelivery` describes one guardian, one channel, and one delivery path. It records guardian identity, channel, delivery status, timestamp, optional incident id, retry count, failure reason, and separate acknowledgement fields.
- `GuardianAcknowledgementStatus` is separate from transport delivery. `SENT` does not mean `DELIVERED`; `DELIVERED` does not mean `ACKNOWLEDGED`; `ACKNOWLEDGED` does not mean the user is safe.
- `UserSafetyState` remains `UNKNOWN` unless a separate authorized safety transition explicitly changes it.
- `EmergencyServiceContactStatus.CALL_UI_OPENED` means the app opened or requested the phone-call surface. It does not prove that a call connected or that an emergency service responded.

Supported delivery statuses are:

- `NOT_STARTED`
- `QUEUED`
- `SENDING`
- `SENT`
- `DELIVERED`
- `FAILED`
- `RETRYING`

`AlertDeliveryStatus.ACKNOWLEDGED` is retained for compatibility with older callers, but new domain logic stores guardian acknowledgement separately. A delivery event carrying `ACKNOWLEDGED` is treated as transport `SENT` and does not create acknowledgement evidence.

Allowed delivery progression is intentionally conservative:

- `NOT_STARTED -> QUEUED`
- `QUEUED -> SENDING`
- `SENDING -> SENT`
- temporary failure may move to `FAILED`, then `RETRYING`
- retry can later become `SENT` or `DELIVERED` when the channel provides that evidence

`SENT` never automatically becomes `DELIVERED` or `ACKNOWLEDGED`. `DELIVERED` never automatically becomes `ACKNOWLEDGED`.

Only channels with measurable delivery receipts may produce `DELIVERED`. SMS may produce `DELIVERED` when the platform/carrier callback supplies it. `PHONE_CALL_REQUEST` cannot produce truthful delivery confirmation; an unsupported `DELIVERED` event is preserved only as the highest truthful transport status, `SENT`, with `UNSUPPORTED_DELIVERY_RECEIPT` recorded.

Aggregate guardian state is derived from per-guardian records:

- no records, or all `NOT_STARTED`: `NOT_STARTED`
- all `QUEUED`, `SENDING`, or `RETRYING`: `PENDING`
- any acknowledged guardian: `ACKNOWLEDGED`
- every guardian failed and no retry is active: `ALL_FAILED`
- mixed reached, failed, or pending records: `PARTIAL`
- all reached without acknowledgement: `SENT` or `DELIVERED` based on the strongest supported transport evidence

Duplicate and stale event policy:

- delivery records are keyed by guardian identity and channel
- events for a different incident do not update an existing incident-specific record
- older delivery events cannot overwrite newer delivery state
- duplicate delivery events update the same record, not a new record
- older acknowledgements cannot overwrite newer accepted acknowledgements
- acknowledgement events update only the matching guardian and channel

Delivery evidence must not silently change risk level, interaction mode, passive-mode reason, location evidence, inferred facts, escalation state, speaking ability, user safety, or emergency lifecycle.
