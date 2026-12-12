const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function sampleProject(uid = ALICE_UID) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Launch Sprint",
    description: "Ship Material 3 Expressive release",
    colorKey: "CORAL",
    iconKey: "ROCKET",
    deadlineMillis: Date.now() + 86400000,
    archived: false,
    createdAt: now,
    updatedAt: now,
  };
}

function sampleWorkItem(uid = ALICE_UID, projectId = "proj_1") {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    projectId,
    title: "Design live countdown notification",
    notes: "Use Android 16 ProgressStyle Pomodoro segments",
    priority: "HIGH",
    status: "TODO",
    scheduledStartMillis: Date.now() + 3600000,
    projectedDurationMinutes: 50,
    deadlineMillis: Date.now() + 14400000,
    progressPercent: 0,
    elapsedSeconds: 0,
    sessionStartedAtMillis: 0,
    pomodoroWorkMinutes: 25,
    pomodoroBreakMinutes: 5,
    pomodoroWorkPeriods: 2,
    pomodoroBreakCount: 1,
    pomodoroPhase: "WORK",
    currentPeriodIndex: 1,
    phaseElapsedSeconds: 0,
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users are denied reads and writes on projects and workItems", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("workItems").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1").set(sampleProject())
  );
});

test("Cross-user access is denied even for authenticated users", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").set(sampleProject(BOB_UID));
    await db.collection("users").doc(BOB_UID).collection("workItems").doc("bob_task").set(sampleWorkItem(BOB_UID, "bob_proj"));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("projects").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("workItems").doc("bob_task").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("projects").doc("bob_proj").update({
      name: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, update, and delete projects with valid Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1");

  await assertSucceeds(projRef.set(sampleProject()));
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("projects").get());

  await assertSucceeds(
    projRef.update({
      name: "Launch Sprint v2",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_bad").set({
      ...sampleProject(),
      id: "proj_bad",
    })
  );
  await assertFails(
    projRef.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertSucceeds(projRef.delete());
});

test("WorkItem creation, Pomodoro phase transitions, legacy v1 docs, and terminal DONE locks", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1");
  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("workItems").doc("task_1");
  const legacyRef = aliceDb.collection("users").doc(ALICE_UID).collection("workItems").doc("task_legacy");

  await assertFails(taskRef.set(sampleWorkItem(ALICE_UID, "missing_proj")));

  await assertSucceeds(projRef.set(sampleProject()));
  await assertSucceeds(taskRef.set(sampleWorkItem(ALICE_UID, "proj_1")));

  // Start Work 1 -> transition to Break 1 -> Work 2 -> Complete
  await assertSucceeds(
    taskRef.update({
      status: "IN_PROGRESS",
      pomodoroPhase: "WORK",
      currentPeriodIndex: 1,
      phaseElapsedSeconds: 0,
      sessionStartedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    taskRef.update({
      pomodoroPhase: "BREAK",
      currentPeriodIndex: 1,
      phaseElapsedSeconds: 0,
      elapsedSeconds: 1500,
      progressPercent: 50,
      sessionStartedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  await assertSucceeds(
    taskRef.update({
      status: "DONE",
      progressPercent: 100,
      elapsedSeconds: 3000,
      phaseElapsedSeconds: 0,
      sessionStartedAtMillis: 0,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Editing details while DONE must fail
  await assertFails(
    taskRef.update({
      title: "Mutate after done",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reopening DONE -> TODO succeeds
  await assertSucceeds(
    taskRef.update({
      status: "TODO",
      progressPercent: 80,
      pomodoroPhase: "WORK",
      phaseElapsedSeconds: 0,
      sessionStartedAtMillis: 0,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject invalid Pomodoro phase
  await assertFails(
    taskRef.update({
      pomodoroPhase: "NAP",
      updatedAt: new Date(Date.now() - 50),
    })
  );

  // Legacy v1 WorkItem doc (missing Pomodoro fields) can still be updated cleanly
  const now = new Date(Date.now() - 3000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("workItems").doc("task_legacy").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      title: "Existing task",
      notes: "",
      priority: "MEDIUM",
      status: "TODO",
      scheduledStartMillis: Date.now(),
      projectedDurationMinutes: 45,
      deadlineMillis: 0,
      progressPercent: 0,
      elapsedSeconds: 0,
      sessionStartedAtMillis: 0,
      createdAt: now,
      updatedAt: now,
    });
  });

  await assertSucceeds(
    legacyRef.update({
      status: "IN_PROGRESS",
      pomodoroPhase: "WORK",
      currentPeriodIndex: 1,
      phaseElapsedSeconds: 0,
      sessionStartedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("Supports CLASS project icon and day-only scheduleHasTime flag on WorkItem", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const classProjRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_class");
  const dayOnlyTaskRef = aliceDb.collection("users").doc(ALICE_UID).collection("workItems").doc("task_dayonly");

  await assertSucceeds(
    classProjRef.set({
      ...sampleProject(),
      name: "Math 240",
      iconKey: "CLASS",
    })
  );

  await assertSucceeds(
    dayOnlyTaskRef.set({
      ...sampleWorkItem(ALICE_UID, "proj_class"),
      scheduleHasTime: false,
    })
  );

  await assertSucceeds(
    dayOnlyTaskRef.update({
      scheduleHasTime: true,
      scheduledStartMillis: Date.now() + 7200000,
      updatedAt: new Date(Date.now() - 50),
    })
  );

  await assertFails(
    dayOnlyTaskRef.update({
      scheduleHasTime: "nope",
      updatedAt: new Date(Date.now() - 20),
    })
  );
});

test("Supports Inbox work items (projectId == '') and recurring completion rollover", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_1");
  const inboxRef = aliceDb.collection("users").doc(ALICE_UID).collection("workItems").doc("task_inbox");

  await assertSucceeds(
    inboxRef.set({
      ...sampleWorkItem(ALICE_UID, ""),
      deadlineHasTime: false,
      recurrenceType: "WEEKLY_DAYS",
      recurrenceDaysMask: 5,
      recurrenceIntervalDays: 1,
      recurrenceMaxCount: 5,
      recurrenceCompletedCount: 0,
      recurrenceEndAfterDays: 0,
      recurrenceEndAnchorMillis: 0,
      recurrenceSeriesFinished: false,
    })
  );

  // Move Inbox task into a project and back into Inbox
  await assertSucceeds(projRef.set(sampleProject()));
  await assertSucceeds(
    inboxRef.update({
      projectId: "proj_1",
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(
    inboxRef.update({
      projectId: "",
      updatedAt: new Date(Date.now() - 80),
    })
  );

  // Recurring completion rollover mutating deadlineMillis MUST fail (deadlines never recur)
  await assertFails(
    inboxRef.update({
      status: "TODO",
      progressPercent: 0,
      elapsedSeconds: 1500,
      sessionStartedAtMillis: 0,
      pomodoroPhase: "WORK",
      currentPeriodIndex: 1,
      phaseElapsedSeconds: 0,
      scheduledStartMillis: Date.now() + 172800000,
      deadlineMillis: Date.now() + 259200000,
      recurrenceCompletedCount: 1,
      updatedAt: new Date(Date.now() - 60),
    })
  );

  // Recurring completion rollover updates scheduledStartMillis and completed count while keeping deadlineMillis fixed
  await assertSucceeds(
    inboxRef.update({
      status: "TODO",
      progressPercent: 0,
      elapsedSeconds: 1500,
      sessionStartedAtMillis: 0,
      pomodoroPhase: "WORK",
      currentPeriodIndex: 1,
      phaseElapsedSeconds: 0,
      scheduledStartMillis: Date.now() + 172800000,
      recurrenceCompletedCount: 1,
      recurrenceSeriesFinished: false,
      updatedAt: new Date(Date.now() - 50),
    })
  );

  // Reject invalid recurrence values
  await assertFails(
    inboxRef.update({
      recurrenceType: "HOURLY",
      updatedAt: new Date(Date.now() - 20),
    })
  );
  await assertFails(
    inboxRef.update({
      recurrenceIntervalDays: 999,
      updatedAt: new Date(Date.now() - 10),
    })
  );
  await assertFails(
    inboxRef.update({
      recurrenceMaxCount: 500,
      updatedAt: new Date(Date.now() - 5),
    })
  );
  await assertFails(
    inboxRef.update({
      recurrenceEndAfterDays: 5000,
      updatedAt: new Date(Date.now() - 2),
    })
  );
});

test("Supports completion Undo (DONE -> PAUSED and recurring schedule/series rollback) and project archiving", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_undo");
  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("workItems").doc("task_undo");
  const recRef = aliceDb.collection("users").doc(ALICE_UID).collection("workItems").doc("task_rec_undo");

  await assertSucceeds(projRef.set(sampleProject()));
  await assertSucceeds(taskRef.set(sampleWorkItem(ALICE_UID, "proj_undo")));
  await assertSucceeds(
    recRef.set({
      ...sampleWorkItem(ALICE_UID, "proj_undo"),
      recurrenceType: "INTERVAL_DAYS",
      recurrenceIntervalDays: 2,
      recurrenceMaxCount: 2,
      recurrenceCompletedCount: 0,
      recurrenceEndAfterDays: 0,
      recurrenceEndAnchorMillis: 0,
      recurrenceSeriesFinished: false,
    })
  );

  // Archive and unarchive project
  await assertSucceeds(
    projRef.update({
      archived: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    projRef.update({
      archived: false,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Complete a one-time task then Undo back to PAUSED with prior elapsedSeconds/phaseElapsedSeconds
  await assertSucceeds(
    taskRef.update({
      status: "DONE",
      progressPercent: 100,
      elapsedSeconds: 900,
      sessionStartedAtMillis: 0,
      phaseElapsedSeconds: 0,
      updatedAt: new Date(Date.now() - 300),
    })
  );
  await assertSucceeds(
    taskRef.update({
      status: "PAUSED",
      progressPercent: 30,
      elapsedSeconds: 750,
      sessionStartedAtMillis: 0,
      pomodoroPhase: "WORK",
      currentPeriodIndex: 1,
      phaseElapsedSeconds: 750,
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Recurring completion rollover then Undo restoring previous scheduled dates & counters
  const prevSched = Date.now() + 3600000;
  await assertSucceeds(
    recRef.update({
      status: "TODO",
      progressPercent: 0,
      elapsedSeconds: 1200,
      sessionStartedAtMillis: 0,
      pomodoroPhase: "WORK",
      currentPeriodIndex: 1,
      phaseElapsedSeconds: 0,
      scheduledStartMillis: Date.now() + 172800000,
      recurrenceCompletedCount: 1,
      recurrenceSeriesFinished: false,
      updatedAt: new Date(Date.now() - 150),
    })
  );
  await assertSucceeds(
    recRef.update({
      status: "PAUSED",
      progressPercent: 45,
      elapsedSeconds: 600,
      sessionStartedAtMillis: 0,
      pomodoroPhase: "WORK",
      currentPeriodIndex: 1,
      phaseElapsedSeconds: 600,
      scheduledStartMillis: prevSched,
      recurrenceCompletedCount: 0,
      recurrenceSeriesFinished: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Final bounded occurrence completes to DONE with recurrenceSeriesFinished = true, then reopens cleanly
  await assertSucceeds(
    recRef.update({
      status: "DONE",
      progressPercent: 100,
      elapsedSeconds: 2000,
      sessionStartedAtMillis: 0,
      pomodoroPhase: "WORK",
      currentPeriodIndex: 2,
      phaseElapsedSeconds: 0,
      recurrenceCompletedCount: 2,
      recurrenceSeriesFinished: true,
      updatedAt: new Date(Date.now() - 60),
    })
  );
  await assertSucceeds(
    recRef.update({
      status: "TODO",
      progressPercent: 80,
      elapsedSeconds: 2000,
      sessionStartedAtMillis: 0,
      pomodoroPhase: "WORK",
      currentPeriodIndex: 1,
      phaseElapsedSeconds: 0,
      recurrenceCompletedCount: 1,
      recurrenceSeriesFinished: false,
      updatedAt: new Date(Date.now() - 30),
    })
  );
});

test("AppFunctions scoped updateTaskScheduleAndFocus allows valid partial edits and rejects DONE or out-of-bounds edits", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projRef = aliceDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_af");
  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("workItems").doc("task_af");

  await assertSucceeds(projRef.set(sampleProject()));
  await assertSucceeds(taskRef.set(sampleWorkItem(ALICE_UID, "proj_af")));

  // Exact payload map sent by TaskPulseRepository.updateTaskScheduleAndFocus / WatchFirestoreRepository.updateTaskScheduleAndFocus
  await assertSucceeds(
    taskRef.update({
      scheduledStartMillis: Date.now() + 7200000,
      scheduleHasTime: true,
      deadlineMillis: 0,
      deadlineHasTime: false,
      pomodoroWorkMinutes: 30,
      pomodoroBreakMinutes: 10,
      pomodoroWorkPeriods: 3,
      pomodoroBreakCount: 2,
      projectedDurationMinutes: 90,
      pomodoroPhase: "WORK",
      currentPeriodIndex: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject out-of-bounds pomodoroWorkPeriods (> 12)
  await assertFails(
    taskRef.update({
      pomodoroWorkPeriods: 15,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Complete task, then reject scoped schedule/focus edit while DONE
  await assertSucceeds(
    taskRef.update({
      status: "DONE",
      progressPercent: 100,
      elapsedSeconds: 5400,
      phaseElapsedSeconds: 0,
      sessionStartedAtMillis: 0,
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(
    taskRef.update({
      scheduledStartMillis: Date.now() + 86400000,
      scheduleHasTime: false,
      deadlineMillis: 0,
      deadlineHasTime: false,
      pomodoroWorkMinutes: 25,
      pomodoroBreakMinutes: 5,
      pomodoroWorkPeriods: 2,
      pomodoroBreakCount: 1,
      projectedDurationMinutes: 50,
      pomodoroPhase: "WORK",
      currentPeriodIndex: 1,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});
