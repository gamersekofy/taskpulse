# Architecture & Shared Domain (`:shared`)

## Module Dependency Graph

```text
   ┌──────────────────────────┐         ┌──────────────────────────┐
   │          :app            │         │          :wear           │
   │  Phone / Tablet / Widget │         │     Wear OS Watch App    │
   └────────────┬─────────────┘         └────────────┬─────────────┘
                │   implementation(project(":shared"))   │
                └──────────────────┬─────────────────────┘
                                   ▼
                     ┌──────────────────────────┐
                     │         :shared          │
                     │  Pure Kotlin + Android   │
                     │  Models, Pomodoro, NLP,  │
                     │  Wear Contract & Codec   │
                     └──────────────────────────┘
```

`:shared` (`com.example.shared`, configured in `shared/build.gradle.kts`) has only `androidx.core:core-ktx` and `junit` as dependencies—no Compose, Firebase, or Play Services dependencies—so its business logic can run in fast pure-JVM unit tests (`gradle :shared:testDebugUnitTest`).

---

## Core Domain Models & Model Mapping Caveat

`:shared/SharedModels.kt` defines canonical cross-device data classes:

- **`SharedProject`**: `id`, `userId`, `name`, `description`, `colorKey`, `iconKey`, `deadlineMillis`, `archived`, `createdAtMillis`, `updatedAtMillis`.
- **`SharedWorkItem`**: `id`, `userId`, `projectId`, `title`, `notes`, `priority` (`LOW`/`MEDIUM`/`HIGH`), `status` (`TODO`/`IN_PROGRESS`/`PAUSED`/`DONE`), `scheduledStartMillis`, `scheduleHasTime`, `projectedDurationMinutes`, `deadlineMillis`, `progressPercent`, `elapsedSeconds`, `sessionStartedAtMillis`, Pomodoro configuration (`pomodoroWorkMinutes`, `pomodoroBreakMinutes`, `pomodoroWorkPeriods`, `pomodoroBreakCount`), live phase cursors (`pomodoroPhase`, `currentPeriodIndex`, `phaseElapsedSeconds`), and timestamps.

### Phone vs. Watch Mapping Pattern (Important!)

- **`:wear`** binds Firestore directly to thin POJO DTOs (`FirestoreProjectDoc`, `FirestoreWorkItemDoc` in `wear/src/main/java/com/example/wear/data/WatchModels.kt`) whose `.toShared()` methods produce `SharedProject` / `SharedWorkItem` used throughout the Wear UI and `WatchSyncCoordinator`.
- **`:app`** defines parallel `@Keep @IgnoreExtraProperties` Firestore models (`Project`, `WorkItem`, `PomodoroSlot`, `PomodoroSnapshot` in `app/src/main/java/com/example/data/Models.kt`) with their own `computePomodoroSnapshot` method and enum wrappers (`WorkStatus`, `WorkPriority`, `PomodoroPhase`, `ProjectColor`, `ProjectIcon`). Mappers `.toShared()` exist both in `app/src/main/java/com/example/data/Models.kt` and privately inside `app/src/main/java/com/example/wearsync/PhoneWearSyncManager.kt`.

> **Maintenance Rule**: Whenever adding or renaming a field on `Project` or `WorkItem`, update `Models.kt`, `SharedModels.kt`, `WearSyncContract.kt` (`WearSyncCodec`), `TaskPulseRepository.kt`, `WatchModels.kt`, `WatchFirestoreRepository.kt`, `PhoneWearSyncManager.kt`, `firebase-blueprint.json`, and `firestore.rules`.

---

## Pomodoro Engine (`SharedPomodoroEngine`)

There is exactly **one** Pomodoro implementation: `SharedPomodoroEngine` in `shared/.../SharedModels.kt`.
`:app`'s `WorkItem.computePomodoroSnapshot` is a thin adapter that projects onto a `SharedWorkItem`,
calls the shared engine, and maps the result back into the app-typed `PomodoroSnapshot`. `:wear` calls
the shared engine directly. `PomodoroEngineParityTest` (in `:app`) asserts the two remain identical.

`:shared`'s `SharedWorkItem.computePomodoroSnapshot(nowMillis)` and the app adapter implement the same interleaved work/break model:

1. **Legacy v1 Normalization**: If `pomodoroWorkPeriods <= 0`, `effectiveWorkPeriods = 1`. If `pomodoroWorkMinutes <= 0`, `effectiveWorkMinutes` falls back to `projectedDurationMinutes.coerceIn(1L, 120L)`. If `pomodoroBreakCount < 0`, it defaults to `(effectiveWorkPeriods - 1).coerceAtLeast(0)`.
2. **Timeline Construction (`buildTimeline`)**: Generates `1..workCount` `Work` slots; after each work period `w <= breakCount`, appends a `Break` slot (`Break w`). Note that if `breakCount == workCount`, a trailing cooldown break is included after the final work period.
3. **Live Phase & Progress Math (`computeSnapshot`)**:
   - Locates the active slot matching `(pomodoroPhase == "BREAK" && effectiveBreakCount > 0)` and `currentPeriodIndex`.
   - When `status == "IN_PROGRESS"` and `sessionStartedAtMillis > 0`, adds `deltaSec = ((nowMillis - sessionStartedAtMillis) / 1000).coerceAtLeast(0)` to `phaseElapsedSeconds` (clamped at `86400s`).
   - Computes `phaseRemainingSeconds = (phaseDurSec - curPhaseElapsed).coerceAtLeast(0)`, `overtimeSeconds = (curPhaseElapsed - phaseDurSec).coerceAtLeast(0)`, `phaseFraction`, `overallFraction` across all timeline minutes, and `nextSlot` (`null` on the final slot).
   - `liveElapsedSeconds(nowMillis)` only accumulates total logged work seconds while `pomodoroPhase == "WORK"`.

---

## Daily Progress Cohort (`TodayProgressCalculator`)

`TodayProgressCalculator.compute(workItems, nowMillis)` in `shared/.../TodayProgressCalculator.kt` powers the Focus tab's Today card and `TodayAgendaGlanceWidget`:

- **Included Open Items (`status != "DONE"`)**: Scheduled today (`isSameDay(scheduledStartMillis, now)`), due today (`isSameDay(deadlineMillis, now)`), **or** actively `IN_PROGRESS` / `PAUSED` (so active focus never vanishes across midnight).
- **Included Completed Items (`status == "DONE"`)**: Scheduled today, due today, or completed/updated today (`isSameDay(updatedAtMillis, now)`). Historical done tasks and future-scheduled tasks are excluded.
- **Sort Order**: Incomplete before `DONE`, `IN_PROGRESS` -> `PAUSED` -> `TODO`, then earliest `scheduledStartMillis`, then earliest `deadlineMillis`.
- **Outputs**: `totalCount`, `doneCount`, `completionRatio`, `plannedMinutesLeft` (sum of `totalWorkMinutes` on open cohort items), and `focusedTodayMinutes` (sum of `liveElapsedSeconds` / 60).

---

## Dashboard Stats (`ProjectStatsCalculator`)

`ProjectStatsCalculator.compute(projects, workItems)` in `shared/.../ProjectStatsCalculator.kt` is the
single source of truth for per-project rollups (`SharedProjectStats`: `doneCount`, `totalCount`,
`totalProjectedMinutes`, `completionFraction`) and for focus selection
(`selectFocus` → `SharedFocusSelection`: the running item, falling back to a paused one only when
nothing is running). Both `:app`'s `TaskPulseViewModel` and `:wear`'s `WatchSyncCoordinator`
delegate here, so the phone and watch dashboards cannot disagree about progress percentages.

`:app` additionally sums `totalElapsedSeconds` per project, which is a phone-only field absent from
the shared rollup.

## Session Transitions (`SharedWorkItem.SessionUpdate`)

`SharedWorkItem` exposes pure transition helpers used by all three persistence paths
(phone Firestore repository, watch Firestore repository, and the watch's optimistic local mirror):

| Helper | Rule |
| :--- | :--- |
| `startedAt(now)` | `TODO` restarts at Work 1 (phase `WORK`, period `1`, elapsed `0`); `PAUSED` resumes its existing cursor |
| `pausedAt(now)` | Freezes the live cursor; `progressPercent` uses `coerceIn(current, 99)` so pause never reports completion |
| `advancedAt(now, nextSlot, keepRunning)` | Moves to `nextSlot`; a `null` slot means the timeline ended → delegates to `completedAt` |
| `completedAt(now)` | `DONE`, `progressPercent = 100`, clears the session cursor |
| `reopenedAt()` | Back to `TODO` / Work 1; progress restored from logged time, capped at `95` |

Each returns a `SessionUpdate`, whose `toFirestoreFields()` emits exactly the keys
`firestore.rules` permits on the live-transition update branch — **`updatedAt` is deliberately excluded**
and added by each repository as `FieldValue.serverTimestamp()`. `SharedWorkItem.applySessionUpdate(...)`
applies the same update to an in-memory copy for optimistic mirrors.

## Scheduling Validators (`SchedulingValidators`)

Used inside `WorkItemEditorSheet` (`shared/.../SchedulingValidators.kt`) to surface non-blocking warnings:

- **`validateDeadlineConflict(...)`**: Checks whether the candidate end timestamp (`scheduledStartMillis + totalDurationMinutes * 60_000` when `scheduleHasTime == true`, or `SharedTimeFormatting.endOfDayForMillis(scheduledStartMillis)` for day-only schedules) exceeds `itemDeadlineMillis` or parent `projectDeadlineMillis`.
- **`findSlotOverlaps(...)`**: Checks whether a time-pinned candidate window `[candStart, candEnd)` overlaps any non-`DONE`, time-pinned (`scheduleHasTime == true`) existing item (`candStart < otherEnd && otherStart < candEnd`). Day-only items intentionally do not trigger clock-hour overlap warnings.

---

## Time Formatting (`SharedTimeFormatting` & `TimeFormatting`)

`SharedTimeFormatting` (`shared/.../SharedTimeFormatting.kt`) formats:
- **Day-only anchors**: `endOfDayForMillis` sets `23:59:59.000`, formatted via `formatScheduleWindow` as `"Today (Anytime)"`, `"Tomorrow (Anytime)"`, or `"EEE, MMM d"` instead of showing `11:59 PM`.
### Urgency Buckets (`SharedDeadlineUrgency`)

The buckets are defined by `SharedTimeFormatting.formatDeadlineCountdown` and are purely cosmetic —
they drive badge/chip colors on the phone, the watch, and the Deadline Radar widget.

| Remaining before `deadlineMillis` | Urgency |
| :--- | :--- |
| Already past | `OVERDUE` |
| `< 1h` | `CRITICAL` |
| `1h – 24h` | `SOON` |
| `1d – 2d` (label switches to an absolute date) | `UPCOMING` |
| `> 2d` | `COMFORTABLE` |
| Item is `DONE` | `DONE` |
| No deadline set | `NONE` |

> `SharedDeadlineUrgency` contains exactly these seven values. An earlier `:app`-local duplicate
> named `DeadlineUrgency` has been removed; all consumers now reference the shared enum directly.
> The code is the source of truth for these thresholds — the docs previously described a different
> (aspirational) set of buckets that the implementation never matched.
- **Live Chips (`formatLiveChipText`)**: Produces compact strings (`<= 7` chars, e.g., `"24m"`, `"45s"`, `"+2m"`, `"Paused"`, `"Brk 5m"`) for Android 16 status-bar chips and lock-screen tiny widgets.

`:app`'s `TimeFormatting` (`app/.../ui/TimeFormatting.kt`) delegates cleanly to `SharedTimeFormatting` while wrapping `DateFormat.is24HourFormat(context)`.

---

## Quick Capture NLP & AICore Pipeline

```text
User types in QuickCaptureCard (FocusScreen.kt)
   │
   ├─► Immediate (synchronous on every keystroke)
   │     AiCoreTaskEnhancer.parseInstant() ──► OfflineNlpTaskParser.parse()
   │
   └─► Debounced 450ms (when smartCaptureAiEnabled && trimmed.length >= 6 && API >= 26)
         AiCoreTaskEnhancer.enhanceWithAiCore() (1800ms timeout)
            └─► ML Kit GenAI Prompt (Gemini Nano) -> mergeAiJson()
                  Only fills/tightens fields not explicitly matched offline;
                  never blocks UI and silently falls back to offline parse.
```

### Offline Rules (`OfflineNlpTaskParser`)
1. **Project tag**: `#tag` (optionally prefixed with `in`/`for`/`under`/`on`), fuzzy-matched against `SharedProject.name` via exact, compact-alphanumeric, or prefix match; unmatched tags become `suggestedProjectName` (auto-created on save in `TaskPulseViewModel.quickCreateFromNlp`).
2. **Priority**: `!high`, `!urgent`, `p1` -> `HIGH`; `!low`, `!chill`, `p3` -> `LOW`; `!med`/`!medium`/`p2` -> `MEDIUM`.
3. **Deadline (`due` / `by` / `deadline` / `before`)**: Extracted *before* generic schedule phrases so `"due Friday"` doesn't get misclassified as the start date.
4. **Duration / Pomodoros**: Supports multipliers (`3x25m`, `4×45`), counts (`3 pomodoros`, `2 blocks`), and hour/minute spans (`for 1.5 hours`, `45m`, ignoring `"in 1 hour"` which is a relative start time). `mapTotalMinutesToPomodoro` splits `> 60m` into clean period lengths (`30, 25, 45, 50, 60, 20, 15`).
5. **Schedule Start**: Supports `now`/`right now`, relative offsets (`in 30m`, `in 2 hours`), dates (`today`, `tonight` 20:00, `tomorrow`/`tmrw`, `in N days/weeks`, weekdays, `Oct 12`), and standalone times (`at 3pm`, `14:30`, `noon`, `midnight`, `this morning/afternoon/evening`).

### On-Device AICore Merge (`AiCoreTaskEnhancer`)
- Checks `Generation.getClient().checkStatus()` (requires `FeatureStatus.AVAILABLE`, Android `>= O`).
- Prompts for strict JSON (`title`, `project`, `priority`, `scheduleDate`, `scheduleTime`, `deadlineDate`, `deadlineTime`, `durationMinutes`) with `temperature = 0.1f`, `maxOutputTokens = 256`.
- `mergeAiJson` preserves explicit offline matches (`priorityExplicit`, `durationExplicit`, already-parsed dates/projects) and marks `NlpParseSource.AICORE` only if at least one field improved.
