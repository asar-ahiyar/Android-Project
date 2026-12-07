package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ThemeModePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.familyGuardDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "familyguard_parent_prefs")

class ThemePreferencesRepository(private val context: Context) {
  private val themeKey = stringPreferencesKey("theme_mode")
  private val notificationsKey = booleanPreferencesKey("notifications_enabled")
  private val welcomeDismissedKey = booleanPreferencesKey("welcome_seen")

  val themeMode: Flow<ThemeModePreference> =
    context.familyGuardDataStore.data.map { prefs ->
      val raw = prefs[themeKey]
      enumValues<ThemeModePreference>().firstOrNull { it.name == raw }
        ?: ThemeModePreference.SYSTEM
    }

  val notificationsEnabled: Flow<Boolean> =
    context.familyGuardDataStore.data.map { prefs -> prefs[notificationsKey] ?: true }

  val welcomeSeen: Flow<Boolean> =
    context.familyGuardDataStore.data.map { prefs -> prefs[welcomeDismissedKey] ?: false }

  suspend fun setThemeMode(mode: ThemeModePreference) {
    context.familyGuardDataStore.edit { prefs -> prefs[themeKey] = mode.name }
  }

  suspend fun setNotificationsEnabled(enabled: Boolean) {
    context.familyGuardDataStore.edit { prefs -> prefs[notificationsKey] = enabled }
  }

  suspend fun setWelcomeSeen(seen: Boolean) {
    context.familyGuardDataStore.edit { prefs -> prefs[welcomeDismissedKey] = seen }
  }
}
