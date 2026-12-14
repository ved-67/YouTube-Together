# Together — Android app

Together is an Android app with YouTube mobile web and a password-locked right-side private text-chat panel.

## V1 scope

- YouTube mobile site in WebView; no YouTube Data API.
- Right-side panel opened by swipe or floating control.
- Local encrypted panel password, default 6767, changeable in Settings.
- One fixed private conversation: no rooms, invite codes, pairing-code screen, or visible login screen.
- Text only: no photo sharing and no profile pictures.
- Editable display names and planned chat features (history, realtime messages, presence, typing, receipts, replies, reactions, search, pinned messages, customization, notifications, YouTube-link sharing).

## Firebase

Firebase is configured for project `together-6a82a`. Anonymous Authentication is intended to run silently in the background; users do not see a login screen. Firestore and Realtime Database SDKs are included for the planned single-chat implementation.

The two anonymous Firebase UIDs must be explicitly allowlisted in restrictive database rules before chat data is enabled. The local panel password is not backend authentication. Never use public/test-mode rules or include service-account credentials in the APK.

## Honest status

The app currently has its YouTube WebView, panel UI, local password lock, local display-name setting, Firebase SDK wiring, and a background anonymous-auth attempt. The chat composer is still a local preview. Firestore message sync, presence, typing, receipts, notifications, security rules, successful build verification, and two-device testing remain outstanding. Do not treat this as a finished release yet.

## Build

Use JDK 17 and Android SDK 35. GitHub Actions is configured to produce a debug APK; verify a successful workflow run before installing it.
