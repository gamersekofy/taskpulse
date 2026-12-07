# Wear OS App (`:wear`) & Cross-Device Sync

The `:wear` module (`com.example.wear` Kotlin namespace) targets Wear OS (`minSdk = 30`, `compileSdk = 36`) and shares the exact same `applicationId` (`com.miaucorp.taskpulse`) and signing certificates as `:app` so Google Play Services Wearable DataLayer and Play Console multi-form-factor distribution work seamlessly.

`wear/src/main/AndroidManifest.xml` declares `<uses-feature android:name="android.hardware.type.watch" />` and `<meta-data android:name="com.google.android.wearable.standalone" android:value="true" />`.

---

## Watch UI, Navigation & Ambient Mode

- **Host & Pager (`WatchMainActivity.kt`)**:
  - Wraps navigation in `TaskPulseWearTheme` (`androidx.wear.compose.material3.MaterialTheme` with `dynamicColorScheme(context)` + forced OLED `Color.Black` background and `MotionScheme.expressive()`).
  - Uses `AppScaffold` (with curved `TimeText`, hidden in ambient mode when an active session overlay is shown) and `SwipeDismissableNavHost`.
  - Root destination `home` renders a 3-page `HorizontalPagerScaffold` + `HorizontalPager` with rotary crown snapping (`RotaryScrollableDefaults.snapBehavior`) and `AnimatedPage`:
    - **Page 0 — `WatchFocusPage`**: Active session hero with `SegmentedCircularProgressIndicator`, Pomodoro slot indicators (`WatchPomodoroSlotStrip`), Play/Pause/Next/Complete buttons, Up Next & Recent Done lists (`TransformingLazyColumn`).
    - **Page 1 — `WatchProjectsPage`**: Sync status header (`WatchSyncStatusPillCard`) + project cards with completion fraction & deadline chips.
    - **Page 2 — `WatchSchedulePage`**: Active, scheduled, unscheduled, and done work items.
- **Detail, Account & Editor Routes (`WatchRoutes`)**:
  - `project/{projectId}` -> `WatchProjectDetailScreen`
  - `item/{itemId}` -> `WatchWorkItemDetailScreen` (start/pause/advance/complete/reopen/postpone +1d/duplicate/progress scrubber/delete)
  - `edit_project?projectId=...` -> `WatchProjectEditorScreen`
  - `edit_item?itemId=...&projectId=...` -> `WatchWorkItemEditorScreen` + `PomodoroStepperSubScreen`
  - `account` -> `WatchAccountSyncScreen` (watch Google Sign-In, manual phone sync trigger, "Open on phone", notification permission prompt)
- **Ambient Mode**: `WatchMainActivity` registers `AmbientLifecycleObserver`. When `isAmbient == true` and a session is running, `WatchFocusPage` switches to `WatchAmbientFocusOverlay`, updating once per minute via `onUpdateAmbient()` to save OLED battery.
- **Text Entry (`WatchComponents.kt`)**: `rememberWatchTextInputLauncher()` uses `RemoteInputIntentHelper.createActionRemoteInputIntent()` + `RemoteInput` for voice/keyboard input directly on the watch.

---

## Watch Foreground Service & Live Notifications

- **`WatchPomodoroForegroundService`** (`foregroundServiceType="specialUse"`):
  - Driven via `syncActiveSession(context, item, projectName)` from both `WatchAppRoot`'s `LaunchedEffect` and background `WatchWearListenerService`.
  - Refreshes the persistent notification **every 15 seconds** (plus immediately on phase transitions) to conserve watch battery, relying on native `Chronometer` / Wear `Status.TimerPart` for per-second ticks.
  - Emits "ending soon" and phase-transition notifications on `wear_pomodoro_alerts` paired with a custom double-pulse vibration waveform (`pulsePhaseTransitionHaptic`).
  - Auto-advances expired Pomodoro slots via `coordinator.advancePhase(item)` even while the UI is backgrounded.
- **`WatchPomodoroNotificationHelper`**:
  - **Wear OS 7+ (`API >= 36`)**: Uses `Notification.ProgressStyle` with work/break segments, rest `Point` markers, `ic_tracker_pulse`, `setRequestPromotedOngoing(true)`, and `setShortCriticalText(...)`.
  - **Wear OS 4–6 (`API < 36`)**: Builds an `OngoingActivity` (`androidx.wear.ongoing`) attaching `Status.TimerPart` (or `Status.StopwatchPart` during overtime) and `#phase# • #time#` templates for the watch face & Recents launcher.

---

## Hybrid Sync Architecture (Cloud + Phone DataLayer)

TaskPulse supports standalone cloud usage on LTE/Wi-Fi watches **and** phone-tethered Bluetooth usage without requiring watch sign-in:

```text
  ┌─────────────────────────┐          Wearable DataLayer           ┌─────────────────────────┐
  │       Phone (:app)      │                                       │      Watch (:wear)      │
  │                         │  DataClient PUT /taskpulse/snapshot   │                         │
  │  TaskPulseApp           ├──────────────────────────────────────►│ WatchWearListenerService│
  │  WorkSessionFGS         │                                       │ WatchSyncCoordinator    │
  │  PhoneWearSyncManager   │  MessageClient /taskpulse/command     │                         │
  │  PhoneWearListenerSvc   │◄──────────────────────────────────────┤   (if no watch auth or  │
  └────────────┬────────────┘             & /request_sync           │    direct write fails)  │
               │                                                    └────────────┬────────────┘
               ▼                                                                 │
        ┌────────────────────────────────────────────────────────────────────────┘
        │  Direct Firestore (when WatchAuthHelper signs user in on Watch)
        ▼
  ┌──────────────────────────────────────────────────────────────────────────────┐
  │            Cloud Firestore (/users/{uid}/projects & workItems)               │
  └──────────────────────────────────────────────────────────────────────────────┘
```

### Sync Modes (`SyncConnectionMode` in `WatchModels.kt`)

`WatchSyncCoordinator` computes the live `syncMode` inside `buildDashboardFromSnapshot`:

| Mode | Condition | Read Source | Mutation Path |
| :--- | :--- | :--- | :--- |
| `HYBRID_CLOUD_AND_PHONE` | `auth.currentUser != null` and phone node reachable | Direct Firestore (`lastCloudSnapshot`) | `WatchFirestoreRepository` (queues `WearCommand` if write fails) |
| `DIRECT_CLOUD` | `auth.currentUser != null` and no phone node reachable | Direct Firestore (`lastCloudSnapshot`) | `WatchFirestoreRepository` (queues `WearCommand` if write fails) |
| `PHONE_BRIDGED` | Not signed in on watch; phone reachable or cached snapshot has `userId` | `lastPhoneSnapshot` (`WatchLocalStore`) | Optimistic local snapshot + `MessageClient` `/taskpulse/command` (queued in `WatchLocalStore` if send fails) |
| `OFFLINE_QUEUED` | Not signed in on watch, no phone reachable, pending queue `> 0` | Cached `WatchLocalStore` snapshot | Optimistic local snapshot + appended to `pending_commands_json` queue |
| `NEEDS_SETUP` | Not signed in on watch, no cached `userId`, no phone reachable | Empty | Prompts user on `WatchAccountSyncScreen` / Focus banner |

### Capabilities, Paths & Wire Codec (`WearSyncContract.kt`)
- **Capabilities**: Phone declares `"taskpulse_phone_app"` (`app/src/main/res/values/wear.xml`); watch declares `"taskpulse_wear_app"` (`wear/src/main/res/values/wear.xml`). `WatchSyncCoordinator.refreshPhoneNodes()` filters reachable `CAPABILITY_PHONE_APP` nodes and falls back to `connectedNodes` if needed.
- **Paths**:
  - `/taskpulse/snapshot`: `DataClient` urgent `PutDataMapRequest` containing JSON `snapshot_json` (`WearSyncSnapshot`) + `published_at`.
  - `/taskpulse/command`: `MessageClient` UTF-8 JSON payload (`WearCommand`) covering all 14 mutation `WearCommandType`s (`START_SESSION`, `PAUSE_SESSION`, `ADVANCE_PHASE`, `COMPLETE_SESSION`, `REOPEN_ITEM`, `POSTPONE_ITEM`, `DUPLICATE_ITEM`, `DELETE_ITEM`, `UPDATE_PROGRESS`, `CREATE_PROJECT`, `UPDATE_PROJECT`, `DELETE_PROJECT`, `CREATE_WORK_ITEM`, `UPDATE_WORK_ITEM`).
  - `/taskpulse/request_sync`: Empty-payload message from watch asking `PhoneWearListenerService` to call `PhoneWearSyncManager.publishFromRepository`.
- **Persistence on Watch (`WatchLocalStore.kt`)**: Stores `snapshot_json` and `pending_commands_json` (`JSONArray` of serialized `WearCommand`s) in `SharedPreferences` (`"taskpulse_wear_store"`). When a phone node connects or `requestSyncFromPhone()` runs, `flushPendingQueue()` sends queued commands FIFO until one fails.

---

## Verified Subtle Sync & Watch Behaviors (Debugging Notes)

These behaviors exist directly in the current code and are worth checking when diagnosing Wear OS sync or UI issues:

1. **Direct-Cloud Failure Queues to Phone Instead of Retrying Firestore**: In `WatchSyncCoordinator`, when `auth.currentUser != null` (watch signed in directly) and a `WatchFirestoreRepository` call fails (e.g. watch temporarily offline), `enqueueOrWarn` puts the `WearCommand` into `WatchLocalStore` targeting the phone (`sendMessageToPhone`), and `saveProject` / `saveWorkItem` emit the failure message without queueing at all.
2. **Phone Must Be Signed In to Execute Bridged Commands**: `PhoneWearSyncManager.handleIncomingCommand` returns immediately if `Firebase.auth.currentUser == null` on the phone, without error feedback back to the watch.
3. **Temp IDs for Offline-Created Items**: In phone-bridged mode (`auth.currentUser == null`), creating a project or work item inserts a local item with `id = "pending_<uuid>"` into `lastPhoneSnapshot`. Operations on that item before the phone executes `CREATE_*` and pushes back a real Firestore-backed snapshot will carry the `pending_` ID (which `PhoneWearSyncManager` won't match against Firestore IDs).
4. **Notification Refresh Cadence vs. Live State**: `WatchPomodoroForegroundService` builds `activeItem` from `Intent` extras (`ACTION_SYNC_SESSION`) and refreshes the notification every `15s` rather than observing `WatchSyncCoordinator.dashboardData`. If a phase or title changes remotely while already `IN_PROGRESS` without triggering `WatchAppRoot`'s `LaunchedEffect` keys, the foreground notification can lag until the next `15s`/phase tick.
5. **Play Store Link on Paired Phone**: `WatchAuthHelper.openOnPairedPhone()` sends `market://details?id=${context.packageName}`, which requires a published Play Store listing to resolve on the phone rather than directly opening `MainActivity`.
6. **`WatchSyncCoordinator` Init Ordering Requirement**: `phoneNodeIds`, `lastPhoneSnapshot`, `isDirectCloudActive`, and `lastCloudSnapshot` must always be declared **before** `_dashboardData` in `WatchSyncCoordinator` because `_dashboardData`'s initializer immediately invokes `buildDashboardFromSnapshot()`.
