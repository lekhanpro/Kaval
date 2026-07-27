## Summary

<!-- What does this change, and why? Link the issue: Closes #123 -->

## Changes

-
-

## Safety review

Kaval must never claim help is active unless it can prove it. Confirm the
following, or explain why an item does not apply:

- [ ] No new success state is shown for an unverified action.
- [ ] Failure and unavailable states are surfaced honestly, not hidden.
- [ ] `SENT` is not presented as `DELIVERED`, and `DELIVERED` is not presented as `ACKNOWLEDGED`.
- [ ] Silence, timeouts, and guardian acknowledgement are not treated as proof of safety.
- [ ] An active emergency session cannot be closed by one accidental tap or a failed request.
- [ ] No claim is made that emergency services have been contacted.
- [ ] Rule-based guidance is not described as AI.

## Testing

<!--
What did you actually run? Include commands.
If this touches SOS, SMS, location, the foreground service, audio recording, or
guardian tracking, state what you verified on a physical device and what you
could not verify. "Not tested on a device" is a fine answer — implying it was
tested when it wasn't is not.
-->

- [ ] `./gradlew assembleDebug --no-daemon`
- [ ] `./gradlew test --no-daemon`
- [ ] Tested on a physical Android phone (describe below)

## Documentation

- [ ] Updated `docs/PROJECT_STATUS.md` if implemented vs simulated status changed.
- [ ] Updated `docs/PHASE_GATE_STATUS.md` only if the required device checks actually passed.
- [ ] Updated `docs/state-machine.md` if state or transition behaviour changed.

## Screenshots

<!-- For UI changes. Before and after, if relevant. -->
