package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeModePreference {
  SYSTEM,
  LIGHT,
  DARK,
}

enum class AgeGroup(val label: String) {
  CHILD("Child (6-9)"),
  PRETEEN("Pre-Teen (10-12)"),
  TEEN("Teen (13-17)"),
  ;

  companion object {
    fun safeValueOf(raw: String?): AgeGroup =
      enumValues<AgeGroup>().firstOrNull { it.name == raw } ?: PRETEEN
  }
}

enum class SafetyStatus(val label: String) {
  SAFE("Protected"),
  LIMIT_NEAR("Limit Near"),
  GEOFENCE_ALERT("Zone Alert"),
  PAUSED("Paused"),
  ;

  companion object {
    fun safeValueOf(raw: String?): SafetyStatus =
      enumValues<SafetyStatus>().firstOrNull { it.name == raw } ?: SAFE
  }
}

enum class AppCategory(val label: String) {
  EDUCATION("Education"),
  VIDEO("Video"),
  GAMES("Games"),
  SOCIAL("Social"),
  UTILITY("Utility"),
  OTHER("Other"),
  ;

  companion object {
    fun safeValueOf(raw: String?): AppCategory =
      enumValues<AppCategory>().firstOrNull { it.name == raw } ?: OTHER
  }
}

enum class GeofenceStatus(val label: String) {
  INSIDE("Inside Safe Zone"),
  OUTSIDE("Outside Safe Zone"),
  UNKNOWN("Location Pending"),
  ;

  companion object {
    fun safeValueOf(raw: String?): GeofenceStatus =
      enumValues<GeofenceStatus>().firstOrNull { it.name == raw } ?: UNKNOWN
  }
}

enum class RuleType(val label: String) {
  APP_LIMIT("Daily App Limit"),
  APP_BLOCK("App Restriction"),
  GEOFENCE_ZONE("Safe Zone Geofence"),
  BEDTIME("Bedtime Schedule"),
  ;

  companion object {
    fun safeValueOf(raw: String?): RuleType =
      enumValues<RuleType>().firstOrNull { it.name == raw } ?: APP_LIMIT
  }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val email: String = "",
  val displayName: String = "",
  val photoUrl: String = "",
  val role: String = "parent",
  val familyId: String = "",
  val fcmToken: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Family(
  @DocumentId val id: String = "",
  val ownerParentId: String = "",
  val familyName: String = "",
  val memberUids: List<String> = emptyList(),
  val parentUids: List<String> = emptyList(),
  val childIds: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChildProfile(
  @DocumentId val id: String = "",
  val familyId: String = "",
  val parentId: String = "",
  val memberUids: List<String> = emptyList(),
  val displayName: String = "",
  val ageGroup: String = AgeGroup.PRETEEN.name,
  val dailyScreenLimitMinutes: Long = 120L,
  val bedtimeStartHour: Long = 21L,
  val bedtimeEndHour: Long = 7L,
  val totalScreenTimeMinutes: Long = 0L,
  val lastActiveApp: String = "",
  val safetyStatus: String = SafetyStatus.SAFE.name,
  val locationSharingEnabled: Boolean = true,
  val usageAccessGranted: Boolean = false,
  val enrollmentVerified: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChildDevice(
  @DocumentId val id: String = "",
  val familyId: String = "",
  val childId: String = "",
  val parentId: String = "",
  val memberUids: List<String> = emptyList(),
  val deviceName: String = "",
  val deviceModel: String = "",
  val osVersion: String = "",
  val appType: String = "CHILD",
  val enrollmentStatus: String = "PENDING",
  val batteryLevel: Long = 100L,
  val fcmToken: String = "",
  @ServerTimestamp val lastSyncAt: Timestamp? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ActivityReport(
  @DocumentId val id: String = "",
  val familyId: String = "",
  val childId: String = "",
  val parentId: String = "",
  val memberUids: List<String> = emptyList(),
  val dateKey: String = "",
  val packageName: String = "",
  val appName: String = "",
  val category: String = AppCategory.OTHER.name,
  val durationMinutes: Long = 0L,
  val launchCount: Long = 0L,
  val periodType: String = "DAILY",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class LocationUpdate(
  @DocumentId val id: String = "",
  val familyId: String = "",
  val childId: String = "",
  val parentId: String = "",
  val memberUids: List<String> = emptyList(),
  val latitude: Double = 0.0,
  val longitude: Double = 0.0,
  val accuracyMeters: Double = 0.0,
  val addressLabel: String = "",
  val geofenceName: String = "",
  val geofenceStatus: String = GeofenceStatus.UNKNOWN.name,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SafetyAlert(
  @DocumentId val id: String = "",
  val familyId: String = "",
  val childId: String = "",
  val parentId: String = "",
  val memberUids: List<String> = emptyList(),
  val alertType: String = "SCREEN_LIMIT",
  val severity: String = "INFO",
  val title: String = "",
  val message: String = "",
  val acknowledged: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppRule(
  @DocumentId val id: String = "",
  val familyId: String = "",
  val childId: String = "",
  val parentId: String = "",
  val memberUids: List<String> = emptyList(),
  val packageName: String = "",
  val appName: String = "",
  val ruleType: String = RuleType.APP_LIMIT.name,
  val blocked: Boolean = false,
  val dailyLimitMinutes: Long = 60L,
  val geofenceName: String = "",
  val geofenceLat: Double = 0.0,
  val geofenceLng: Double = 0.0,
  val geofenceRadiusMeters: Long = 250L,
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SharedMedia(
  @DocumentId val id: String = "",
  val familyId: String = "",
  val childId: String = "",
  val parentId: String = "",
  val memberUids: List<String> = emptyList(),
  val uploaderUid: String = "",
  val title: String = "",
  val caption: String = "",
  val storagePath: String = "",
  val downloadUrl: String = "",
  val mimeType: String = "image/jpeg",
  val bytesSize: Long = 0L,
  val approvedByChild: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class EnrollmentToken(
  @DocumentId val id: String = "",
  val familyId: String = "",
  val parentId: String = "",
  val memberUids: List<String> = emptyList(),
  val childId: String = "",
  val childName: String = "",
  val tokenCode: String = "",
  val status: String = "ACTIVE",
  val expiresAtEpochMs: Long = 0L,
  val redeemedDeviceId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)
