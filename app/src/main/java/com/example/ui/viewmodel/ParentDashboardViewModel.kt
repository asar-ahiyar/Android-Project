package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ActivityReport
import com.example.data.model.AgeGroup
import com.example.data.model.AppRule
import com.example.data.model.ChildDevice
import com.example.data.model.ChildProfile
import com.example.data.model.EnrollmentToken
import com.example.data.model.Family
import com.example.data.model.LocationUpdate
import com.example.data.model.SafetyAlert
import com.example.data.model.SharedMedia
import com.example.data.model.UserProfile
import com.example.data.repository.FamilyGuardRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>

  data class Success<T>(val data: T) : UiState<T>

  data class Error(val message: String) : UiState<Nothing>
}

data class FamilyDashboardData(
  val userProfile: UserProfile? = null,
  val family: Family? = null,
  val children: List<ChildProfile> = emptyList(),
  val devices: List<ChildDevice> = emptyList(),
  val activity: List<ActivityReport> = emptyList(),
  val locations: List<LocationUpdate> = emptyList(),
  val alerts: List<SafetyAlert> = emptyList(),
  val rules: List<AppRule> = emptyList(),
  val sharedMedia: List<SharedMedia> = emptyList(),
  val enrollmentTokens: List<EnrollmentToken> = emptyList(),
)

private data class CoreFamilyStreams(
  val profile: UserProfile?,
  val family: Family?,
  val children: List<ChildProfile>,
  val devices: List<ChildDevice>,
  val activity: List<ActivityReport>,
)

private data class SafetyStreams(
  val locations: List<LocationUpdate>,
  val alerts: List<SafetyAlert>,
  val rules: List<AppRule>,
  val media: List<SharedMedia>,
  val tokens: List<EnrollmentToken>,
)

class ParentDashboardViewModel(
  private val repository: FamilyGuardRepository,
  private val currentUserId: String,
) : ViewModel() {

  private val _selectedChildId = MutableStateFlow<String?>(null)
  val selectedChildId: StateFlow<String?> = _selectedChildId.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _isBusy = MutableStateFlow(false)
  val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

  private val _activeQrToken = MutableStateFlow<EnrollmentToken?>(null)
  val activeQrToken: StateFlow<EnrollmentToken?> = _activeQrToken.asStateFlow()

  init {
    viewModelScope.launch {
      val user = Firebase.auth.currentUser
      if (user != null && user.uid == currentUserId) {
        repository.ensureParentProfileAndFamily(user).onFailure { err ->
          _statusMessage.value = err.localizedMessage ?: "Failed to sync parent profile"
        }
      }
    }
  }

  private val coreStreams =
    combine(
      repository.observeUserProfile(currentUserId),
      repository.observeFamily(currentUserId),
      repository.observeChildren(currentUserId),
      repository.observeDevices(currentUserId),
      repository.observeActivity(currentUserId),
    ) { profile, family, children, devices, activity ->
      CoreFamilyStreams(profile, family, children, devices, activity)
    }

  private val safetyStreams =
    combine(
      repository.observeLocations(currentUserId),
      repository.observeAlerts(currentUserId),
      repository.observeRules(currentUserId),
      repository.observeSharedMedia(currentUserId),
      repository.observeEnrollmentTokens(currentUserId),
    ) { locations, alerts, rules, media, tokens ->
      SafetyStreams(locations, alerts, rules, media, tokens)
    }

  val dashboardState: StateFlow<UiState<FamilyDashboardData>> =
    combine(coreStreams, safetyStreams) { core, safety ->
        val data =
          FamilyDashboardData(
            userProfile = core.profile,
            family = core.family,
            children = core.children,
            devices = core.devices,
            activity = core.activity,
            locations = safety.locations,
            alerts = safety.alerts,
            rules = safety.rules,
            sharedMedia = safety.media,
            enrollmentTokens = safety.tokens,
          )
        if (_selectedChildId.value == null && core.children.isNotEmpty()) {
          _selectedChildId.value = core.children.first().id
        }
        UiState.Success(data) as UiState<FamilyDashboardData>
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing family dashboard", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Unable to load family data"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  fun selectChild(childId: String) {
    _selectedChildId.value = childId
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun addChildAndGenerateQr(
    familyId: String,
    name: String,
    ageGroup: AgeGroup,
    dailyLimitMinutes: Long,
    bedtimeStartHour: Long,
    bedtimeEndHour: Long,
  ) {
    viewModelScope.launch {
      _isBusy.value = true
      val childResult =
        repository.addChildProfile(
          familyId = familyId,
          displayName = name,
          ageGroup = ageGroup,
          dailyScreenLimitMinutes = dailyLimitMinutes,
          bedtimeStartHour = bedtimeStartHour,
          bedtimeEndHour = bedtimeEndHour,
        )
      childResult
        .onSuccess { childId ->
          _selectedChildId.value = childId
          repository
            .createEnrollmentToken(familyId = familyId, childId = childId, childName = name)
            .onSuccess { token ->
              _activeQrToken.value = token
              _statusMessage.value = "Child profile added. Scan QR code with FamilyGuard Child."
            }
            .onFailure { err ->
              _statusMessage.value = err.localizedMessage ?: "Child added, QR generation failed."
            }
        }
        .onFailure { err ->
          _statusMessage.value = err.localizedMessage ?: "Could not add child profile."
        }
      _isBusy.value = false
    }
  }

  fun generateQrForChild(familyId: String, child: ChildProfile) {
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .createEnrollmentToken(familyId = familyId, childId = child.id, childName = child.displayName)
        .onSuccess { token ->
          _activeQrToken.value = token
          _statusMessage.value = "New pairing QR code ready (expires in 15 min)."
        }
        .onFailure { err ->
          _statusMessage.value = err.localizedMessage ?: "Failed to generate QR code."
        }
      _isBusy.value = false
    }
  }

  fun revokeToken(tokenId: String) {
    viewModelScope.launch {
      repository
        .revokeEnrollmentToken(tokenId)
        .onSuccess {
          if (_activeQrToken.value?.id == tokenId) _activeQrToken.value = null
          _statusMessage.value = "Enrollment token revoked."
        }
        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to revoke token." }
    }
  }

  fun togglePause(child: ChildProfile) {
    viewModelScope.launch {
      repository
        .toggleChildPause(child)
        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to update pause state." }
    }
  }

  fun updateLimits(childId: String, dailyLimit: Long, bedtimeStart: Long, bedtimeEnd: Long) {
    viewModelScope.launch {
      repository
        .updateChildLimits(childId, dailyLimit, bedtimeStart, bedtimeEnd)
        .onSuccess { _statusMessage.value = "Screen-time & bedtime schedule saved." }
        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to update limits." }
    }
  }

  fun saveAppRule(
    familyId: String,
    child: ChildProfile,
    packageName: String,
    appName: String,
    dailyLimitMinutes: Long,
    blocked: Boolean,
  ) {
    viewModelScope.launch {
      repository
        .upsertAppRule(familyId, child, packageName, appName, dailyLimitMinutes, blocked)
        .onSuccess { _statusMessage.value = "Rule saved for $appName." }
        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to save rule." }
    }
  }

  fun toggleRuleBlocked(rule: AppRule) {
    viewModelScope.launch {
      repository
        .toggleRuleBlocked(rule)
        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to toggle rule." }
    }
  }

  fun deleteRule(ruleId: String) {
    viewModelScope.launch {
      repository
        .deleteRule(ruleId)
        .onSuccess { _statusMessage.value = "Rule removed." }
        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete rule." }
    }
  }

  fun createGeofence(
    familyId: String,
    child: ChildProfile,
    name: String,
    lat: Double,
    lng: Double,
    radiusMeters: Long,
  ) {
    viewModelScope.launch {
      repository
        .createGeofenceRule(familyId, child, name, lat, lng, radiusMeters)
        .onSuccess { _statusMessage.value = "Safe zone \"$name\" added." }
        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to create geofence." }
    }
  }

  fun acknowledgeAlert(alertId: String) {
    viewModelScope.launch {
      repository
        .acknowledgeAlert(alertId)
        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to acknowledge alert." }
    }
  }

  fun deleteSharedMedia(media: SharedMedia) {
    viewModelScope.launch {
      repository
        .deleteSharedMedia(media)
        .onSuccess { _statusMessage.value = "Shared photo deleted." }
        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete media." }
    }
  }

  fun updateFamilyName(familyId: String, newName: String) {
    viewModelScope.launch {
      repository
        .updateFamilyName(familyId, newName)
        .onSuccess { _statusMessage.value = "Family name updated." }
        .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to update family name." }
    }
  }

  fun deleteAccount(familyId: String?, onDeleted: () -> Unit) {
    viewModelScope.launch {
      _isBusy.value = true
      repository
        .deleteParentAccountAndData(familyId)
        .onSuccess {
          _isBusy.value = false
          onDeleted()
        }
        .onFailure { err ->
          _isBusy.value = false
          _statusMessage.value =
            err.localizedMessage ?: "Re-authentication may be required before account deletion."
        }
    }
  }

  private companion object {
    const val TAG = "ParentDashboardVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
