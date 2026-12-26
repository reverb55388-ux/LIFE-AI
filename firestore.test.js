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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated user cannot read or write LIFE AI tasks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Sneak",
      category: "WORK",
      priority: "HIGH",
      scheduledEpochMs: Date.now(),
      completed: false,
      reminderType: "NOTIFICATION",
      repeatRule: "NONE",
      clientUpdatedAtMs: Date.now(),
      deleted: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner can create, list, and partially update Kotlin-aligned task payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const taskRef = aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1");

  await assertSucceeds(
    taskRef.set({
      userId: ALICE_UID,
      title: "Fajr Prayer",
      description: "Morning worship",
      category: "PRAYER",
      priority: "URGENT",
      scheduledEpochMs: Date.now(),
      durationMinutes: 30,
      completed: false,
      reminderType: "CALL_STYLE",
      repeatRule: "DAILY",
      clientUpdatedAtMs: Date.now(),
      deleted: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").get()
  );

  await assertSucceeds(
    taskRef.update({
      title: "Fajr Prayer",
      description: "Updated note",
      category: "PRAYER",
      priority: "URGENT",
      scheduledEpochMs: Date.now(),
      durationMinutes: 30,
      completed: true,
      reminderType: "CALL_STYLE",
      repeatRule: "DAILY",
      clientUpdatedAtMs: Date.now(),
      deleted: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / id field injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      title: "Bad ID key",
      category: "WORK",
      priority: "MEDIUM",
      scheduledEpochMs: Date.now(),
      completed: false,
      reminderType: "NOTIFICATION",
      repeatRule: "NONE",
      clientUpdatedAtMs: Date.now(),
      deleted: false,
      createdAt: created,
      updatedAt: created,
    })
  );
});

test("Cross-user access is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).collection("tasks").doc("bob_task").set({
      userId: BOB_UID,
      title: "Bob Private",
      category: "PERSONAL",
      priority: "LOW",
      scheduledEpochMs: Date.now(),
      completed: false,
      reminderType: "NONE",
      repeatRule: "NONE",
      clientUpdatedAtMs: Date.now(),
      deleted: false,
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("tasks").get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("tasks").doc("bob_task").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
