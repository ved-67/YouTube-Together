# Together — Android app

Together is a YouTube-in-app experience with a right-side, password-locked private text-chat panel.

## Locked V1 scope

- Open YouTube mobile web at https://m.youtube.com/ inside the app (no YouTube Data API).
- Open/close the chat panel with a right-swipe gesture and a floating chat control.
- Ask for a local panel password whenever the panel is locked. Default first-use password: 6767. The user can change it in Settings.
- One fixed private conversation shared by the two intended devices. There is no room creation, invite code, pairing-code screen, or login screen.
- Text-only chat. No photo sharing and no profile pictures.
- Editable display names.
- Planned chat features: message history, real-time updates, online/offline presence, typing indicator, read receipts, replies, edit/delete, reactions, search, pinned messages, chat appearance settings, notifications, and YouTube-link sharing.

## Backend decision

Firebase is the selected backend direction:
- Firebase Authentication with anonymous sign-in silently in the background (no visible login form).
- Cloud Firestore for the single conversation and message history.
- Firebase Realtime Database for presence and typing state.
- Firebase Cloud Messaging for notifications, if notification delivery is configured.

The local panel password only unlocks the panel on that device. It is not the shared-chat security boundary and does not identify the two devices to Firebase. The eventual Firestore/Realtime Database rules must restrict access to the two explicitly approved anonymous-auth UIDs. Do not make the database publicly readable/writable. Do not put service-account credentials in the Android app.

## Current implementation status — not a finished release

The current Kotlin app is a UI foundation. YouTube WebView, the right-side drawer, local password lock, and local display-name setting exist. Messages are currently held in memory/on-device only; they do not reach another phone. Firebase SDK integration, silent anonymous auth, fixed-conversation database rules, persistent message history, presence, typing, read receipts, push notifications, and two-device testing are not implemented yet.

No photo/profile-image code or media-storage feature is part of V1.

## Build

Open the project in Android Studio with JDK 17 and Android SDK 35, or use the GitHub Actions workflow in the Actions tab. The workflow is intended to upload a debug APK. Do not treat the app as release-ready until a successful build and two-device test are verified.

## YouTube note

The app loads YouTube's mobile website in a WebView. Playback, sign-in, and some site behavior can differ from Chrome or the official YouTube app.
