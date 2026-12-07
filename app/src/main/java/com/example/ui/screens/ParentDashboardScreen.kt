package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ChildProfile
import com.example.data.model.SafetyAlert
import com.example.data.model.SafetyStatus
import com.example.ui.components.EmptyFamilyStateCard
import com.example.ui.components.FamilyHeroCard
import com.example.ui.components.SafetyStatusPill
import com.example.ui.components.ScreenTimeGaugeRing
import com.example.ui.viewmodel.FamilyDashboardData

@Composable
fun ParentDashboardScreen(
  data: FamilyDashboardData,
  selectedChildId: String?,
  onSelectChild: (String) -> Unit,
  onTogglePause: (ChildProfile) -> Unit,
  onAcknowledgeAlert: (String) -> Unit,
  onNavigateAddChild: () -> Unit,
  onNavigateReports: () -> Unit,
  onNavigateRules: () -> Unit,
  onNavigateSafety: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val selectedChild =
    data.children.firstOrNull { it.id == selectedChildId } ?: data.children.firstOrNull()
  val unacknowledgedAlerts = data.alerts.filter { !it.acknowledged }
  val pairedCount = data.devices.count { it.enrollmentStatus == "PAIRED" }

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Spacer(modifier = Modifier.height(4.dp))
      FamilyHeroCard(
        familyName = data.family?.familyName ?: "My Family",
        childrenCount = data.children.size,
        pairedDevicesCount = pairedCount,
        unacknowledgedAlerts = unacknowledgedAlerts.size,
      )
    }

    if (data.children.isEmpty()) {
      item {
        EmptyFamilyStateCard(onAddChildClick = onNavigateAddChild)
      }
    } else {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          data.children.forEach { child ->
            FilterChip(
              selected = child.id == selectedChild?.id,
              onClick = { onSelectChild(child.id) },
              label = { Text(child.displayName) },
              modifier = Modifier.testTag("child_chip_${child.id}"),
            )
          }
          OutlinedButton(
            onClick = onNavigateAddChild,
            modifier = Modifier.testTag("add_child_chip_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Child")
          }
        }
      }

      if (selectedChild != null) {
        item {
          val childStatus = SafetyStatus.safeValueOf(selectedChild.safetyStatus)
          val isPaused = childStatus == SafetyStatus.PAUSED
          val childLocation = data.locations.firstOrNull { it.childId == selectedChild.id }
          val childDevices = data.devices.filter { it.childId == selectedChild.id }

          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column {
                  Text(selectedChild.displayName, style = MaterialTheme.typography.headlineSmall)
                  Text(
                    text =
                      "${childDevices.size} device(s) • Last app: ${selectedChild.lastActiveApp.ifBlank { "None yet" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                SafetyStatusPill(status = childStatus)
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
              ) {
                ScreenTimeGaugeRing(
                  usedMinutes = selectedChild.totalScreenTimeMinutes,
                  limitMinutes = selectedChild.dailyScreenLimitMinutes,
                )
                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text =
                      "Bedtime: ${selectedChild.bedtimeStartHour}:00 - ${selectedChild.bedtimeEndHour}:00",
                    style = MaterialTheme.typography.bodyMedium,
                  )
                  Text(
                    text =
                      childLocation?.let {
                        "Zone: ${it.geofenceName.ifBlank { it.addressLabel.ifBlank { "Live GPS" } }}"
                      } ?: "Location: Waiting for child sync",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                      onClick = { onTogglePause(selectedChild) },
                      modifier = Modifier.weight(1f).testTag("toggle_pause_button"),
                    ) {
                      Icon(
                        imageVector =
                          if (isPaused) Icons.Rounded.PlayCircle else Icons.Rounded.PauseCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(if (isPaused) "Resume" else "Pause")
                    }
                    FilledTonalButton(
                      onClick = onNavigateAddChild,
                      modifier = Modifier.testTag("pair_qr_shortcut_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = "QR Pairing",
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Quick Controls", style = MaterialTheme.typography.titleMedium)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            QuickActionTile(
              icon = Icons.Rounded.BarChart,
              title = "Usage Reports",
              subtitle = "Daily & weekly",
              onClick = onNavigateReports,
              modifier = Modifier.weight(1f).testTag("quick_reports_tile"),
            )
            QuickActionTile(
              icon = Icons.Rounded.Block,
              title = "App Rules",
              subtitle = "${data.rules.size} active",
              onClick = onNavigateRules,
              modifier = Modifier.weight(1f).testTag("quick_rules_tile"),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            QuickActionTile(
              icon = Icons.Rounded.LocationOn,
              title = "Location & Zones",
              subtitle = "${data.locations.size} updates",
              onClick = onNavigateSafety,
              modifier = Modifier.weight(1f).testTag("quick_location_tile"),
            )
            QuickActionTile(
              icon = Icons.Rounded.PhotoLibrary,
              title = "Shared Gallery",
              subtitle = "${data.sharedMedia.size} photos",
              onClick = onNavigateSafety,
              modifier = Modifier.weight(1f).testTag("quick_gallery_tile"),
            )
          }
        }
      }

      item {
        Text("Recent Safety Alerts", style = MaterialTheme.typography.titleMedium)
      }

      if (unacknowledgedAlerts.isEmpty()) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "All clear! No unacknowledged alerts right now.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(unacknowledgedAlerts.take(5), key = { it.id }) { alert ->
          AlertPreviewCard(alert = alert, onAcknowledge = { onAcknowledgeAlert(alert.id) })
        }
      }
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }
}

@Composable
private fun QuickActionTile(
  icon: ImageVector,
  title: String,
  subtitle: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.clickable(onClick = onClick),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
      Text(title, style = MaterialTheme.typography.titleMedium)
      Text(
        subtitle,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun AlertPreviewCard(
  alert: SafetyAlert,
  onAcknowledge: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = Icons.Rounded.WarningAmber,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.error,
        )
        Column {
          Text(
            alert.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
          )
          Text(
            alert.message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      if (!alert.acknowledged) {
        FilledTonalButton(
          onClick = onAcknowledge,
          modifier = Modifier.testTag("ack_alert_${alert.id}"),
        ) {
          Text("Ack")
        }
      }
    }
  }
}
