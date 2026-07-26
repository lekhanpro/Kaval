# Task: Implement the complete Kaval SOS and GUARD state flow

## Objective

Implement the end-to-end Kaval emergency session flow inside the existing Android repository.

The feature must reduce the burden on a person in danger. It must automatically perform available protection actions, ask only minimum action-changing questions, adapt to discreet or silent interaction, provide deterministic guidance, keep guardians informed, and remain active until safe closure.

This is not a UI-only task.

Implement the complete path through:

`Trigger → Automatic protection → Interaction mode → Immediate need → Hazard gate → Approved guidance → Stabilisation → Safe handover → Secure closure`

Do not create an isolated demonstration screen unless the repository itself is currently a prototype. Integrate the feature with the existing app architecture, navigation, persistence, location, guardians, notifications, and design system wherever those components exist.

## Mandatory first step: repository audit

Before editing any code:

1. Read the repository-level `AGENTS.md`.
2. Inspect the complete repository.
3. Identify:

   * UI framework
   * navigation
   * architecture
   * state-management mechanism
   * dependency injection
   * local persistence
   * location implementation
   * backend or API layer
   * notification system
   * guardian model
   * authentication
   * testing framework
4. Locate existing SOS and emergency code.
5. Run the existing build and tests.
6. Produce a short implementation map containing:

   * reusable components
   * components requiring modification
   * missing components
   * external blockers
   * expected files to change

Then proceed with implementation. Do not stop after producing the plan.

Do not ask for confirmation unless work is blocked by missing repository access, unavailable credentials, destructive migration requirements, or an irreversible external action.

## Product behaviour

### Entry points

Support these conceptual entry routes:

1. `EMERGENCY_SOS`
2. `SAFETY_ASSIST`
3. `HELP_SOMEONE`
4. `DISCREET_SOS`

For this task, prioritize the complete `EMERGENCY_SOS` flow.

Reuse existing entry screens when present. Do not duplicate existing buttons or routes.

### SOS activation

When the user activates Emergency SOS:

1. Create a unique local emergency session.
2. Record the trigger source and timestamp.
3. Capture the last known location immediately when available.
4. Request a fresh location.
5. Start the repository’s appropriate active emergency/background execution mechanism.
6. begin guardian alert attempts.
7. begin active-session location updates.
8. persist the session and state transitions.
9. expose access to call India’s emergency number, 112.
10. navigate to or reveal the active emergency interface.

These operations must begin before GUARD asks situational questions.

Do not block session creation while waiting for:

* fresh GPS
* reverse geocoding
* guardian acknowledgement
* backend response
* incident category
* landmark information

### Honest operation statuses

Model and display separate statuses for:

#### Location

* `UNKNOWN`
* `LAST_KNOWN`
* `ACQUIRING`
* `CURRENT`
* `LOW_ACCURACY`
* `STALE`
* `UNAVAILABLE`
* `PERMISSION_REQUIRED`

Location data must carry:

* latitude
* longitude
* accuracy
* capture timestamp
* source
* freshness

#### Guardian alert delivery

* `NOT_STARTED`
* `QUEUED`
* `SENDING`
* `SENT`
* `DELIVERED`, only if measurable
* `ACKNOWLEDGED`
* `FAILED`
* `RETRYING`

Do not present `SENT` as `ACKNOWLEDGED`.

#### Emergency service contact

* `NOT_CONTACTED`
* `CALL_UI_OPENED`
* `USER_CONFIRMED_CONTACTED`
* `CONTACT_CONFIRMED_BY_INTEGRATION`, only if a real verified integration exists

Do not simulate emergency-service contact.

## State architecture

Implement the state model using the repository’s current architectural conventions.

The state must separate at least:

```kotlin
enum class IncidentLifecycle {
    IDLE,
    TRIGGERED,
    AUTO_PROTECTION,
    ACTIVE,
    STABILISING,
    SAFE_HANDOVER,
    CLOSURE_PENDING,
    CLOSED
}

enum class InteractionMode {
    UNKNOWN,
    FULL,
    DISCREET,
    SILENT_PASSIVE,
    UNRESPONSIVE
}

enum class RiskLevel {
    SUPPORT,
    MODERATE,
    HIGH,
    CRITICAL
}

enum class ImmediateNeed {
    MOVE_AWAY,
    CANNOT_MOVE,
    INJURY_HELP,
    MONITOR_ONLY
}

enum class GuidanceMode {
    NONE,
    ESCAPE,
    SHELTER,
    TRAPPED,
    MEDICAL,
    GOOD_SAMARITAN,
    STRANDED
}
```

Adapt names when necessary to match existing project conventions, but preserve the separation of concerns.

Create or adapt a complete emergency session state containing:

* session ID
* lifecycle
* trigger method
* interaction mode
* risk level
* actor role
* immediate need
* active hazards
* guidance mode or playbook ID
* current instruction ID
* location state
* communication status
* guardian acknowledgement state
* emergency-service contact status
* battery and connectivity state
* created timestamp
* last updated timestamp
* last user interaction timestamp
* closure status

Do not reduce this to a single `isSosActive` Boolean.

## Event-driven state transitions

All changes to the emergency state must pass through a controlled transition layer.

Use a reducer, state machine, coordinator, or use-case structure compatible with the existing repository.

Support events equivalent to:

```kotlin
sealed interface EmergencyInput {
    data class SosTriggered(
        val triggerMethod: TriggerMethod,
        val timestamp: Long
    ) : EmergencyInput

    data class InteractionSelected(
        val mode: InteractionMode
    ) : EmergencyInput

    data class ImmediateNeedSelected(
        val need: ImmediateNeed
    ) : EmergencyInput

    data class HazardReported(
        val hazard: HazardType,
        val answer: SafetyAnswer
    ) : EmergencyInput

    data class LocationUpdated(
        val location: EmergencyLocation
    ) : EmergencyInput

    data class GuardianDeliveryChanged(
        val guardianId: String,
        val status: AlertDeliveryStatus
    ) : EmergencyInput

    data class GuardianAcknowledged(
        val guardianId: String
    ) : EmergencyInput

    data object DangerWorsening : EmergencyInput
    data object CannotRespondSafely : EmergencyInput
    data object StabilisationReached : EmergencyInput
    data object SafeHandoverRequested : EmergencyInput
    data object ClosureRequested : EmergencyInput
}
```

Persist important events or the derived session state using the project’s existing persistence approach.

Do not allow individual screens to mutate emergency state independently.

## GUARD interaction flow

### Step 1: active-SOS confirmation

Immediately show an honest emergency-session status.

Example content:

```text
SOS active
Alerting guardians…
Location updating
```

Primary controls:

* Call 112
* Use discreetly
* False alarm or cancel request

Do not show “Help is on the way.”

### Step 2: interaction capability

Ask:

```text
Can you safely use your phone?
```

Options:

* Yes
* Only discreetly
* Stay silent

Transitions:

* Yes → `FULL`
* Only discreetly → `DISCREET`
* Stay silent → `SILENT_PASSIVE`
* No response after the configured interval → remain active and transition to an appropriate passive or unresponsive state without declaring the user injured

### Step 3: immediate need

When interaction is permitted, ask:

```text
What do you need right now?
```

Options:

* Help me move away
* I cannot move
* Someone is injured
* Monitor me

Map these to deterministic guidance routes.

### Step 4: hazard gate

Before showing movement, shelter, rescue, or first-aid instructions, assess only hazards relevant to the selected route.

Possible hazards:

* fire
* smoke
* gas or fuel
* electricity
* moving traffic
* deep water
* structural damage
* violence
* weapons
* aggressive person
* unsafe crowd
* unknown hazard

Use structured answers:

* Yes
* No
* Not sure
* Cannot answer safely

Never interpret `Not sure` as `No`.

Do not ask every hazard question in every case.

### Step 5: approved guidance

Emergency instructions must come from a local, version-controlled, deterministic playbook library.

Each instruction should have a structure equivalent to:

```kotlin
data class GuardInstruction(
    val id: String,
    val playbookId: String,
    val textResource: Int,
    val allowedConditions: Set<InstructionCondition>,
    val blockedByHazards: Set<HazardType>,
    val availableResponses: List<GuardResponse>
)
```

Example:

```text
Instruction:
Move into the nearest occupied public place.

Responses:
- Start directions
- I cannot do this
- Danger is increasing
```

Do not request unrestricted LLM-generated emergency instructions.

If the project already contains an AI integration, restrict its role to optional extraction such as:

* likely user intent
* possible landmark
* possible hazard
* language identification
* structured guardian summary

All extracted values must be treated as uncertain and validated through the state engine before changing guidance.

### Step 6: stabilisation

Enter stabilisation when there is evidence that immediate exposure has reduced, such as:

* user reaches an appropriate populated place
* guardian acknowledges and establishes contact
* emergency responders are reported as present
* the user confirms temporary separation from danger

Stabilisation must:

* continue location sharing
* keep guardian status visible
* retain 112 access
* allow instant escalation through “Danger returned”
* provide timed check-ins where appropriate
* avoid forcing the user to describe the incident

Do not automatically close the session.

### Step 7: secure handover and closure

A handover can be recorded when the user is with:

* a trusted guardian
* police
* ambulance personnel
* fire responders
* hospital staff
* appropriate verified security personnel
* another user-confirmed trusted person

Request closure through:

* press and hold
* safety PIN if already supported
* explicit user confirmation
* optional guardian confirmation

One tap must not close the emergency.

The closure screen must offer:

* End SOS
* Continue monitoring
* Danger returned

## Discreet mode

Implement a genuine interaction-state variation, not a decorative theme.

Discreet mode must:

* disable GUARD voice output
* avoid alarms and unexpected sounds
* use haptic feedback only when configured
* minimize obvious emergency wording where the product design already defines safe alternate wording
* use tap-based responses
* retain emergency-state visibility through accessible but discreet indicators
* continue location and guardian operations
* allow fast screen minimization or navigation away
* allow immediate escalation
* avoid introducing unknown secret gestures during the emergency

Do not create deceptive functionality that the user has not configured or learned.

## Silent-passive mode

When the user selects silent mode:

* stop nonessential questions
* continue the active session
* continue location acquisition and updates where possible
* continue guardian delivery and retry logic
* record that the user cannot safely interact
* expose discreet access to 112
* do not produce sound or speech
* do not interpret silence as safety
* do not automatically close the session

## Context-specific landmark collection

Ask landmark information only when it materially improves reachability or when location is unavailable, stale, or insufficiently precise.

### Building

Possible fields:

* building name
* floor
* room or unit
* entrance or gate
* access obstruction

### Highway

Possible fields:

* highway number
* direction of travel
* side of road
* kilometre marker
* toll gate or fuel station

### Outdoor urban location

Possible fields:

* street
* junction
* shop or landmark
* bus stop
* metro or railway entrance

Do not present all fields simultaneously.

Do not make landmark completion mandatory before sending guardian alerts.

## Guardian workflow

Integrate with the existing guardian model and communication mechanism.

An alert payload should support:

* user identity
* session ID
* trigger time
* current or last-known location
* location age
* location accuracy
* interaction mode
* immediate need, when known
* risk level, when known
* user movement status, if available
* battery state
* network state
* last update time
* whether 112 contact is confirmed
* guardian-specific delivery status

Support guardian acknowledgement if the existing backend and guardian interface permit it.

Do not fabricate acknowledgement.

If the repository does not contain a guardian-facing application or backend, implement:

* the internal domain model
* repository interface
* outbound payload
* delivery-status model
* test implementation or labelled development fake
* visible failure and pending states

Clearly report the external component required for real acknowledgement.

## Location and active-session operation

Use the repository’s existing location abstractions where available.

Requirements:

* use last-known location immediately when available
* request current location
* preserve accuracy and timestamp
* label stale location honestly
* handle permission denial
* handle location disabled
* handle weak or absent connectivity
* stop location sharing when the emergency is securely closed
* avoid tracking outside an active or explicitly enabled session
* avoid writing precise coordinates to ordinary debug or production logs

Use the Android mechanism appropriate for a user-initiated active emergency session and the repository’s minimum SDK.

Do not promise uninterrupted operation under every operating-system condition.

Expose interruptions and recovery states honestly.

## Offline and failure handling

Implement explicit handling for:

* no network at activation
* temporary network loss
* backend timeout
* location permission denied
* GPS unavailable
* location stale
* guardian request failure
* app process recreation
* screen lock
* low battery
* guardian not acknowledging
* user not responding
* cancellation attempt
* service interruption, where observable

Queue eligible outbound updates locally using existing persistence mechanisms.

Retry using bounded backoff appropriate to the project.

Do not use infinite rapid retries.

Do not discard the active local session because the backend is unavailable.

## Screens

Adapt the existing Kaval design system.

Implement screens or states equivalent to:

### Active SOS

```text
SOS active
Guardian alerts: Sending
Location: Acquiring

[Call 112]
[Use discreetly]
[Cancel request]
```

### Interaction mode

```text
Can you safely use your phone?

[Yes]
[Only discreetly]
[Stay silent]
```

### Immediate need

```text
What do you need right now?

[Help me move away]
[I cannot move]
[Someone is injured]
[Monitor me]
```

### Approved action

```text
Move into the nearest occupied public place.

[Start directions]
[I cannot do this]
[Danger is increasing]
```

### Stabilisation

```text
Monitoring continues
Guardian acknowledgement status
Location-sharing status

[Danger returned]
[Continue monitoring]
[I am with someone safe]
```

### Closure

```text
Are you safe enough to stop sharing?

[Hold to end SOS]
[Continue monitoring]
[Danger returned]
```

Use existing typography, components, spacing, and theme architecture.

Do not replace the rest of the app.

## Accessibility

Ensure:

* buttons have accessible labels
* important status is not communicated through colour alone
* touch targets are suitable for stressed use
* text remains readable at larger system font sizes
* screen-reader order is logical
* haptic feedback is not the only confirmation mechanism in full interaction mode
* discreet mode does not accidentally announce emergency text through text-to-speech

## Security and privacy

Implement or preserve:

* explicit active-session boundaries
* minimum necessary data
* secure local storage consistent with project infrastructure
* no secrets in source code
* no exact coordinates in normal logs
* no unrestricted guardian access outside an active or permitted session
* secure cancellation
* session-level audit events without unnecessary sensitive content
* data cleanup or retention hooks consistent with existing product policy

Do not silently introduce continuous background tracking.

## Required tests

Add tests appropriate to the repository.

At minimum, test:

### State transitions

1. SOS trigger enters automatic protection.
2. Questions do not block guardian alert initiation.
3. Full interaction mode is selected correctly.
4. Discreet mode suppresses voice output state.
5. Silent mode stops conversational prompts.
6. No response does not close the incident.
7. Danger worsening raises or preserves escalation.
8. Stabilisation does not close the session.
9. Guardian acknowledgement does not close the session.
10. One accidental cancellation input does not close the session.
11. Secure closure reaches `CLOSED`.
12. Danger returning from stabilisation returns to an active state.

### Delivery and location

13. Last-known location is accepted with correct freshness metadata.
14. Stale location is labelled stale.
15. Fresh location replaces last-known location.
16. Failed delivery becomes failed or retrying, not acknowledged.
17. Offline alert remains queued.
18. Retried alert preserves the same emergency session identity.
19. Permission denial produces a recoverable state.
20. Location failure does not terminate the session.

### Guidance safety

21. Instructions are selected from the approved library.
22. Unknown hazards do not pass a safety condition as clear.
23. Fire or smoke can block an incompatible shelter instruction.
24. Moving traffic can block an unsafe bystander instruction.
25. An optional AI classification cannot directly set an arbitrary instruction.
26. No unrestricted model-generated instruction reaches the UI.

### UI

27. Core SOS flow requires no typing.
28. No emergency question screen displays more than four primary choices.
29. Discreet mode has no voice-output side effect.
30. Closure requires the defined secure interaction.

Use fakes only at external boundaries. Do not hardcode production success.

## Acceptance criteria

The implementation is acceptable only when all applicable criteria below are supported by code and test evidence:

1. SOS creates a persisted local emergency session.
2. Location and guardian-alert attempts start before situational questions.
3. Location includes timestamp and accuracy.
4. Alert status distinguishes attempted, sent, and acknowledged.
5. GUARD supports full, discreet, and silent-passive interaction.
6. The first guidance route requires no keyboard input.
7. The state engine is separate from the UI.
8. Emergency instructions come only from approved playbooks.
9. The app handles temporary network loss without silently ending SOS.
10. Stabilisation remains an active monitored state.
11. Secure closure prevents accidental one-tap cancellation.
12. Existing application functionality remains intact.
13. Existing and new tests pass.
14. The Android build succeeds.
15. No new hardcoded secrets, fake acknowledgements, or false emergency-service claims exist.
16. The final report clearly identifies any blocked external integration.

## Prohibited shortcuts

Do not:

* return fixed success states
* create UI-only mocks and call the task complete
* add TODOs instead of required implementation
* disable failing tests
* delete existing tests
* weaken assertions
* replace real repositories with hardcoded lists
* silently omit offline handling
* silently omit discreet behaviour
* silently omit secure closure
* claim real guardian delivery through a development fake
* claim 112 was contacted because the dialer was opened
* place emergency decision logic directly in composables, fragments, or activities
* use an LLM to invent first-aid or emergency instructions
* rewrite unrelated screens
* add unnecessary dependencies
* state that work is complete without running verification

## Execution procedure

Follow this order:

1. Audit the repository.
2. Run baseline build and tests.
3. Create the implementation map.
4. Implement domain state and events.
5. Implement deterministic state transitions.
6. Implement persistence and recovery.
7. Implement location and communication orchestration.
8. Implement approved GUARD playbooks.
9. Implement UI integration.
10. Implement discreet and silent-passive variations.
11. Implement stabilisation and secure closure.
12. Add unit and UI tests.
13. Run tests, lint, and build.
14. Review the complete diff.
15. Search for placeholders and false-success code.
16. Verify every acceptance criterion.
17. Fix failures caused by this implementation.
18. Provide the evidence-based final report.

Do not stop after planning. Continue through implementation and verification unless genuinely blocked by missing permissions, credentials, external systems, or unavailable repository code.

## Required final report

Return:

### Repository findings

Describe the actual architecture and relevant existing implementation.

### Implemented behaviour

Describe only behaviour that now exists in code.

### Files changed

List each file and its purpose.

### State-flow implementation

Explain events, transitions, persistence, and UI rendering.

### External integrations

Distinguish:

* real integration
* development fake
* interface only
* blocked dependency

### Commands executed

Provide every relevant build, test, and lint command.

### Results

Provide exact outcomes, including failed tests.

### Acceptance matrix

For every acceptance criterion, report:

* PASS
* FAIL
* BLOCKED
* NOT TESTED

Include evidence.

### Remaining risks

List unresolved safety, Android lifecycle, backend, notification, location, privacy, medical, and legal risks.

### Assumptions

List all material assumptions.

Do not use the word “complete” unless every non-blocked acceptance criterion passes and the Android build succeeds.
