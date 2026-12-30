# Kinweek 3.2 native Android

A Java native Android community app (no WebView or browser login). Build with JDK 17, Android SDK platform 36, Gradle wrapper 8.13 and Android Gradle Plugin 8.11.1. Run the included GitHub workflow, or use `./gradlew :app:assembleDebug` in an Android SDK environment.

Version 3.2 / version code 5; application id ae.ftlarabia.kinweek. Run migration-3.2.sql on your existing Supabase project before opening this build. Use the same existing family account. Optional household size/age bands with consent-controlled sharing, admin-controlled new family approval (OFF by default on first migration), native Family Circle friends, event-only messaging, meetup confirmations, blind star ratings, photo picker and moderation all use Supabase APIs. Session refresh tokens are encrypted with Android Keystore. Photos are compressed to small JPEG thumbnails on-device. Offline planner remains available. Device calendar and sharing use system intents.

No secret API key is included. The APK is not built here; GitHub Actions generates and verifies a test-signed APK. Use a stable private signing key for production, as differing test certificates require reinstalling. The authoring environment checked Java syntax, not SDK compilation or live installation. See UPDATE-INSTRUCTIONS.md for tests and specific trust rules.
