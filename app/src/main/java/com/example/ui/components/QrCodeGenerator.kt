package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.EnrollmentToken
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import org.json.JSONObject

fun buildQrPayloadJson(token: EnrollmentToken): String {
  return JSONObject()
    .apply {
      put("app", "FamilyGuard")
      put("tokenId", token.id)
      put("tokenCode", token.tokenCode)
      put("familyId", token.familyId)
      put("parentId", token.parentId)
      put("childId", token.childId)
      put("childName", token.childName)
      put("expiresAtEpochMs", token.expiresAtEpochMs)
    }
    .toString()
}

fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
  return try {
    val hints = mapOf(EncodeHintType.MARGIN to 1)
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    for (x in 0 until sizePx) {
      for (y in 0 until sizePx) {
        bitmap.setPixel(
          x,
          y,
          if (matrix.get(x, y)) AndroidColor.parseColor("#0F1E3D") else AndroidColor.WHITE,
        )
      }
    }
    bitmap
  } catch (_: Exception) {
    null
  }
}

@Composable
fun QrEnrollmentCard(
  token: EnrollmentToken,
  onRevoke: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val payload = remember(token) { buildQrPayloadJson(token) }
  val bitmap = remember(payload) { generateQrBitmap(payload) }
  val remainingMinutes =
    ((token.expiresAtEpochMs - System.currentTimeMillis()).coerceAtLeast(0L) / 60000L)

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.QrCode2,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = "Pair ${token.childName}'s Device",
          style = MaterialTheme.typography.titleLarge,
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = "Open FamilyGuard Child on the child's phone and scan this QR code.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(16.dp))
      Box(
        modifier =
          Modifier.size(216.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(12.dp),
        contentAlignment = Alignment.Center,
      ) {
        if (bitmap != null) {
          Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "QR pairing code for ${token.childName}",
            modifier = Modifier.size(192.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(14.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
      ) {
        Text(
          text = token.tokenCode,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onPrimaryContainer,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Timer,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "Expires in ~${remainingMinutes.coerceAtLeast(1)} min • Status: ${token.status}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(modifier = Modifier.height(12.dp))
      OutlinedButton(
        onClick = { onRevoke(token.id) },
        modifier = Modifier.testTag("revoke_qr_token_button"),
      ) {
        Text("Revoke Pairing Code")
      }
    }
  }
}
