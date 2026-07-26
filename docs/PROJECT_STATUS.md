# Kaval Project Status

Last updated: June 20, 2026

## Product Positioning

Kaval is a **personal safety companion app** for Android. It is being designed to support emergency alerts, trusted contacts, safer journeys, passive monitoring, practical escape tools, and clear safety check-ins.

The project has progressed beyond a static prototype, but it is not yet production-ready. Core screens, local storage, fake calls, Android sharing, and the first real SMS integration exist. Live GPS, persistent guardian sessions, cloud notifications, and production testing remain to be completed.

## Repository and Application

- Repository: `https://github.com/manasvi-0523/Kaval`
- Local project: `C:\Users\Lenovo\Desktop\kaval\Kaval`
- Android package: `com.kaval.app`
- Platform: Native Android
- Language: Kotlin
- UI: Jetpack Compose with Material 3
- Local data: Room and application preferences
- Minimum build JDK: JDK 17

## Work Completed

### Android Project Foundation

- Created the native Android project structure.
- Added the Gradle wrapper and stabilized Android builds.
- Configured Kotlin and Jetpack Compose.
- Added Room-backed local data storage.
- Added application navigation and a reusable UI component system.
- Added debug APK generation.

### Product and Interface

- Updated product positioning from "women's safety app" to "personal safety companion app."
- Built the Home, Map, Trusted Contacts, Activity, Settings, Profile, Appearance, Fake Call, SOS Countdown, and Emergency Mode screens.
- Moved Settings out of the bottom navigation and into a top-left menu on Home.
- Kept the bottom navigation focused on Home, Map, Contacts, and Activity.
- Added Light, Dark, and Emergency High Contrast theme support.

### SOS Flow

- Added the SOS hold interaction.
- Added a reliable countdown before emergency activation.
- Added cancellation before activation.
- Added Emergency Mode and local emergency activity records.
- Added Demo Mode, enabled by default, to prevent accidental real SMS delivery.
- Added the Android `SEND_SMS` permission and runtime permission request.
- When Demo Mode is off, Kaval attempts to send an offline SMS to trusted contacts with valid phone numbers.
- If SMS permission is denied or sending fails, the emergency is still logged locally and Emergency Mode opens.

Current limitation:

- The SMS contains `Demo Location`; real GPS coordinates have not yet been integrated.
- SMS delivery success and failure are not yet recorded separately in the Activity screen.
- The real SMS path still requires controlled testing on a physical phone with a SIM.

### Trusted Contacts

- Added creation, editing, listing, and deletion of trusted contacts.
- Stored trusted contacts locally.
- Connected trusted-contact phone numbers to the real SMS fallback.
- Added basic validation that a number contains digits before attempting SMS delivery.

### Fake Call

- Added selectable caller identities.
- Added Immediate, 10-second, 30-second, and 1-minute delays.
- Added a live scheduling countdown and cancellation.
- Added an incoming-call interface.
- Added phone ringtone playback and vibration.
- Added Answer, Decline, and End Call controls.
- Added caller speech after Answer using Android text-to-speech.
- Added different caller scripts for Mom, Brother, Friend, and Emergency Contact.

Testing note:

- Ringtone volume must be audible for the incoming ring.
- Media volume must be audible for the text-to-speech caller voice.
- The installed APK must be updated to the latest build to receive this flow.

### Guardian, Passive Safety, and Journeys

- Added a Guardian Mode toggle to Home.
- Added a Passive Safety Mode toggle with visible state.
- Added Before, During, and After journey phases.
- Added Start Journey.
- Added "I've boarded" and "I've reached" actions.
- Added a current journey status and demo ETA.
- Added an Arrived Safely state.

Current limitation:

- These states currently live in app memory and do not run as persistent background monitoring.
- Guardians do not yet receive automatic cloud updates.
- ETA is currently a demo value.

### Sharing and Practical Escapes

- Added Android's system share sheet for safety updates.
- Safety updates can be shared through compatible apps such as Google Messages, Gmail, or WhatsApp.
- Added a Google Maps-style link to the share content.
- Added a Quick Exit Script action with confirmation feedback.
- Added clear feedback to avoid implying that background WhatsApp automation is occurring.

Current limitation:

- Sharing requires the user to choose and confirm a destination app.
- Quick Exit Script does not yet send a configurable real message directly to a selected contact.

### Map

- Added a route-preview Map screen.
- Added visible demo-map and location-status messaging so simulated data is not mistaken for live GPS.
- Added route and safety status information.

Current limitation:

- The map is a demonstration view and does not yet use the phone's real location.

### Settings and Profile

- Added Demo Mode settings.
- Added user profile and emergency-note storage.
- Added appearance settings and theme application.
- Updated Demo Mode copy to explain whether real SMS is blocked or available.

## Current Build Status

- Latest completed checkpoint: `af8aa2e Add real SOS SMS and complete fake call flow`
- Debug build: successful
- Latest APK:

```text
C:\Users\Lenovo\Desktop\kaval\Kaval\app\build\outputs\apk\debug\app-debug.apk
```

- The app has previously been installed and opened successfully on a physical Android phone.
- The latest fake-call and SMS build must be reinstalled to replace the older installed APK.
- The desktop emulator remains blocked by hardware-acceleration configuration, so a physical phone is the preferred test device.

## Installed Development Requirements

Installed or configured during this project:

- JDK 17 under `.tools\jdk17`
- Gradle 8.7 under `.tools\gradle-8.7`
- Committed Gradle wrapper
- Android SDK and command-line tools
- Android platform and build tools
- Android platform tools, including ADB
- Android Emulator
- Android 35 x86_64 and ARM64 system images
- Android Emulator Hypervisor Driver package
- Two test AVD definitions: `KavalPixel` and `KavalArm`

The full machine-level record is maintained in `docs/INSTALLATION_TRACKER.md`.

No new external dependency was installed for the repaired fake-call flow. It uses Android ringtone, vibration, and text-to-speech APIs.

## Features Still Simulated or Incomplete

- Live GPS and current-location map
- Real Google Maps location link in SOS messages
- Continuous location sharing during an emergency
- Persistent Guardian Mode and background journey monitoring
- Guardian accounts or guardian-facing tracking page
- Cloud synchronization and push notifications
- Real ETA calculation and overdue alerts
- Late Night Mode auto-activation after 9 PM
- Cab/auto vehicle-number verification and sharing
- Configurable Quick Exit Script delivery
- Detailed SMS delivery reporting
- Production permission education and onboarding
- Release signing, Play Store packaging, privacy policy, and production security review

Secret audio recording is intentionally not part of the current plan. Any future recording feature must require explicit action, informed consent, visible status, and legal review.

## Recommended Next Build Order

1. Add live device location with a clear Android permission flow.
2. Include the real latitude/longitude and Google Maps link in SOS SMS messages.
3. Test SMS permission, sending, failure handling, and multipart messages on a physical phone.
4. Add SMS success/failure details to the Activity screen.
5. Create persistent Guardian journey sessions with foreground/background handling.
6. Add a backend for guardian updates, authentication, and push notifications.
7. Add vehicle verification, real ETA, missed check-ins, and Late Night Mode.
8. Complete accessibility, security, privacy, release signing, and full device testing.

## Useful Commands

Build the debug APK:

```powershell
$env:JAVA_HOME=(Resolve-Path '.tools\jdk17\jdk-*').Path
$env:Path="$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat assembleDebug --no-daemon
```

Install or update the app on a connected phone:

```powershell
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Launch Kaval:

```powershell
adb shell monkey -p com.kaval.app 1
```

## Related Documentation

- `docs/FEATURE_ROADMAP.md`
- `docs/INSTALLATION_TRACKER.md`
- `docs/MVP_SCOPE.md`
- `docs/SOS_FLOW.md`
- `docs/UI_DESIGN_SYSTEM.md`
