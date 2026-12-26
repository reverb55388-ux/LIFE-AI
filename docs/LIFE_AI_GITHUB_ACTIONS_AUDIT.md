# LIFE AI — GITHUB ACTIONS CI/CD AUDIT (PHASE 02)

- **Audit Date:** 2026-12-25
- **Workflow File Audited:** `.github/workflows/android-apk.yml` (126 lines)
- **Other Workflow Files Found Locally:** None (`0` Deno workflows on local disk)
- **Remote GitHub Actions API Check:** `BLOCKED` (`HTTP 404 Not Found` on `https://api.github.com/repos/amarchandinaesaba-cmyk/LIFE-AI/actions/runs?per_page=5` — private repository)

---

## 1. Line-by-Line Audit of Local `.github/workflows/android-apk.yml`

| Lines | Step / Section | Current Implementation | Audit Verdict & Findings |
|---|---|---|---|
| `1–12` | Triggers & Permissions | `push` / `pull_request` on `[main, master]`, `workflow_dispatch`; `permissions: contents: read` | **GOOD** — least-privilege read permissions |
| `13–28` | Runner & JDK | `ubuntu-latest`, `timeout-minutes: 25`, `actions/checkout@v4`, `actions/setup-java@v4` (`temurin`, `'17'`) | **VALID** — note local wrapper uses JDK 21, while `app/build.gradle.kts` compiles Java 11 targets cleanly under JDK 17 or 21 |
| `29–45` | Android SDK Setup | Locates `sdkmanager`, accepts licenses, runs `--install "platform-tools" "build-tools;37.0.0" "platforms;android-37.0" \|\| ... "platforms;android-37"` | **P2 FINDING (`ISS-008`):** `"platforms;android-37.0"` does not exist in Android SDK repository (`platforms;android-37` is the real package name), causing an unnecessary failed first attempt and noisy stderr before `\|\|` fallback succeeds |
| `46–50` | Gradle Setup | `gradle/actions/setup-gradle@v4` + `chmod +x gradlew` | **GOOD** — caches Gradle dependencies and sets executable bit |
| `52–62` | Debug Keystore Restore | Decodes `debug.keystore.base64` if `debug.keystore` absent, or generates fallback debug keystore | **GOOD** — matches `app/build.gradle.kts:35-40` |
| `64–75` | Clean / Test / Lint / Debug APK | `./gradlew clean --no-daemon`, `./gradlew test --no-daemon`, `./gradlew lint --no-daemon`, `./gradlew assembleDebug --no-daemon` | **VERIFIED WORKING LOCALLY** (all tasks pass with `app/build.gradle.kts`) |
| `76–97` | Verify & Upload Debug APK | Checks non-empty APK, `unzip -tq`, `apksigner verify --print-certs`, `aapt2 dump badging`, uploads `LIFE-AI-ARIA-ANDROID-APK` with `if-no-files-found: error` | **GOOD** — ensures real, verified APK artifact |
| `99–125` | Release APK/AAB (Conditional) | `if: github.event_name != 'pull_request'`, maps `secrets.KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD` to `env:`, decodes keystore, runs `:app:assembleRelease :app:bundleRelease` if non-empty | **VALID YAML EXPRESSION** — `secrets.*` is properly referenced inside `env:` rather than `if:`! **Gap:** Does not verify `app/google-services.json` presence/package match or run `firestore.test.js` or Web CI checks |

---

## 2. Root-Cause Diagnosis of Historical CI Errors Reported by Owner

Because remote GitHub Actions logs (`Run #4` and earlier) are `BLOCKED` (`HTTP 404`), these root causes are diagnosed against standard GitHub Actions / Android SDK semantics and the current local `.github/workflows/android-apk.yml`:

### A. `"Setup Deno" -> "Error: TypeError: terminated"`
- **Root Cause:** Likely belonged to a separate remote GitHub Actions workflow (e.g., Supabase Edge Function / Deno deploy workflow or `denoland/setup-deno` network download abort on runner) that is **not present** in the local Android workspace.
- **Impact on Android APK:** None. LIFE AI Android uses Gradle/Kotlin/Firebase, not Deno.

### B. Run #4: `"Invalid workflow file — Line: 77, Col: 13 — Unrecognized named-value: 'secrets'"`
- **Root Cause:** GitHub Actions **forbids** using `${{ secrets.* }}` inside step-level or job-level `if:` conditionals (the `secrets` context is not in scope during `if:` expression evaluation). Earlier workflow versions commonly failed with `if: ${{ secrets.KEYSTORE_BASE64 != '' }}` at step ~line 77.
- **Current Local Fix Status:** **ALREADY FIXED** in local `.github/workflows/android-apk.yml:101-108`, where `secrets.*` was moved into `env:` and checked inside bash `[ -n "$KEYSTORE_BASE64" ]`.

### C. `"Warning: Failed to find package 'tools' — sdkmanager failed with exit code 1"`
- **Root Cause:** Legacy Android CI templates invoked `sdkmanager "tools"`, which Google removed/deprecated in favor of `cmdline-tools` + `platform-tools` + `build-tools;37.0.0` + `platforms;android-37`.
- **Current Local Fix Status:** **ALREADY REMOVED** in local `.github/workflows/android-apk.yml:43-44` (zero occurrences of `sdkmanager "tools"` remain locally), though `"platforms;android-37.0"` should be cleaned up to `"platforms;android-37"` in Phase 03.

---

## 3. Recommended Phase 03 Workflow Hardening

1. Remove invalid `"platforms;android-37.0"` trial package and install `"platform-tools" "build-tools;37.0.0" "platforms;android-37"` directly (`android-apk.yml:43`).
2. Add an explicit pre-build check asserting `app/google-services.json` exists and contains `"package_name": "com.aistudio.lifeai.kxrqvn"`.
3. Verify `actions/upload-artifact` and test report uploads (`app/build/test-results/` and `lint-results-debug.html` on failure via `if: always()`) so CI failures are self-diagnosing without guesswork.
4. Sync verified local changes to `amarchandinaesaba-cmyk/LIFE-AI` `main` branch once authorized.
