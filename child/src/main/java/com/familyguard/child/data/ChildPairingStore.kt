package com.familyguard.child.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.childDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "familyguard_child_pairing")

data class ChildPairingState(
  val isPaired: Boolean = false,
  val familyId: String = "",
  val parentId: String = "",
  val childId: String = "",
  val childName: String = "",
  val deviceId: String = "",
  val locationSharingEnabled: Boolean = true,
  val lastSyncAtEpochMs: Long = 0L,
)

class ChildPairingStore(private val context: Context) {
  private val pairedKey = booleanPreferencesKey("is_paired")
  private val familyIdKey = stringPreferencesKey("family_id")
  private val parentIdKey = stringPreferencesKey("parent_id")
  private val childIdKey = stringPreferencesKey("child_id")
  private val childNameKey = stringPreferencesKey("child_name")
  private val deviceIdKey = stringPreferencesKey("device_id")
  private val locationEnabledKey = booleanPreferencesKey("location_enabled")
  private val lastSyncKey = longPreferencesKey("last_sync_ms")

  val pairingState: Flow<ChildPairingState> =
    context.childDataStore.data.map { prefs ->
      ChildPairingState(
        isPaired = prefs[pairedKey] ?: false,
        familyId = prefs[familyIdKey] ?: "",
        parentId = prefs[parentIdKey] ?: "",
        childId = prefs[childIdKey] ?: "",
        childName = prefs[childNameKey] ?: "",
        deviceId = prefs[deviceIdKey] ?: "",
        locationSharingEnabled = prefs[locationEnabledKey] ?: true,
        lastSyncAtEpochMs = prefs[lastSyncKey] ?: 0L,
      )
    }

  suspend fun savePairing(
    familyId: String,
    parentId: String,
    childId: String,
    childName: String,
    deviceId: String,
  ) {
    context.childDataStore.edit { prefs ->
      prefs[pairedKey] = true
      prefs[familyIdKey] = familyId
      prefs[parentIdKey] = parentId
      prefs[childIdKey] = childId
      prefs[childNameKey] = childName
      prefs[deviceIdKey] = deviceId
      prefs[lastSyncKey] = System.currentTimeMillis()
    }
  }

  suspend fun setLocationSharingEnabled(enabled: Boolean) {
    context.childDataStore.edit { prefs -> prefs[locationEnabledKey] = enabled }
  }

  suspend fun markSynced() {
    context.childDataStore.edit { prefs -> prefs[lastSyncKey] = System.currentTimeMillis() }
  }

  suspend fun clearPairing() {
    context.childDataStore.edit { prefs -> prefs.clear() }
  }
}
