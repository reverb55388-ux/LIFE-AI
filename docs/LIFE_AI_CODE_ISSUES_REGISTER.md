# LIFE AI — CODE ISSUES REGISTER (PHASE 02)

- **Audit Date:** 2026-12-25
- **Scope:** All 40 Kotlin files, 6 Gradle/catalog files, 13 Android XML files, Firebase config/rules, and `.github/workflows/android-apk.yml`.
- **Severity Legend:**
  - **P0 (Critical):** Crash, build failure, data corruption, or severe security vulnerability. *(0 verified in current local Debug build)*
  - **P1 (Blocker):** Blocks release delivery, CI/CD release verification, or remote repo verification.
  - **P2 (High):** Real functional/reliability/threading/audio/CI defect affecting Samsung Galaxy A54 or multi-device usage.
  - **P3 (Medium):** Lifecycle/state freshness bug, partial localization, synthetic metrics, or maintenance hazard.
  - **P4 (Low / Parity):** Lint cleanup, unused dependency/resource warnings, or unimplemented STONIC AI parity features.

---

## Summary Counts

| Priority | Count | IDs |
|---|---|---|
| **P0 (Critical)** | **0** | Local Debug APK compiles, lints with 0 errors, and passes 15/15 unit + Robolectric tests |
| **P1 (Blocker)** | **2** | `ISS-001`, `ISS-002` |
| **P2 (High)** | **6** | `ISS-003`, `ISS-004`, `ISS-005`, `ISS-006`, `ISS-007`, `ISS-008` |
| **P3 (Medium)** | **7** | `ISS-009`, `ISS-010`, `ISS-011`, `ISS-012`, `ISS-013`, `ISS-014`, `ISS-015` |
| **P4 (Low / Parity)** | **2** | `ISS-016`, `ISS-017` |

---

## Detailed Issue Register

### `ISS-001` [P1 — Blocker] Remote GitHub Repository & CI Run #4 Logs Inaccessible
- **Component / File:** `https://github.com/amarchandinaesaba-cmyk/LIFE-AI`
- **Root Cause:** Local workspace has no `.git` metadata, `git ls-remote` lacks credentials, and unauthenticated GitHub REST API calls return `HTTP 404 Not Found` (private repo).
- **Impact:** Remote branches, commit divergence vs local workspace, GitHub Actions Secrets, and historical Actions logs (Deno error, Run #4 `secrets` error, `sdkmanager "tools"` log) cannot be independently inspected.
- **Recommended Fix:** Provide repository read token or push/sync from authorized local git environment after Phase 02 approval.
- **Validation Method:** `git ls-remote` + GitHub Actions run status check on `main`.

---

### `ISS-002` [P1 — Blocker] Release Signing & Production Firebase OAuth SHA-1 Readiness Gap
- **Component / File:** `app/build.gradle.kts:28-34,43-51`; `app/google-services.json`
- **Root Cause:**
  1. Release signing expects `KEYSTORE_PATH` (`${rootDir}/my-upload-key.jks`), `STORE_PASSWORD`, and `KEY_PASSWORD`, which do not exist locally.
  2. `app/google-services.json` `oauth_client` (`client_type: 1`) **only** registers the debug keystore SHA-1 (`54f3dcbbece2c90c6c5dcc0e6a52bd71720d2be9`).
  3. `buildTypes.release.isMinifyEnabled = false` leaves release builds unobfuscated and unshrunk.
- **Impact:** Signed release APKs/AABs cannot be built locally, and a release APK signed with a production upload keystore will fail Google Sign-In (`ApiException` / Credential Manager `NoCredentialException`) until the release keystore's SHA-1 & SHA-256 are added in Firebase Console and `app/google-services.json` is regenerated.
- **Recommended Fix:** Register release keystore SHA-1/SHA-256 in Firebase Console (`gen-lang-client-0747091576`), update `app/google-services.json`, add GitHub Secrets (`KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD`), and verify R8/ProGuard keep rules before turning on `isMinifyEnabled = true`.
- **Validation Method:** Build signed release APK (`:app:assembleRelease`) and run Google Sign-In on physical Samsung Galaxy A54.

---

### `ISS-003` [P2 — High] Call-Style Alarm Ringtone Plays on `STREAM_RING` Instead of `USAGE_ALARM`
- **Component / File:** `app/src/main/java/com/example/reminder/CallReminderActivity.kt:336-342`
- **Root Cause:** `startAlertFeedback()` obtains `RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)` and calls `RingtoneManager.getRingtone(this, uri)?.apply { play() }` without setting `AudioAttributes` (`USAGE_ALARM`) on `ringtone` (API 28+).
- **Impact:** When a Samsung Galaxy A54 or Xiaomi phone is set to Vibrate or Mute (common overnight or during meetings), `STREAM_RING` is silenced while `USAGE_ALARM` would still ring cleanly for urgent call-style prayer/medicine reminders.
- **Recommended Fix:** On `Build.VERSION.SDK_INT >= Build.VERSION_CODES.P`, set `ringtone.audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()` before `play()`, optionally looping (`isLooping = true`) with user-configurable volume/tone fallback.
- **Validation Method:** Test `CallReminderActivity` on Galaxy A54 while device ringer mode is Vibrate/Mute.

---

### `ISS-004` [P2 — High] `CallReminderActivity` `finish()` Races With `lifecycleScope` Room IO Writes
- **Component / File:** `app/src/main/java/com/example/reminder/CallReminderActivity.kt:144-168,170-202,204-228`
- **Root Cause:** `handleMarkDone`, `handleSnooze`, and `handleTomorrow` launch asynchronous Room DB updates (`lifecycleScope.launch(Dispatchers.IO)`) and immediately call `voiceManager?.speak(..., onComplete = { finish() }) ?: finish()`. If TTS is disabled/not yet initialized or completes quickly, `finish()` triggers `onDestroy()`, which cancels `lifecycleScope` before the IO write or `AlarmScheduler.scheduleTask` finishes!
- **Impact:** Intermittent loss of "Done" / "Tomorrow" / "+1h" status updates or missed alarm rescheduling after answering a call reminder.
- **Recommended Fix:** Perform Room update inside `withContext(NonCancellable + Dispatchers.IO)` (or `CoroutineScope(SupervisorJob() + Dispatchers.IO)`) or await DB persistence completion before calling `finish()`.
- **Validation Method:** Robolectric/unit test verifying `CallReminderActivity` persists completion even when `voiceManager` immediately invokes `finish()`.

---

### `ISS-005` [P2 — High] `ContactsContract` ContentResolver Query Executed on Main Thread
- **Component / File:** `app/src/main/java/com/example/ui/LifeAiViewModel.kt:539-549`; `app/src/main/java/com/example/ui/components/AiAssistantSheet.kt:132-141`
- **Root Cause:** `ContactsHelper.findContactsByName()` runs a synchronous SQLite `ContentResolver.query` against `ContactsContract.CommonDataKinds.Phone.CONTENT_URI` directly inside `prepareMessageDraft()` (invoked from `viewModelScope.launch` on `Dispatchers.Main`) and inside `rememberLauncherForActivityResult` callback on Main thread.
- **Impact:** UI frame drops / ANR risk on devices with thousands of contacts, and StrictMode `DiskReadViolation` failures.
- **Recommended Fix:** Make `ContactsHelper.findContactsByName` a `suspend` function wrapped in `withContext(Dispatchers.IO)` and call it from a coroutine scope.
- **Validation Method:** StrictMode thread-policy check + unit test with mocked `ContentResolver`.

---

### `ISS-006` [P2 — High] Cloud Sync Schema Parity Gap & One-Shot Task `RepeatRule` Not Rescheduled
- **Component / File:** `app/src/main/java/com/example/data/LifeAiRepository.kt:236-271,340-449`; `app/src/main/java/com/example/data/CloudSyncRepository.kt`; `firestore.rules`; `app/src/main/java/com/example/reminder/AlarmReceiver.kt:58-82`
- **Root Cause:**
  1. `Habits`, `Notes`, `ImportantEvents` (added in Room v2) and `ttsSpeed`/`ttsPitch` are persisted locally and included in JSON Backup v2 (`BackupManager.kt`), but are **not** queued to `sync_queue`, implemented in `CloudSyncRepository`, or allowed in `firestore.rules`.
  2. When a `TaskEntity` with `repeatRule` (`DAILY`/`WEEKLY`/`WEEKDAYS`) fires in `AlarmReceiver.ACTION_FIRE_REMINDER`, only `isRoutine` re-schedules the next trigger; recurring tasks never advance `scheduledEpochMs` or re-schedule automatically.
- **Impact:** Signed-in users switching devices lose Habits, Notes, Events, and TTS voice tuning; tasks configured with `DAILY`/`WEEKLY` repeat fire only once unless manually edited.
- **Recommended Fix:** Add Firestore rules + sync support for Habits/Notes/Events & `ttsSpeed`/`ttsPitch`, and add `RepeatRule` next-occurrence rescheduling in `AlarmReceiver` (matching `AlarmScheduler`).
- **Validation Method:** `firestore.test.js` emulator tests + `AriaUnitTest` covering recurring `TaskEntity` roll-forward.

---

### `ISS-007` [P2 — High] Permissive `MissingGoogleServicesStrategy.WARN` & `passthrough=true` Masks Missing Firebase Config
- **Component / File:** `app/build.gradle.kts:81`; `gradle.properties:28`
- **Root Cause:** `googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }` and `googleServices.missing.passthrough=true` allow Gradle builds to pass even if `app/google-services.json` is absent or in the wrong directory.
- **Impact:** If CI or another developer strips `google-services.json`, the APK compiles cleanly without `default_web_client_id`, `project_id`, or `google_app_id`, causing silent runtime authentication/Firestore failures. *(Right now `app/google-services.json` IS present locally and verified by `ExampleRobolectricTest`.)*
- **Recommended Fix:** Enforce `MissingGoogleServicesStrategy.FAIL` (or add a dedicated CI pre-build step verifying `app/google-services.json` exists and matches `applicationId`).
- **Validation Method:** CI workflow check + existing `ExampleRobolectricTest.google services generated resources match uploaded firebase config`.

---

### `ISS-008` [P2 — High] GitHub Actions Workflow SDK Package Fallback & Missing Pre-Build Safeguards
- **Component / File:** `.github/workflows/android-apk.yml:43-44,101-125`
- **Root Cause:**
  1. Line 43 attempts `sdkmanager ... "platforms;android-37.0"` (an invalid package naming convention for Android SDK platforms, which always use `platforms;android-37`), forcing a failed invocation before falling back via `||` to `platforms;android-37`.
  2. Workflow does not explicitly fail if `app/google-services.json` is missing, does not run `node --test firestore.test.js` (emulator rules validation), and has `web/` without a web CI check.
- **Impact:** Extra stderr noise/delay in CI logs and lack of automated Firestore rules regression checks on PRs.
- **Recommended Fix:** Replace `"platforms;android-37.0"` directly with `"platforms;android-37"`, add a `google-services.json` package validation step, and optionally run `firestore.test.js` in a separate CI job.
- **Validation Method:** `yamllint` / GitHub Actions `workflow_dispatch` execution.

---

### `ISS-009` [P3 — Medium] Stale Permission Badges in `SettingsScreen` & Uncaught Settings `Intent`
- **Component / File:** `app/src/main/java/com/example/ui/screens/SettingsScreen.kt:106-117,458-471`
- **Root Cause:** `hasNotifPerm`, `canExact`, `canFullScreen`, `hasMicPerm`, `hasContactsPerm` are computed via `remember(prefs)`. When the user taps **Grant** for Exact Alarms or Full-Screen Intents, leaves to Android System Settings, enables the toggle, and presses Back, `prefs` has not changed—so `SettingsScreen` displays stale `"Grant"` state. Additionally, `context.startActivity(...)` at lines 460 and 467 is not wrapped in `try/catch` (`ActivityNotFoundException` on restricted OEM ROMs).
- **Impact:** Confusing UX on Android 12–17 (including Galaxy A54) where users think permission wasn't saved; potential crash on stripped-down Android Go/custom ROMs.
- **Recommended Fix:** Observe `Lifecycle.Event.ON_RESUME` via `LifecycleEventEffect` (or `DisposableEffect`) to refresh all permission states on resume, and wrap system Settings launches in `try/catch` with `ACTION_APPLICATION_DETAILS_SETTINGS` fallback.
- **Validation Method:** Manual resume test on Android 14+ / Compose UI test with lifecycle state transition.

---

### `ISS-010` [P3 — Medium] Background Voice Service Wake-Word Race, Android 14+ BAL Constraint & Single-Pending TTS Slot
- **Component / File:** `app/src/main/java/com/example/reminder/AriaVoiceService.kt:148-152,210-214`; `app/src/main/java/com/example/reminder/VoiceAssistantManager.kt:24,108-112,157-190`
- **Root Cause:**
  1. `AriaVoiceService.startVadLoop()` sleeps a fixed `delay(4_500)` after calling `checkPhraseWithRecognizer()`, racing with `onResult`/`onError` toggling `isCheckingWakeWord = false`.
  2. When wake-word matches in `AriaVoiceService.kt:210-214`, calling `startActivity(launch)` from a foreground service while the app is backgrounded or screen-locked is subject to Android 10–15+ Background Activity Launch (BAL) restrictions on One UI / MIUI unless routed via high-priority notification/full-screen intent or while screen is unlocked with explicit user opt-in.
  3. `VoiceAssistantManager.onPendingSpeakAfterInit` overwrites any previous queued utterance if `speak()` is called multiple times during TTS engine cold start.
- **Impact:** Dropped wake-word activations on locked/backgrounded Android 14–15 devices and dropped early TTS prompts.
- **Recommended Fix:** Synchronize VAD pause with `CompletableDeferred` completion from `SpeechRecognizer`, fall back to a high-priority "ARIA Ready" notification action if BAL prevents direct `startActivity`, and replace single `onPendingSpeakAfterInit` lambda with a small pending queue or latest-intent buffer cleared on `shutdown()`.
- **Validation Method:** Unit test for `VoiceAssistantManager` init queue + Android 14 Galaxy A54 background wake-word test.

---

### `ISS-011` [P3 — Medium] `AppCheckHelper` Uses `getIdentifier` Reflection (`DiscouragedApi`) & Blocking `commit()`
- **Component / File:** `app/src/main/java/com/example/core/AppCheckHelper.kt:35,46-50`
- **Root Cause:** `configureAppCheck` uses `context.resources.getIdentifier("recaptcha_site_key", "string", context.packageName)` instead of `R.string.recaptcha_site_key` (or `BuildConfig`), which triggers Lint `DiscouragedApi` and causes Android Lint (`UnusedResources`) to believe `R.string.recaptcha_site_key` in `firebase_applet_config.xml` is unused.
- **Impact:** If `isShrinkResources = true` is later enabled on release builds, R8 resource shrinking could strip `recaptcha_site_key` at build time, silently breaking Release App Check for Gemini! Also `prefs.edit().putString(...).commit()` triggers `ApplySharedPref` warning (intentional for sync init before `installAppCheckProviderFactory`, should be `@SuppressLint("ApplySharedPref")` if kept).
- **Recommended Fix:** Reference `context.getString(R.string.recaptcha_site_key)` directly (since `firebase_applet_config.xml` defines it) or declare it in `keep.xml`.
- **Validation Method:** `./gradlew :app:lintDebug` confirms `UnusedResources` and `DiscouragedApi` warnings disappear.

---

### `ISS-012` [P3 — Medium] Backup Restore Hardcodes `syncEnabled = false` & Lacks Per-Item JSON Fault Tolerance
- **Component / File:** `app/src/main/java/com/example/data/BackupManager.kt:148-150,255`; `app/src/main/java/com/example/data/LifeAiRepository.kt:309-338`
- **Root Cause:** `BackupManager.deserialize` forces `syncEnabled = false` and omits `alwaysListeningEnabled`; `LifeAiRepository.importBackupJson` restores `preferences` without enqueuing `"PREFERENCES"` to `sync_queue` or restoring `Habits`/`Notes`/`Events` to cloud; `obj.getString("id")`/`getString("title")` fails the entire restore if one array element is malformed.
- **Impact:** Restoring a backup disables cloud sync state locally and skips malformed-single-row recovery.
- **Recommended Fix:** Preserve existing `syncEnabled`/`alwaysListeningEnabled` when restoring locally, validate per-item cleanly, and enqueue restored preferences if signed in.
- **Validation Method:** `ExampleRobolectricTest` expansion for `BackupManager` malformed-entry & preferences merge behavior.

---

### `ISS-013` [P3 — Medium] `ReportsScreen` Bar Chart Uses Synthetic Multipliers Instead of Actual Period Data
- **Component / File:** `app/src/main/java/com/example/ui/screens/ReportsScreen.kt:73-100`
- **Root Cause:** `chartData` calculates bar heights by multiplying the single overall completion `pct` by fixed constants (`base * 0.72f`, `base * 0.85f`, `base * 0.65f`, `base * 0.92f`, etc.) rather than grouping `filteredTasks` by hour-of-day (`Daily`), day-of-week (`Weekly`), or week-of-month (`Monthly`).
- **Impact:** Productivity chart bars do not reflect the user's real completion distribution across days/hours (misleading analytics).
- **Recommended Fix:** Bucket `filteredTasks` by actual timestamp (`Calendar.HOUR_OF_DAY`, `DAY_OF_WEEK`, week index) to compute real completion ratios per bucket.
- **Validation Method:** Pure JVM unit test in `AriaUnitTest` verifying bucketed bar ratios match test task timestamps.

---

### `ISS-014` [P3 — Medium] Incomplete Localization (`bn`/`en`/`ar`) Across Secondary UI & Error Strings
- **Component / File:** `AiAssistantSheet.kt:196,241-254,277-379,454`; `CallReminderActivity.kt:427,555,575`; `ToolkitSections.kt:90,132,189-247,279-350`; `SettingsScreen.kt:124,132,188,212-221,517-532`; `LifeAiViewModel.kt:241-244,311-320,417-446`
- **Root Cause:** Over 25 UI labels, toast notifications, suggestion chips, and dialog headings are hardcoded in English instead of sourced from `LocalizedCopy` in `LifeAiStrings.kt`.
- **Impact:** Bengali (`bn`) and Arabic (`ar`) users see mixed English strings inside AI Chat suggestions, Focus Mode, Notes/Events forms, Call screen (`"Tomorrow"`, `"Speak"`), and Settings OEM guide.
- **Recommended Fix:** Move all user-facing copy into `LocalizedCopy` (`bn`, `en`, `ar`) and pass `copy` into helper composables/viewModel messages.
- **Validation Method:** Unit test checking non-blank localized strings across all 3 `AppLanguage` entries + UI check.

---

### `ISS-015` [P3 — Medium] Calendar Midnight Rollover, Static Event Date & Missing `testTag` Coverage
- **Component / File:** `CalendarScreen.kt:70-80`; `ToolkitSections.kt:366`; `TaskEditorDialog.kt`; `RoutineEditorDialog.kt`
- **Root Cause:**
  1. `CalendarScreen.kt:70` computes `weekDays` once with `remember {}`, so leaving the app open across midnight keeps yesterday as offset `0`.
  2. `ToolkitSections.kt:366` creates new Events at hardcoded `System.currentTimeMillis() + 86_400_000L` (always tomorrow) with no date selector UI.
  3. Primary interactive controls in `CalendarScreen`, `RoutineEditorDialog`, `TasksScreen` task cards/switches, and `ToolkitSections` event chips lack `Modifier.testTag(...)`.
- **Impact:** Event creation cannot pick arbitrary birthdays/appointments; Compose UI automation cannot target several primary buttons reliably.
- **Recommended Fix:** Key `weekDays` by current day-of-year, add an M3 `DatePickerDialog` for Events, and add consistent `snake_case` `testTag`s across all interactive controls.
- **Validation Method:** Compose UI tests via Robolectric `createComposeRule()`.

---

### `ISS-016` [P4 — Low] Lint Hygiene & Unused Template Artifacts (`65` Warnings)
- **Component / File:** `app/src/main/res/values/colors.xml:3-9`; `app/src/main/res/drawable/life_ai_icon_1798184428551.jpg`; `AndroidManifest.xml:52,75-76`; `res/xml/shortcuts.xml`; `gradle/libs.versions.toml`
- **Root Cause:** Template `purple_*`/`teal_*`/`black`/`white` colors unused; splash JPEG placed in `res/drawable/` instead of `drawable-nodpi/`; `minSdk=24` triggers `UnusedAttribute` lint warnings for API 25 shortcuts and API 27 `showWhenLocked`/`turnScreenOn`; `libs.versions.toml` has newer upstream library/AGP/Gradle versions available.
- **Impact:** Zero runtime failures; increases lint noise (65 warnings) and minor splash bitmap memory scaling on high-DPI devices.
- **Recommended Fix:** Move splash artwork to `drawable-nodpi/` (or WebP), prune unused `colors.xml` entries, add `tools:targetApi` where intentional, and keep `libs.versions.toml` aligned with tested compatibility matrix.
- **Validation Method:** `./gradlew :app:lintDebug` warning count reduction.

---

### `ISS-017` [P4 — Low / Feature Parity] Unimplemented STONIC AI Reference & Phase 01 Visual Brief Capabilities
- **Component / File:** Cross-app (see `docs/LIFE_AI_FEATURE_IMPLEMENTATION_STATUS.md`)
- **Root Cause:** Existing codebase covers Phase 00 core productivity (`Tasks`, `Routines`, `Habits`, `Focus`, `Notes/Events`, `Call Alarms`, `AI Chat + Smart Plan`, `WhatsApp/Messenger/IMO Handoff`, `Sync`), while advanced STONIC AI Gen 3 parity modules (`Long-Term Memory`, `Visual Memory`, `Chat History Sessions`, `Explore Hub`, `My Files + Document Q&A`, `Biometric App Lock`, `Voice App Launcher`, `Device Health Monitor`, `Think Deeper / Quiet Mode`, `Cancelable AI Timer`) are not yet built.
- **Impact:** Feature gap relative to Phase 01 STONIC AI master register (`STN-01`..`STN-37`).
- **Recommended Fix:** Address sequentially in Phase 03+ repair & feature-parity roadmap.
- **Validation Method:** Phase 03 feature checklist & Robolectric CUJ tests.
