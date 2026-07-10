# Kaval Repository Instructions

## Project identity

Kaval is an Android-first personal-safety application.

The Android package name is:

`com.kaval.app`

The emergency assistant inside Kaval is called **GUARD**.

This is a safety-critical application. Do not treat emergency workflows as ordinary chatbot, form, navigation, or notification features.

## Source-of-truth hierarchy

When implementing any task, use this order of authority:

1. The current user task and its acceptance criteria
2. This `AGENTS.md`
3. Existing repository architecture and conventions
4. Existing product documentation and approved state diagrams
5. Existing tests
6. Conservative engineering judgment

Do not invent existing files, APIs, backend services, environment variables, integrations, credentials, or completed features.

When information is unavailable, write `Unknown` in the implementation report and use the safest minimal assumption that does not create false functionality.

## Mandatory repository inspection

Before editing code:

1. Inspect the complete repository structure.
2. Identify whether the UI uses Jetpack Compose, XML layouts, or both.
3. Identify the current navigation approach.
4. Identify the current architecture pattern.
5. Identify dependency injection, persistence, networking, location, background-work, testing, and notification mechanisms.
6. Locate existing SOS, guardian, map, profile, authentication, permission, and emergency-related code.
7. Inspect Gradle files, manifest declarations, resources, tests, and configuration.
8. Search for unfinished implementations, TODOs, mocks, placeholders, hardcoded responses, and duplicate flows.
9. Run the existing build and tests before changing code.
10. Record existing failures separately from failures introduced by the task.

Do not begin implementation based only on filenames or assumptions.

## Architecture preservation

Preserve the repository’s existing architecture unless it prevents the feature from being implemented safely.

Do not:

* Replace the entire application architecture for convenience.
* Introduce a second navigation system.
* Introduce duplicate repositories, services, state holders, or networking clients.
* Replace working screens with simplified mock screens.
* create parallel implementations of existing features.
* Remove current functionality merely to make the new feature compile.
* hardcode successful emergency outcomes.
* implement fake guardian acknowledgement, fake delivery status, fake GPS results, or fake emergency-service integration.

When an architectural change is necessary, document:

* Why the existing architecture is insufficient
* What alternatives were considered
* Why the selected change is the smallest safe solution
* Which existing components are affected

## Safety-critical rules

The following rules are non-negotiable:

1. Triggering SOS must start automatic protection before GUARD asks situational questions.
2. GUARD questions must never delay guardian alert attempts or location acquisition.
3. The application must not claim that an alert was delivered unless delivery is confirmed by the available system.
4. The application must distinguish:

   * queued
   * sending
   * sent
   * delivered, when measurable
   * acknowledged
   * failed
5. The application must not claim:

   * “Police have been notified”
   * “An ambulance is coming”
   * “Help is on the way”
     unless a verified integration or explicit confirmation proves it.
6. Silence must never be interpreted as safety.
7. A stale or low-accuracy location must not be represented as exact or current.
8. GUARD must not generate unrestricted emergency, medical, first-aid, or legal instructions.
9. Emergency actions must come from deterministic, version-controlled, approved playbooks.
10. AI may classify optional user language, but it must not bypass the state engine or directly control emergency actions.
11. The user must not be required to type during the core SOS flow.
12. One accidental tap must not terminate an active SOS.
13. Reaching a public location must not automatically close an incident.
14. Guardian acknowledgement must not automatically mean the user is safe.
15. A failed network request must not close or reset the emergency session.
16. Existing emergency state must survive ordinary configuration changes and recover as far as technically possible after process recreation.
17. Do not implement hidden surveillance, secret recording, or continuous tracking outside an explicitly active safety session.

## Required state separation

Do not represent the entire emergency through one Boolean such as:

`isSosActive`

Maintain separate state dimensions for:

* Incident lifecycle
* Interaction mode
* Risk level
* Immediate need
* Guidance playbook
* Current instruction
* Location availability and freshness
* Communication and alert-delivery status
* Guardian acknowledgement
* Device and connectivity status
* Active hazards
* Safety handover status

Screens must render state. Screens must not independently determine safety decisions.

All state-changing inputs must pass through one controlled state-transition layer such as a reducer, state machine, or use-case coordinator consistent with the existing architecture.

## GUARD interaction rules

During an active emergency:

* Ask one question at a time.
* Show no more than four primary choices.
* Do not require keyboard input.
* Provide an actionable instruction after no more than two questions.
* Display one primary instruction per step.
* Always provide an escape response such as:

  * I cannot do this
  * I cannot answer safely
  * Danger is increasing
* Do not ask for information that the device or system already knows.
* Ask landmark questions only when location context requires them.
* Stop asking questions in silent-passive mode.
* Never use a general LLM response as the source of the displayed emergency instruction.

## Implementation quality requirements

All production code must:

* Compile
* Follow existing formatting and naming conventions
* Avoid unnecessary dependencies
* Avoid dead code
* Avoid placeholder production implementations
* Avoid broad exception swallowing
* Expose meaningful error states
* Include structured logging without leaking sensitive personal data
* Avoid storing precise emergency location in ordinary logs
* Be testable through dependency abstraction
* Handle lifecycle and configuration changes appropriately
* Use existing design-system components where available
* Include accessibility labels and usable tap targets
* Keep emergency text concise and readable

## No-shortcut rules

The task is not complete when:

* Screens alone have been created
* Data is hardcoded
* A mock location is shown as real
* Guardian notifications are simulated without being labelled
* Only the happy path works
* Tests were written but not run
* Code compiles only after disabling existing features
* Existing tests were deleted or weakened
* TODO comments replace required behaviour
* Exceptions are ignored
* The final response describes intended behaviour that is not implemented
* Only interfaces were added without concrete integration
* A repository or ViewModel returns fixed success values
* The implementation depends on unavailable secrets without documenting the blocked path

Do not reduce the requested scope silently.

When a requirement cannot be completed because of a genuine external dependency, implement the complete internal boundary, error state, configuration contract, and test double. Mark the external integration as blocked and explain the exact requirement needed to unblock it.

## Verification requirements

After implementation:

1. Run the repository’s existing test suite.
2. Run newly added unit tests.
3. Run static analysis or lint available in the repository.
4. Build the relevant Android variant.
5. Inspect the final diff.
6. Check for hardcoded secrets and sensitive logs.
7. Search for new TODO, FIXME, placeholder, mock, and hardcoded-success statements.
8. Verify every acceptance criterion against actual code or test evidence.
9. Report commands and their exact outcomes.
10. Do not state “completed” if a required build or test failed.

## Final response format

Every implementation response must contain:

### Implemented

List actual completed behaviours.

### Files changed

List changed files and why each was changed.

### Architecture decisions

Explain important state, data-flow, lifecycle, and safety decisions.

### Verification evidence

Provide:

* Commands executed
* Build result
* Test result
* Lint result
* Relevant test names

### Acceptance criteria

Mark every criterion as:

* PASS
* FAIL
* BLOCKED
* NOT TESTED

Give evidence for each result.

### Remaining risks

List unresolved technical, safety, legal, medical, platform, and integration risks.

### Assumptions

List every material assumption.

Do not claim completion without this evidence.
