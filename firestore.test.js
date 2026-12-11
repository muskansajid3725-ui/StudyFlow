const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_student_123";
const BOB_UID = "bob_student_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated users cannot read or write any StudyFlow collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("subjects").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("subjects")
      .doc("sub_math")
      .set({
        userId: ALICE_UID,
        name: "গণিত",
        iconName: "calculate",
        colorHex: "#4F46E5",
        description: "",
        weeklyGoalHours: 5.0,
        priority: "HIGH",
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("Authenticated owner: Subject CRUD matches Kotlin payload and rejects invalid fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const subjectsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("subjects");

  // Empty collection list succeeds
  await assertSucceeds(subjectsRef.get());

  // Valid Kotlin create payload (no @DocumentId `id` field)
  await assertSucceeds(
    subjectsRef.doc("sub_math").set({
      userId: ALICE_UID,
      name: "গণিত",
      iconName: "calculate",
      colorHex: "#4F46E5",
      description: "বীজগণিত ও জ্যামিতি",
      weeklyGoalHours: 6.5,
      priority: "HIGH",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update preserving createdAt and userId
  await assertSucceeds(
    subjectsRef.doc("sub_math").update({
      name: "উচ্চতর গণিত",
      weeklyGoalHours: 8,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    subjectsRef.doc("sub_math").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field & @DocumentId `id` in payload
  await assertFails(
    subjectsRef.doc("sub_eng").set({
      id: "sub_eng",
      userId: ALICE_UID,
      name: "English",
      iconName: "translate",
      colorHex: "#2563EB",
      description: "",
      weeklyGoalHours: 4.0,
      priority: "MEDIUM",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject tampered future timestamp
  await assertFails(
    subjectsRef.doc("sub_future").set({
      userId: ALICE_UID,
      name: "Future",
      iconName: "book",
      colorHex: "#4F46E5",
      description: "",
      weeklyGoalHours: 4.0,
      priority: "LOW",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner: StudySchedule CRUD, validation & cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const aliceSchedRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("schedules");

  await assertSucceeds(
    aliceSchedRef.doc("sched_1").set({
      userId: ALICE_UID,
      subjectId: "sub_math",
      subjectName: "গণিত",
      subjectColorHex: "#4F46E5",
      dateString: "2026-11-29",
      weekdays: [7],
      startMinuteOfDay: 960,
      endMinuteOfDay: 1050,
      reminderEnabled: true,
      reminderOffsetMinutes: 5,
      recurring: true,
      notes: "অধ্যায় ৩ অনুশীলন",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid time range (end <= start)
  await assertFails(
    aliceSchedRef.doc("sched_bad").set({
      userId: ALICE_UID,
      subjectId: "sub_math",
      subjectName: "গণিত",
      subjectColorHex: "#4F46E5",
      dateString: "2026-11-29",
      weekdays: [],
      startMinuteOfDay: 1050,
      endMinuteOfDay: 960,
      reminderEnabled: true,
      reminderOffsetMinutes: 5,
      recurring: false,
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read & write denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("schedules")
      .doc("sched_1")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("schedules").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("schedules")
      .doc("sched_1")
      .update({ notes: "Hijack" })
  );
});

test("Authenticated owner: StudySession terminal state locking & UserSettings singleton", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const sessionsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sessions");

  // Create IN_PROGRESS session and transition to COMPLETED
  await assertSucceeds(
    sessionsRef.doc("sess_1").set({
      userId: ALICE_UID,
      scheduleId: "sched_1",
      subjectId: "sub_math",
      subjectName: "গণিত",
      subjectColorHex: "#4F46E5",
      dateString: "2026-11-29",
      plannedMinutes: 45,
      actualMinutes: 0,
      status: "IN_PROGRESS",
      startedAtMillis: Date.now() - 1800000,
      completedAtMillis: 0,
      notes: "",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    sessionsRef.doc("sess_1").update({
      actualMinutes: 45,
      status: "COMPLETED",
      completedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: once COMPLETED, updates must fail
  await assertFails(
    sessionsRef.doc("sess_1").update({
      actualMinutes: 99,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Settings singleton must use doc ID 'preferences'
  const settingsRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("settings");

  await assertSucceeds(
    settingsRef.doc("preferences").set({
      userId: ALICE_UID,
      userName: "আরিফ",
      language: "BN",
      themeMode: "DARK",
      notificationsEnabled: true,
      defaultReminderOffsetMinutes: 5,
      soundEnabled: true,
      pomodoroStudyMinutes: 25,
      pomodoroShortBreakMinutes: 5,
      pomodoroLongBreakMinutes: 15,
      weekStartDay: 6,
      defaultsSeeded: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    settingsRef.doc("arbitrary_doc").set({
      userId: ALICE_UID,
      userName: "Test",
      language: "BN",
      themeMode: "SYSTEM",
      notificationsEnabled: true,
      defaultReminderOffsetMinutes: 5,
      soundEnabled: true,
      pomodoroStudyMinutes: 25,
      pomodoroShortBreakMinutes: 5,
      pomodoroLongBreakMinutes: 15,
      weekStartDay: 6,
      defaultsSeeded: true,
      createdAt: created,
      updatedAt: created,
    })
  );
});
