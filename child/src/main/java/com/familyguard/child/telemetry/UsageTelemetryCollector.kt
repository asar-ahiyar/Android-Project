package com.familyguard.child.telemetry

import android.Manifest
import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.app.PendingIntent
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.BatteryManager
import android.os.Build
import android.os.Process
import android.util.Log
import androidx.core.content.ContextCompat
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import com.google.android.gms.location.GeofencingRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.util.Calendar
import kotlinx.coroutines.tasks.await

data class LocalAppUsageItem(
  val packageName: String,
  val appName: String,
  val category: String,
  val durationMinutes: Long,
)

object UsageTelemetryCollector {
  fun hasUsageStatsPermission(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(
          AppOpsManager.OPSTR_GET_USAGE_STATS,
          Process.myUid(),
          context.packageName,
        )
      } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(
          AppOpsManager.OPSTR_GET_USAGE_STATS,
          Process.myUid(),
          context.packageName,
        )
      }
    return mode == AppOpsManager.MODE_ALLOWED
  }

  fun collectTodayUsage(context: Context): List<LocalAppUsageItem> {
    if (!hasUsageStatsPermission(context)) return emptyList()
    val usageManager =
      context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyList()
    val cal = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val start = cal.timeInMillis
    val end = System.currentTimeMillis()
    val stats = usageManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
    val pm = context.packageManager

    return stats
      .filter { it.totalTimeInForeground >= 60_000L }
      .sortedByDescending { it.totalTimeInForeground }
      .take(15)
      .map { stat ->
        val label =
          try {
            val appInfo = pm.getApplicationInfo(stat.packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
          } catch (_: Exception) {
            stat.packageName.substringAfterLast(".")
          }
        LocalAppUsageItem(
          packageName = stat.packageName,
          appName = label.take(80),
          category = inferCategory(stat.packageName),
          durationMinutes = (stat.totalTimeInForeground / 60_000L).coerceAtLeast(1L),
        )
      }
  }

  private fun inferCategory(pkg: String): String {
    val lower = pkg.lowercase()
    return when {
      "khan" in lower || "duolingo" in lower || "classroom" in lower -> "EDUCATION"
      "youtube" in lower || "netflix" in lower || "video" in lower -> "VIDEO"
      "game" in lower || "roblox" in lower || "minecraft" in lower -> "GAMES"
      "instagram" in lower || "snapchat" in lower || "tiktok" in lower -> "SOCIAL"
      "chrome" in lower || "settings" in lower || "maps" in lower -> "UTILITY"
      else -> "OTHER"
    }
  }

  fun getBatteryPercentage(context: Context): Int {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
    return bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 100
  }
}

object LocationGeofenceHelper {
  fun hasLocationPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
  }

  @SuppressLint("MissingPermission")
  suspend fun fetchCurrentLocation(context: Context): Location? {
    if (!hasLocationPermission(context)) return null
    return try {
      val client = LocationServices.getFusedLocationProviderClient(context)
      client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
        ?: client.lastLocation.await()
    } catch (e: Exception) {
      Log.w("ChildLocation", "Failed to get location: ${e.message}")
      null
    }
  }

  @SuppressLint("MissingPermission")
  fun registerGeofence(
    context: Context,
    zoneId: String,
    lat: Double,
    lng: Double,
    radiusMeters: Float,
  ) {
    if (!hasLocationPermission(context)) return
    val geofencingClient = LocationServices.getGeofencingClient(context)
    val geofence =
      Geofence.Builder()
        .setRequestId(zoneId)
        .setCircularRegion(lat, lng, radiusMeters.coerceAtLeast(50f))
        .setExpirationDuration(Geofence.NEVER_EXPIRE)
        .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER or Geofence.GEOFENCE_TRANSITION_EXIT)
        .build()

    val request =
      GeofencingRequest.Builder()
        .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
        .addGeofence(geofence)
        .build()

    val intent = Intent(context, GeofenceTransitionReceiver::class.java)
    val pendingIntent =
      PendingIntent.getBroadcast(
        context,
        zoneId.hashCode(),
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
      )

    geofencingClient.addGeofences(request, pendingIntent).addOnFailureListener { e ->
      Log.w("ChildGeofence", "Geofence registration skipped: ${e.message}")
    }
  }
}

class GeofenceTransitionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val event = GeofencingEvent.fromIntent(intent) ?: return
    if (event.hasError()) {
      Log.w("GeofenceReceiver", "Geofencing error code=${event.errorCode}")
      return
    }
    val transition = event.geofenceTransition
    val zoneIds = event.triggeringGeofences?.joinToString { it.requestId }.orEmpty()
    Log.i("GeofenceReceiver", "Geofence transition=$transition zones=$zoneIds")
  }
}
