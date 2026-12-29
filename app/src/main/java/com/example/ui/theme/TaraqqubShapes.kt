package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom architectural shapes derived directly from Taraqqub's official Iraqi logo:
 * - Slanted rising ribbon cards (mirroring the ascending stacked layers of the emblem)
 * - Sweeping asymmetric Midnight Tigris Lapis broadcast stage floor
 */
fun slantedCardShape(slantPx: Float = 26f, cornerPx: Float = 36f): Shape = GenericShape { size, _ ->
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

fun stageBottomArcShape(curveDp: Dp = 28.dp): Shape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    val dip = (curveDp.value * 2.6f).coerceAtMost(h * 0.22f)
    moveTo(0f, 0f)
    lineTo(w, 0f)
    lineTo(w, h - dip * 0.35f)
    cubicTo(
        w * 0.68f, h,
        w * 0.28f, h - dip * 1.1f,
        0f, h - dip * 0.15f
    )
    close()
}

/**
 * Subtle geometric ribbon watermark echoing the user's official Taraqqub logo silhouette.
 */
@Composable
fun LogoRibbonStageBackdrop(
    accentColor: Color = CamelGold,
    lineColor: Color = OnEmerald,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Lower sweeping ivory ribbon arc (subtle architectural texture)
        val band1 = Path().apply {
            moveTo(-w * 0.08f, h * 0.92f)
            cubicTo(w * 0.35f, h * 0.80f, w * 0.72f, h * 0.56f, w * 1.08f, h * 0.28f)
        }
        drawPath(
            path = band1,
            color = lineColor.copy(alpha = 0.045f),
            style = Stroke(width = h * 0.12f, cap = StrokeCap.Round)
        )

        val band2 = Path().apply {
            moveTo(-w * 0.05f, h * 0.62f)
            cubicTo(w * 0.28f, h * 0.50f, w * 0.64f, h * 0.30f, w * 1.05f, h * 0.02f)
        }
        drawPath(
            path = band2,
            color = lineColor.copy(alpha = 0.032f),
            style = Stroke(width = h * 0.075f, cap = StrokeCap.Round)
        )

        // Subtle terracotta summit beacon accent in far upper corner
        drawCircle(
            color = accentColor.copy(alpha = 0.16f),
            radius = minOf(w, h) * 0.18f,
            center = Offset(w * 0.08f, h * 0.16f)
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.28f),
            radius = minOf(w, h) * 0.045f,
            center = Offset(w * 0.16f, h * 0.22f)
        )
    }
}
