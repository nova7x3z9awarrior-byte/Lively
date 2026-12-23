package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LoopCastColorScheme =
  darkColorScheme(
    primary = TikTokCyan,
    onPrimary = StudioBackground,
    primaryContainer = TikTokCyanSoft,
    onPrimaryContainer = StudioTextPrimary,
    secondary = WhatsAppEmerald,
    onSecondary = StudioBackground,
    secondaryContainer = WhatsAppEmeraldSoft,
    onSecondaryContainer = StudioTextPrimary,
    tertiary = TikTokCoral,
    onTertiary = StudioTextPrimary,
    background = StudioBackground,
    onBackground = StudioTextPrimary,
    surface = StudioSurface,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = StudioTextSecondary,
    outline = StudioSurfaceBorder,
    outlineVariant = StudioSurfaceBorderStrong,
    error = StudioError,
    onError = StudioTextPrimary,
  )

private val LoopCastShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
  )

@Composable
fun LoopCastTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = LoopCastColorScheme,
    typography = Typography,
    shapes = LoopCastShapes,
    content = content,
  )
}
