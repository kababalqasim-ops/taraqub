package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.example.data.model.AppAppearance

private val TaraqqubLapisLightScheme = lightColorScheme(
    primary = PalmEmerald,
    onPrimary = OnEmerald,
    primaryContainer = PalmEmeraldSoft,
    onPrimaryContainer = PalmEmerald,
    secondary = CamelGold,
    onSecondary = OnEmerald,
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

private val TaraqqubMidnightDarkScheme = darkColorScheme(
    primary = NightPrimary,
    onPrimary = NightOnPrimary,
    primaryContainer = NightPrimarySoft,
    onPrimaryContainer = NightPrimary,
    secondary = NightCopper,
    onSecondary = NightOnPrimary,
    secondaryContainer = NightCopperSoft,
    onSecondaryContainer = NightCopper,
    tertiary = NightDanger,
    onTertiary = NightDangerSoft,
    tertiaryContainer = NightDangerSoft,
    onTertiaryContainer = NightDanger,
    background = NightCanvas,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = NightSurfaceAlt,
    onSurfaceVariant = NightInkMuted,
    outline = NightBorder,
    outlineVariant = NightDivider,
    error = NightDanger,
    onError = NightDangerSoft,
    errorContainer = NightDangerSoft,
    onErrorContainer = NightDanger
)

val TaraqqubShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun TaraqqubTheme(
    appearance: AppAppearance = AppAppearance.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (appearance) {
        AppAppearance.DARK -> true
        AppAppearance.LIGHT -> false
        AppAppearance.SYSTEM -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (useDark) TaraqqubMidnightDarkScheme else TaraqqubLapisLightScheme,
        typography = TaraqqubTypography,
        shapes = TaraqqubShapes,
        content = content
    )
}

