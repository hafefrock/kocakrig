package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val Color_YellowContainer = androidx.compose.ui.graphics.Color(0xFF313114)

private val KocakRigColorScheme = darkColorScheme(
    primary = SketchYellow,
    onPrimary = OnSketchYellow,
    primaryContainer = Color_YellowContainer,
    onPrimaryContainer = SketchYellow,
    secondary = HandleSky,
    onSecondary = InkBlack,
    secondaryContainer = StudioSurfaceHighest,
    onSecondaryContainer = TextPrimary,
    tertiary = ElectricCoral,
    onTertiary = TextPrimary,
    background = StudioBg,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = ElectricCoral,
    onError = TextPrimary,
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun KocakRigTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = KocakRigColorScheme,
        typography = AppTypography,
        shapes = StudioShapes,
        content = content,
    )
}
