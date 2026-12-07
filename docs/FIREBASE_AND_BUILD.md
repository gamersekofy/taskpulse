# Firebase Backend, Signing, Build & Tests

## Firebase Project & Named Database

- **Named Firestore Database ID**: `ai-studio-android-flowstat-58062aad-a218-4bca-a22e-cc1d0e59acd1`
  - Configured in `firebase.json`, `app/src/main/res/values/firebase_applet_config.xml`, and `wear/src/main/res/values/firebase_applet_config.xml`.
  - Both repositories initialize Firestore with `FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))` (never the `(default)` database).
- **Google Services JSON (`google-services.json`)**:
  - Required in **both** `app/google-services.json` and `wear/google-services.json` for Firebase Auth, Firestore, and `default_web_client_id` (used by Credential Manager Google Sign-In).
  - Both modules enable `MissingGoogleServicesStrategy.WARN` (`googleServices.missing.passthrough=true` in `gradle.properties`) so Gradle builds succeed even when `google-services.json` is omitted, though auth fails at runtime without it.
- **No Anonymous Auth**: Authentication exclusively uses **Google Sign-In** via Jetpack `CredentialManager` (`GetSignInWithGoogleOption` / `GetGoogleIdOption`) in `app/.../auth/AuthScreen.kt` and `wear/.../auth/WatchAuthHelper.kt`.

---

## Firestore Schema & Security Rules

Defined in `firebase-blueprint.json` and enforced strictly in `firestore.rules`.

### Collections
- `/users/{userId}/projects/{projectId}`
  - Fields: `userId`, `name` (1–60), `description` (0–300), `colorKey` (`CORAL|INDIGO|MINT|AMBER|BERRY|SKY`), `iconKey` (`ROCKET|PALETTE|CODE|BOOK|BOLT|HEART|CLASS`), `deadlineMillis` (`>= 0`), `archived` (`bool`), `createdAt`, `updatedAt` (`@ServerTimestamp`).
- `/users/{userId}/workItems/{workItemId}`
  - Fields: `userId`, `projectId` (must reference an existing `/projects/{projectId}` doc under the same user on create or reparent), `title` (1–100), `notes` (0–500), `priority` (`LOW|MEDIUM|HIGH`), `status` (`TODO|IN_PROGRESS|PAUSED|DONE`), `scheduledStartMillis` (`>= 0`), `scheduleHasTime` (`bool`, optional for legacy docs), `projectedDurationMinutes` (1–1440), `deadlineMillis` (`>= 0`), `progressPercent` (0–100), `elapsedSeconds` (`0..8640000`), `sessionStartedAtMillis` (`>= 0`), Pomodoro config (`pomodoroWorkMinutes` 1–120, `pomodoroBreakMinutes` 1–60, `pomodoroWorkPeriods` 1–12, `pomodoroBreakCount` 0–12, `pomodoroPhase` `WORK|BREAK`, `currentPeriodIndex` 1–12, `phaseElapsedSeconds` 0–86400 — marked optional in `isValidWorkItem` for v1 backward compatibility), `createdAt`, `updatedAt`.

### Security Rules Highlights (`firestore.rules`)
- **Zero-Trust Default**: `match /{document=**} { allow read, write: if false; }`.
- **Owner-Only Access**: `isOwner(userId)` requires `request.auth != null && request.auth.uid == userId`; all document IDs must match `^[a-zA-Z0-9_\-]+$` (1–128 chars).
- **Create Key Whitelisting**: Uses strict `hasAll` + `hasOnly` checks; server timestamps must be `<= request.time`.
- **Explicit Update State Machine** (enforcing immutability of `userId` and `createdAt`):
  - **Projects**: Either edit details (`name`, `description`, `colorKey`, `iconKey`, `deadlineMillis`, `updatedAt`) or toggle archive (`archived`, `updatedAt`).
  - **Work Items** (3 mutually exclusive `update` branches):
    1. *Edit details/schedule/Pomodoro config* — allowed only when `existing().status != 'DONE'`, verifying `exists(...)` on `incoming().projectId`.
    2. *Live Pomodoro session transition / progress scrub* — allowed only when `existing().status != 'DONE'`, touching only `status`, `progressPercent`, `elapsedSeconds`, `sessionStartedAtMillis`, `pomodoroPhase`, `currentPeriodIndex`, `phaseElapsedSeconds`, `updatedAt`.
    3. *Reopen* — allowed only when `existing().status == 'DONE' && incoming().status == 'TODO'`, resetting live session keys.
- **Note on Repository Batching**: Deleting a project executes a `WriteBatch` deleting child `workItems` and the parent `project`; starting a new session while another is running atomically pauses the prior item and starts the target item in one `WriteBatch`. `advancePomodoroPhase` uses `db.runTransaction` to guard against concurrent phone/watch/service advances on the same `(pomodoroPhase, currentPeriodIndex)`.

---

## Gradle Configuration, Signing & Secrets

- **Version Catalog (`gradle/libs.versions.toml`)**: Manages AGP `9.1.1`, Kotlin `2.4.21`, KSP `2.3.5`, Compose BOM `2025.09.00`, Firebase BOM `35.1.0`, Wear Compose `1.5.5`, Glance `1.2.0`, ML Kit GenAI Prompt `1.0.0-beta2`, Robolectric `4.16.1`.
- **Application IDs & Versioning**:
  - `:app`: `applicationId = "com.miaucorp.taskpulse"`, `namespace = "com.example"`, `versionCode = 10`, `versionName = "10.0"`, `minSdk = 24`.
  - `:wear`: `applicationId = "com.miaucorp.taskpulse"`, `namespace = "com.example.wear"`, `versionCode = 360010004`, `versionName = "4.0-wear"`, `minSdk = 30`.
- **Manifest Override (`app/src/main/AndroidManifest.xml`)**: `<uses-sdk tools:overrideLibrary="com.google.mlkit.genai.prompt,com.google.mlkit.genai.common" />` allows `minSdk = 24` even though AICore runtime checks guard on `Build.VERSION.SDK_INT >= Build.VERSION_CODES.O`.
- **Signing Configs** (identical in `app/build.gradle.kts` & `wear/build.gradle.kts` — do not alter for AI Studio compatibility):
  - `debugConfig`: `${rootDir}/debug.keystore`, store/key password `"android"`, alias `"androiddebugkey"`.
  - `release`: `KEYSTORE_PATH` env var or `${rootDir}/my-upload-key.jks`, alias `"upload"`, `STORE_PASSWORD` & `KEY_PASSWORD` env vars.
  - Because Play Services Wearable checks package name + signing certificate signatures, companion sync only works when `:app` and `:wear` are signed with the same debug or Play App Signing key.
- **Secrets Plugin (`app/build.gradle.kts`)**: Reads `.env` / `.env.example` (presently empty/commented; `BuildConfig.GEMINI_API_KEY` is unused—smart capture runs locally via ML Kit GenAI Prompt/AICore).

---

## Testing Guide

| Suite | Location | Command | Notes |
| :--- | :--- | :--- | :--- |
| `:shared` JVM Unit Tests | `shared/src/test/java/com/example/shared/` | `gradle :shared:testDebugUnitTest` | Fast & offline-safe; covers `OfflineNlpTaskParser`, `SchedulingValidators`, `SharedPomodoroEngine`, `SharedTimeFormatting`, `TodayProgressCalculator`. |
| `:app` Unit & Robolectric Tests | `app/src/test/java/com/example/` | `gradle :app:testDebugUnitTest` | Covers `ExampleUnitTest`, `ExampleRobolectricTest` (models/Pomodoro/lock-screen parser/widget state), `UiFixesAndSettingsTest`. Requires network on first run to fetch Robolectric `android-all` jars. |
| `:wear` Robolectric Tests | `wear/src/test/java/com/example/wear/` | `gradle :wear:testDebugUnitTest` | `WearSyncCodecRobolectricTest` verifies `WearSyncCodec` & `WearSyncSnapshot`/`WearCommand` round-tripping. Requires Robolectric runtime jars on first run. |
| Firestore Rules Tests | `firestore.test.js` | Firebase Emulator (`127.0.0.1:8085`) + Node test runner | Verifies zero-trust isolation, update transition branches, legacy doc compatibility, and validation limits against `firestore.rules`. |

> **Container Sandbox Note**: In offline build environments (without Maven Central access), `gradle :shared:testDebugUnitTest` and `gradle :shared:compileDebugKotlin :app:compileDebugKotlin :wear:compileDebugKotlin` succeed, whereas `:app:testDebugUnitTest` / `:wear:testDebugUnitTest` only run cleanly after Robolectric's Android framework jars are cached.
