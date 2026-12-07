const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PARENT_A = "parent_alice_123";
const PARENT_B = "parent_bob_456";
const CHILD_UID = "child_device_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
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

test("Unauthenticated access is denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(PARENT_A).get());
  await assertFails(unauthDb.collection("families").where("memberUids", "array-contains", PARENT_A).get());
  await assertFails(unauthDb.collection("children").where("parentId", "==", PARENT_A).get());
  await assertFails(unauthDb.collection("devices").where("parentId", "==", PARENT_A).get());
  await assertFails(unauthDb.collection("activity").where("parentId", "==", PARENT_A).get());
  await assertFails(unauthDb.collection("locations").where("parentId", "==", PARENT_A).get());
  await assertFails(unauthDb.collection("alerts").where("parentId", "==", PARENT_A).get());
  await assertFails(unauthDb.collection("rules").where("parentId", "==", PARENT_A).get());
  await assertFails(unauthDb.collection("sharedMedia").where("parentId", "==", PARENT_A).get());
  await assertFails(unauthDb.collection("enrollmentTokens").where("parentId", "==", PARENT_A).get());
});

test("User profile creation, update, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(PARENT_A).firestore();
  const bobDb = testEnv.authenticatedContext(PARENT_B).firestore();
  const ts = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(PARENT_A).set({
      userId: PARENT_A,
      email: "alice@example.com",
      displayName: "Alice Parent",
      role: "parent",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject role escalation or ghost fields
  await assertFails(
    aliceDb.collection("users").doc(PARENT_A).update({
      role: "admin",
      updatedAt: pastDate(1000),
    })
  );

  // Partial update succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(PARENT_A).update({
      familyId: "fam_alice",
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user read/write fails
  await assertFails(bobDb.collection("users").doc(PARENT_A).get());
  await assertFails(bobDb.collection("users").doc(PARENT_A).update({ displayName: "Hacked", updatedAt: pastDate(500) }));
});

test("Family, child, device, rule, activity, location, alert, sharedMedia, and enrollmentToken flows", async () => {
  const aliceDb = testEnv.authenticatedContext(PARENT_A).firestore();
  const bobDb = testEnv.authenticatedContext(PARENT_B).firestore();
  const childDb = testEnv.authenticatedContext(CHILD_UID).firestore();
  const ts = pastDate(10000);

  // Non-existent family check returns empty without PERMISSION_DENIED
  await assertSucceeds(aliceDb.collection("families").doc("fam_nonexistent_check").get());

  // 1. Create family
  await assertSucceeds(
    aliceDb.collection("families").doc("fam_1").set({
      ownerParentId: PARENT_A,
      familyName: "Alice Family",
      memberUids: [PARENT_A, CHILD_UID],
      parentUids: [PARENT_A],
      childIds: ["child_1"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob cannot list or read Alice's family
  await assertFails(bobDb.collection("families").doc("fam_1").get());
  await assertFails(bobDb.collection("families").where("memberUids", "array-contains", PARENT_A).get());
  await assertSucceeds(aliceDb.collection("families").where("memberUids", "array-contains", PARENT_A).get());

  // 2. Create child profile (must reject extra "id" field)
  await assertFails(
    aliceDb.collection("children").doc("child_1").set({
      id: "child_1",
      familyId: "fam_1",
      parentId: PARENT_A,
      memberUids: [PARENT_A, CHILD_UID],
      displayName: "Leo",
      ageGroup: "PRETEEN",
      dailyScreenLimitMinutes: 120,
      safetyStatus: "SAFE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("children").doc("child_1").set({
      familyId: "fam_1",
      parentId: PARENT_A,
      memberUids: [PARENT_A, CHILD_UID],
      displayName: "Leo",
      ageGroup: "PRETEEN",
      dailyScreenLimitMinutes: 120,
      bedtimeStartHour: 21,
      bedtimeEndHour: 7,
      totalScreenTimeMinutes: 45,
      lastActiveApp: "Khan Academy",
      safetyStatus: "SAFE",
      locationSharingEnabled: true,
      usageAccessGranted: true,
      enrollmentVerified: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unfiltered list fails; filtered query succeeds
  await assertFails(aliceDb.collection("children").get());
  await assertSucceeds(aliceDb.collection("children").where("parentId", "==", PARENT_A).get());
  await assertFails(bobDb.collection("children").where("parentId", "==", PARENT_A).get());

  // 3. Create enrollmentToken & redeem update
  await assertSucceeds(
    aliceDb.collection("enrollmentTokens").doc("tok_1").set({
      familyId: "fam_1",
      parentId: PARENT_A,
      memberUids: [PARENT_A],
      childId: "child_1",
      childName: "Leo",
      tokenCode: "FG-982341-XYZ",
      status: "ACTIVE",
      expiresAtEpochMs: Date.now() + 900000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 4. Child device registration & heartbeat
  await assertSucceeds(
    childDb.collection("devices").doc("dev_1").set({
      familyId: "fam_1",
      childId: "child_1",
      parentId: PARENT_A,
      memberUids: [PARENT_A, CHILD_UID],
      deviceName: "Leo Pixel",
      deviceModel: "Pixel 8",
      osVersion: "Android 15",
      appType: "CHILD",
      enrollmentStatus: "PAIRED",
      batteryLevel: 88,
      lastSyncAt: ts,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 5. Activity & Location & Alerts & Rules & SharedMedia
  await assertSucceeds(
    childDb.collection("activity").doc("act_1").set({
      familyId: "fam_1",
      childId: "child_1",
      parentId: PARENT_A,
      memberUids: [PARENT_A, CHILD_UID],
      dateKey: "2026-12-06",
      packageName: "org.khanacademy.android",
      appName: "Khan Academy",
      category: "EDUCATION",
      durationMinutes: 32,
      launchCount: 4,
      periodType: "DAILY",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    childDb.collection("locations").doc("loc_1").set({
      familyId: "fam_1",
      childId: "child_1",
      parentId: PARENT_A,
      memberUids: [PARENT_A, CHILD_UID],
      latitude: 37.7749,
      longitude: -122.4194,
      accuracyMeters: 15.0,
      addressLabel: "Oakridge Elementary",
      geofenceName: "School Zone",
      geofenceStatus: "INSIDE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("rules").doc("rule_1").set({
      familyId: "fam_1",
      childId: "child_1",
      parentId: PARENT_A,
      memberUids: [PARENT_A, CHILD_UID],
      packageName: "com.zhiliaoapp.musically",
      appName: "Short Video",
      ruleType: "APP_LIMIT",
      blocked: false,
      dailyLimitMinutes: 30,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Child cannot tamper with parent rules
  await assertFails(
    childDb.collection("rules").doc("rule_1").update({
      blocked: false,
      dailyLimitMinutes: 500,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    childDb.collection("alerts").doc("alert_1").set({
      familyId: "fam_1",
      childId: "child_1",
      parentId: PARENT_A,
      memberUids: [PARENT_A, CHILD_UID],
      alertType: "GALLERY_SHARED",
      severity: "INFO",
      title: "New Shared Photo",
      message: "Leo shared a science fair project photo.",
      acknowledged: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("alerts").doc("alert_1").update({
      acknowledged: true,
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    childDb.collection("sharedMedia").doc("media_1").set({
      familyId: "fam_1",
      childId: "child_1",
      parentId: PARENT_A,
      memberUids: [PARENT_A, CHILD_UID],
      uploaderUid: CHILD_UID,
      title: "Science Fair Robot",
      caption: "Built our rover today!",
      storagePath: "families/fam_1/children/child_1/sharedMedia/media_1.jpg",
      mimeType: "image/jpeg",
      bytesSize: 204800,
      approvedByChild: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Tampered future timestamp rejected
  await assertFails(
    aliceDb.collection("alerts").doc("alert_future").set({
      familyId: "fam_1",
      childId: "child_1",
      parentId: PARENT_A,
      memberUids: [PARENT_A, CHILD_UID],
      alertType: "SCREEN_LIMIT",
      severity: "WARNING",
      title: "Future",
      message: "Bad clock",
      acknowledged: false,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});
