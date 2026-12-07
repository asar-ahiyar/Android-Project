package com.familyguard.child.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.familyguard.child.R
import com.familyguard.child.data.ChildPairingState
import com.familyguard.child.data.ChildQrPayload
import com.familyguard.child.data.ChildRuleItem
import com.familyguard.child.telemetry.LocalAppUsageItem
import com.familyguard.child.telemetry.LocationGeofenceHelper
import com.familyguard.child.telemetry.UsageTelemetryCollector
import com.familyguard.child.ui.theme.EmeraldSafe
import com.familyguard.child.ui.theme.Navy800
import com.familyguard.child.ui.theme.Navy900
import com.familyguard.child.ui.theme.Sapphire600
import com.familyguard.child.ui.theme.Sky400

@Composable
fun ChildWelcomeScreen(
  onStartQrScan: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize().padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      Box(
        modifier = Modifier.fillMaxWidth().height(210.dp).clip(MaterialTheme.shapes.large)
      ) {
        Image(
          painter = painterResource(id = R.drawable.img_welcome_shield),
          contentDescription = "FamilyGuard Child Welcome Shield",
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(Brush.verticalGradient(listOf(Color.Transparent, Navy900.copy(alpha = 0.88f))))
              .padding(18.dp),
          contentAlignment = Alignment.BottomStart,
        ) {
          Column {
            Text(
              text = stringResource(id = R.string.child_welcome_title),
              style = MaterialTheme.typography.headlineMedium,
              color = Color.White,
            )
            Text(
              text = stringResource(id = R.string.child_welcome_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.9f),
            )
          }
        }
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = EmeraldSafe)
            Text("Transparent Safety Promise", style = MaterialTheme.typography.titleMedium)
          }
          Text(
            text = stringResource(id = R.string.transparency_promise),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      Button(
        onClick = onStartQrScan,
        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("child_scan_qr_button"),
      ) {
        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Scan Parent QR Code")
      }
    }
  }
}

@Composable
fun EnrollmentVerificationScreen(
  payload: ChildQrPayload,
  isBusy: Boolean,
  errorMessage: String?,
  onConfirmConnect: () -> Unit,
  onCancel: () -> Unit,
) {
  BackHandler { onCancel() }
  Column(
    modifier = Modifier.fillMaxSize().padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Text("Confirm Family Connection", style = MaterialTheme.typography.headlineMedium)
    Card(
      modifier = Modifier.fillMaxWidth(),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Child Profile: ${payload.childName}", style = MaterialTheme.typography.titleLarge)
        Text("Pairing Code: ${payload.tokenCode}", style = MaterialTheme.typography.bodyMedium)
        Text("Family ID: ${payload.familyId}", style = MaterialTheme.typography.labelMedium)
      }
    }
    if (errorMessage != null) {
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
      ) {
        Text(
          text = errorMessage,
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.padding(12.dp),
        )
      }
    }
    Button(
      onClick = onConfirmConnect,
      enabled = !isBusy,
      modifier = Modifier.fillMaxWidth().height(52.dp).testTag("confirm_pair_button"),
    ) {
      if (isBusy) {
        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
      } else {
        Text("Verify & Connect to Parent")
      }
    }
    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
      Text("Scan Again")
    }
  }
}

@Composable
fun ChildDashboardScreen(
  pairing: ChildPairingState,
  rules: List<ChildRuleItem>,
  usageItems: List<LocalAppUsageItem>,
  onSyncNow: () -> Unit,
  onOpenPermissions: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val totalMinutes = usageItems.sumOf { it.durationMinutes }

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Spacer(modifier = Modifier.height(4.dp))
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(Navy900, Navy800, Sapphire600)))
            .padding(20.dp)
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text("Hi, ${pairing.childName}", style = MaterialTheme.typography.headlineSmall, color = Color.White)
              Text("Connected to FamilyGuard", style = MaterialTheme.typography.bodyMedium, color = Sky400)
            }
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = Sky400, modifier = Modifier.size(32.dp))
          }
          Text(
            text = "Today's Screen Time: ${totalMinutes / 60}h ${totalMinutes % 60}m • ${rules.size} active rules",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
          )
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = onSyncNow,
          modifier = Modifier.weight(1f).testTag("child_sync_now_button"),
        ) {
          Icon(Icons.Rounded.Sync, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Sync Now")
        }
        OutlinedButton(
          onClick = onOpenPermissions,
          modifier = Modifier.weight(1f).testTag("child_open_permissions_button"),
        ) {
          Text("Permissions")
        }
      }
    }

    item {
      Text("Active App Limits & Rules", style = MaterialTheme.typography.titleMedium)
    }

    if (rules.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Text(
            text = "No app restrictions set by parent right now.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    } else {
      items(rules, key = { it.id }) { rule ->
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(rule.appName.ifBlank { rule.geofenceName.ifBlank { rule.ruleType } }, style = MaterialTheme.typography.titleMedium)
            Text(
              text = if (rule.blocked) "Paused" else "${rule.dailyLimitMinutes}m limit",
              style = MaterialTheme.typography.labelLarge,
              color = if (rule.blocked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    item {
      Text("Today's App Activity", style = MaterialTheme.typography.titleMedium)
    }

    if (usageItems.isEmpty()) {
      item {
        Text(
          text = "Enable Usage Access in Permissions to see your daily app usage breakdown.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(usageItems, key = { it.packageName }) { item ->
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Icon(Icons.Rounded.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Column {
                Text(item.appName, style = MaterialTheme.typography.titleMedium)
                Text(item.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            Text("${item.durationMinutes} min", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }
}

@Composable
fun ChildShareAndLocationScreen(
  pairing: ChildPairingState,
  onToggleLocationSharing: (Boolean) -> Unit,
  onSharePhoto: (Uri, String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
  var photoTitle by remember { mutableStateOf("") }
  var photoCaption by remember { mutableStateOf("") }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) selectedPhotoUri = uri
    }

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Spacer(modifier = Modifier.height(4.dp))
      Text("Location & Gallery Sharing", style = MaterialTheme.typography.headlineSmall)
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = EmeraldSafe)
            Column {
              Text("Location Sharing Status", style = MaterialTheme.typography.titleMedium)
              Text(
                text = if (pairing.locationSharingEnabled) "Sharing GPS & Safe Zones with Parent" else "Location sharing paused",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Switch(
            checked = pairing.locationSharingEnabled,
            onCheckedChange = onToggleLocationSharing,
            modifier = Modifier.testTag("child_location_switch"),
          )
        }
      }
    }

    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Share a Photo with Family", style = MaterialTheme.typography.titleMedium)
          }
          Text(
            text = "Only photos you explicitly pick here are shared with your parent.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            modifier = Modifier.fillMaxWidth().testTag("pick_gallery_photo_button"),
          ) {
            Text("Choose Photo via Android Photo Picker")
          }
          if (selectedPhotoUri != null) {
            AsyncImage(
              model = selectedPhotoUri,
              contentDescription = "Selected photo preview",
              modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(14.dp)),
              contentScale = ContentScale.Crop,
            )
            OutlinedTextField(
              value = photoTitle,
              onValueChange = { photoTitle = it },
              label = { Text("Photo Title") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = photoCaption,
              onValueChange = { photoCaption = it },
              label = { Text("Caption (Optional)") },
              modifier = Modifier.fillMaxWidth(),
            )
            Button(
              onClick = {
                val uri = selectedPhotoUri ?: return@Button
                onSharePhoto(uri, photoTitle, photoCaption)
                selectedPhotoUri = null
                photoTitle = ""
                photoCaption = ""
              },
              modifier = Modifier.fillMaxWidth().testTag("upload_shared_photo_button"),
            ) {
              Text("Share Photo to Family Gallery")
            }
          }
        }
      }
    }
  }
}

@Composable
fun ChildPermissionsAndPrivacyScreen(
  onUnpair: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val hasUsage = UsageTelemetryCollector.hasUsageStatsPermission(context)
  val hasLocation = LocationGeofenceHelper.hasLocationPermission(context)
  val hasCamera =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
      PackageManager.PERMISSION_GRANTED
  val hasNotifications =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else true

  val locationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
  val notificationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Spacer(modifier = Modifier.height(4.dp))
      Text("Permissions & Privacy", style = MaterialTheme.typography.headlineSmall)
    }

    item {
      PermissionItemCard(
        title = "App Usage Access",
        description = "Allows sharing daily screen-time totals and app usage durations.",
        granted = hasUsage,
        onAction = {
          context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        },
      )
    }
    item {
      PermissionItemCard(
        title = "Precise Location & Geofencing",
        description = "Shares your GPS location and safe zone enter/exit status with your parent.",
        granted = hasLocation,
        onAction = {
          locationLauncher.launch(
            arrayOf(
              Manifest.permission.ACCESS_FINE_LOCATION,
              Manifest.permission.ACCESS_COARSE_LOCATION,
            )
          )
        },
      )
    }
    item {
      PermissionItemCard(
        title = "Safety Notifications",
        description = "Shows screen-time reminders and family safety updates.",
        granted = hasNotifications,
        onAction = {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
          }
        },
      )
    }
    item {
      PermissionItemCard(
        title = "Camera (QR Pairing Only)",
        description = "Used strictly when scanning the parent's pairing QR code.",
        granted = hasCamera,
        onAction = {},
      )
    }
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("What FamilyGuard Never Accesses", style = MaterialTheme.typography.titleMedium)
          Text(
            text = stringResource(id = R.string.transparency_promise),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = onUnpair,
            modifier = Modifier.fillMaxWidth().testTag("child_unpair_button"),
          ) {
            Text("Disconnect This Device")
          }
        }
      }
    }
  }
}

@Composable
private fun PermissionItemCard(
  title: String,
  description: String,
  granted: Boolean,
  onAction: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
          description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      if (granted) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = "Granted", tint = EmeraldSafe)
      } else {
        OutlinedButton(onClick = onAction) { Text("Grant") }
      }
    }
  }
}
