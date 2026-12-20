const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_racer_1";
const BOB_UID = "bob_racer_2";
const CHARLIE_UID = "charlie_racer_3";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Driver One",
    selectedCarId: "m5_cs",
    carColorHex: "#1E5BFF",
    credits: 25000,
    unlockedCarIds: ["city_800", "swift_rs", "m5_cs"],
    completedLevels: 0,
    totalWins: 0,
    totalDistanceKm: 0,
    bestLapMs: 0,
    transmissionMode: "MANUAL",
    cameraMode: "CHASE",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validRoomPayload(hostUid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    roomCode: "APEX42",
    hostUserId: hostUid,
    hostName: "Driver One",
    mapId: "coastal",
    gameMode: "RACE",
    laps: 2,
    status: "WAITING",
    memberUids: [hostUid],
    maxPlayers: 4,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validRacerPayload(uid, memberUids, overrides = {}) {
  const now = new Date(Date.now() - 1000);
  return {
    userId: uid,
    displayName: "Driver One",
    carId: "m5_cs",
    carColorHex: "#1E5BFF",
    memberUids,
    posX: 0,
    posZ: 0,
    headingDeg: 0,
    speedKmh: 0,
    gear: 1,
    progress: 0,
    finished: false,
    finishTimeMs: 0,
    updatedAt: now,
    ...overrides,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );
  await assertFails(unauth.collection("rooms").where("status", "==", "WAITING").get());
  await assertFails(
    unauth.collection("leaderboard").where("publicEntry", "==", true).get()
  );
});

test("PlayerProfile: owner CRUD succeeds, cross-user and shadow fields fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID))
  );

  // Valid partial update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      credits: 30000,
      selectedCarId: "swift_rs",
      cameraMode: "COCKPIT",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable createdAt cannot change
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Ghost/shadow field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read/write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      credits: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Unfiltered list on users denied
  await assertFails(alice.collection("users").get());

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      credits: 31000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("RaceRoom: host creates, open lobby list query works, Bob joins, host starts", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const roomRef = alice.collection("rooms").doc("room_apex42");

  await assertSucceeds(roomRef.set(validRoomPayload(ALICE_UID)));

  // Waiting rooms query aligns with Kotlin repository
  await assertSucceeds(
    bob.collection("rooms").where("status", "==", "WAITING").get()
  );

  // Unfiltered rooms list query fails
  await assertFails(bob.collection("rooms").get());

  // Bob joins waiting room by only adding self
  await assertSucceeds(
    bob.collection("rooms").doc("room_apex42").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-host Bob cannot change mapId or start race
  await assertFails(
    bob.collection("rooms").doc("room_apex42").update({
      status: "RACING",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Host starts race
  await assertSucceeds(
    roomRef.update({
      status: "RACING",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Member finishes race
  await assertSucceeds(
    bob.collection("rooms").doc("room_apex42").update({
      status: "FINISHED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Terminal state locking: no updates after FINISHED
  await assertFails(
    roomRef.update({
      mapId: "mountain",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("RacerState: per-racer telemetry updates allowed only for owner; reads restricted to room members", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const members = [ALICE_UID, BOB_UID];

  await assertSucceeds(
    alice
      .collection("rooms")
      .doc("room_1")
      .collection("racers")
      .doc(ALICE_UID)
      .set(validRacerPayload(ALICE_UID, members))
  );

  // Bob (member) can query racers using memberUids filter
  await assertSucceeds(
    bob
      .collection("rooms")
      .doc("room_1")
      .collection("racers")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Charlie (non-member) cannot read or hijack Alice's telemetry
  await assertFails(
    charlie
      .collection("rooms")
      .doc("room_1")
      .collection("racers")
      .doc(ALICE_UID)
      .get()
  );
  await assertFails(
    bob
      .collection("rooms")
      .doc("room_1")
      .collection("racers")
      .doc(ALICE_UID)
      .update({
        speedKmh: 200,
        updatedAt: new Date(Date.now() - 100),
      })
  );
});

test("Leaderboard: public non-PII query works, immutable after create, owner-only write", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    alice.collection("leaderboard").doc("entry_1").set({
      userId: ALICE_UID,
      displayName: "Driver One",
      carId: "m5_cs",
      carName: "Valkyrie M5 GT",
      mapId: "coastal",
      gameMode: "TIME_ATTACK",
      lapTimeMs: 68420,
      topSpeedKmh: 292,
      score: 14500,
      publicEntry: true,
      createdAt: now,
    })
  );

  // Aligned list query
  await assertSucceeds(
    bob.collection("leaderboard").where("publicEntry", "==", true).get()
  );

  // Spoofed userId fails
  await assertFails(
    bob.collection("leaderboard").doc("entry_spoof").set({
      userId: ALICE_UID,
      displayName: "Spoof",
      carId: "swift_rs",
      carName: "Swift RS Turbo",
      mapId: "coastal",
      gameMode: "RACE",
      lapTimeMs: 50000,
      topSpeedKmh: 250,
      score: 99999,
      publicEntry: true,
      createdAt: now,
    })
  );

  // Immutable leaderboard entries
  await assertFails(
    alice.collection("leaderboard").doc("entry_1").update({ score: 999999 })
  );
});
