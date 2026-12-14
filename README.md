# Together — Android app

Together is an Android app that loads the YouTube mobile website and provides a private, password-locked side panel.

## Current scope
- Native Kotlin Android project.
- YouTube mobile site in WebView (no YouTube Data API).
- Right-side sliding panel with a floating button and swipe gesture.
- Local encrypted-preferences panel lock; default password: `6767`.
- Change-password and display-name settings.
- Text-chat foundation.
- Initial Supabase database schema for private two-member rooms and text messages.
- GitHub Actions workflow for a debug APK artifact.

## Not included in this version
- Photo sharing in chat.
- Profile pictures or profile-picture syncing.

These can be considered for a later update.

## Honest feature status
This is the first Android foundation, not yet the completed two-phone release. Messages and display names currently stay on the same device. Cross-device authentication, realtime text-message sync, online presence, typing indicators, read receipts, and notifications still need the Supabase client integration and project credentials. The app must not claim a message was delivered to the other phone until that integration is finished.

## Build
Open in Android Studio with JDK 17 and Android SDK 35, or run the workflow in the GitHub Actions tab. The workflow is intended to upload `app-debug.apk`; a successful build has not yet been verified.

## YouTube
The app loads `https://m.youtube.com/` without the YouTube Data API. YouTube sign-in and playback inside WebView can differ from Chrome or the official YouTube app.
