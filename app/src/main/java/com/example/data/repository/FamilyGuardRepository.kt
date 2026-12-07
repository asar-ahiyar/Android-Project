package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.ActivityReport
import com.example.data.model.AgeGroup
import com.example.data.model.AppRule
import com.example.data.model.ChildDevice
import com.example.data.model.ChildProfile
import com.example.data.model.EnrollmentToken
import com.example.data.model.Family
import com.example.data.model.LocationUpdate
import com.example.data.model.RuleType
import com.example.data.model.SafetyAlert
import com.example.data.model.SafetyStatus
import com.example.data.model.SharedMedia
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import java.security.SecureRandom
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FamilyGuardRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
  private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("Parent must sign in with Google before accessing Firestore.")
  }

  private fun <T> Flow<T>.guardStream(path: String): Flow<T> = catch { error ->
    val firestoreError =
      generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser != null) {
      handleFirestoreError(exceptionToLog, OperationType.LIST, path)
    }
    throw error
  }

  suspend fun ensureParentProfileAndFamily(user: FirebaseUser): Result<String> {
    val uid = user.uid
    var currentPath = "users/$uid"
    return try {
      val userRef = db.collection("users").document(uid)
      val existingUser = userRef.get().await()
      val defaultFamilyId = "fam_${uid.take(18)}"

      if (!existingUser.exists()) {
        val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Parent Guardian").take(80)
        val userPayload =
          buildMap<String, Any> {
            put("userId", uid)
            if (!user.email.isNullOrBlank()) put("email", user.email!!.take(120))
            put("displayName", displayName)
            if (user.photoUrl != null) put("photoUrl", user.photoUrl.toString().take(500))
            put("role", "parent")
            put("familyId", defaultFamilyId)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
          }
        userRef.set(userPayload).await()

        currentPath = "families/$defaultFamilyId"
        val familyRef = db.collection("families").document(defaultFamilyId)
        val familyName = "${displayName.substringBefore(" ").ifBlank { "My" }} Family".take(60)
        val familyPayload =
          mapOf(
            "ownerParentId" to uid,
            "familyName" to familyName,
            "memberUids" to listOf(uid),
            "parentUids" to listOf(uid),
            "childIds" to emptyList<String>(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        familyRef.set(familyPayload).await()
        Result.success(defaultFamilyId)
      } else {
        val existingFamilyId =
          existingUser.getString("familyId")?.takeIf { it.isNotBlank() } ?: defaultFamilyId
        val updates =
          buildMap<String, Any> {
            put("familyId", existingFamilyId)
            if (!user.email.isNullOrBlank()) put("email", user.email!!.take(120))
            if (!user.displayName.isNullOrBlank()) put("displayName", user.displayName!!.take(80))
            if (user.photoUrl != null) put("photoUrl", user.photoUrl.toString().take(500))
            put("updatedAt", FieldValue.serverTimestamp())
          }
        userRef.update(updates).await()

        currentPath = "families/$existingFamilyId"
        val familyRef = db.collection("families").document(existingFamilyId)
        if (!familyRef.get().await().exists()) {
          val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "Parent Guardian").take(80)
          val familyName = "${displayName.substringBefore(" ").ifBlank { "My" }} Family".take(60)
          familyRef
            .set(
              mapOf(
                "ownerParentId" to uid,
                "familyName" to familyName,
                "memberUids" to listOf(uid),
                "parentUids" to listOf(uid),
                "childIds" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            )
            .await()
        }
        Result.success(existingFamilyId)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, currentPath)
      Result.failure(e)
    }
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
    if (userId.isBlank()) {
      emit(null)
      return@flow
    }
    db.collection("users")
      .document(userId)
      .snapshots()
      .map { snap ->
        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .guardStream("users/$userId")
      .collect { emit(it) }
  }

  fun observeFamily(userId: String): Flow<Family?> = flow {
    if (userId.isBlank()) {
      emit(null)
      return@flow
    }
    db.collection("families")
      .whereArrayContains("memberUids", userId)
      .snapshots()
      .map { snap ->
        snap
          .toObjects(Family::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .firstOrNull()
      }
      .guardStream("families")
      .collect { emit(it) }
  }

  fun observeChildren(userId: String): Flow<List<ChildProfile>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    db.collection("children")
      .whereEqualTo("parentId", userId)
      .snapshots()
      .map { snap ->
        snap.toObjects(ChildProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .guardStream("children")
      .collect { emit(it) }
  }

  fun observeDevices(userId: String): Flow<List<ChildDevice>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    db.collection("devices")
      .whereEqualTo("parentId", userId)
      .snapshots()
      .map { snap ->
        snap.toObjects(ChildDevice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .guardStream("devices")
      .collect { emit(it) }
  }

  fun observeActivity(userId: String): Flow<List<ActivityReport>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    db.collection("activity")
      .whereEqualTo("parentId", userId)
      .snapshots()
      .map { snap ->
        snap.toObjects(ActivityReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .guardStream("activity")
      .collect { emit(it) }
  }

  fun observeLocations(userId: String): Flow<List<LocationUpdate>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    db.collection("locations")
      .whereEqualTo("parentId", userId)
      .snapshots()
      .map { snap ->
        snap.toObjects(LocationUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .guardStream("locations")
      .collect { emit(it) }
  }

  fun observeAlerts(userId: String): Flow<List<SafetyAlert>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    db.collection("alerts")
      .whereEqualTo("parentId", userId)
      .snapshots()
      .map { snap ->
        snap.toObjects(SafetyAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .guardStream("alerts")
      .collect { emit(it) }
  }

  fun observeRules(userId: String): Flow<List<AppRule>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    db.collection("rules")
      .whereEqualTo("parentId", userId)
      .snapshots()
      .map { snap ->
        snap.toObjects(AppRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .guardStream("rules")
      .collect { emit(it) }
  }

  fun observeSharedMedia(userId: String): Flow<List<SharedMedia>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    db.collection("sharedMedia")
      .whereEqualTo("parentId", userId)
      .snapshots()
      .map { snap ->
        snap.toObjects(SharedMedia::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .guardStream("sharedMedia")
      .collect { emit(it) }
  }

  fun observeEnrollmentTokens(userId: String): Flow<List<EnrollmentToken>> = flow {
    if (userId.isBlank()) {
      emit(emptyList())
      return@flow
    }
    db.collection("enrollmentTokens")
      .whereEqualTo("parentId", userId)
      .snapshots()
      .map { snap ->
        snap.toObjects(
          EnrollmentToken::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      }
      .guardStream("enrollmentTokens")
      .collect { emit(it) }
  }

  suspend fun addChildProfile(
    familyId: String,
    displayName: String,
    ageGroup: AgeGroup,
    dailyScreenLimitMinutes: Long,
    bedtimeStartHour: Long,
    bedtimeEndHour: Long,
  ): Result<String> {
    val cleanName = displayName.trim().take(60)
    if (cleanName.isBlank()) return Result.failure(IllegalArgumentException("Child name is required"))
    val clampedLimit = dailyScreenLimitMinutes.coerceIn(15L, 720L)
    val childId = "child_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val path = "children/$childId"
    return try {
      val uid = requireUserId()
      val familyRef = db.collection("families").document(familyId)
      val familySnap = familyRef.get().await()
      val existingMemberUids =
        (familySnap.get("memberUids") as? List<*>)?.filterIsInstance<String>()?.ifEmpty { listOf(uid) }
          ?: listOf(uid)
      val payload =
        mapOf(
          "familyId" to familyId,
          "parentId" to uid,
          "memberUids" to existingMemberUids,
          "displayName" to cleanName,
          "ageGroup" to ageGroup.name,
          "dailyScreenLimitMinutes" to clampedLimit,
          "bedtimeStartHour" to bedtimeStartHour.coerceIn(0L, 23L),
          "bedtimeEndHour" to bedtimeEndHour.coerceIn(0L, 23L),
          "totalScreenTimeMinutes" to 0L,
          "lastActiveApp" to "Awaiting first sync",
          "safetyStatus" to SafetyStatus.SAFE.name,
          "locationSharingEnabled" to true,
          "usageAccessGranted" to false,
          "enrollmentVerified" to false,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("children").document(childId).set(payload).await()
      familyRef
        .update(
          mapOf(
            "childIds" to FieldValue.arrayUnion(childId),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(childId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun createEnrollmentToken(
    familyId: String,
    childId: String,
    childName: String,
  ): Result<EnrollmentToken> {
    val tokenId = "tok_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val path = "enrollmentTokens/$tokenId"
    return try {
      val uid = requireUserId()
      val code = generateSecureTokenCode()
      val expiresAt = System.currentTimeMillis() + 15L * 60L * 1000L
      val payload =
        mapOf(
          "familyId" to familyId,
          "parentId" to uid,
          "memberUids" to listOf(uid),
          "childId" to childId,
          "childName" to childName.trim().take(60),
          "tokenCode" to code,
          "status" to "ACTIVE",
          "expiresAtEpochMs" to expiresAt,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("enrollmentTokens").document(tokenId).set(payload).await()
      Result.success(
        EnrollmentToken(
          id = tokenId,
          familyId = familyId,
          parentId = uid,
          memberUids = listOf(uid),
          childId = childId,
          childName = childName,
          tokenCode = code,
          status = "ACTIVE",
          expiresAtEpochMs = expiresAt,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun revokeEnrollmentToken(tokenId: String): Result<Unit> {
    val path = "enrollmentTokens/$tokenId"
    return try {
      requireUserId()
      db.collection("enrollmentTokens")
        .document(tokenId)
        .update(mapOf("status" to "REVOKED", "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateChildLimits(
    childId: String,
    dailyLimitMinutes: Long,
    bedtimeStartHour: Long,
    bedtimeEndHour: Long,
  ): Result<Unit> {
    val path = "children/$childId"
    return try {
      requireUserId()
      db.collection("children")
        .document(childId)
        .update(
          mapOf(
            "dailyScreenLimitMinutes" to dailyLimitMinutes.coerceIn(15L, 720L),
            "bedtimeStartHour" to bedtimeStartHour.coerceIn(0L, 23L),
            "bedtimeEndHour" to bedtimeEndHour.coerceIn(0L, 23L),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleChildPause(child: ChildProfile): Result<Unit> {
    val path = "children/${child.id}"
    return try {
      requireUserId()
      val nextStatus =
        if (child.safetyStatus == SafetyStatus.PAUSED.name) {
          SafetyStatus.SAFE.name
        } else {
          SafetyStatus.PAUSED.name
        }
      db.collection("children")
        .document(child.id)
        .update(mapOf("safetyStatus" to nextStatus, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun upsertAppRule(
    familyId: String,
    child: ChildProfile,
    packageName: String,
    appName: String,
    dailyLimitMinutes: Long,
    blocked: Boolean,
  ): Result<Unit> {
    val ruleId = "rule_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val path = "rules/$ruleId"
    return try {
      val uid = requireUserId()
      val payload =
        mapOf(
          "familyId" to familyId,
          "childId" to child.id,
          "parentId" to uid,
          "memberUids" to child.memberUids.ifEmpty { listOf(uid) },
          "packageName" to packageName.trim().take(120),
          "appName" to appName.trim().take(80),
          "ruleType" to if (blocked) RuleType.APP_BLOCK.name else RuleType.APP_LIMIT.name,
          "blocked" to blocked,
          "dailyLimitMinutes" to dailyLimitMinutes.coerceIn(0L, 720L),
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("rules").document(ruleId).set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun createGeofenceRule(
    familyId: String,
    child: ChildProfile,
    geofenceName: String,
    latitude: Double,
    longitude: Double,
    radiusMeters: Long,
  ): Result<Unit> {
    val ruleId = "geo_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val path = "rules/$ruleId"
    return try {
      val uid = requireUserId()
      val payload =
        mapOf(
          "familyId" to familyId,
          "childId" to child.id,
          "parentId" to uid,
          "memberUids" to child.memberUids.ifEmpty { listOf(uid) },
          "ruleType" to RuleType.GEOFENCE_ZONE.name,
          "blocked" to false,
          "geofenceName" to geofenceName.trim().take(80),
          "geofenceLat" to latitude.coerceIn(-90.0, 90.0),
          "geofenceLng" to longitude.coerceIn(-180.0, 180.0),
          "geofenceRadiusMeters" to radiusMeters.coerceIn(50L, 10000L),
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("rules").document(ruleId).set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleRuleBlocked(rule: AppRule): Result<Unit> {
    val path = "rules/${rule.id}"
    return try {
      requireUserId()
      db.collection("rules")
        .document(rule.id)
        .update(mapOf("blocked" to !rule.blocked, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteRule(ruleId: String): Result<Unit> {
    val path = "rules/$ruleId"
    return try {
      requireUserId()
      db.collection("rules").document(ruleId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun acknowledgeAlert(alertId: String): Result<Unit> {
    val path = "alerts/$alertId"
    return try {
      requireUserId()
      db.collection("alerts")
        .document(alertId)
        .update(mapOf("acknowledged" to true, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteSharedMedia(media: SharedMedia): Result<Unit> {
    val path = "sharedMedia/${media.id}"
    return try {
      requireUserId()
      if (media.storagePath.isNotBlank()) {
        try {
          storage.reference.child(media.storagePath).delete().await()
        } catch (e: Exception) {
          Log.w("FamilyGuardRepo", "Storage object delete skipped: ${e.message}")
        }
      }
      db.collection("sharedMedia").document(media.id).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun updateFamilyName(familyId: String, familyName: String): Result<Unit> {
    val path = "families/$familyId"
    val clean = familyName.trim().take(60)
    if (clean.isBlank()) return Result.failure(IllegalArgumentException("Family name cannot be empty"))
    return try {
      requireUserId()
      db.collection("families")
        .document(familyId)
        .update(mapOf("familyName" to clean, "updatedAt" to FieldValue.serverTimestamp()))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteParentAccountAndData(familyId: String?): Result<Unit> {
    return try {
      val user = auth.currentUser ?: error("Not signed in")
      val uid = user.uid
      val scopedCollections =
        listOf(
          "enrollmentTokens",
          "sharedMedia",
          "rules",
          "alerts",
          "locations",
          "activity",
          "devices",
          "children",
        )
      for (col in scopedCollections) {
        val docs = db.collection(col).whereEqualTo("parentId", uid).get().await()
        for (doc in docs.documents) {
          doc.reference.delete().await()
        }
      }
      if (!familyId.isNullOrBlank()) {
        db.collection("families").document(familyId).delete().await()
      }
      db.collection("users").document(uid).delete().await()
      user.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "users/${auth.currentUser?.uid ?: "unknown"}")
      Result.failure(e)
    }
  }

  private fun generateSecureTokenCode(): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val random = SecureRandom()
    val part1 = (1..4).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
    val part2 = (1..4).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
    return "FG-$part1-$part2"
  }
}
