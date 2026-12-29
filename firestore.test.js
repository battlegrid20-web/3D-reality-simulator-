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
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "abhinavrai009566@gmail.com";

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

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("events").where("active", "==", true).get());
  await assertFails(db.collection("rooms").doc("AB12CD").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Hacker",
      equippedWeaponId: "m9_tac",
      equippedSkinId: "default",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("User profile owner create/update works; cross-user denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      equippedWeaponId: "m9_tac",
      equippedSkinId: "default",
      attachments: ["holo_sight", "suppressor"],
      gyroMode: "ADS_ONLY",
      masterSensitivity: 1.0,
      horizontalSensitivity: 1.0,
      verticalSensitivity: 1.0,
      adsSensitivity: 0.75,
      gyroSensitivity: 1.1,
      gyroSmoothing: 0.4,
      invertTouchX: false,
      invertTouchY: false,
      invertGyroX: false,
      invertGyroY: false,
      invertArX: false,
      invertArY: false,
      soundVolume: 0.85,
      musicVolume: 0.5,
      soundEnabled: true,
      hapticsEnabled: true,
      graphicsQuality: "HIGH",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      gyroMode: "ALWAYS_ON",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Spoofed",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Live events: verified admin writes, regular users denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  const eventPayload = {
    title: "Gyro Cup Weekend",
    subtitle: "2x coins in AR Combat!",
    active: true,
    startTimeMs: Date.now() - 60000,
    endTimeMs: Date.now() + 86400000,
    eventType: "GYRO_CUP",
    rewardMultiplier: 2.0,
    bannerColor: "#2FD4F4",
    targetScore: 500,
    createdAt: now,
    updatedAt: now,
  };

  await assertFails(aliceDb.collection("events").doc("ev_1").set(eventPayload));
  await assertFails(spoofAdminDb.collection("events").doc("ev_1").set(eventPayload));
  await assertSucceeds(adminDb.collection("events").doc("ev_1").set(eventPayload));
  await assertSucceeds(aliceDb.collection("events").where("active", "==", true).get());
  await assertFails(aliceDb.collection("events").get());
});

test("Multiplayer room create, join, player sync, and combat hit", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("rooms").doc("AB12CD").set({
      code: "AB12CD",
      hostUid: ALICE_UID,
      status: "waiting",
      mode: "AR_COMBAT",
      memberUids: [ALICE_UID],
      maxPlayers: 6,
      eventId: "",
      matchRound: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc("AB12CD").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("rooms").doc("AB12CD").collection("players").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      memberUids: [ALICE_UID, BOB_UID],
      ready: true,
      alive: true,
      hp: 100,
      maxHp: 100,
      score: 0,
      kills: 0,
      deaths: 0,
      weaponId: "pulse_pistol",
      skinId: "default",
      attachments: ["laser_pointer"],
      posX: 0.0,
      posY: 0.0,
      posZ: 0.0,
      yawDeg: 0.0,
      pitchDeg: 0.0,
      shotSeq: 0,
      grenadeSeq: 0,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc("AB12CD").collection("players").doc(ALICE_UID).update({
      hp: 65,
      alive: true,
      deaths: 0,
      lastHitByUid: BOB_UID,
      lastHitDamage: 35,
      lastHitDirDeg: 45.0,
      flinchAtMs: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(
    bobDb.collection("rooms").doc("AB12CD").collection("hits").doc("hit_1").set({
      memberUids: [ALICE_UID, BOB_UID],
      attackerUid: BOB_UID,
      attackerName: "Bob",
      targetUid: ALICE_UID,
      damage: 35,
      hitZone: "head",
      hitDirDeg: 45.0,
      createdAt: new Date(Date.now() - 400),
    })
  );

  await assertFails(
    bobDb.collection("rooms").doc("AB12CD").collection("hits").doc("hit_spoof").set({
      memberUids: [ALICE_UID, BOB_UID],
      attackerUid: ALICE_UID,
      attackerName: "Spoof",
      targetUid: ALICE_UID,
      damage: 99,
      hitZone: "head",
      hitDirDeg: 0.0,
      createdAt: new Date(Date.now() - 400),
    })
  );
});

test("player_ids enforces uniqueness and friends are owner-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("player_ids").doc("PLR-839201").set({
      uid: ALICE_UID,
      shortPlayerUid: "PLR-839201",
      displayName: "Alice",
      isGuest: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    bobDb.collection("player_ids").doc("PLR-839201").set({
      uid: BOB_UID,
      shortPlayerUid: "PLR-839201",
      displayName: "Bob",
      isGuest: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(bobDb.collection("player_ids").doc("PLR-839201").get());
  await assertFails(bobDb.collection("player_ids").get());

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).set({
      friendUid: BOB_UID,
      shortPlayerUid: "PLR-112233",
      displayName: "Bob",
      isGuest: true,
      addedAtMs: Date.now(),
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("friends").doc(BOB_UID).get()
  );
});

test("Anonymous guest UID can never perform admin event writes", async () => {
  const anonSpoofDb = testEnv.authenticatedContext("guest_99", {
    email: ADMIN_EMAIL,
    email_verified: true,
    firebase: { sign_in_provider: "anonymous" },
  }).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    anonSpoofDb.collection("events").doc("ev_hack").set({
      title: "Fake Event",
      subtitle: "Should fail",
      active: true,
      startTimeMs: Date.now() - 60000,
      endTimeMs: Date.now() + 86400000,
      eventType: "GYRO_CUP",
      rewardMultiplier: 2.0,
      bannerColor: "#2FD4F4",
      targetScore: 500,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    anonSpoofDb.collection("config").doc("live_event").set({
      activeEventId: "ev_hack",
      updatedAt: now,
    })
  );
});

