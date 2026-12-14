# Together — Android app

Together is an Android app that loads the YouTube mobile website and provides a private, password-locked side panel.

## Included in the current source
- Native Kotlin Android project.
- YouTube mobile site in WebView (no YouTube Data API).
- Right-side sliding panel with a floating button and swipe gesture.
- Local encrypted-preferences panel lock; default password: `6767`.
- Change-password and local display-name settings.
- Local-only message composer and conversation display.
- GitHub Actions workflow for a debug APK artifact.
- Initial Supabase database schema with membership-based Row Level Security.

## Honest feature status
This is the first buildable foundation, not yet the completed two-phone release. Messages and display names currently stay on the same device. Cross-device authentication, realtime message sync, profile-photo sync, image uploads, online presence, read receipts, and notifications still need the Supabase client integration and project credentials. The app must not claim a message was delivered to the other phone until that integration is finished.

## Build
Open in Android Studio with JDK 17 and Android SDK 35, or run the workflow in the GitHub Actions tab. The workflow uploads `app-debug.apk`.

## YouTube
The app loads `https://m.youtube.com/` without the YouTube Data API. YouTube sign-in and playback inside WebView can differ from Chrome or the official YouTube app.
