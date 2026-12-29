package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TaraqqubLapisColorScheme = lightColorScheme(
    primary = PalmEmerald,
    onPrimary = OnEmerald,
    primaryContainer = PalmEmeraldSoft,
    onPrimaryContainer = PalmEmerald,
    secondary = CamelGold,
    onSecondary = EspressoInk,
    secondaryContainer = CamelGoldSoft,
    onSecondaryContainer = CamelGoldDeep,
    tertiary = LiveCrimson,
    onTertiary = OnEmerald,
    tertiaryContainer = LiveCrimsonSoft,
    onTertiaryContainer = LiveCrimson,
    background = AlabasterCanvas,
    onBackground = EspressoInk,
    surface = SurfaceIvory,
    onSurface = EspressoInk,
    surfaceVariant = SurfaceSand,
    onSurfaceVariant = UmberSecondary,
    outline = SandBorder,
    outlineVariant = DividerSand,
    error = LiveCrimson,
    onError = OnEmerald,
    errorContainer = LiveCrimsonSoft,
    onErrorContainer = LiveCrimson
)

val TaraqqubShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun TaraqqubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TaraqqubLapisColorScheme,
        typography = TaraqqubTypography,
        shapes = TaraqqubShapes,
        content = content
    )
}
