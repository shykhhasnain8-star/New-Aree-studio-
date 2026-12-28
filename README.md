# Aree

*Everything for u my heart*

Aree is a personal romantic lifestyle Android application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, and **Firebase**.

## Key Features
- **Animated Welcome & Onboarding**: Displays *Everything for u my heart* with bundled serif and script typography, skippable setup steps, and permission explanations.
- **12 Complete Themes & Typography**: Switch instantly across 12 distinct color palettes (warm sand, rose, olive, lavender, peach, sky blue, teal, burgundy, emerald, champagne, midnight, sunset) with persistent preferences.
- **6 Launcher Logo Variants**: Switch between 6 cohesive Aree emblem designs using real Android `<activity-alias>` entries while keeping the app name `Aree` unchanged.
- **Customizable Home Dashboard**: Greeting, date, next Namaz reminder, daily overview, upcoming reminders, quick access cards, and reorder/hide/show controls.
- **Reminders & Native Notifications**: Five manually configurable daily Namaz reminders plus Gym, Daily Routine, Madarsa, Hifz, Wake-up, Sleep, and Custom categories backed by `AlarmManager`, `ReminderReceiver`, `SnoozeReceiver`, `BootReceiver`, per-category channels, custom audio selection, vibration patterns, and snooze.
- **Custom Message Presets**: Create, edit, delete, rotate, preview, and SAF-export/import caring, playful, and respectful reminder messages.
- **Encrypted Private Gallery & Vault Lock**: Zero-permission Android Photo Picker imports encrypted locally using Android Keystore AES-256-GCM inside app-private storage (`.nomedia`), albums, favorites, slideshow, trash/restore, salted SHA-256 PIN lock, `BiometricPrompt`, configurable auto-lock, and `FLAG_SECURE`.
- **Music Player**: Zero-permission SAF audio import, `MusicPlaybackService` foreground media playback with `MediaSessionCompat` lock-screen and notification controls, playlists, albums, artists, favorites, shuffle, repeat, seek, sleep timer, and hardware equalizer.
- **Notes, Shayari, Quotes, Diary, Voice Notes & Letters**: Separate persistent sections with diary lock (`FLAG_SECURE`), `MediaRecorder`/`MediaPlayer` voice notes, search, copy/share, and organization.
- **Android Home Screen Widgets**: 4 real `AppWidgetProvider` widgets (Clock & Date, Next Reminder, Custom Message/Quote, Music Controls) plus an in-app Widget Studio.
- **Cloud Sync & Backup**: Real Google Sign-In via Jetpack Credential Manager + Firebase Auth & Firestore offline-first timestamp-merged sync (metadata & user records). Selective local SAF JSON backup/restore with SHA-256 checksum verification.

## Build & CI
- **APK Workflow**: GitHub Actions (`.github/workflows/build-apk.yml`) runs `assembleDebug` on JDK 21 and uploads the artifact named **`Aree-Android-APK`**.
- **Local Build**: `./gradlew assembleDebug`

## Important Notes
- **Firebase Storage**: Private photos, videos, and audio files remain securely encrypted on-device. If you want encrypted cloud binary backups, enable **Firebase Storage** manually in the Firebase Console.
- **Permissions**: Uses zero-permission Photo Picker (`PickVisualMedia`) and SAF (`OpenDocument`) instead of broad storage permissions (`READ_MEDIA_*` / `READ_EXTERNAL_STORAGE`).
- **Release Signing**: CI and preview builds use `debug.keystore` for debug APKs. Provide your own release keystore when publishing to Google Play.