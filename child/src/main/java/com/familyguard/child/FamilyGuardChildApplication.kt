package com.familyguard.child

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class FamilyGuardChildApplication : Application() {
  override fun onCreate() {
    super.onCreate()
    initializeFirebaseIfConfigured()
  }

  private fun initializeFirebaseIfConfigured() {
    if (FirebaseApp.getApps(this).isNotEmpty()) return
    val apiKey = BuildConfig.FIREBASE_API_KEY
    val appId = BuildConfig.FIREBASE_APP_ID
    val projectId = BuildConfig.FIREBASE_PROJECT_ID
    if (apiKey.isBlank() || appId.isBlank() || projectId.isBlank()) {
      Log.w("FamilyGuardChildApp", "Firebase config fields are empty; skipping manual init.")
      return
    }
    val options =
      FirebaseOptions.Builder()
        .setApiKey(apiKey)
        .setApplicationId(appId)
        .setProjectId(projectId)
        .apply {
          if (BuildConfig.FIREBASE_PROJECT_NUMBER.isNotBlank()) {
            setGcmSenderId(BuildConfig.FIREBASE_PROJECT_NUMBER)
          }
          if (BuildConfig.FIREBASE_STORAGE_BUCKET.isNotBlank()) {
            setStorageBucket(BuildConfig.FIREBASE_STORAGE_BUCKET)
          }
        }
        .build()
    FirebaseApp.initializeApp(this, options)
  }
}
