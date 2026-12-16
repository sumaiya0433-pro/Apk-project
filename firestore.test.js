const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_123";
const OTHER_UID = "other_999";
const STAFF_UID = "staff_456";
const STAFF_EMAIL = "staff.tech@gmail.com";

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
  await assertFails(db.collection("sumaiya_telecom_shops").doc(OWNER_UID).get());
  await assertFails(
    db.collection("sumaiya_telecom_shops").doc(OWNER_UID).set({ shopName: "Hack" })
  );
  await assertFails(
    db.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("cash_entries").get()
  );
});

test("Owner can write & read shop meta, module docs, cash_entries, activity_logs, and secure PIN", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "owner@gmail.com",
    email_verified: true,
  }).firestore();
  const shopRef = ownerDb.collection("sumaiya_telecom_shops").doc(OWNER_UID);

  await assertSucceeds(
    shopRef.set({
      shopName: "Sumaiya Telecom",
      shopTagline: "Fast Mobile Repair",
      shopTheme: "amber",
      updatedAt: new Date().toISOString(),
    })
  );

  await assertSucceeds(
    shopRef.collection("data").doc("jobs").set({
      items: [{ id: "J1", name: "Rahim", model: "Redmi Note 12", cost: 1500 }],
      itemIds: ["J1"],
      updatedAt: new Date().toISOString(),
    })
  );

  await assertSucceeds(
    shopRef.collection("cash_entries").doc("TX1").set({
      ownerUid: OWNER_UID,
      type: "IN",
      mode: "CASH",
      amt: 1500,
      date: "2026-12-16",
      desc: "Repair bill",
    })
  );

  await assertSucceeds(
    shopRef.collection("activity_logs").doc("LOG1").set({
      ownerUid: OWNER_UID,
      ts: new Date(Date.now() - 1000),
      tsClient: new Date().toISOString(),
      actorName: "Owner",
      actorEmail: "owner@gmail.com",
      actorRole: "OWNER",
      action: "ADD",
      module: "Service",
      title: "New Job",
      detail: "Redmi Note 12",
      changes: ["Created job J1"],
    })
  );

  await assertSucceeds(
    ownerDb.collection("sumaiya_telecom_secure").doc(OWNER_UID).set({
      pinHash: "pbkdf2:v1:salt:hash",
      updatedAt: Date.now(),
    })
  );

  await assertSucceeds(shopRef.collection("cash_entries").get());
  await assertSucceeds(shopRef.collection("activity_logs").get());
});

test("Cross-user isolation: another authenticated user cannot access owner shop or PIN", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).set({ shopName: "Sumaiya Telecom" });
    await adminDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("cash_entries").doc("TX1").set({
      ownerUid: OWNER_UID, type: "IN", amt: 500, date: "2026-12-16"
    });
    await adminDb.collection("sumaiya_telecom_secure").doc(OWNER_UID).set({
      pinHash: "secret", updatedAt: 12345
    });
  });

  const otherDb = testEnv.authenticatedContext(OTHER_UID, {
    email: "stranger@gmail.com",
    email_verified: true,
  }).firestore();

  await assertFails(otherDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).get());
  await assertFails(otherDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("cash_entries").get());
  await assertFails(otherDb.collection("sumaiya_telecom_secure").doc(OWNER_UID).get());
});

test("Verified linked staff can read/write permitted modules and cash_entries, but spoofed/unverified email is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("sumaiya_telecom_staff_links").doc(STAFF_EMAIL).set({
      staffEmail: STAFF_EMAIL,
      staffName: "Karim",
      ownerUid: OWNER_UID,
      accessMode: "LIMITED",
      permissions: { jobs: true, cash: true, canAdd: true, canEdit: true },
      updatedAt: new Date().toISOString(),
    });
    await adminDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("data").doc("jobs").set({
      items: [{ id: "J1", name: "A" }],
      itemIds: ["J1"],
      updatedAt: new Date().toISOString(),
    });
    await adminDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("data").doc("recycleBin").set({
      items: [],
      itemIds: [],
      updatedAt: new Date().toISOString(),
    });
  });

  const verifiedStaffDb = testEnv.authenticatedContext(STAFF_UID, {
    email: STAFF_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    verifiedStaffDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("data").doc("jobs").get()
  );
  // Staff cannot read recycleBin
  await assertFails(
    verifiedStaffDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("data").doc("recycleBin").get()
  );
  // Staff can add a job while preserving existing itemIds
  await assertSucceeds(
    verifiedStaffDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("data").doc("jobs").update({
      items: [{ id: "J1", name: "A" }, { id: "J2", name: "B" }],
      itemIds: ["J1", "J2"],
      updatedAt: new Date().toISOString(),
    })
  );
  // Staff cannot drop an existing itemId
  await assertFails(
    verifiedStaffDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("data").doc("jobs").update({
      items: [{ id: "J2", name: "B" }],
      itemIds: ["J2"],
      updatedAt: new Date().toISOString(),
    })
  );
  // Staff cannot write fake OWNER role in activity_logs
  await assertFails(
    verifiedStaffDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("activity_logs").doc("LOG2").set({
      ownerUid: OWNER_UID,
      ts: new Date(Date.now() - 1000),
      actorRole: "OWNER",
      action: "ADD",
      module: "Service",
      title: "Fake",
      changes: [],
    })
  );

  // Unverified email spoof attack must fail
  const unverifiedStaffDb = testEnv.authenticatedContext(OTHER_UID, {
    email: STAFF_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(
    unverifiedStaffDb.collection("sumaiya_telecom_shops").doc(OWNER_UID).collection("data").doc("jobs").get()
  );
});

test("Staff links query aligns with whereEqualTo(ownerUid)", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "owner@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    ownerDb.collection("sumaiya_telecom_staff_links").doc(STAFF_EMAIL).set({
      staffEmail: STAFF_EMAIL,
      staffName: "Karim",
      ownerUid: OWNER_UID,
      accessMode: "LIMITED",
      permissions: { jobs: true, canAdd: true },
      updatedAt: new Date().toISOString(),
    })
  );

  await assertSucceeds(
    ownerDb.collection("sumaiya_telecom_staff_links").where("ownerUid", "==", OWNER_UID).get()
  );
  await assertFails(ownerDb.collection("sumaiya_telecom_staff_links").get());
});
