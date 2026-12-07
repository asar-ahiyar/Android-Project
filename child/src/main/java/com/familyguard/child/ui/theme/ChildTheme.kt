package com.familyguard.child.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.familyguard.child.R

val Navy950 = Color(0xFF071126)
val Navy900 = Color(0xFF0F1E3D)
val Navy800 = Color(0xFF172C57)
val Sapphire600 = Color(0xFF2563EB)
val Sapphire400 = Color(0xFF60A5FA)
val Sky400 = Color(0xFF38BDF8)
val EmeraldSafe = Color(0xFF10B981)
val AmberWarning = Color(0xFFF59E0B)
val CrimsonAlert = Color(0xFFEF4444)

private val ChildDarkScheme = darkColorScheme(
  primary = Sapphire400,
  onPrimary = Navy950,
  primaryContainer = Navy800,
  onPrimaryContainer = Color(0xFFE0F2FE),
  secondary = Sky400,
  onSecondary = Navy950,
  tertiary = EmeraldSafe,
  onTertiary = Navy950,
  background = Color(0xFF0B1426),
  onBackground = Color(0xFFF1F5F9),
  surface = Color(0xFF13203B),
  onSurface = Color(0xFFF1F5F9),
  surfaceVariant = Color(0xFF1A2B4D),
  onSurfaceVariant = Color(0xFF94A3B8),
  error = CrimsonAlert,
  onError = Color.White,
)

private val ChildLightScheme = lightColorScheme(
  primary = Sapphire600,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFE0F2FE),
  onPrimaryContainer = Navy900,
  secondary = Navy800,
  onSecondary = Color.White,
  tertiary = EmeraldSafe,
  onTertiary = Color.White,
  background = Color(0xFFF4F7FC),
  onBackground = Color(0xFF0F172A),
  surface = Color.White,
  onSurface = Color(0xFF0F172A),
  surfaceVariant = Color(0xFFE7EEF9),
  onSurfaceVariant = Color(0xFF475569),
  error = CrimsonAlert,
  onError = Color.White,
)

private val PlusJakarta = FontFamily(Font(R.font.plus_jakarta_sans, FontWeight.SemiBold))
private val Inter = FontFamily(Font(R.font.inter, FontWeight.Normal))

private val ChildTypography = Typography(
  headlineMedium = TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.Bold, fontSize = 24.sp),
  headlineSmall = TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
  titleLarge = TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.SemiBold, fontSize = 18.sp),
  titleMedium = TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
  bodyLarge = TextStyle(fontFamily = Inter, fontSize = 15.sp, lineHeight = 22.sp),
  bodyMedium = TextStyle(fontFamily = Inter, fontSize = 14.sp, lineHeight = 20.sp),
  labelLarge = TextStyle(fontFamily = PlusJakarta, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
  labelMedium = TextStyle(fontFamily = Inter, fontWeight = FontWeight.Medium, fontSize = 12.sp),
)

private val ChildShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(24.dp),
)

@Composable
fun FamilyGuardChildTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  MaterialTheme(
    colorScheme = if (darkTheme) ChildDarkScheme else ChildLightScheme,
    typography = ChildTypography,
    shapes = ChildShapes,
    content = content,
  )
}
