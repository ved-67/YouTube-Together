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
- App attempts anonymous sign-in on launch and displays a connection state in the chat panel.
- Firestore messages, Realtime Database presence/typing, receipts, and push notifications are not implemented yet.

## Security gate before database access

Because there is no pairing flow, the two intended anonymous Firebase UIDs must be approved out-of-band and explicitly allowlisted in Firestore and Realtime Database rules. Do not enable public/test-mode access. The app must not write or read chat data until restrictive rules are deployed. If app data is cleared or the app is reinstalled, its anonymous UID may change and require re-approval.

## Required Firebase Console action

In Firebase Console, open Authentication → Sign-in method and enable the Anonymous provider. Then run the app on each intended phone once. Both anonymous identities will appear in Authentication → Users. Record only the two intended UIDs for the later rules setup; do not post them publicly.

## Status

Firebase SDK wiring and silent anonymous identity initialization are added, but a successful build and Firebase sign-in have not yet been verified. Messaging is still a local preview, not live cross-device chat.
