package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlin.random.Random

class FamilyGuardMessagingService : FirebaseMessagingService() {

  override fun onNewToken(token: String) {
    super.onNewToken(token)
    val uid = Firebase.auth.currentUser?.uid ?: return
    val databaseId = getString(R.string.firestore_database_id)
    FirebaseFirestore.getInstance(databaseId)
      .collection("users")
      .document(uid)
      .update(mapOf("fcmToken" to token, "updatedAt" to FieldValue.serverTimestamp()))
      .addOnFailureListener { e -> Log.w("FamilyGuardFCM", "Failed to save FCM token: ${e.message}") }
  }

  override fun onMessageReceived(message: RemoteMessage) {
    super.onMessageReceived(message)
    val title = message.notification?.title ?: message.data["title"] ?: "FamilyGuard Safety Alert"
    val body =
      message.notification?.body ?: message.data["message"] ?: "New update from a connected child device."
    showSafetyNotification(title, body)
  }

  private fun showSafetyNotification(title: String, body: String) {
    val channelId = getString(R.string.notification_channel_id)
    val channelName = getString(R.string.notification_channel_name)
    val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_HIGH).apply {
          description = "Geofence transitions, screen-time limits, and family gallery notifications."
        }
      manager.createNotificationChannel(channel)
    }

    val notification =
      NotificationCompat.Builder(this, channelId)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .build()

    manager.notify(Random.nextInt(), notification)
  }
}
