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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AppRule
import com.example.data.model.ChildProfile
import com.example.data.model.RuleType
import com.example.ui.viewmodel.FamilyDashboardData

@Composable
fun AppRestrictionsScreen(
  data: FamilyDashboardData,
  selectedChildId: String?,
  onUpdateLimits: (String, Long, Long, Long) -> Unit,
  onSaveAppRule: (String, ChildProfile, String, String, Long, Boolean) -> Unit,
  onToggleRuleBlocked: (AppRule) -> Unit,
  onDeleteRule: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val selectedChild =
    data.children.firstOrNull { it.id == selectedChildId } ?: data.children.firstOrNull()
  val appRules =
    remember(data.rules, selectedChild) {
      data.rules
        .filter { selectedChild == null || it.childId == selectedChild.id }
        .filter { it.ruleType != RuleType.GEOFENCE_ZONE.name }
    }

  var showAddRuleDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Spacer(modifier = Modifier.height(4.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("App & Time Controls", style = MaterialTheme.typography.headlineSmall)
          Text(
            text = "Manage daily budgets, bedtime, and supported app rules.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (selectedChild != null) {
          Button(
            onClick = { showAddRuleDialog = true },
            modifier = Modifier.testTag("open_add_rule_dialog_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(4.dp))
            Text("Rule")
          }
        }
      }
    }

    if (selectedChild == null) {
      item {
        Text(
          text = "Add a child profile first to configure screen-time schedules and app limits.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      item {
        DailyScheduleCard(child = selectedChild, onSaveLimits = onUpdateLimits)
      }

      item {
        Text(
          text = "App Rules for ${selectedChild.displayName} (${appRules.size})",
          style = MaterialTheme.typography.titleMedium,
        )
      }

      if (appRules.isEmpty()) {
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          ) {
            Text(
              text = "No app restrictions configured yet. Tap + Rule to add a limit or block.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(appRules, key = { it.id }) { rule ->
          AppRuleRowCard(
            rule = rule,
            onToggleBlocked = { onToggleRuleBlocked(rule) },
            onDelete = { onDeleteRule(rule.id) },
          )
        }
      }
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }

  if (showAddRuleDialog && selectedChild != null) {
    AddAppRuleDialog(
      onDismiss = { showAddRuleDialog = false },
      onConfirm = { pkg, appName, limit, blocked ->
        val familyId = data.family?.id ?: selectedChild.familyId
        onSaveAppRule(familyId, selectedChild, pkg, appName, limit, blocked)
        showAddRuleDialog = false
      },
    )
  }
}

@Composable
private fun DailyScheduleCard(
  child: ChildProfile,
  onSaveLimits: (String, Long, Long, Long) -> Unit,
) {
  var dailyLimit by remember(child.id, child.dailyScreenLimitMinutes) {
    mutableFloatStateOf(child.dailyScreenLimitMinutes.toFloat())
  }
  var bedtimeStart by remember(child.id, child.bedtimeStartHour) {
    mutableFloatStateOf(child.bedtimeStartHour.toFloat())
  }
  var bedtimeEnd by remember(child.id, child.bedtimeEndHour) {
    mutableFloatStateOf(child.bedtimeEndHour.toFloat())
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text("Daily Budget & Bedtime", style = MaterialTheme.typography.titleMedium)
      }

      Text("Daily Screen Limit: ${dailyLimit.toInt()} minutes", style = MaterialTheme.typography.bodyMedium)
      Slider(
        value = dailyLimit,
        onValueChange = { dailyLimit = it },
        valueRange = 15f..480f,
      )

      Text(
        text = "Bedtime Window: ${bedtimeStart.toInt()}:00 to ${bedtimeEnd.toInt()}:00",
        style = MaterialTheme.typography.bodyMedium,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Slider(
          value = bedtimeStart,
          onValueChange = { bedtimeStart = it },
          valueRange = 18f..23f,
          steps = 4,
          modifier = Modifier.weight(1f),
        )
        Slider(
          value = bedtimeEnd,
          onValueChange = { bedtimeEnd = it },
          valueRange = 5f..10f,
          steps = 4,
          modifier = Modifier.weight(1f),
        )
      }

      Button(
        onClick = {
          onSaveLimits(
            child.id,
            dailyLimit.toLong(),
            bedtimeStart.toLong(),
            bedtimeEnd.toLong(),
          )
        },
        modifier = Modifier.fillMaxWidth().testTag("save_schedule_button"),
      ) {
        Text("Save Schedule")
      }
    }
  }
}

@Composable
private fun AppRuleRowCard(
  rule: AppRule,
  onToggleBlocked: () -> Unit,
  onDelete: () -> Unit,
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
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column {
          Text(rule.appName.ifBlank { rule.packageName }, style = MaterialTheme.typography.titleMedium)
          Text(
            text =
              if (rule.blocked) "Blocked on child device"
              else "Daily limit: ${rule.dailyLimitMinutes} min",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically) {
        Switch(
          checked = rule.blocked,
          onCheckedChange = { onToggleBlocked() },
          modifier = Modifier.testTag("rule_switch_${rule.id}"),
        )
        IconButton(
          onClick = onDelete,
          modifier = Modifier.testTag("rule_delete_${rule.id}"),
        ) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete rule")
        }
      }
    }
  }
}

@Composable
private fun AddAppRuleDialog(
  onDismiss: () -> Unit,
  onConfirm: (String, String, Long, Boolean) -> Unit,
) {
  var appName by remember { mutableStateOf("") }
  var packageName by remember { mutableStateOf("") }
  var limitMinutes by remember { mutableFloatStateOf(45f) }
  var blocked by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add App Rule") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = appName,
          onValueChange = { appName = it },
          label = { Text("App Name (e.g., YouTube)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("rule_app_name_input"),
        )
        OutlinedTextField(
          value = packageName,
          onValueChange = { packageName = it },
          label = { Text("Package Name (e.g., com.google.android.youtube)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("rule_package_input"),
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Block App Completely")
          Switch(checked = blocked, onCheckedChange = { blocked = it })
        }
        if (!blocked) {
          Text("Daily Limit: ${limitMinutes.toInt()} min")
          Slider(
            value = limitMinutes,
            onValueChange = { limitMinutes = it },
            valueRange = 10f..240f,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (appName.isNotBlank()) {
            val resolvedPkg =
              packageName.ifBlank {
                "com.app.${appName.lowercase().replace(Regex("[^a-z0-9]"), "")}"
              }
            onConfirm(resolvedPkg, appName, limitMinutes.toLong(), blocked)
          }
        },
        enabled = appName.isNotBlank(),
        modifier = Modifier.testTag("confirm_add_rule_button"),
      ) {
        Text("Save Rule")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}
