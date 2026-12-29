package com.example.ui.theme

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom architectural shapes inspired by the Taraqqub Malwiya emblem and Tigris River horizon.
 */
fun slantedCardShape(slantPx: Float = 24f, cornerPx: Float = 32f): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val c = cornerPx.coerceAtMost(minOf(w, h) * 0.2f)
    val s = slantPx.coerceAtMost(h * 0.14f)

    moveTo(0f, s + c)
    quadraticTo(0f, s, c, s - (s * c / w))
    lineTo(w - c, c * 0.15f)
    quadraticTo(w, 0f, w, c)
    lineTo(w, h - c)
    quadraticTo(w, h, w - c, h)
    lineTo(c, h)
    quadraticTo(0f, h, 0f, h - c)
    close()
}

fun stageBottomArcShape(curveDp: Dp = 24.dp): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val dip = (curveDp.value * 2.2f).coerceAtMost(h * 0.18f)
    moveTo(0f, 0f)
    lineTo(w, 0f)
    lineTo(w, h - dip * 0.28f)
    cubicTo(
        w * 0.72f, h,
        w * 0.30f, h - dip * 0.92f,
        0f, h - dip * 0.12f
    )
    close()
}

/**
 * Zero-allocation architectural Tigris/Malwiya ribbon texture cached via Modifier.drawWithCache.
 * Replaces standalone Canvas allocations for calm, museum-grade broadcast backdrops.
 */
@Composable
fun LogoRibbonStageBackdrop(
    accentColor: Color = CamelGold,
    lineColor: Color = OnEmerald,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val minDim = minOf(w, h)

            val primaryBand = Path().apply {
                moveTo(-w * 0.10f, h * 0.94f)
                cubicTo(w * 0.32f, h * 0.80f, w * 0.68f, h * 0.50f, w * 1.12f, h * 0.18f)
            }
            val secondaryBand = Path().apply {
                moveTo(-w * 0.06f, h * 0.64f)
                cubicTo(w * 0.28f, h * 0.52f, w * 0.62f, h * 0.26f, w * 1.08f, -h * 0.04f)
            }
            val hairLineArc = Path().apply {
                moveTo(-w * 0.04f, h * 0.78f)
                cubicTo(w * 0.34f, h * 0.64f, w * 0.70f, h * 0.36f, w * 1.06f, h * 0.08f)
            }
            val copperGlow = Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.20f), Color.Transparent),
                center = Offset(w * 0.10f, h * 0.16f),
                radius = minDim * 0.42f
            )
            val tealGlow = Brush.radialGradient(
                colors = listOf(Color(0xFF1F635D).copy(alpha = 0.28f), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.24f),
                radius = minDim * 0.52f
            )
            val stroke1 = Stroke(width = (h * 0.10f).coerceAtLeast(12f), cap = StrokeCap.Round)
            val stroke2 = Stroke(width = (h * 0.055f).coerceAtLeast(6f), cap = StrokeCap.Round)
            val strokeHair = Stroke(width = 1.2f, cap = StrokeCap.Round)

            onDrawBehind {
                drawRect(brush = tealGlow)
                drawRect(brush = copperGlow)
                drawPath(path = primaryBand, color = lineColor.copy(alpha = 0.036f), style = stroke1)
                drawPath(path = secondaryBand, color = lineColor.copy(alpha = 0.025f), style = stroke2)
                drawPath(path = hairLineArc, color = accentColor.copy(alpha = 0.14f), style = strokeHair)
            }
        }
    )
}
