package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AgeGroup
import com.example.data.model.ChildDevice
import com.example.data.model.ChildProfile
import com.example.data.model.EnrollmentToken
import com.example.ui.components.QrEnrollmentCard
import com.example.ui.viewmodel.FamilyDashboardData

@Composable
fun AddChildAndQrScreen(
  data: FamilyDashboardData,
  activeQrToken: EnrollmentToken?,
  isBusy: Boolean,
  onAddChildAndQr: (String, String, AgeGroup, Long, Long, Long) -> Unit,
  onGenerateQrForChild: (String, ChildProfile) -> Unit,
  onRevokeToken: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var childName by remember { mutableStateOf("") }
  var ageGroup by remember { mutableStateOf(AgeGroup.PRETEEN) }
  var dailyLimitMinutes by remember { mutableFloatStateOf(120f) }
  val familyId = data.family?.id.orEmpty()
  val displayToken =
    activeQrToken ?: data.enrollmentTokens.firstOrNull { it.status == "ACTIVE" }

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("qr_back_button")) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text("Add Child & QR Pairing", style = MaterialTheme.typography.headlineSmall)
      }
    }

    if (displayToken != null && displayToken.status == "ACTIVE") {
      item {
        QrEnrollmentCard(token = displayToken, onRevoke = onRevokeToken)
      }
    }

    item {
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
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Create Child Profile", style = MaterialTheme.typography.titleLarge)
          }

          OutlinedTextField(
            value = childName,
            onValueChange = { childName = it },
            label = { Text("Child's First Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("child_name_input"),
          )

          Text("Age Group", style = MaterialTheme.typography.labelLarge)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AgeGroup.entries.forEach { group ->
              FilterChip(
                selected = ageGroup == group,
                onClick = { ageGroup = group },
                label = { Text(group.name) },
              )
            }
          }

          Text(
            text = "Daily Screen-Time Budget: ${dailyLimitMinutes.toInt()} minutes",
            style = MaterialTheme.typography.labelLarge,
          )
          Slider(
            value = dailyLimitMinutes,
            onValueChange = { dailyLimitMinutes = it },
            valueRange = 30f..360f,
            steps = 10,
          )

          Button(
            onClick = {
              if (familyId.isNotBlank() && childName.isNotBlank()) {
                onAddChildAndQr(
                  familyId,
                  childName,
                  ageGroup,
                  dailyLimitMinutes.toLong(),
                  21L,
                  7L,
                )
                childName = ""
              }
            },
            enabled = !isBusy && familyId.isNotBlank() && childName.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("create_child_qr_button"),
          ) {
            Icon(Icons.Rounded.QrCode2, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Create Child & Generate QR Code")
          }
        }
      }
    }

    if (data.children.isNotEmpty()) {
      item {
        Text("Generate QR for Existing Child", style = MaterialTheme.typography.titleMedium)
      }
      items(data.children, key = { it.id }) { child ->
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
            Column {
              Text(child.displayName, style = MaterialTheme.typography.titleMedium)
              Text(
                text =
                  if (child.enrollmentVerified) "Paired & Verified" else "Pending device pairing",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            OutlinedButton(
              onClick = { if (familyId.isNotBlank()) onGenerateQrForChild(familyId, child) },
              modifier = Modifier.testTag("regen_qr_${child.id}"),
            ) {
              Text("New QR")
            }
          }
        }
      }
    }

    item {
      Text("Managed Devices (${data.devices.size})", style = MaterialTheme.typography.titleMedium)
    }

    if (data.devices.isEmpty()) {
      item {
        Text(
          text = "No child devices enrolled yet. Scan the QR code above using FamilyGuard Child.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      items(data.devices, key = { it.id }) { device ->
        DeviceStatusCard(device = device)
      }
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }
}

@Composable
private fun DeviceStatusCard(device: ChildDevice) {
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
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Devices,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Column {
          Text(device.deviceName, style = MaterialTheme.typography.titleMedium)
          Text(
            text = "${device.deviceModel} • ${device.osVersion} • ${device.enrollmentStatus}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.BatteryChargingFull,
          contentDescription = "Battery level",
          tint = MaterialTheme.colorScheme.tertiary,
        )
        Text("${device.batteryLevel}%", style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}
