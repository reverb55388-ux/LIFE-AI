# LIFE AI — Android + Web (PWA) Architecture & Deployment Guide

## 1. Platform Architecture (Free-First & Offline-First)
Both clients share the exact same product identity, multilingual copy (`bn`, `en`, `ar`), data schema (`/shared/schema.json` & `/firebase-blueprint.json`), security rules (`/firestore.rules`), and Firebase backend (`gen-lang-client-0747091576`).

| Capability | Native Android (`app/`) | Web PWA (`web/`) |
|---|---|---|
| Local Storage | **Room Database** (`life_ai_offline.db`) | `localStorage` + PWA Service Worker Cache |
| Offline Changes Queue | `sync_queue` table + **WorkManager** (`SyncWorker`) | Local sync queue (`life_ai_sync_queue_v1`) |
| Cloud Sync (Optional) | Firestore + **Credential Manager** Google Sign-In | Firestore + Google Sign-In (`signInWithPopup`) |
| AI Assistant | **Firebase AI Logic** (`gemini-4-hydrogen` + `gemini-3.5-flash-lite`) | Optional Web integration |
| Reminders | **AlarmManager** exact alarms, reboot recovery (`BootReceiver`) | Browser Notifications (while permitted/open) |
| Call-Style Alerts | Full-screen `CallReminderActivity` (`USE_FULL_SCREEN_INTENT`) | **Not supported** by browser sandboxes |
| Voice (Male/Female) | Native `TextToSpeech` + `SpeechRecognizer` | Web Speech API (`speechSynthesis`) |
| Backup & Restore | JSON via Android Storage Access Framework | JSON file download/upload (100% compatible) |

> **Honest Platform Limit:** Web browsers cannot perform native Android background calling, wake the lock screen for alarms, or guarantee exact alarms when closed. Use the native Android app for mission-critical reminders.

## 2. Building the Android APK
1. Open the repository root in Android Studio or run from terminal:
   ```bash
   ./gradlew :app:assembleDebug
   ```
   Output APK: `app/build/outputs/apk/debug/app-debug.apk`
2. For a signed release APK/AAB:
   ```bash
   ./gradlew :app:assembleRelease
   ./gradlew :app:bundleRelease
   ```
3. Notice `app/google-services.json` and `app/src/main/res/values/firebase_applet_config.xml` are already provisioned for `com.aistudio.lifeai.kxrqvn`. No `GEMINI_API_KEY` is required on Android because Firebase AI Logic uses App Check attestation.

## 3. Running & Deploying the Web PWA (`web/`)
1. Install dependencies:
   ```bash
   cd web
   npm install
   ```
2. Optional cloud sync: copy `web/.env.example` to `web/.env` and fill in your Firebase Web App `VITE_FIREBASE_API_KEY` and `VITE_FIREBASE_APP_ID` from the Firebase Console (project `gen-lang-client-0747091576`).
3. Run locally:
   ```bash
   npm run dev
   ```
4. Build for production:
   ```bash
   npm run build
   ```
   Deploy `web/dist/` to any free-tier static host (Firebase Hosting, Cloudflare Pages, Netlify, or Vercel).

## 4. Shared Sync & Conflict Resolution
- Every mutable entity stores `clientUpdatedAtMs` (epoch ms) and soft-delete tombstone `deleted`.
- Offline writes update the local store immediately and append an entry to the sync queue.
- When connectivity returns, WorkManager (Android) or manual/online sync (Web) pushes queued mutations and pulls remote documents, resolving conflicts with **Last-Write-Wins** (`clientUpdatedAtMs`).
- Zero-trust `firestore.rules` isolate all records under `/users/{userId}/...` with strict schema validation and server timestamps (`FieldValue.serverTimestamp()`).
