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

private val TaraqqubTigrisLightScheme = lightColorScheme(
    primary = PalmEmerald,
    onPrimary = OnEmerald,
    primaryContainer = PalmEmeraldSoft,
    onPrimaryContainer = PalmEmerald,
    secondary = CamelGold,
    onSecondary = OnEmerald,
    secondaryContainer = CamelGoldSoft,
    onSecondaryContainer = CamelGoldDeep,
    tertiary = OchreWarning,
    onTertiary = OnEmerald,
    tertiaryContainer = OchreSoft,
    onTertiaryContainer = OchreWarning,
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
    tertiary = NightWarning,
    onTertiary = NightOnPrimary,
    tertiaryContainer = NightWarningSoft,
    onTertiaryContainer = NightWarning,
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
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
        colorScheme = if (useDark) TaraqqubMidnightDarkScheme else TaraqqubTigrisLightScheme,
        typography = TaraqqubTypography,
        shapes = TaraqqubShapes,
        content = content
    )
}
