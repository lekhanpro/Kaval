# Kaval Emergency State Machine

This document records the current Stage 1 GUARD interaction semantics.

## Interaction Timing

- `SosTriggered(timestamp)` creates the local `TRIGGERED` emergency session and records `createdAtMillis`, `updatedAtMillis`, and `interactionPromptPresentedAtMillis` from the supplied timestamp.
- `AutoProtectionStarted(timestamp)` must be dispatched immediately after the triggered session is durably saved; it moves the same session into `AUTO_PROTECTION` without waiting for user input, fresh GPS, guardian acknowledgement, reverse geocoding, category selection or landmark input.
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

## Reducer Authority

`GuardStateMachine` is the central authority for durable emergency-session changes. Orchestration layers may perform side effects, collect measured results, and submit typed `EmergencyInput` events, but durable axes must change through the reducer.

The reducer boundary is pure:

- no Android context;
- no repositories or Room writes;
- no SMS, backend, GPS, foreground-service or timer side effects;
- no navigation;
- no system-clock reads.

Inputs carry all timestamps and evidence needed for deterministic decisions. `reduceWithResult(...)` returns either `TransitionResult.Applied` or `TransitionResult.Rejected`. A rejected transition preserves the previous immutable state and exposes a typed `TransitionRejectionReason`. `reduce(...)` remains as a compatibility wrapper for existing tests and legacy callers.

Allowed direct-mutation exceptions:

- initial reconstruction from persistence or `SavedStateHandle`;
- DTO serialization/deserialization and persistence mapping;
- immutable test-fixture construction;
- strictly derived UI projection such as countdown seconds or formatting.

## Initial SOS Risk

`SosTriggered` establishes the approved initial risk: `HIGH`. `AutoProtectionStarted` preserves or raises to at least `HIGH` while keeping the same session identity.

A default `EmergencySessionState` is not an active SOS session. Its default `SUPPORT` risk is only an idle baseline; the trigger transition, not the data-class default, creates the active emergency risk.

## Risk Evidence

Risk may increase when current emergency facts indicate worsening conditions:

- `DangerWorsening` raises risk to `CRITICAL`;
- `CannotRespondSafely` raises risk to `CRITICAL`;
- relevant immediate needs may raise risk;
- unresolved or unsafe hazard reports may raise risk to `CRITICAL`.

Risk reduction requires typed positive evidence:

- `USER_CONFIRMED_SEPARATION_FROM_DANGER`;
- `REPORTED_HAZARD_RESOLVED`;
- `VERIFIED_HANDOVER_COMPLETED`;
- `USER_CONFIRMED_SAFE_THROUGH_SECURE_CLOSURE`.

The following cannot reduce risk:

- user silence;
- interaction timeout;
- entering `SILENT_PASSIVE`;
- becoming `UNRESPONSIVE`;
- message queued, sent or delivered;
- guardian acknowledgement alone;
- opening a dialer;
- location becoming unavailable;
- network becoming available;
- absence of new danger evidence.

`CRITICAL -> HIGH` is a risk reduction and still requires accepted positive evidence.

## Secure Closure

`ClosureRequested` records closure intent and moves the session to `CLOSURE_PENDING`; it does not close the emergency.

`SecureClosureConfirmed` closes the emergency only from `CLOSURE_PENDING` and only with accepted closure evidence:

- `USER_CONFIRMED_SAFE_THROUGH_SECURE_CLOSURE`;
- `VERIFIED_HANDOVER_COMPLETED`.

Guardian acknowledgement, SMS delivery, dialer opening, silence, location loss or recovered communication cannot close the session.

## Lifecycle Transition Matrix

| Current lifecycle | Event | Evidence requirement | Next lifecycle | Risk effect | Other axes affected | Rejection reason |
|---|---|---|---|---|---|---|
| `IDLE` | `SosTriggered` | trigger timestamp | `TRIGGERED` | `HIGH` | trigger, location acquiring, guardian queued, prompt time | none |
| `TRIGGERED` | `AutoProtectionStarted` | supplied timestamp | `AUTO_PROTECTION` | unchanged or at least `HIGH` | same session, prompt time preserved, location/guardian state preserved | none |
| `IDLE` | `AutoProtectionStarted` | supplied timestamp for non-SOS auto-protection entry | `AUTO_PROTECTION` | `HIGH` | safety-assist trigger, location acquiring, guardian queued, prompt time | none |
| non-`IDLE` | `SosTriggered` / `AutoProtectionStarted` | none accepted | unchanged | unchanged | none | `DUPLICATE_SESSION_TRIGGER` |
| any non-closed | `InteractionSelected` | selected mode | `ACTIVE` | unchanged | interaction mode, passive reason, prompt | none |
| any non-closed | `NoResponseTimeout` before deadline | supplied time | unchanged | unchanged | updated time only | none |
| any non-closed | `NoResponseTimeout` at first deadline from `UNKNOWN` | supplied time | `ACTIVE` | unchanged | inactivity-derived `SILENT_PASSIVE` | none |
| inactivity-derived passive | `NoResponseTimeout` at unresponsive deadline | supplied time | `ACTIVE` | unchanged | `UNRESPONSIVE` signal state | none |
| any non-closed | `ImmediateNeedSelected` | selected need | `ACTIVE` | may increase only | guidance, prompt, need | none |
| any non-closed | `HazardReported` | hazard answer | unchanged | may increase only | hazard map, prompt/instruction | none |
| any non-closed | `LocationUpdated` | valid location evidence | unchanged | unchanged | location only | `INVALID_LOCATION_EVIDENCE` |
| any non-closed | `ConnectivityChanged` | measured condition | unchanged | unchanged | connectivity only | none |
| any non-closed | `GuardianDeliveryChanged` | delivery event | unchanged | unchanged | matching guardian delivery only | none |
| any non-closed | `GuardianAcknowledged` | guardian identity and timestamp | unchanged | unchanged | matching acknowledgement only | none |
| any non-closed | `EmergencyCallUiOpened` | dialer/open event | unchanged | unchanged | emergency-service contact status only | none |
| any non-closed | `DangerWorsening` | worsening event | `ACTIVE` | increases to `CRITICAL` | closure reset, prompt | none |
| any non-closed | `CannotRespondSafely` | user cannot respond safely | `ACTIVE` | increases to `CRITICAL` | silent passive reason | none |
| any non-closed | `StabilisationReached` | separation or hazard-resolved evidence | `STABILISING` | unchanged | prompt/closure status | `MISSING_POSITIVE_SAFETY_EVIDENCE` |
| any non-closed | `SafeHandoverRequested` | verified handover evidence | `SAFE_HANDOVER` | unchanged | prompt | `MISSING_POSITIVE_SAFETY_EVIDENCE` |
| any non-closed | `ClosureRequested` | user closure intent | `CLOSURE_PENDING` | unchanged | closure confirmation prompt | none |
| `CLOSURE_PENDING` | `SecureClosureConfirmed` | secure safety or verified handover evidence | `CLOSED` | unchanged | closure status, clears prompt/instruction | `MISSING_POSITIVE_SAFETY_EVIDENCE` |
| not `CLOSURE_PENDING` | `SecureClosureConfirmed` | even if evidence exists | unchanged | unchanged | none | `INVALID_LIFECYCLE_TRANSITION` |
| `STABILISING` / `SAFE_HANDOVER` / `CLOSURE_PENDING` | `DangerReturned` | danger returned | `ACTIVE` | `CRITICAL` | closure reset, danger prompt | none |
| `CLOSED` | any event | none accepted | unchanged | unchanged | none | `TERMINAL_SESSION_CLOSED` |

Guardian acknowledgement proves only that a guardian response was accepted for the matching record. It does not prove user safety, hazard resolution, responder arrival, secure handover or closure.

## Active Emergency Persistence And Recovery

The authoritative durable store for active GUARD emergency recovery is Room, using the `active_emergency_sessions` table. `SavedStateHandle` remains a short-lived UI reconstruction aid only. It is not sufficient for process-death recovery.

The active-session snapshot schema is versioned separately from the Room database with `snapshotVersion = 1`. The Room database version is `6`; migration `5 -> 6` creates the active-session table without destructive migration.

Persisted source fields:

- incident id and session id;
- trigger method and trigger timestamp;
- lifecycle and closure status;
- interaction mode, passive-mode reason, interaction-prompt timestamp, passive-mode start timestamp, and last user-interaction timestamp;
- risk, guidance mode, immediate need, and active hazard answers;
- current prompt/instruction identifiers;
- communication condition, emergency-service contact state, user safety state;
- per-guardian delivery source records, including guardian id, channel, status, event timestamp, failure reason, retry count, incident association, acknowledgement status, and acknowledgement timestamp;
- non-coordinate location evidence summary: status, accuracy, capture timestamp, source, evidence source, last-known flag, and evidence condition;
- nullable absolute escalation deadline for later orchestration.

Deliberately excluded fields:

- coroutine jobs, timers, callbacks, Android contexts, navigation state, and foreground-service state;
- SMS/backend/push side-effect state beyond measured delivery facts;
- full conversations, unrestricted medical text, and unrestricted session JSON;
- raw latitude and longitude, because no encrypted or approved sensitive-coordinate storage convention exists in the current repository;
- derived aggregate values such as guardian aggregate state and recovered remaining escalation duration.

Recovery sequence:

1. query the single active-session row where lifecycle is not `CLOSED`;
2. decode snapshot version, required identifiers, timestamps, and enum values safely;
3. return `NoActiveSession`, `Recovered`, `CorruptStoredSession`, or `UnsupportedStoredVersion`;
4. reconstruct immutable `EmergencySessionState`;
5. recalculate location freshness from `recoveryNowMillis - capturedAtMillis`;
6. rebuild guardian aggregate state from individual guardian records;
7. expose escalation remaining/overdue information without executing escalation;
8. publish recovered in-memory state without replaying SMS, backend calls, push sends, tracking, phone intents, guardian acknowledgements, or incident creation.

Location recovery follows Stage 2 boundaries: evidence becomes stale only when `age > threshold`; evidence exactly at the threshold is still fresh. Recovered location evidence is never automatically marked current, and missing coordinates remain missing.

Guardian recovery follows Stage 3 truth rules:

- `QUEUED` stays `QUEUED`;
- `SENDING` stays `SENDING`;
- `SENT` stays `SENT`;
- `DELIVERED` stays distinct from `ACKNOWLEDGED`;
- acknowledgement never marks user safety.

Closed sessions are not active sessions. They must not be resumed, reopened, used to restart tracking, used to replay communication, or navigated to as active emergency UI.

Corrupt or unsupported stored state must not create a default emergency. Unknown enum values, invalid identifiers, malformed guardian records, invalid timestamps, unsupported snapshot versions, and impossible closed-active combinations are exposed as typed recovery failures.

Retention status: active sessions are excluded from the existing completed-log cleanup by active lifecycle/status rules. Historical incident retention remains controlled by `logRetentionDays` in DataStore, defaulting to 28 days.

Sensitive-storage evidence: no encrypted Room/DataStore convention was found. Active emergency persistence therefore stores only location evidence metadata, not raw coordinates.
