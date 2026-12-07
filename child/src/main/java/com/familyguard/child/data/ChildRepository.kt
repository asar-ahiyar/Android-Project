package com.familyguard.child.data

import android.content.Context
import android.net.Uri
import android.os.Build
import android.util.Log
import com.familyguard.child.BuildConfig
import com.familyguard.child.telemetry.LocalAppUsageItem
import com.familyguard.child.telemetry.LocationGeofenceHelper
import com.familyguard.child.telemetry.UsageTelemetryCollector
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

data class ChildQrPayload(
  val tokenId: String,
  val tokenCode: String,
  val familyId: String,
  val parentId: String,
  val childId: String,
  val childName: String,
  val expiresAtEpochMs: Long,
)

data class ChildRuleItem(
  val id: String = "",
  val ruleType: String = "",
  val appName: String = "",
  val packageName: String = "",
  val blocked: Boolean = false,
  val dailyLimitMinutes: Long = 0L,
  val geofenceName: String = "",
  val geofenceLat: Double = 0.0,
  val geofenceLng: Double = 0.0,
  val geofenceRadiusMeters: Long = 250L,
)

class ChildRepository(private val context: Context) {

  private val db: FirebaseFirestore?
    get() =
      if (FirebaseApp.getApps(context).isNotEmpty() && BuildConfig.FIRESTORE_DATABASE_ID.isNotBlank()) {
        FirebaseFirestore.getInstance(BuildConfig.FIRESTORE_DATABASE_ID)
      } else null

  private val auth: FirebaseAuth?
    get() = if (FirebaseApp.getApps(context).isNotEmpty()) FirebaseAuth.getInstance() else null

  fun parseQrPayload(raw: String): Result<ChildQrPayload> {
    return try {
      val json = JSONObject(raw)
      val tokenId = json.getString("tokenId")
      val tokenCode = json.getString("tokenCode")
      val familyId = json.getString("familyId")
      val parentId = json.getString("parentId")
      val childId = json.getString("childId")
      val childName = json.optString("childName", "Child Device")
      val expiresAt = json.getLong("expiresAtEpochMs")
      if (expiresAt < System.currentTimeMillis()) {
        return Result.failure(IllegalStateException("This QR pairing code has expired. Generate a new one on Parent."))
      }
      Result.success(
        ChildQrPayload(
          tokenId = tokenId,
          tokenCode = tokenCode,
          familyId = familyId,
          parentId = parentId,
          childId = childId,
          childName = childName,
          expiresAtEpochMs = expiresAt,
        )
      )
    } catch (e: Exception) {
      Result.failure(IllegalArgumentException("Invalid FamilyGuard QR code format."))
    }
  }

  suspend fun redeemEnrollmentAndConnect(
    payload: ChildQrPayload,
    pairingStore: ChildPairingStore,
  ): Result<String> {
    val deviceId = "dev_${UUID.randomUUID().toString().replace("-", "").take(14)}"
    val deviceName = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".take(80)
    return try {
      val functions = FirebaseFunctions.getInstance()
      val requestData =
        hashMapOf(
          "tokenId" to payload.tokenId,
          "tokenCode" to payload.tokenCode,
          "familyId" to payload.familyId,
          "childId" to payload.childId,
          "deviceId" to deviceId,
          "deviceName" to deviceName,
          "deviceModel" to Build.MODEL.take(80),
          "osVersion" to "Android ${Build.VERSION.RELEASE}".take(40),
        )
      val result = functions.getHttpsCallable("redeemEnrollmentToken").call(requestData).await()
      @Suppress("UNCHECKED_CAST")
      val dataMap = result.data as? Map<String, Any?>
      val customToken = dataMap?.get("customToken") as? String
      if (!customToken.isNullOrBlank()) {
        auth?.signInWithCustomToken(customToken)?.await()
      }
      pairingStore.savePairing(
        familyId = payload.familyId,
        parentId = payload.parentId,
        childId = payload.childId,
        childName = payload.childName,
        deviceId = deviceId,
      )
      Result.success("Connected to ${payload.childName}'s FamilyGuard account!")
    } catch (e: Exception) {
      Log.w("ChildRepo", "Cloud Function redeemEnrollmentToken call status: ${e.message}")
      Result.failure(
        IllegalStateException(
          "Could not verify token with Firebase Cloud Functions (${e.localizedMessage ?: "not deployed"}). Deploy functions/ to complete live token redemption."
        )
      )
    }
  }

  fun observeChildRules(pairing: ChildPairingState): Flow<List<ChildRuleItem>> = flow {
    val firestore = db
    val uid = auth?.currentUser?.uid
    if (!pairing.isPaired || firestore == null || uid.isNullOrBlank()) {
      emit(emptyList())
      return@flow
    }
    firestore
      .collection("rules")
      .whereArrayContains("memberUids", uid)
      .snapshots()
      .map { snap ->
        snap.documents.map { doc ->
          ChildRuleItem(
            id = doc.id,
            ruleType = doc.getString("ruleType").orEmpty(),
            appName = doc.getString("appName").orEmpty(),
            packageName = doc.getString("packageName").orEmpty(),
            blocked = doc.getBoolean("blocked") ?: false,
            dailyLimitMinutes = doc.getLong("dailyLimitMinutes") ?: 0L,
            geofenceName = doc.getString("geofenceName").orEmpty(),
            geofenceLat = doc.getDouble("geofenceLat") ?: 0.0,
            geofenceLng = doc.getDouble("geofenceLng") ?: 0.0,
            geofenceRadiusMeters = doc.getLong("geofenceRadiusMeters") ?: 250L,
          )
        }
      }
      .collect { emit(it) }
  }

  suspend fun syncTelemetryNow(
    pairing: ChildPairingState,
    pairingStore: ChildPairingStore,
  ): Result<Unit> {
    val firestore = db ?: return Result.failure(IllegalStateException("Firebase not initialized"))
    val uid = auth?.currentUser?.uid ?: return Result.failure(IllegalStateException("Child device not authenticated"))
    if (!pairing.isPaired) return Result.failure(IllegalStateException("Device not paired"))

    return try {
      val members = listOf(pairing.parentId, uid).distinct()
      val battery = UsageTelemetryCollector.getBatteryPercentage(context).toLong()
      val usageItems: List<LocalAppUsageItem> = UsageTelemetryCollector.collectTodayUsage(context)
      val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

      // 1. Update device heartbeat
      firestore
        .collection("devices")
        .document(pairing.deviceId)
        .set(
          mapOf(
            "familyId" to pairing.familyId,
            "childId" to pairing.childId,
            "parentId" to pairing.parentId,
            "memberUids" to members,
            "deviceName" to "${Build.MANUFACTURER} ${Build.MODEL}".take(80),
            "deviceModel" to Build.MODEL.take(80),
            "osVersion" to "Android ${Build.VERSION.RELEASE}".take(40),
            "appType" to "CHILD",
            "enrollmentStatus" to "PAIRED",
            "batteryLevel" to battery,
            "lastSyncAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      // 2. Sync daily usage stats
      var totalMinutes = 0L
      for (item in usageItems) {
        totalMinutes += item.durationMinutes
        val docId = "${pairing.childId}_${dateKey}_${item.packageName.replace(".", "_")}".take(120)
        firestore
          .collection("activity")
          .document(docId)
          .set(
            mapOf(
              "familyId" to pairing.familyId,
              "childId" to pairing.childId,
              "parentId" to pairing.parentId,
              "memberUids" to members,
              "dateKey" to dateKey,
              "packageName" to item.packageName.take(120),
              "appName" to item.appName.take(80),
              "category" to item.category,
              "durationMinutes" to item.durationMinutes.coerceIn(0L, 1440L),
              "launchCount" to 1L,
              "periodType" to "DAILY",
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }

      // 3. Sync location if permission & toggle enabled
      if (pairing.locationSharingEnabled && LocationGeofenceHelper.hasLocationPermission(context)) {
        val loc = LocationGeofenceHelper.fetchCurrentLocation(context)
        if (loc != null) {
          val locId = "loc_${pairing.childId}"
          firestore
            .collection("locations")
            .document(locId)
            .set(
              mapOf(
                "familyId" to pairing.familyId,
                "childId" to pairing.childId,
                "parentId" to pairing.parentId,
                "memberUids" to members,
                "latitude" to loc.latitude,
                "longitude" to loc.longitude,
                "accuracyMeters" to loc.accuracy.toDouble(),
                "addressLabel" to "Live device coordinates",
                "geofenceName" to "Active GPS",
                "geofenceStatus" to "INSIDE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
        }
      }

      // 4. Update child summary
      firestore
        .collection("children")
        .document(pairing.childId)
        .update(
          mapOf(
            "totalScreenTimeMinutes" to totalMinutes.coerceIn(0L, 1440L),
            "lastActiveApp" to (usageItems.firstOrNull()?.appName ?: "FamilyGuard Child"),
            "usageAccessGranted" to UsageTelemetryCollector.hasUsageStatsPermission(context),
            "locationSharingEnabled" to pairing.locationSharingEnabled,
            "enrollmentVerified" to true,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      pairingStore.markSynced()
      Result.success(Unit)
    } catch (e: Exception) {
      Log.w("ChildRepo", "Sync telemetry failed: ${e.message}")
      Result.failure(e)
    }
  }

  suspend fun shareSelectedPhoto(
    pairing: ChildPairingState,
    photoUri: Uri,
    title: String,
    caption: String,
  ): Result<Unit> {
    val firestore = db ?: return Result.failure(IllegalStateException("Firebase not initialized"))
    val uid = auth?.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
    val mediaId = "media_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val storagePath =
      "families/${pairing.familyId}/children/${pairing.childId}/sharedMedia/$mediaId.jpg"
    return try {
      val storageRef = FirebaseStorage.getInstance().reference.child(storagePath)
      storageRef.putFile(photoUri).await()
      val downloadUrl = storageRef.downloadUrl.await().toString()
      val members = listOf(pairing.parentId, uid).distinct()

      firestore
        .collection("sharedMedia")
        .document(mediaId)
        .set(
          mapOf(
            "familyId" to pairing.familyId,
            "childId" to pairing.childId,
            "parentId" to pairing.parentId,
            "memberUids" to members,
            "uploaderUid" to uid,
            "title" to title.trim().ifBlank { "Shared Moment" }.take(100),
            "caption" to caption.trim().take(240),
            "storagePath" to storagePath,
            "downloadUrl" to downloadUrl,
            "mimeType" to "image/jpeg",
            "approvedByChild" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      val alertId = "alert_${UUID.randomUUID().toString().replace("-", "").take(14)}"
      firestore
        .collection("alerts")
        .document(alertId)
        .set(
          mapOf(
            "familyId" to pairing.familyId,
            "childId" to pairing.childId,
            "parentId" to pairing.parentId,
            "memberUids" to members,
            "alertType" to "GALLERY_SHARED",
            "severity" to "INFO",
            "title" to "New Shared Photo",
            "message" to "${pairing.childName} shared \"${title.ifBlank { "a photo" }}\" to the family gallery.",
            "acknowledged" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()

      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }
}
