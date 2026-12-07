import * as admin from "firebase-admin";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onDocumentCreated } from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";

admin.initializeApp();

const DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-familygu-b1693f02-d071-41cf-9e5c-cd5a8c36fbbf";

const db = admin.firestore();
db.settings({ databaseId: DATABASE_ID });

export const redeemEnrollmentToken = onCall(async (request) => {
  const {
    tokenId,
    tokenCode,
    familyId,
    childId,
    deviceId,
    deviceName,
    deviceModel,
    osVersion,
  } = request.data as Record<string, string>;

  if (!tokenId || !tokenCode || !familyId || !childId || !deviceId) {
    throw new HttpsError("invalid-argument", "Missing required enrollment parameters.");
  }

  const tokenRef = db.collection("enrollmentTokens").doc(tokenId);
  const childUid = `child_${childId}`;

  await db.runTransaction(async (tx) => {
    const tokenSnap = await tx.get(tokenRef);
    if (!tokenSnap.exists) {
      throw new HttpsError("not-found", "Enrollment token does not exist.");
    }
    const tokenData = tokenSnap.data()!;
    if (tokenData.status !== "ACTIVE") {
      throw new HttpsError("failed-precondition", "Enrollment token is no longer active.");
    }
    if (tokenData.tokenCode !== tokenCode || tokenData.familyId !== familyId || tokenData.childId !== childId) {
      throw new HttpsError("permission-denied", "Enrollment token verification mismatch.");
    }
    if (typeof tokenData.expiresAtEpochMs === "number" && tokenData.expiresAtEpochMs < Date.now()) {
      tx.update(tokenRef, {
        status: "EXPIRED",
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });
      throw new HttpsError("deadline-exceeded", "Enrollment token has expired.");
    }

    const familyRef = db.collection("families").doc(familyId);
    const childRef = db.collection("children").doc(childId);
    const deviceRef = db.collection("devices").doc(deviceId);
    const alertRef = db.collection("alerts").doc(`alert_pair_${deviceId}`);

    tx.update(tokenRef, {
      status: "REDEEMED",
      redeemedDeviceId: deviceId,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.update(familyRef, {
      memberUids: admin.firestore.FieldValue.arrayUnion(childUid),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.update(childRef, {
      memberUids: admin.firestore.FieldValue.arrayUnion(childUid),
      enrollmentVerified: true,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(deviceRef, {
      familyId,
      childId,
      parentId: tokenData.parentId,
      memberUids: [tokenData.parentId, childUid],
      deviceName: (deviceName || "Child Device").slice(0, 80),
      deviceModel: (deviceModel || "Android").slice(0, 80),
      osVersion: (osVersion || "Android").slice(0, 40),
      appType: "CHILD",
      enrollmentStatus: "PAIRED",
      batteryLevel: 100,
      lastSyncAt: admin.firestore.FieldValue.serverTimestamp(),
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    tx.set(alertRef, {
      familyId,
      childId,
      parentId: tokenData.parentId,
      memberUids: [tokenData.parentId, childUid],
      alertType: "DEVICE_PAIRED",
      severity: "INFO",
      title: "Child Device Connected",
      message: `${tokenData.childName}'s device (${deviceName || "Android"}) was paired via QR code.`,
      acknowledged: false,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  });

  const customToken = await admin.auth().createCustomToken(childUid, {
    familyId,
    childId,
    role: "child",
  });

  return { customToken, childUid };
});

export const notifyParentOnSafetyAlert = onDocumentCreated(
  { document: "alerts/{alertId}", database: DATABASE_ID },
  async (event) => {
    const alertData = event.data?.data();
    if (!alertData || !alertData.parentId) return;

    const parentSnap = await db.collection("users").doc(alertData.parentId).get();
    const fcmToken = parentSnap.get("fcmToken") as string | undefined;
    if (!fcmToken) return;

    await admin.messaging().send({
      token: fcmToken,
      notification: {
        title: alertData.title || "FamilyGuard Safety Alert",
        body: alertData.message || "Check your FamilyGuard dashboard for details.",
      },
      data: {
        alertType: String(alertData.alertType || "SCREEN_LIMIT"),
        childId: String(alertData.childId || ""),
      },
    });
  }
);

export const cleanupExpiredEnrollmentTokens = onSchedule("every 30 minutes", async () => {
  const now = Date.now();
  const snap = await db
    .collection("enrollmentTokens")
    .where("status", "==", "ACTIVE")
    .where("expiresAtEpochMs", "<", now)
    .limit(100)
    .get();

  const batch = db.batch();
  snap.docs.forEach((doc) => {
    batch.update(doc.ref, {
      status: "EXPIRED",
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
    });
  });
  if (!snap.empty) {
    await batch.commit();
  }
});
