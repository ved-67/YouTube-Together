# Firebase setup and implementation status

## App identity

- Firebase project: `together-6a82a`
- Android application ID: `com.vedant.youtubetogether`
- Configuration file: `app/google-services.json`

## Product constraints

- No visible login or registration screen. Firebase Anonymous Authentication runs silently in the background.
- No room creation, invite code, pairing code, or photo features.
- One fixed private text conversation for the two intended devices.
- The local panel password (default 6767) is only a local UI lock, not a Firebase credential.

## Current Firebase wiring

- Google Services Gradle plugin is applied.
- Firebase Android BoM, Authentication, Cloud Firestore, and Realtime Database SDKs are included.
- Anonymous Authentication runs silently at app launch.
- The chat now listens to Firestore at `conversations/together-private/messages`, ordered by server timestamp.
- Sending a message writes its sender UID, display name, text, and server timestamp to that collection.
- Firestore snapshot updates render on both connected devices and Firestore's local persistence supports cached history.
- Realtime Database presence/typing, read receipts, and push notifications are not implemented yet.
- A successful build and two-device runtime test are still required.

## Security gate before database access

Because there is no pairing flow, the two intended anonymous Firebase UIDs must be approved out-of-band and explicitly allowlisted in Firestore rules. Do not enable public/test-mode access. Until restrictive rules are deployed, Firestore should deny access; the app reports that private chat access is not configured rather than falling back to a fake local chat. If app data is cleared or the app is reinstalled, its anonymous UID may change and require re-approval.

## Required Firebase Console action

In Firebase Console, open Authentication → Sign-in method and enable the Anonymous provider. After a successful APK build, run the app on each intended phone once. Both anonymous identities will appear in Authentication → Users. Keep the two UIDs private and use them to create the restrictive Firestore allowlist rules. Do not post them publicly.

## Status

Firestore live-message code is now wired in the app, but it is not yet verified by a successful build or two-device test. The database rules must be secured for the two approved UIDs before the chat can exchange messages.