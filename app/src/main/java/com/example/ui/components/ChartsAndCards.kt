package com.example.ui.components

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppCategory
import com.example.data.model.SafetyStatus
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSafe
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Sapphire500
import com.example.ui.theme.Sapphire600
import com.example.ui.theme.Sky400
import kotlin.math.min

@Composable
fun SafetyStatusPill(status: SafetyStatus, modifier: Modifier = Modifier) {
  val (bg, fg) =
    when (status) {
      SafetyStatus.SAFE -> EmeraldContainer to Color(0xFF065F46)
      SafetyStatus.LIMIT_NEAR -> AmberContainer to Color(0xFF92400E)
      SafetyStatus.GEOFENCE_ALERT -> CrimsonContainer to Color(0xFF991B1B)
      SafetyStatus.PAUSED -> Color(0xFFE2E8F0) to Navy900
    }
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(50),
    color = bg,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(fg))
      Text(
        text = status.label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = fg,
      )
    }
  }
}

@Composable
fun FamilyHeroCard(
  familyName: String,
  childrenCount: Int,
  pairedDevicesCount: Int,
  unacknowledgedAlerts: Int,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.large)
        .background(
          Brush.linearGradient(colors = listOf(Navy900, Navy800, Sapphire600))
        )
        .padding(20.dp)
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = familyName.ifBlank { "FamilyGuard Shield" },
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White,
          )
          Text(
            text = "Transparent Protection Active",
            style = MaterialTheme.typography.bodyMedium,
            color = Sky400,
          )
        }
        Surface(
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.14f),
          modifier = Modifier.size(46.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Shield,
              contentDescription = "FamilyGuard Shield Active",
              tint = Sky400,
              modifier = Modifier.size(26.dp),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        HeroStatTile(
          label = "Children",
          value = childrenCount.toString(),
          modifier = Modifier.weight(1f),
        )
        HeroStatTile(
          label = "Devices",
          value = pairedDevicesCount.toString(),
          modifier = Modifier.weight(1f),
        )
        HeroStatTile(
          label = "Alerts",
          value = unacknowledgedAlerts.toString(),
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun HeroStatTile(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = Color.White.copy(alpha = 0.12f),
  ) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = Color.White,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = Color.White.copy(alpha = 0.8f),
      )
    }
  }
}

@Composable
fun ScreenTimeGaugeRing(
  usedMinutes: Long,
  limitMinutes: Long,
  modifier: Modifier = Modifier,
) {
  val safeLimit = limitMinutes.coerceAtLeast(1L)
  val progress = (usedMinutes.toFloat() / safeLimit.toFloat()).coerceIn(0f, 1f)
  val trackColor = MaterialTheme.colorScheme.surfaceVariant
  val ringColor =
    when {
      progress >= 0.95f -> CrimsonAlert
      progress >= 0.75f -> AmberWarning
      else -> Sapphire500
    }

  Box(modifier = modifier.size(128.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val stroke = 12.dp.toPx()
      val diameter = min(size.width, size.height) - stroke
      val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
      drawArc(
        color = trackColor,
        startAngle = 0f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = topLeft,
        size = Size(diameter, diameter),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
      )
      drawArc(
        color = ringColor,
        startAngle = -90f,
        sweepAngle = 360f * progress,
        useCenter = false,
        topLeft = topLeft,
        size = Size(diameter, diameter),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
      )
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = "${usedMinutes / 60}h ${usedMinutes % 60}m",
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      )
      Text(
        text = "of ${limitMinutes / 60}h ${limitMinutes % 60}m",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun UsageBarChart(
  entries: List<Pair<String, Float>>,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val accent = MaterialTheme.colorScheme.secondary
  val track = MaterialTheme.colorScheme.surfaceVariant
  val maxVal = (entries.maxOfOrNull { it.second } ?: 1f).coerceAtLeast(1f)

  Column(modifier = modifier.fillMaxWidth()) {
    Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
      if (entries.isEmpty()) return@Canvas
      val count = entries.size
      val spacing = 12.dp.toPx()
      val barWidth = ((size.width - spacing * (count + 1)) / count).coerceAtLeast(12f)
      entries.forEachIndexed { idx, (_, value) ->
        val left = spacing + idx * (barWidth + spacing)
        drawRoundRect(
          color = track,
          topLeft = Offset(left, 0f),
          size = Size(barWidth, size.height),
          cornerRadius = CornerRadius(10f, 10f),
        )
        val barHeight = (value / maxVal) * size.height
        val barTop = size.height - barHeight
        drawRoundRect(
          brush = Brush.verticalGradient(listOf(accent, primary)),
          topLeft = Offset(left, barTop),
          size = Size(barWidth, barHeight),
          cornerRadius = CornerRadius(10f, 10f),
        )
      }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
      entries.forEach { (label, value) ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Text(
            text = "${value.toInt()}m",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}

@Composable
fun CategoryBreakdownCard(
  totalsByCategory: Map<AppCategory, Long>,
  modifier: Modifier = Modifier,
) {
  val colors =
    mapOf(
      AppCategory.EDUCATION to EmeraldSafe,
      AppCategory.VIDEO to Sapphire500,
      AppCategory.GAMES to AmberWarning,
      AppCategory.SOCIAL to CrimsonAlert,
      AppCategory.UTILITY to Sky400,
      AppCategory.OTHER to Navy800,
    )
  val total = totalsByCategory.values.sum().coerceAtLeast(1L)

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Text("Category Breakdown", style = MaterialTheme.typography.titleMedium)
      if (totalsByCategory.isEmpty()) {
        Text(
          text = "No app activity synced yet for this period.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
          Canvas(modifier = Modifier.size(104.dp)) {
            val stroke = 16.dp.toPx()
            val diameter = min(size.width, size.height) - stroke
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            var startAngle = -90f
            totalsByCategory.forEach { (category, minutes) ->
              val sweep = (minutes.toFloat() / total.toFloat()) * 360f
              drawArc(
                color = colors[category] ?: Sapphire500,
                startAngle = startAngle,
                sweepAngle = sweep.coerceAtLeast(4f),
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = stroke, cap = StrokeCap.Butt),
              )
              startAngle += sweep
            }
          }
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            totalsByCategory.entries.sortedByDescending { it.value }.forEach { (cat, mins) ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Box(
                    modifier =
                      Modifier.size(9.dp)
                        .clip(CircleShape)
                        .background(colors[cat] ?: Sapphire500)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(cat.label, style = MaterialTheme.typography.bodyMedium)
                }
                Text(
                  text = "${mins}m",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
fun EmptyFamilyStateCard(
  onAddChildClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_empty_family),
        contentDescription = "Connect your child's device illustration",
        modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(16.dp)),
        contentScale = ContentScale.Crop,
      )
      Text(
        text = "Add Your First Child Device",
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
      )
      Text(
        text =
          "Create a child profile and scan a short-lived QR code with the FamilyGuard Child app to activate transparent screen-time and location safety.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Button(
        onClick = onAddChildClick,
        modifier = Modifier.fillMaxWidth().testTag("empty_add_child_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("Add Child Device")
      }
    }
  }
}
