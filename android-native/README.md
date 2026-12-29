# Kinweek 2.0 — Native Android

This is a standalone Java Android app with native views and direct Supabase HTTPS API calls. It does not embed or open the website for community authentication or core screens. The existing offline planner remains available, including favourites, sharing and calendar handoff. The project uses the Kinweek Supabase project's public URL and publishable key; no service role key or database password is present.

## Build

- JDK 17, Android SDK platform 36, build tools 35.0.0, Gradle wrapper 8.13 and Android Gradle Plugin 8.11.1.
- Run `./gradlew :app:assembleDebug` (Windows: `gradlew.bat :app:assembleDebug`) in an Android SDK environment or use the included GitHub Actions workflow.
- Install the generated app-debug.apk on Android 8 or newer. The application id is ae.ftlarabia.kinweek, version 2.0, version code 2.
- The original APK was signed with a separate test certificate. Android rejects an update signed with a different certificate; uninstall the old APK before testing v2 (local offline favourites may be cleared). For future releases, manage a persistent signing key securely in your own environment.
- Run migration-2.0.sql in the existing Supabase project before opening Chats.

## Implemented screens

Sign in, Create account, Home, Families, Explore, My plans, private Chats, Profile/application status, Community guidelines and Admin moderation for authorized accounts. Chat pages have per-family conversations, left/right message bubbles, server-side unread badges and read receipts, loading older messages, and foreground-only polling every eight seconds. System alerts require Android notification permission and the app to be active. Background push notifications (FCM, a secure backend delivery service, and device token registration) are not included.

Session refresh token is encrypted with Android Keystore AES-GCM. The direct API uses the existing Supabase RLS rules and a publishable key. Network requests run off the UI thread. Native account sign-up expects the project's current email-confirmation policy; no password reset email handler is included in the app. Browser-based password recovery remains available on the website if custom SMTP is configured.

The Android SDK was unavailable in the authoring environment, so Java syntax was parsed but the source was not compiled against the Android SDK, installed, or exercised against the live Supabase project. Use the GitHub build workflow and test with two approved accounts before distributing the APK.
