package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityReport
import com.example.data.model.AppCategory
import com.example.ui.components.CategoryBreakdownCard
import com.example.ui.components.UsageBarChart
import com.example.ui.viewmodel.FamilyDashboardData

@Composable
fun ScreenTimeAndReportsScreen(
  data: FamilyDashboardData,
  selectedChildId: String?,
  modifier: Modifier = Modifier,
) {
  var selectedPeriod by remember { mutableStateOf("DAILY") }
  val activeChildId = selectedChildId ?: data.children.firstOrNull()?.id
  val childReports =
    remember(data.activity, activeChildId, selectedPeriod) {
      data.activity
        .filter { (activeChildId == null || it.childId == activeChildId) }
        .filter {
          when (selectedPeriod) {
            "DAILY" -> it.periodType == "DAILY" || it.periodType.isBlank()
            "WEEKLY" -> it.periodType == "WEEKLY" || it.periodType == "DAILY"
            else -> true
          }
        }
        .sortedByDescending { it.durationMinutes }
    }

  val totalMinutes = childReports.sumOf { it.durationMinutes }
  val totalsByCategory =
    remember(childReports) {
      childReports.groupBy { AppCategory.safeValueOf(it.category) }.mapValues { (_, list) ->
        list.sumOf { it.durationMinutes }
      }
    }

  val chartEntries =
    remember(childReports, selectedPeriod) {
      val groupedByDate =
        childReports.groupBy { it.dateKey.takeLast(5).ifBlank { "Today" } }.map { (k, list) ->
          k to list.sumOf { it.durationMinutes }.toFloat()
        }
      if (groupedByDate.isNotEmpty()) {
        groupedByDate.take(7)
      } else {
        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").map { it to 0f }
      }
    }

  LazyColumn(
    modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Spacer(modifier = Modifier.height(4.dp))
      Text("Screen Time & App Reports", style = MaterialTheme.typography.headlineSmall)
      Text(
        text = "Transparent usage insights reported from paired child devices.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    item {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("DAILY" to "Daily", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach {
          (key, label) ->
          FilterChip(
            selected = selectedPeriod == key,
            onClick = { selectedPeriod = key },
            label = { Text(label) },
            modifier = Modifier.testTag("period_chip_$key"),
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
        Column(
          modifier = Modifier.padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Usage Trend", style = MaterialTheme.typography.titleMedium)
            Text(
              text = "${totalMinutes / 60}h ${totalMinutes % 60}m total",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }
          UsageBarChart(entries = chartEntries)
        }
      }
    }

    item {
      CategoryBreakdownCard(totalsByCategory = totalsByCategory)
    }

    item {
      Text("App Usage Breakdown", style = MaterialTheme.typography.titleMedium)
    }

    if (childReports.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Text(
            text =
              "No usage logs received yet. Grant Usage Access in FamilyGuard Child to sync daily app summaries.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    } else {
      items(childReports, key = { it.id }) { report ->
        AppUsageRowCard(report = report, maxMinutes = totalMinutes.coerceAtLeast(1L))
      }
    }

    item { Spacer(modifier = Modifier.height(16.dp)) }
  }
}

@Composable
private fun AppUsageRowCard(report: ActivityReport, maxMinutes: Long) {
  val fraction = (report.durationMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0f, 1f)
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Apps,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Column {
            Text(
              report.appName,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
              text = "${AppCategory.safeValueOf(report.category).label} • ${report.launchCount} opens",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Text(
          text = "${report.durationMinutes} min",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxWidth().height(6.dp),
      )
    }
  }
}
