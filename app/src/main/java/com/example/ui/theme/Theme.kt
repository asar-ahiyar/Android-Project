package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FamilyGuardDarkScheme = darkColorScheme(
  primary = Sapphire400,
  onPrimary = Navy950,
  primaryContainer = Navy700,
  onPrimaryContainer = Sky100,
  secondary = Sky400,
  onSecondary = Navy950,
  secondaryContainer = DarkCardElevated,
  onSecondaryContainer = TextPrimaryDark,
  tertiary = EmeraldSafe,
  onTertiary = Navy950,
  background = DarkSurface,
  onBackground = TextPrimaryDark,
  surface = DarkCard,
  onSurface = TextPrimaryDark,
  surfaceVariant = DarkCardElevated,
  onSurfaceVariant = TextSecondaryDark,
  error = CrimsonAlert,
  onError = Color.White,
  outline = Color(0xFF2B3E66),
)

private val FamilyGuardLightScheme = lightColorScheme(
  primary = Sapphire600,
  onPrimary = Color.White,
  primaryContainer = Sky100,
  onPrimaryContainer = Navy900,
  secondary = Navy700,
  onSecondary = Color.White,
  secondaryContainer = IceSurfaceVariant,
  onSecondaryContainer = Navy900,
  tertiary = EmeraldSafe,
  onTertiary = Color.White,
  background = IceSurface,
  onBackground = TextPrimaryLight,
  surface = WhiteCard,
  onSurface = TextPrimaryLight,
  surfaceVariant = IceSurfaceVariant,
  onSurfaceVariant = TextSecondaryLight,
  error = CrimsonAlert,
  onError = Color.White,
  outline = Color(0xFFCBD5E1),
)

val FamilyGuardShapes = Shapes(
  small = RoundedCornerShape(10.dp),
  medium = RoundedCornerShape(16.dp),
  large = RoundedCornerShape(24.dp),
  extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun FamilyGuardTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) FamilyGuardDarkScheme else FamilyGuardLightScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = FamilyGuardTypography,
    shapes = FamilyGuardShapes,
    content = content,
  )
}
