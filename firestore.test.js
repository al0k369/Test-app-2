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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validRunPayload(userId, nowTimestamp) {
  return {
    userId,
    dateString: "2026-11-02",
    startTimeEpochMs: 1793604600000,
    endTimeEpochMs: 1793607000000,
    durationSeconds: 2400,
    distanceMeters: 6240.8,
    avgSpeedKmh: 9.36,
    topSpeedKmh: 13.85,
    syncStatus: "SYNCED",
    routePoints: [
      {
        latitude: 28.6139,
        longitude: 77.209,
        altitude: 216.4,
        speedKmh: 8.4,
        timestampEpochMs: 1793604601000,
      },
    ],
    createdAt: nowTimestamp,
    updatedAt: nowTimestamp,
  };
}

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

test("Unauthenticated user: cannot read or create runs", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("runs").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_1")
      .set(validRunPayload(ALICE_UID, new Date(Date.now() - 1000)))
  );
});

test("Authenticated user: can create and read their own valid run", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_20261102_01")
      .set(validRunPayload(ALICE_UID, now))
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_20261102_01")
      .get()
  );
});

test("Authenticated user: cannot read another user's run (cross-user isolation)", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("runs")
      .doc("bob_run_1")
      .set(validRunPayload(BOB_UID, now));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("runs")
      .doc("bob_run_1")
      .get()
  );
});

test("Authenticated user: can list own runs with matching userId filter", async () => {
  const now = new Date(Date.now() - 1000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("alice_run_1")
      .set(validRunPayload(ALICE_UID, now));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .where("userId", "==", ALICE_UID)
      .get()
  );
});

test("Authenticated user: rejects shadow fields and invalid dateString", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Shadow field injection
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_shadow")
      .set({
        ...validRunPayload(ALICE_UID, now),
        isAdmin: true,
      })
  );

  // Invalid dateString format
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("runs")
      .doc("run_baddate")
      .set({
        ...validRunPayload(ALICE_UID, now),
        dateString: "02-11-2026",
      })
  );
});
