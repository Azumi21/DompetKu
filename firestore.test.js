const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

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

test("Unauthenticated user cannot read or write profiles or backups", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("backups").doc("b1").set({
      userId: ALICE_UID,
      profileName: "Utama",
      accountCount: 1,
      transactionCount: 2,
      netWorthIdr: 500000,
      encryptedPayload: "ciphertext",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Owner can create, read, update, and list own user profile and backups", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      updatedAt: updated,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_1").set({
      userId: ALICE_UID,
      profileName: "Akun Utama",
      accountCount: 3,
      transactionCount: 12,
      netWorthIdr: 4500000,
      encryptedPayload: "base64_aes_gcm_payload_here",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").get()
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("backup_1").update({
      accountCount: 4,
      transactionCount: 15,
      netWorthIdr: 5200000,
      encryptedPayload: "updated_aes_gcm_payload",
      updatedAt: updated,
    })
  );
});

test("Rejects ghost fields, immutable createdAt changes, future timestamps, and @DocumentId id injection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const future = new Date(Date.now() + 60000);

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("bad_id_field").set({
      id: "bad_id_field",
      userId: ALICE_UID,
      profileName: "Akun Utama",
      accountCount: 1,
      transactionCount: 1,
      netWorthIdr: 100000,
      encryptedPayload: "payload",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("bad_future").set({
      userId: ALICE_UID,
      profileName: "Akun Utama",
      accountCount: 1,
      transactionCount: 1,
      netWorthIdr: 100000,
      encryptedPayload: "payload",
      createdAt: future,
      updatedAt: future,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("valid_doc").set({
      userId: ALICE_UID,
      profileName: "Akun Utama",
      accountCount: 1,
      transactionCount: 1,
      netWorthIdr: 100000,
      encryptedPayload: "payload",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("backups").doc("valid_doc").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Cross-user isolation blocks Bob from accessing or modifying Alice backups", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const now = new Date(Date.now() - 5000);
    await db.collection("users").doc(ALICE_UID).collection("backups").doc("alice_backup").set({
      userId: ALICE_UID,
      profileName: "Akun Alice",
      accountCount: 2,
      transactionCount: 5,
      netWorthIdr: 2500000,
      encryptedPayload: "secret_cipher",
      createdAt: now,
      updatedAt: now,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backups").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("backups").doc("alice_backup").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("backups").doc("alice_backup").delete()
  );
});
