# TaskPulse Documentation

TaskPulse is a multi-module Android productivity suite built with **Kotlin** and **Jetpack Compose** across phone/tablet (`:app`), Wear OS (`:wear`), and shared domain logic (`:shared`), backed by **Firebase Authentication** (Google Sign-In) and **Cloud Firestore**.

## Feature Overview

- **Project & Work Item Management**: Projects with accent colors, icons, and deadlines; work items with priority, scheduled start (`scheduleHasTime` clock-time or day-only anchors), hard deadlines, notes, and custom multi-block Pomodoro schedules.
- **Live Pomodoro Execution**: Multi-slot work/break timelines with live countdowns, overtime tracking, auto-advance alerts, and **Android 16 (API 36) Live Updates** (`Notification.ProgressStyle` + promoted ongoing chips) with graceful `<36` fallbacks.
- **Smart Quick Capture**: Instant offline rule-based natural-language parsing (`#project`, priorities, dates/times, deadlines, `3x25m` / duration blocks) optionally refined on-device by **Android AICore / Gemini Nano** (`mlkit-genai-prompt`).
- **Home & Lock Screen Widgets**: Four **Jetpack Glance** app widgets (Focus Hero, Today Agenda, Deadline Radar, Quick Capture) plus Samsung One UI lock-screen & AOD tiny/small variants.
- **Wear OS Companion**: Independent + phone-bridged Wear OS Compose Material 3 app with ambient mode, rotary input, `OngoingActivity` / Live Updates, and hybrid Firebase + Wearable DataLayer sync.

## Stack & Target Versions

| Area | Configuration |
| :--- | :--- |
| Application ID | `com.miaucorp.taskpulse` (`:app` and `:wear`) |
| Android SDK | `compileSdk = 36` (`minorApiLevel = 1`), `targetSdk = 36`, `minSdk = 24` (`:app` / `:shared`), `minSdk = 30` (`:wear`) |
| Toolchain | AGP `9.5.3`, Kotlin `2.4.21`, KSP `2.3.6`, Java 11 bytecode |
| Phone UI | Compose BOM `2025.09.00`, Material 3 `1.5.0-alpha08`, `NavigationSuite`, Adaptive `1.2.0`, Glance `1.2.0` |
| Watch UI | Wear Compose Material 3 / Foundation / Navigation `1.5.5`, Wear Ongoing `1.1.0`, Play Services Wearable `19.0.0` |
| Backend & Auth | Firebase BOM `35.1.0` (Firestore + Auth), Jetpack Credential Manager `1.5.0` (Google ID) |
| Named Firestore DB | `ai-studio-android-flowstat-58062aad-a218-4bca-a22e-cc1d0e59acd1` |

> `gradle/libs.versions.toml` is the authoritative source for every version above. This table is a convenience summary and historically drifted from the catalog — check the catalog when in doubt.

## Getting Started

This repository does **not** ship `google-services.json`. You must supply your own before the
app can authenticate or reach Firestore.

1. **Create/select a Firebase project** at <https://console.firebase.google.com>.
2. **Register an Android app** with the package name `com.miaucorp.taskpulse`.
3. **Enable** Authentication → Google, and create a Cloud Firestore database.
4. **Download `google-services.json`** and place a copy in **both**:
   - `app/google-services.json`
   - `wear/google-services.json`
5. **Point the app at your Firestore database.** The repository is configured for a specific
   named database. Update the `firestore_database_id` string in:
   - `app/src/main/res/values/firebase_applet_config.xml`
   - `wear/src/main/res/values/firebase_applet_config.xml`
   and the `firestore` block in `firebase.json`.
6. **Build.** Both modules use `MissingGoogleServicesStrategy.WARN`, so the project compiles even
   without the JSON file — but sign-in and Firestore will fail at runtime until it is present.

> [!NOTE]
> `google-services.json`, `.env*`, `*.jks`/`*.keystore` and build output are gitignored. Never commit
> them. If you need a Gemini API key, copy `.env.example`-style variables into a local `.env`
> (the Secrets Gradle Plugin reads it); the key is not required for smart capture, which runs
> on-device via ML Kit GenAI.

## Documentation Index

| Document | Scope |
| :--- | :--- |
| [CODE_MAP.md](CODE_MAP.md) | Complete module/file tree, package breakdown, and "Where does X live?" lookup index |
| [ARCHITECTURE_AND_SHARED.md](ARCHITECTURE_AND_SHARED.md) | Module dependencies, `:shared` domain models, Pomodoro math, Today cohort rules, validators, and NLP/AICore pipeline |
| [PHONE_APP.md](PHONE_APP.md) | `:app` navigation, adaptive phone/tablet layouts, M3 Expressive theme, DataStore prefs, Live Updates, and Glance widgets |
| [WEAR_APP_AND_SYNC.md](WEAR_APP_AND_SYNC.md) | `:wear` Wear Compose M3 UI, ambient mode, foreground service, hybrid Cloud + DataLayer sync, and known sync quirks |
| [FIREBASE_AND_BUILD.md](FIREBASE_AND_BUILD.md) | Firestore schema, `firestore.rules`, Google Sign-In, signing configs, Gradle setup, and test suites |
| [TASKPULSE_14_RELEASE_GUIDE.md](TASKPULSE_14_RELEASE_GUIDE.md) | Phase 1 (`14.0`) implemented features & numbered testing checklist, plus approved Phase 2 (`14.1`) planned spec & draft checks |

## Developer & Agent Quickstart

1. **Firebase Configuration**: Supply your own `app/google-services.json` and `wear/google-services.json` (see *Getting Started* above) for Google Sign-In (`default_web_client_id`) and Firestore. Both modules configure `MissingGoogleServicesStrategy.WARN`, so compilation succeeds without them, while runtime auth fails.
2. **Shared Signing Keys**: Companion Wearable DataLayer communication requires `:app` and `:wear` to share both `applicationId` (`com.miaucorp.taskpulse`) and the signing certificate. Debug builds expect `${rootDir}/debug.keystore` (`androiddebugkey` / `android`).
3. **Compile & Test Commands** (use system `gradle`, or `./gradlew` locally):
   - Compile all Kotlin sources: `gradle :shared:compileDebugKotlin :app:compileDebugKotlin :wear:compileDebugKotlin`
   - Run pure JVM shared unit tests (fast, offline-safe): `gradle :shared:testDebugUnitTest`
   - Run phone/watch Robolectric tests (requires Maven Central access for Robolectric runtime jars): `gradle :app:testDebugUnitTest :wear:testDebugUnitTest`
   - Run Firestore security rules tests (requires Firebase Emulator): see `firestore.test.js` in [FIREBASE_AND_BUILD.md](FIREBASE_AND_BUILD.md)

## Verified Areas & Rough Edges to Keep in Mind

Future debugging passes—especially on Wear OS—should keep these verified codebase behaviors in mind:

- **Duplicate Model Layers**: `:app` maintains Firestore-annotated `Project` / `WorkItem` models in `app/src/main/java/com/example/data/Models.kt` alongside `:shared`'s `SharedProject` / `SharedWorkItem`, whereas `:wear` binds directly to `:shared` models via thin DTOs (`FirestoreProjectDoc` / `FirestoreWorkItemDoc`). Field additions must be mirrored across both model sets, DataLayer codecs, repositories, and `firestore.rules`.
  - **Already deduplicated (do not re-copy these)**: all Pomodoro math (`WorkItem` delegates to `SharedPomodoroEngine`), session state transitions (`startedAt`/`pausedAt`/`advancedAt`/`completedAt`/`reopenedAt` on `SharedWorkItem`), dashboard stat rollups (`ProjectStatsCalculator`), deadline urgency formatting (`SharedTimeFormatting` / `SharedDeadlineUrgency`), and the quick-capture icon heuristic (`NlpProjectHeuristics`). Reuse these rather than reimplementing them per module.
  - **Guarded by tests**: `PomodoroEngineParityTest` asserts the `:app` and `:shared` engines agree; `WearSyncCodecRoundTripTest` and `WidgetSnapshotCodecTest` assert every model field survives encode/decode and fail if a model gains a field the codec does not handle.
- **Asymmetric Wear Auth & Queue Routing**:
  - When the watch is **not** signed into Firebase (`PHONE_BRIDGED`), mutations mutate `WatchLocalStore` optimistically and send a `WearCommand` over `MessageClient` to `PhoneWearListenerService` -> `PhoneWearSyncManager`. If the phone has no active `Firebase.auth.currentUser`, incoming watch commands are dropped silently.
  - When the watch **is** signed into Firebase (`DIRECT_CLOUD` / `HYBRID_CLOUD_AND_PHONE`), failed Firestore writes fall back to `enqueueOrWarn()`, queueing a `WearCommand` into the phone DataLayer queue rather than retrying direct Firestore later.
- **Watch Service Sync via Intent Extras**: `WatchPomodoroForegroundService` reconstructs an active `SharedWorkItem` snapshot from `Intent` extras (`WatchMainActivity` `LaunchedEffect` and `WatchWearListenerService`) rather than observing `WatchSyncCoordinator.dashboardData` directly; if another device edits the active item's title or config without changing the `LaunchedEffect` keys, the foreground notification keeps its prior snapshot until the next sync trigger.
- **Paired Phone Deep Link**: `WatchAuthHelper.openOnPairedPhone()` launches `market://details?id=com.miaucorp.taskpulse` via `RemoteActivityHelper`, which only resolves on devices where the app listing is published on Google Play (not on sideloaded debug builds without a Play Store listing).
