# Firebase integration plan for Together V1

This document describes the intended backend setup. It is not evidence that Firebase is already connected.

## Product constraints

- One fixed private conversation for the two intended phones.
- No visible login, registration, room, invite-code, or pairing-code flow.
- Use Firebase anonymous authentication silently after app launch.
- No photos, profile pictures, file uploads, or media storage in V1.

## Firebase products

1. Firebase Authentication: enable Anonymous provider. Each installation receives a Firebase UID without a login screen.
2. Cloud Firestore: store one conversation and its text messages.
3. Firebase Realtime Database: store each approved UID's online state and transient typing state.
4. Firebase Cloud Messaging: optional push notifications after the core chat is working.

## Critical access-control requirement

The panel password (default 6767) is only a local app lock. It must never be used as the database credential or hardcoded as a shared backend secret.

Because there is no pairing flow, the two Firebase anonymous UIDs must be approved out-of-band during setup and placed in restrictive database security rules. Rules must allow only those two UIDs to read/write the fixed conversation and their own presence records. All other authenticated users and unauthenticated clients must be denied. Never deploy test-mode/public rules and never include a service-account/private key in the APK.

Anonymous identities can be lost if app data is cleared or the app is reinstalled. A recovery/re-approval procedure will be needed unless a different device-approval mechanism is added later.

## Implementation sequence

- Add Firebase BoM, Authentication, Firestore, and Realtime Database Android dependencies.
- Add the Firebase Android app configuration (google-services.json) for application ID com.vedant.youtubetogether.
- Apply the Google Services Gradle plugin.
- Sign in anonymously in the background; show no login UI.
- Implement a single fixed conversation document and message collection.
- Add restrictive UID allowlist rules before enabling live traffic.
- Implement presence, typing, receipts, and notification delivery.
- Verify on both intended phones, then build and test a release candidate.

## Status

Not implemented yet. The current app still stores messages locally and does not sync between phones. Do not add Firebase configuration secrets or claim realtime functionality until the integration and rules have been tested.
