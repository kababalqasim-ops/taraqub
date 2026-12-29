package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
    secondary = CamelGoldDeep,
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

val TaraqqubShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp)
)

enum class AppAppearance(val label: String) { SYSTEM("تلقائي"), LIGHT("فاتح"), DARK("داكن") }
class AppearanceController(val value: AppAppearance, val change: (AppAppearance) -> Unit)
val LocalAppearance = staticCompositionLocalOf { AppearanceController(AppAppearance.SYSTEM) {} }

@Composable
fun TaraqqubTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("appearance", 0) }
    var appearance by remember { mutableStateOf(AppAppearance.entries.firstOrNull { it.name == prefs.getString("theme", "") } ?: AppAppearance.SYSTEM) }
    val dark = appearance == AppAppearance.DARK || (appearance == AppAppearance.SYSTEM && isSystemInDarkTheme())
    val scheme = if (dark) darkColorScheme(
        primary = Color(0xFFA8D9CC), onPrimary = Color(0xFF0F3835),
        secondary = Color(0xFFF2B896), onSecondary = Color(0xFF4E2518),
        secondaryContainer = Color(0xFF563226), onSecondaryContainer = Color(0xFFFFDBCA),
        background = Color(0xFF101C28), onBackground = Color(0xFFF7F3E7),
        surface = Color(0xFF152433), onSurface = Color(0xFFF7F3E7),
        surfaceVariant = Color(0xFF263746), onSurfaceVariant = Color(0xFFBCCAD3),
        primaryContainer = Color(0xFF273E50), onPrimaryContainer = Color(0xFFF7F3E7),
        outline = Color(0xFF71818E), outlineVariant = Color(0xFF344653)
    ) else TaraqqubLapisColorScheme
    CompositionLocalProvider(LocalAppearance provides AppearanceController(appearance) {
        appearance = it; prefs.edit().putString("theme", it.name).apply()
    }) {
        MaterialTheme(colorScheme = scheme, typography = TaraqqubTypography, shapes = TaraqqubShapes, content = content)
    }
}
