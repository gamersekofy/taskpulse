# Phone & Tablet App (`:app`)

The `:app` module (`com.example` source namespace, `com.miaucorp.taskpulse` application ID) delivers the primary mobile/tablet experience, Live Updates service, settings, and four Jetpack Glance widgets.

---

## Entry Point & Authentication Flow

1. **`MainActivity`** (`app/.../MainActivity.kt`):
   - Calls `enableEdgeToEdge` with transparent status/navigation bars and disables navigation bar contrast enforcement on API 29+.
   - Ensures notification channels (`WorkSessionNotificationHelper.ensureChannel`) and captures widget launch intents (`ACTION_QUICK_CAPTURE`, `ACTION_NEW_WORK_ITEM`) in `onCreate` and `onNewIntent`.
2. **`TaskPulseRootApp` & `AuthScreen`** (`ui/TaskPulseApp.kt`, `auth/AuthScreen.kt`):
   - Listens to `Firebase.auth` via `FirebaseAuth.AuthStateListener`.
   - When signed out, stops `WorkSessionForegroundService`, clears `WidgetSnapshotStore` and `PhoneWearSyncManager` (`clearSignedOut`), and renders `AuthScreen`.
   - `AuthScreen` attempts silent sign-in (`attemptAutoSignIn` using `GetGoogleIdOption` with `setFilterByAuthorizedAccounts(true)`) on mount, or interactive Google Sign-In (`GetSignInWithGoogleOption`) using `default_web_client_id` + `Firebase.auth.signInWithCredential`.
   - Signing out (`signOutUser`) clears Credential Manager state inside `NonCancellable` and signs out of Firebase Auth.

---

## Navigation, State & Adaptive Layouts

When authenticated, `AuthenticatedTaskPulse` keys a `TaskPulseViewModel` by `user.uid` (injected with `FirebaseFirestore.getInstance(databaseId)`).

### State & Side Effects (`TaskPulseViewModel` & `TaskPulseApp`)
- `dashboardState`: Combines `observeProjects(uid)` and `observeWorkItems(uid)` via `WhileSubscribed(5000ms)` into `UiState<DashboardData>`, tracking `activeRunningItem` and `pausedItem`.
- `tickerMillis`: Emits `System.currentTimeMillis()` every `1000ms` while subscribed.
- Whenever `dashboardState` succeeds, a `LaunchedEffect` pushes updated snapshots on `Dispatchers.IO` to both **`WidgetSnapshotStore.syncFromDashboard`** and **`PhoneWearSyncManager.publishSnapshot`**.
- Another `LaunchedEffect` monitors `activeRunningItem` fields and starts/updates `WorkSessionForegroundService` (if `POST_NOTIFICATIONS` is granted) or stops it when no item is `IN_PROGRESS`.

### Adaptive Navigation & Breakpoints
- **Navigation Chrome (`NavigationSuiteScaffoldLayout`)**: Switches between bottom `NavigationBar` (phone portrait) and left `NavigationRail` (`useNavRail = isLandscape || windowWidthAtLeastMedium`) for `PulseDestination`:
  - `FOCUS` (`FocusScreen`)
  - `PROJECTS` (`ProjectsScreen`)
  - `SCHEDULE` (`ScheduleScreen`)
- **IME-Invariant Focus Layout (`AdaptiveLayoutState.kt`)**:
  `computeFocusAdaptiveMetrics(...)` intentionally avoids `containerMaxHeightDp` so an open soft keyboard (IME) while typing in `QuickCaptureCard` does not falsely collapse a tablet split view or flip a portrait phone into landscape layout. Tablet split requires `(containerMaxWidthDp >= 720 || widthExpanded) && (smallestScreenWidthDp >= 600 || (heightMedium && screenHeightDp >= 500))`.
- **Canonical List-Detail (`ProjectsScreen.kt`)**: Displays `ProjectsListPane` and `ProjectDetailPane` side-by-side on medium/expanded widths, or navigates between list and detail with `BackHandler` on compact screens.
- **Settings (`SettingsScreen.kt`)**: Overlay screen managed via `showSettings` state with three internal subpages (`MAIN`, `FOCUS_DEFAULTS`, `AICORE_STATUS`) and hardware `BackHandler`.
- **Sheets (`EditorsAndDetailSheets.kt`)**: `ProjectEditorSheet`, `WorkItemEditorSheet` (Pomodoro steppers, `DateTimePickerModal`, deadline/overlap warnings), and `WorkItemDetailSheet` (live progress scrubber + Pomodoro timeline controls).

---

## Material 3 Expressive Theme & Motion

- **`Theme.kt`**: Wraps content in `MaterialExpressiveTheme` using `MotionScheme.expressive()`, `TaskPulseShapes` (`10dp`–`36dp` rounded corners), and dynamic color schemes on Android 12+ (`API 31+`) with custom warm cream/coral/indigo/mint (`ExpressiveLightColorScheme`) and deep violet-slate (`ExpressiveDarkColorScheme`) fallbacks in `Color.kt`.
- **`Type.kt` (`res/font/*.ttf`)**: Bundles 7 local fonts:
  - `Fraunces` (`EditorialItalicFamily` for hero/display/headline typography)
  - `Antonio` (`AntonioCondensedFamily` tabular numerals `tnum` for countdowns/stats)
  - `Fredoka` (`FredokaPlayfulFamily` for titles/button labels)
  - `Plus Jakarta Sans` (`JakartaBodyFamily` for body/captions)
  - `JetBrains Mono` (`JetBrainsMonoFamily` for `MonoBadgeStyle`)
  - (`bricolage_grotesque.ttf` & `instrument_serif.ttf` are also bundled in `res/font/`.)
- **`ExpressiveMotion.kt` & `ExpressiveComponents.kt`**: Provides `Modifier.bouncyPressScale`, `LocalHapticsEnabled` + `ExpressiveHaptics`, `LiveSessionHeroCard`, `PomodoroTimelineStrip`, `LiveUpdateStatusChip`, and `WorkItemExpressiveCard` (with mouse/stylus secondary-click context menu support via `consumeSecondaryClickForContextMenu`).

---

## Preferences (`AppPreferencesStore`)

Stored in Jetpack Preferences DataStore (`"taskpulse_settings"`):

| Key (`UserPreferences`) | Default | Valid Range |
| :--- | :--- | :--- |
| `defaultWorkMinutes` | `25` | `5..90` |
| `defaultBreakMinutes` | `5` | `1..30` |
| `defaultWorkPeriods` | `2` | `1..12` |
| `hapticsEnabled` | `true` | `Boolean` |
| `smartCaptureAiEnabled` | `true` | `Boolean` |
| `liveUpdateAlertsEnabled` | `true` | `Boolean` |

---

## Foreground Service & Android Live Updates

Defined in `app/.../liveupdates/`:

1. **`WorkSessionForegroundService`** (`foregroundServiceType="specialUse"`):
   - Synced via `ACTION_SYNC_SESSION` intent extras from `TaskPulseApp` or Glance widget actions.
   - Ticks every `1000ms` to:
     - Trigger once-per-phase "ending soon" alerts (`<= 60s` remaining if phase `>= 180s`, else `<= 15s`) when `liveUpdateAlertsEnabled` is true.
     - Automatically call `repository.advancePomodoroPhase(..., autoContinue = true)` when `phaseRemainingSeconds == 0`, send transition alerts, and refresh both `WidgetSnapshotStore` and `PhoneWearSyncManager`.
     - Rebuild and notify `NOTIFICATION_ID` (`4107`).
   - Handles notification action buttons (`ACTION_PAUSE_SESSION`, `ACTION_NEXT_PHASE`, `ACTION_COMPLETE_SESSION`) directly in the service.
2. **`WorkSessionNotificationHelper`**:
   - Creates two channels: `work_session_live` (silent `IMPORTANCE_DEFAULT`) and `pomodoro_alerts` (`IMPORTANCE_HIGH` with vibration).
   - **Android 16+ (`API >= 36`)**: Uses `Notification.Builder` with `Notification.ProgressStyle` (color-coded `Segment` blocks for work/break slots + `Point` markers for rest transitions + `ic_tracker_pulse`), `setRequestPromotedOngoing(true)`, `setShortCriticalText(...)` status-bar pill, and `CATEGORY_PROGRESS`. Checks promotion status via `NotificationManager.canPostPromotedNotifications()`.
   - **Android `< 36`**: Falls back to `NotificationCompat.Builder` with a running chronometer (`setUsesChronometer(true)`, `setChronometerCountDown`) and `setProgress(1000, overallThousand, false)`.

---

## Jetpack Glance Widgets & Lock Screen Support

Four widgets share a single local state snapshot stored as JSON in DataStore `"taskpulse_widget_snapshot"` (`WidgetSnapshotStore.kt`), kept up to date by `TaskPulseApp`, `WorkSessionForegroundService`, and widget `ActionCallback`s:

| Widget & Receiver | `xml/*_info.xml` | Capabilities & Behavior |
| :--- | :--- | :--- |
| `TaskPulseGlanceWidget` / `TaskPulseWidgetReceiver` | `task_pulse_widget_info.xml` | Hero Pomodoro card, Up Next `LazyColumn` on large size, interactive Pause/Resume/Next/Complete buttons, Home + Keyguard/AOD |
| `TodayAgendaGlanceWidget` / `TodayAgendaWidgetReceiver` | `today_agenda_widget_info.xml` | Today's progress ratio & scheduled/due cohort list with per-row Start/Pause button, Home + Keyguard/AOD |
| `DeadlineRadarGlanceWidget` / `DeadlineRadarWidgetReceiver` | `deadline_radar_widget_info.xml` | Sorted upcoming/overdue deadlines with urgency badges & focus triggers, Home + Keyguard/AOD |
| `QuickCaptureGlanceWidget` / `QuickCaptureWidgetReceiver` | `quick_capture_widget_info.xml` | Strip/card launcher firing `MainActivity.ACTION_QUICK_CAPTURE` or `ACTION_NEW_WORK_ITEM` |

- **Smooth Countdown in Launcher**: While a session is running (`hero.isRunning && remainingSeconds > 0L` and not preview), `TaskPulseGlanceWidget` swaps in native Android `RemoteViews` (`R.layout.widget_pomodoro_chronometer` / `_compact`) configured with `setChronometer` + `setChronometerCountDown(true)` so seconds tick without waking Glance every second.
- **Lock Screen & Samsung One UI Support (`LockScreenWidgetSupport.kt`, `samsung_widget_attrs.xml`)**:
  - `WidgetLockOptionsParser` inspects `AppWidgetManager.OPTION_APPWIDGET_HOST_CATEGORY` (`WIDGET_CATEGORY_KEYGUARD`), Samsung host bundle keys (`sem_is_lockscreen`, `sem_is_aod`, `sem_is_monotone`, `targetHost`, `widgetStyle`), and `DpSize` bounds to select `TINY_LOCK`, `SMALL_LOCK`, or `HOME_REGULAR`, plus monochrome AOD styling (`isMonotone`).
  - `samsung_widget_attrs.xml` defines One UI widget XML attributes (`targetHost`, `widgetStyle`, `monotoneInitialLayoutTiny`, `monotoneInitialLayoutSmall`, etc.) referenced by the lock/AOD XML layouts in `res/layout/`.
- **API 35+ Generated Previews (`WidgetPreviewCoordinator.kt`)**: Calls `GlanceAppWidgetManager.setWidgetPreviews(...)` on startup with a 45-minute cooldown and schema version (`PREVIEW_SCHEMA_VERSION = 3`) in DataStore `"taskpulse_widget_previews"`.
