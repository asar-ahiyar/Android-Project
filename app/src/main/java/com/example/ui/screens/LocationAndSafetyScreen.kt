package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppRule
import com.example.data.model.ChildProfile
import com.example.data.model.GeofenceStatus
import com.example.data.model.LocationUpdate
import com.example.data.model.RuleType
import com.example.data.model.SharedMedia
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.Sapphire500
import com.example.ui.theme.Sky400
import com.example.ui.viewmodel.FamilyDashboardData

@Composable
fun LocationAndSafetyScreen(
  data: FamilyDashboardData,
  selectedChildId: String?,
  onCreateGeofence: (String, ChildProfile, String, Double, Double, Long) -> Unit,
  onDeleteRule: (String) -> Unit,
  onAcknowledgeAlert: (String) -> Unit,
  onDeleteSharedMedia: (SharedMedia) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by remember { mutableStateOf("LOCATION") }
  var showGeofenceDialog by remember { mutableStateOf(false) }

  val selectedChild =
    data.children.firstOrNull { it.id == selectedChildId } ?: data.children.firstOrNull()
  val childLocations =
    data.locations.filter { selectedChild == null || it.childId == selectedChild.id }
  val geofenceRules =
    data.rules.filter {
      it.ruleType == RuleType.GEOFENCE_ZONE.name &&
        (selectedChild == null || it.childId == selectedChild.id)
    }

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Spacer(modifier = Modifier.height(4.dp))
      Text("Location, Gallery & Alerts", style = MaterialTheme.typography.headlineSmall)
      Spacer(modifier = Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
          selected = selectedTab == "LOCATION",
          onClick = { selectedTab = "LOCATION" },
          label = { Text("Location & Zones") },
          modifier = Modifier.testTag("safety_tab_location"),
        )
        FilterChip(
          selected = selectedTab == "GALLERY",
          onClick = { selectedTab = "GALLERY" },
          label = { Text("Gallery (${data.sharedMedia.size})") },
          modifier = Modifier.testTag("safety_tab_gallery"),
        )
        FilterChip(
          selected = selectedTab == "ALERTS",
          onClick = { selectedTab = "ALERTS" },
          label = { Text("Alerts (${data.alerts.size})") },
          modifier = Modifier.testTag("safety_tab_alerts"),
        )
      }
    }

    when (selectedTab) {
      "LOCATION" -> {
        item {
          GeofenceRadarCard(
            latestLocation = childLocations.firstOrNull(),
            geofences = geofenceRules,
            canAdd = selectedChild != null,
            onAddGeofenceClick = { showGeofenceDialog = true },
          )
        }
        if (geofenceRules.isNotEmpty()) {
          item { Text("Active Safe Zones", style = MaterialTheme.typography.titleMedium) }
          items(geofenceRules, key = { it.id }) { zone ->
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
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = EmeraldSafe)
                  Column {
                    Text(zone.geofenceName, style = MaterialTheme.typography.titleMedium)
                    Text(
                      text =
                        "Radius ${zone.geofenceRadiusMeters}m • (${String.format("%.4f", zone.geofenceLat)}, ${String.format("%.4f", zone.geofenceLng)})",
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                IconButton(onClick = { onDeleteRule(zone.id) }) {
                  Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete zone")
                }
              }
            }
          }
        }
      }

      "GALLERY" -> {
        if (data.sharedMedia.isEmpty()) {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = MaterialTheme.shapes.large,
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  Icons.Rounded.PhotoLibrary,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text("Shared Family Gallery", style = MaterialTheme.typography.titleMedium)
                Text(
                  text =
                    "Photos intentionally shared by your child from FamilyGuard Child appear here.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(data.sharedMedia, key = { it.id }) { media ->
            SharedMediaCard(media = media, onDelete = { onDeleteSharedMedia(media) })
          }
        }
      }

      "ALERTS" -> {
        if (data.alerts.isEmpty()) {
          item {
            Text(
              text = "No safety alerts recorded yet.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          items(data.alerts, key = { it.id }) { alert ->
            AlertPreviewCard(alert = alert, onAcknowledge = { onAcknowledgeAlert(alert.id) })
          }
        }
      }
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }

  if (showGeofenceDialog && selectedChild != null) {
    AddGeofenceDialog(
      onDismiss = { showGeofenceDialog = false },
      onConfirm = { name, lat, lng, radius ->
        val famId = data.family?.id ?: selectedChild.familyId
        onCreateGeofence(famId, selectedChild, name, lat, lng, radius)
        showGeofenceDialog = false
      },
    )
  }
}

@Composable
private fun GeofenceRadarCard(
  latestLocation: LocationUpdate?,
  geofences: List<AppRule>,
  canAdd: Boolean,
  onAddGeofenceClick: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("Live Location & Safe Zones", style = MaterialTheme.typography.titleLarge)
          Text(
            text =
              latestLocation?.let {
                "${GeofenceStatus.safeValueOf(it.geofenceStatus).label} • ${it.addressLabel.ifBlank { "GPS Active" }}"
              } ?: "Awaiting location update from child device",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (canAdd) {
          Button(
            onClick = onAddGeofenceClick,
            modifier = Modifier.testTag("add_geofence_button"),
          ) {
            Icon(Icons.Rounded.AddLocationAlt, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Zone")
          }
        }
      }

      Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(
          color = Sapphire500.copy(alpha = 0.14f),
          radius = size.minDimension * 0.45f,
          center = center,
        )
        drawCircle(
          color = Sapphire500.copy(alpha = 0.45f),
          radius = size.minDimension * 0.45f,
          center = center,
          style = Stroke(width = 3f),
        )
        drawCircle(
          color = Sky400.copy(alpha = 0.35f),
          radius = size.minDimension * 0.25f,
          center = center,
          style = Stroke(width = 2f),
        )
        drawCircle(
          color = if (latestLocation != null) EmeraldSafe else Sapphire500,
          radius = 14f,
          center = center,
        )
      }

      if (latestLocation != null) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text =
              "Lat ${String.format("%.5f", latestLocation.latitude)}, Lng ${String.format("%.5f", latestLocation.longitude)} (±${latestLocation.accuracyMeters.toInt()}m) • ${geofences.size} zones",
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun SharedMediaCard(media: SharedMedia, onDelete: () -> Unit) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      if (media.downloadUrl.isNotBlank()) {
        AsyncImage(
          model = media.downloadUrl,
          contentDescription = media.title,
          modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp)),
          contentScale = ContentScale.Crop,
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(media.title, style = MaterialTheme.typography.titleMedium)
          if (media.caption.isNotBlank()) {
            Text(
              media.caption,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(onClick = onDelete) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete shared photo")
        }
      }
    }
  }
}

@Composable
private fun AddGeofenceDialog(
  onDismiss: () -> Unit,
  onConfirm: (String, Double, Double, Long) -> Unit,
) {
  var name by remember { mutableStateOf("Home Zone") }
  var latText by remember { mutableStateOf("37.7749") }
  var lngText by remember { mutableStateOf("-122.4194") }
  var radius by remember { mutableFloatStateOf(250f) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Create Safe Zone Geofence") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Zone Name (Home, School)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = latText,
            onValueChange = { latText = it },
            label = { Text("Latitude") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = lngText,
            onValueChange = { lngText = it },
            label = { Text("Longitude") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Text("Radius: ${radius.toInt()} meters")
        Slider(value = radius, onValueChange = { radius = it }, valueRange = 100f..2000f)
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val lat = latText.toDoubleOrNull() ?: 37.7749
          val lng = lngText.toDoubleOrNull() ?: -122.4194
          if (name.isNotBlank()) onConfirm(name, lat, lng, radius.toLong())
        },
        enabled = name.isNotBlank(),
      ) {
        Text("Save Zone")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
