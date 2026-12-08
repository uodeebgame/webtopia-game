const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_shinobi_123";
const BOB_UID = "bob_shinobi_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfilePayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    xp: 250,
    level: 1,
    completedLevels: ["html_1", "html_2"],
    unlockedBadges: ["first_challenge"],
    hintsUsed: 1,
    totalAttempts: 4,
    flawlessCompletions: 1,
    hintScrollsRemaining: 5,
    equippedSkinId: "skin_default",
    equippedThemeId: "theme_cyber",
    purchasedItemIds: ["skin_default", "theme_cyber"],
    createdAt: past,
    updatedAt: past,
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

test("Unauthenticated user cannot read, list, create, or update user progress", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const profileRef = unauthDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("progress")
    .doc("profile");

  await assertFails(profileRef.get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("progress").get()
  );
  await assertFails(profileRef.set(validProfilePayload(ALICE_UID)));
});

test("Authenticated owner can create, get, list, partially update, and delete own profile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const progressCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("progress");
  const profileRef = progressCol.doc("profile");

  await assertSucceeds(profileRef.set(validProfilePayload(ALICE_UID)));
  await assertSucceeds(profileRef.get());
  await assertSucceeds(progressCol.get());

  await assertSucceeds(
    profileRef.update({
      xp: 450,
      completedLevels: ["html_1", "html_2", "html_3"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(profileRef.delete());
});

test("Cross-user access to another player's progress is strictly denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("progress")
      .doc("profile")
      .set(validProfilePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobProgressCol = aliceDb
    .collection("users")
    .doc(BOB_UID)
    .collection("progress");
  const bobProfileRef = bobProgressCol.doc("profile");

  await assertFails(bobProfileRef.get());
  await assertFails(bobProgressCol.get());
  await assertFails(bobProfileRef.set(validProfilePayload(ALICE_UID)));
  await assertFails(
    bobProfileRef.update({ xp: 9999, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(bobProfileRef.delete());
});

test("Schema validation blocks shadow fields, non-profile docId, immutable createdAt edits, and invalid bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const progressCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("progress");

  // Non-profile document ID rejected
  await assertFails(
    progressCol.doc("other_doc").set(validProfilePayload(ALICE_UID))
  );

  // Shadow/ghost field rejected on create
  await assertFails(
    progressCol
      .doc("profile")
      .set(validProfilePayload(ALICE_UID, { isAdmin: true }))
  );

  // Negative XP rejected on create
  await assertFails(
    progressCol.doc("profile").set(validProfilePayload(ALICE_UID, { xp: -10 }))
  );

  // Future updatedAt timestamp rejected
  await assertFails(
    progressCol.doc("profile").set(
      validProfilePayload(ALICE_UID, {
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Valid create followed by invalid updates
  await assertSucceeds(
    progressCol.doc("profile").set(validProfilePayload(ALICE_UID))
  );

  // Immutable createdAt mutation rejected
  await assertFails(
    progressCol.doc("profile").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable userId mutation rejected
  await assertFails(
    progressCol.doc("profile").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Out-of-range level rejected
  await assertFails(
    progressCol.doc("profile").update({
      level: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
