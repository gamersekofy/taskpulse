# TaskPulse Code Map

## High-Level Repository Layout

```text
TaskPulse/
├── build.gradle.kts               # Top-level plugin declarations (AGP, Kotlin Compose, KSP, Secrets, Google Services)
├── settings.gradle.kts            # Includes :shared, :app, :wear
├── gradle.properties              # 4GB JVM heap, parallel builds, config cache, non-transitive R, missing google-services passthrough
├── gradle/libs.versions.toml      # Central version catalog
├── firebase.json                  # Named Firestore DB mapping & local emulator config (port 8085)
├── firebase-blueprint.json        # Canonical Firestore entity schema (Project, WorkItem)
├── firestore.rules                # Zero-trust per-user security rules & transition validation
├── firestore.test.js              # Firestore Rules unit tests (@firebase/rules-unit-testing)
├── metadata.json                  # AI Studio platform app metadata ("TaskPulse")
├── .env.example                   # Template for Secrets Gradle Plugin (all lines commented by default)
├── shared/                        # Pure Android library module shared by :app and :wear
├── app/                           # Phone, foldable, & tablet application + Glance widgets
├── wear/                          # Wear OS watch companion application
└── docs/                          # Project documentation
```

## Module Package Inventories

### 1. `:shared` (`shared/src/main/java/com/example/shared/`)

Package namespace: `com.example.shared` (`shared/build.gradle.kts`).

| File | Primary Symbols & Responsibility |
| :--- | :--- |
| `SharedModels.kt` | `SharedProject`, `SharedWorkItem`, `SharedPomodoroSlot`, `SharedPomodoroSnapshot`, `SharedPomodoroEngine` (timeline builder & phase/progress math) |
| `WearSyncContract.kt` | `WearSyncContract` (capabilities & DataLayer paths), `WearCommandType`, `WearSyncSnapshot`, `WearCommand`, `WearSyncCodec` (JSON serialization) |
| `OfflineNlpTaskParser.kt` | `OfflineNlpTaskParser`, `NlpParsedTask`, `NlpParseSource` — regex/keyword extraction for `#project`, priority, schedule, deadline, and Pomodoro durations |
| `SchedulingValidators.kt` | `SchedulingValidators`, `DeadlineWarning`, `SlotOverlapWarning` — deadline overrun & clock-slot overlap checks |
| `TodayProgressCalculator.kt` | `TodayProgressCalculator`, `TodayProgressSummary` — daily cohort filtering & completion/remaining/focused totals |
| `SharedTimeFormatting.kt` | `SharedTimeFormatting`, `SharedDeadlineUrgency`, `SharedDeadlineDisplay` — platform-independent date, window, countdown, and live chip formatting |
| `ProjectStatsCalculator.kt` | `ProjectStatsCalculator`, `SharedProjectStats`, `SharedFocusSelection` — per-project rollups and running/paused focus selection shared by both dashboards |
| `NlpProjectHeuristics.kt` | `NlpProjectHeuristics.isAcademicKeywordMatch` — coursework detection used to pick the `CLASS` project icon during quick capture |

**Tests (`shared/src/test/java/com/example/shared/`)**:
- `OfflineNlpTaskParserTest.kt`
- `SchedulingValidatorsTest.kt`
- `SharedPomodoroEngineTest.kt`
- `SharedTimeFormattingTest.kt`
- `TodayProgressCalculatorTest.kt`
- `WearSyncCodecRoundTripTest.kt` — exhaustive codec round-trip + field-count coverage guards
- `SessionTransitionsTest.kt` — start/pause/advance/complete/reopen transition rules
- `ProjectStatsCalculatorTest.kt` — dashboard rollups & focus selection
- `NlpProjectHeuristicsTest.kt` — coursework keyword detection

> `:shared`'s unit tests include a real `org.json:json` dependency (`libs.json`). Without it the
> Android framework's `org.json` stub is on the test classpath and every codec call throws
> "Method not mocked".

---

### 2. `:app` (`app/src/main/java/com/example/`)

Kotlin namespace: `com.example` | Application ID: `com.miaucorp.taskpulse` (`app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`).

| Package / File | Primary Symbols & Responsibility |
| :--- | :--- |
| `MainActivity.kt` | Edge-to-edge host activity, `NotificationHelper.ensureChannel`, intent actions (`ACTION_QUICK_CAPTURE`, `ACTION_NEW_WORK_ITEM`) |
| `auth/AuthScreen.kt` | `AuthScreen`, `attemptAutoSignIn`, `onGoogleSignInClicked`, `signOutUser` (Jetpack `CredentialManager` + Firebase Auth) |
| `data/Models.kt` | `UiState`, `Project`, `WorkItem`, `ProjectColor`, `ProjectIcon`, `WorkPriority`, `WorkStatus`, `PomodoroPhase`, `PomodoroSlot`, `PomodoroSnapshot`, `ProjectWithStats`, `.toShared()` |
| `data/TaskPulseRepository.kt` | Firestore realtime `snapshots()` observers, CRUD, atomic Pomodoro transitions (`runTransaction`), batch project deletion |
| `data/FirestoreErrorHandler.kt` | `OperationType`, `handleFirestoreError` — diagnostic logging & user-facing Firestore exception formatting |
| `settings/AppPreferencesStore.kt` | `AppPreferencesStore`, `UserPreferences` — DataStore `"taskpulse_settings"` for Pomodoro defaults, haptics, AI capture, alert toggles |
| `nlp/AiCoreTaskEnhancer.kt` | `AiCoreTaskEnhancer`, `AiCoreSupportStatus`, `AiCoreDiagnosticInfo` — hardware probe & Gemini Nano JSON refinement (`mlkit-genai-prompt`) |
| `liveupdates/WorkSessionForegroundService.kt` | `WorkSessionForegroundService` — `specialUse` foreground service ticking 1s, auto-advancing Pomodoro slots, updating widgets & Wear snapshot |
| `liveupdates/WorkSessionNotificationHelper.kt` | `WorkSessionNotificationHelper` — channels (`work_session_live`, `pomodoro_alerts`), API 36 `ProgressStyle` Live Updates vs `<36` compat notifications |
| `wearsync/PhoneWearSyncManager.kt` | `PhoneWearSyncManager` — pushes `WearSyncSnapshot` via `DataClient`, executes incoming `WearCommand` actions against Firestore |
| `wearsync/PhoneWearListenerService.kt` | `PhoneWearListenerService` — `WearableListenerService` handling `PATH_REQUEST_SYNC` and `PATH_COMMAND` |
| `ui/TaskPulseApp.kt` | `TaskPulseRootApp`, `AuthenticatedTaskPulse`, `PulseDestination`, `NavigationSuiteScaffoldLayout`, sheet/dialog orchestration |
| `ui/TaskPulseViewModel.kt` | `TaskPulseViewModel`, `DashboardData` — combines Firestore streams, hosts 1s ticker, executes mutations & quick-capture creation |
| `ui/AdaptiveLayoutState.kt` | `FocusAdaptiveMetrics`, `computeFocusAdaptiveMetrics` — IME-invariant breakpoint calculator for phone portrait/landscape vs tablet split |
| `ui/TimeFormatting.kt` | `TimeFormatting`, `DeadlineUrgency`, `DeadlineDisplay` — phone wrapper over `SharedTimeFormatting` |
| `ui/theme/Color.kt` | Light/dark cream-ink-coral-indigo-mint palettes & per-project accent hex tokens |
| `ui/theme/Type.kt` | `TaskPulseTypography` & custom styles (`FrauncesDisplayFamily`, `AntonioCondensedFamily`, `FredokaPlayfulFamily`, `JakartaBodyFamily`, `JetBrainsMonoFamily`) |
| `ui/theme/Theme.kt` | `TaskPulseTheme` (`MaterialExpressiveTheme`, dynamic color on API 31+, `MotionScheme.expressive()`) |
| `ui/components/ExpressiveComponents.kt` | `LiveSessionHeroCard`, `PomodoroTimelineStrip`, `LiveUpdateStatusChip`, `WorkItemExpressiveCard`, `ProjectAccentBadge`, `DeadlineBadge`, `EmptyStateCard` |
| `ui/components/ExpressiveMotion.kt` | `ExpressiveHaptics`, `LocalHapticsEnabled`, `rememberExpressiveHaptics`, `Modifier.bouncyPressScale` |
| `ui/screens/FocusScreen.kt` | `FocusScreen`, `FocusHeroSection`, `QuickCaptureCard`, `TodayProgressCard`, `DeadlineRadarCard` |
| `ui/screens/ProjectsScreen.kt` | `ProjectsScreen`, `ProjectsListPane`, `ProjectDetailPane`, `DeleteProjectExpressiveDialog` (canonical list-detail on wide displays) |
| `ui/screens/ScheduleScreen.kt` | `ScheduleScreen` — day buckets, time-scheduled vs day-only sorting, status filters |
| `ui/screens/SettingsScreen.kt` | `SettingsScreen`, `FocusDefaultsSubpage`, `AiCoreStatusSubpage` |
| `ui/sheets/EditorsAndDetailSheets.kt` | `ProjectEditorSheet`, `WorkItemEditorSheet`, `WorkItemDetailSheet`, `WorkItemDraft`, `DateTimePickerModal`, conflict/overlap banners |
| `widget/TaskPulseGlanceWidget.kt` | `TaskPulseGlanceWidget` — active focus/break timer (with native `Chronometer` `RemoteViews`) & Up Next queue |
| `widget/TaskPulseWidgetReceiver.kt` | `TaskPulseWidgetReceiver` (`GlanceAppWidgetReceiver`) |
| `widget/TodayAgendaGlanceWidget.kt` | `TodayAgendaGlanceWidget` + `TodayAgendaWidgetReceiver` |
| `widget/DeadlineRadarGlanceWidget.kt` | `DeadlineRadarGlanceWidget` + `DeadlineRadarWidgetReceiver` |
| `widget/QuickCaptureGlanceWidget.kt` | `QuickCaptureGlanceWidget` + `QuickCaptureWidgetReceiver` |
| `widget/TaskPulseWidgetActions.kt` | `RefreshWidgetAction`, `StartOrPauseWidgetAction`, `AdvancePhaseWidgetAction`, `CompleteItemWidgetAction` |
| `widget/WidgetSnapshotStore.kt` | `WidgetSnapshotStore`, `WidgetSnapshotCodec`, `TaskPulseWidgetState`, `WidgetFocusItemSnapshot` (`taskpulse_widget_snapshot` DataStore) |
| `widget/LockScreenWidgetSupport.kt` | `WidgetLockOptionsParser`, `FocusLockWidgetContent`, `TodayLockWidgetContent`, `DeadlinesLockWidgetContent` (`TINY_LOCK` / `SMALL_LOCK`) |
| `widget/WidgetPreviewCoordinator.kt` | `WidgetPreviewCoordinator` — API 35+ `setWidgetPreviews` registration with 45m cooldown |

**Tests (`app/src/test/java/com/example/`)**:
- `ExampleUnitTest.kt`
- `ExampleRobolectricTest.kt`
- `UiFixesAndSettingsTest.kt`
- `PomodoroEngineParityTest.kt` — asserts `:app`'s `WorkItem` engine matches `:shared`'s
- `WidgetSnapshotCodecTest.kt` — widget snapshot round-trip (Robolectric, for `android.util.Log`)

**Notable Resources (`app/src/main/res/`)**:
- `values/`: `strings.xml`, `colors.xml`, `dimens.xml`, `themes.xml`, `firebase_applet_config.xml`, `samsung_widget_attrs.xml`, `wear.xml` (`taskpulse_phone_app`)
- `xml/`: `task_pulse_widget_info.xml`, `today_agenda_widget_info.xml`, `deadline_radar_widget_info.xml`, `quick_capture_widget_info.xml`, `backup_rules.xml`, `data_extraction_rules.xml`
- `layout/`: 15 XML layouts — `widget_pomodoro_chronometer*.xml` (2), `widget_lock_tiny_*.xml` (3), `widget_lock_monotone_*.xml` (6), `widget_preview_*.xml` (4)
- `font/`: `antonio.ttf`, `bricolage_grotesque.ttf`, `fraunces.ttf`, `fredoka.ttf`, `instrument_serif.ttf`, `jetbrains_mono.ttf`, `plus_jakarta_sans.ttf`
- `drawable/` & `mipmap-anydpi-v26/`: launcher adaptive icons, `img_focus_hero.jpg`, `img_empty_tasks.jpg`, notification/tracker icons, `ic_widget_*` vectors, lock/preview shape XMLs

---

### 3. `:wear` (`wear/src/main/java/com/example/wear/`)

Kotlin namespace: `com.example.wear` | Application ID: `com.miaucorp.taskpulse` (`wear/build.gradle.kts`, `wear/src/main/AndroidManifest.xml`).

| Package / File | Primary Symbols & Responsibility |
| :--- | :--- |
| `WatchMainActivity.kt` | `WatchMainActivity`, `WatchAppRoot`, `WatchRoutes`, `AmbientLifecycleObserver`, `AppScaffold`, `SwipeDismissableNavHost`, `HorizontalPagerScaffold` |
| `auth/WatchAuthHelper.kt` | `WatchAuthHelper` — `CredentialManager` Google Sign-In on watch, sign-out, `RemoteActivityHelper.openOnPairedPhone` |
| `data/WatchModels.kt` | `FirestoreProjectDoc`, `FirestoreWorkItemDoc`, `WatchDashboardData`, `WatchProjectStats`, `SyncConnectionMode`, `WatchProjectColor`/`Icon`/`WorkPriority`/`WorkStatus` |
| `data/WatchFirestoreRepository.kt` | Direct Firestore client (`observeProjects`, `observeWorkItems`, CRUD, atomic Pomodoro transitions, batch delete) |
| `data/WatchLocalStore.kt` | `WatchLocalStore` — `SharedPreferences` (`taskpulse_wear_store`) caching `WearSyncSnapshot` and pending `WearCommand` queue |
| `data/WatchSyncCoordinator.kt` | `WatchSyncCoordinator` — singleton orchestrating direct Firestore vs phone DataLayer, optimistic updates, capability discovery & queue flush |
| `data/WatchWearListenerService.kt` | `WatchWearListenerService` — background `WearableListenerService` receiving `PATH_SNAPSHOT` data items & syncing foreground service |
| `liveupdates/WatchPomodoroForegroundService.kt` | `WatchPomodoroForegroundService` — `specialUse` foreground service refreshing notification every 15s & auto-advancing slots |
| `liveupdates/WatchPomodoroNotificationHelper.kt` | `WatchPomodoroNotificationHelper` — API 36 `ProgressStyle` Live Updates vs Wear OS 4–6 `OngoingActivity` + waveform haptic phase alerts |
| `ui/WatchViewModel.kt` | `WatchViewModel` — exposes `dashboardData`, `events`, 1s `tickerMillis`, and action delegates to `WatchSyncCoordinator` |
| `ui/theme/WatchTheme.kt` | `TaskPulseWearTheme` (dynamic watch scheme + OLED black), `WatchHaptics`, `WatchCountdownLargeStyle`, `WatchHeroSerifStyle` |
| `ui/components/WatchComponents.kt` | `rememberWatchTextInputLauncher` (`RemoteInput`), `WatchProjectBadge`, `WatchDeadlineChip`, `WatchPomodoroSlotStrip`, `WatchWorkItemCard`, `WatchDeleteConfirmDialog` |
| `ui/screens/WatchHomeScreens.kt` | `WatchFocusPage` (+ `ActivePomodoroHeroRing`, `WatchAmbientFocusOverlay`), `WatchProjectsPage`, `WatchSchedulePage` |
| `ui/screens/WatchDetailScreens.kt` | `WatchProjectDetailScreen`, `WatchWorkItemDetailScreen`, `WatchAccountSyncScreen` |
| `ui/screens/WatchEditorScreens.kt` | `WatchProjectEditorScreen`, `WatchWorkItemEditorScreen`, `PomodoroStepperSubScreen` |

**Tests (`wear/src/test/java/com/example/wear/`)**:
- `WearSyncCodecRobolectricTest.kt`

**Notable Resources (`wear/src/main/res/`)**:
- `values/`: `strings.xml`, `themes.xml`, `firebase_applet_config.xml`, `wear.xml` (`taskpulse_wear_app`)
- `font/`: same 7 `.ttf` fonts bundled locally as `:app`
- `drawable/` & `mipmap-anydpi-v26/`: watch launcher icons & notification/tracker icons

---

## Where Does X Live? (Quick Lookup)

| Need to Change or Debug... | Primary Files to Open |
| :--- | :--- |
| Pomodoro phase/slot/overtime calculation | `shared/.../SharedModels.kt` (`SharedPomodoroEngine`) — the only implementation; `app/.../data/Models.kt` just adapts it |
| Session start/pause/advance/complete/reopen rules | `shared/.../SharedModels.kt` (`SharedWorkItem.startedAt` / `pausedAt` / `advancedAt` / `completedAt` / `reopenedAt`) |
| Dashboard project rollups & focus selection | `shared/.../ProjectStatsCalculator.kt` |
| Deadline urgency thresholds & badge colors | `shared/.../SharedTimeFormatting.kt` (`SharedDeadlineUrgency`) + `app/.../ui/components/ExpressiveComponents.kt` |
| Natural-language Quick Capture parsing | `shared/.../OfflineNlpTaskParser.kt` & `app/.../nlp/AiCoreTaskEnhancer.kt` |
| Deadline / time-slot overlap validation | `shared/.../SchedulingValidators.kt` & `app/.../ui/sheets/EditorsAndDetailSheets.kt` |
| Today's progress metrics & cohort rules | `shared/.../TodayProgressCalculator.kt` |
| Phone Firestore schema / reads / mutations | `app/.../data/Models.kt`, `app/.../data/TaskPulseRepository.kt`, `firebase-blueprint.json`, `firestore.rules` |
| Google Sign-In flow (phone or watch) | `app/.../auth/AuthScreen.kt`, `wear/.../auth/WatchAuthHelper.kt` |
| Phone navigation & adaptive split layouts | `app/.../ui/TaskPulseApp.kt`, `app/.../ui/AdaptiveLayoutState.kt`, `app/.../ui/screens/ProjectsScreen.kt` |
| Phone live notification & auto-advance | `app/.../liveupdates/WorkSessionForegroundService.kt`, `app/.../liveupdates/WorkSessionNotificationHelper.kt` |
| Home widgets & Samsung lock/AOD widgets | `app/.../widget/TaskPulseGlanceWidget.kt`, `WidgetSnapshotStore.kt`, `LockScreenWidgetSupport.kt`, `TaskPulseWidgetActions.kt` |
| Watch-to-phone / Watch-to-cloud sync | `shared/.../WearSyncContract.kt`, `app/.../wearsync/PhoneWearSyncManager.kt`, `wear/.../data/WatchSyncCoordinator.kt`, `wear/.../data/WatchLocalStore.kt` |
| Watch UI screens & ambient timer overlay | `wear/.../WatchMainActivity.kt`, `wear/.../ui/screens/WatchHomeScreens.kt`, `WatchDetailScreens.kt`, `WatchEditorScreens.kt` |
| Build versions, signing keys, dependencies | `gradle/libs.versions.toml`, `app/build.gradle.kts`, `wear/build.gradle.kts`, `shared/build.gradle.kts` |
