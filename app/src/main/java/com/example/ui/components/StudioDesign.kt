package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.sin
import kotlin.math.PI
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.OnEmerald

val BrandNight = Color(0xFF102638)
val BrandCopper = Color(0xFFF4BC91)
val BrandIvory = Color(0xFFFFF6E7)
val BrandMuted = Color(0xFFC2D0D7)

private data class BrandPiece(
    val drawable: Int, val start: Float, val offsetX: Float, val offsetY: Float,
    val angle: Float, val pivotX: Float, val pivotY: Float,
    val left: Float, val right: Float, val sweepFromLeft: Boolean
) {
    fun time(progress: Float) = ((progress - start) / .48f).coerceIn(0f, 1f)
}

// Original mark's five layers: paint each along its own arch, with an alternate brush direction.
private val brandPieces = listOf(
    BrandPiece(R.drawable.brand_part_base, 0f, -.10f, .17f, -5f, .50f, .74f, 130f/512, 384f/512, true),
    BrandPiece(R.drawable.brand_part_ribbon, .13f, .24f, .11f, 7f, .50f, .64f, 149f/512, 363f/512, false),
    BrandPiece(R.drawable.brand_part_slender, .26f, -.23f, .05f, -7f, .48f, .52f, 171f/512, 319f/512, true),
    BrandPiece(R.drawable.brand_part_upper, .39f, .20f, -.08f, 6f, .50f, .42f, 171f/512, 342f/512, false),
    BrandPiece(R.drawable.brand_part_cap, .52f, .07f, -.26f, -12f, .50f, .28f, 193f/512, 319f/512, true)
)

/** Five independently arriving pieces rebuild the original Malwiya mark. The tile never moves.
 * Once assembled, render the unchanged published asset to avoid keeping five live layers. */
@Composable
fun AnimatedBrandMark(size: Dp, modifier: Modifier = Modifier, animate: Boolean = true) {
    val progress = remember(animate) { Animatable(if (animate) 0f else 1f) }
    var assembled by remember(animate) { mutableStateOf(!animate) }
    LaunchedEffect(animate) {
        if (animate) {
            progress.animateTo(1f, tween(1440, easing = LinearEasing))
            assembled = true
        }
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(Modifier.size(size * .94f).clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF0D1A2B)).semantics { contentDescription = "شعار ترقّب" }) {
            if (assembled) {
                Image(painterResource(R.drawable.taraqqub_icon_fg), contentDescription = null,
                    contentScale = ContentScale.Fit, modifier = Modifier.matchParentSize())
            } else {
                brandPieces.forEach { piece ->
                    Image(painterResource(piece.drawable), contentDescription = null, contentScale = ContentScale.Fit,
                        modifier = Modifier.matchParentSize().graphicsLayer {
                            val t = piece.time(progress.value)
                            val remaining = (1f - t) * (1f - t) * (1f - t)
                            transformOrigin = TransformOrigin(piece.pivotX, piece.pivotY)
                            // A curved brush trajectory rather than a straight translation.
                            val arch = sin(t * PI).toFloat() * (1f - t)
                            translationX = this.size.width * (piece.offsetX * remaining + arch * piece.angle / 100f)
                            translationY = this.size.height * (piece.offsetY * remaining - arch * .13f)
                            rotationZ = piece.angle * remaining
                            scaleX = 1f - .10f * remaining
                            scaleY = scaleX
                            alpha = (t * 5f).coerceIn(0f, 1f)
                        }.drawWithContent {
                            val t = piece.time(progress.value)
                            if (t >= .88f) drawContent()
                            else if (t > 0f) {
                                val paint = (t / .88f).coerceIn(0f, 1f)
                                val w = this.size.width
                                val h = this.size.height
                                val start = (piece.left - .18f) * w
                                val end = (piece.right + .18f) * w
                                val edge = if (piece.sweepFromLeft) start + (end - start) * paint
                                           else end - (end - start) * paint
                                // Slanted brush edge crosses only the layer being painted.
                                val stroke = Path().apply {
                                    if (piece.sweepFromLeft) {
                                        moveTo(0f, 0f); lineTo(edge, 0f)
                                        lineTo(edge - w * .12f, h); lineTo(0f, h)
                                    } else {
                                        moveTo(edge, 0f); lineTo(w, 0f)
                                        lineTo(w, h); lineTo(edge + w * .12f, h)
                                    }
                                    close()
                                }
                                clipPath(stroke) { this@drawWithContent.drawContent() }
                            }
                        })
                }
            }
        }
    }
}

/**
 * Lapis and copper bands echo the Malwiya spiral. Paths/brushes are cached by size.
 * Only the bounded reveal reads animated state in the drawing phase.
 */
@Composable
fun BroadcastBackdrop(modifier: Modifier = Modifier, motionKey: Any? = Unit, animated: Boolean = true) {
    val reveal = remember { Animatable(1f) }
    LaunchedEffect(motionKey, animated) {
        if (animated) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(780, easing = FastOutSlowInEasing))
        } else reveal.snapTo(1f)
    }
    Box(modifier.background(Brush.verticalGradient(listOf(Color(0xFF1C3647), BrandNight, Color(0xFF091824))))
        .drawWithCache {
            val w = size.width
            val h = size.height
            val light = Brush.radialGradient(listOf(Color(0xFFAC6F43).copy(alpha = .22f), Color.Transparent),
                Offset(w * .14f, h * .12f), (w * .9f).coerceAtLeast(1f))
            val bands = List(5) { i ->
                val y = h * (.80f + .055f * i)
                Path().apply {
                    moveTo(-w * .18f, y)
                    cubicTo(w * .07f, y - h * .015f, w * .51f, y - h * .065f, w * .87f, y - h * .235f)
                    cubicTo(w * 1.04f, y - h * .32f, w * 1.10f, y - h * .37f, w * 1.12f, y - h * .43f)
                }
            }
            val lineWidth = .85.dp.toPx()
            onDrawBehind {
                drawRect(light)
                bands.forEachIndexed { i, path ->
                    drawPath(path, BrandCopper.copy(alpha = .058f + i * .012f), style = Stroke(lineWidth))
                }
                // A copper glint follows the round transition then fades into the fixed architecture.
                val f = reveal.value
                if (f < 1f) clipRect(right = w * f) {
                    drawPath(bands[2], BrandCopper.copy(alpha = .45f * (1f - f)), style = Stroke(2.dp.toPx()))
                }
            }
        })
}

/** First-result entrances are bounded; subsequent flood traffic stays visually quiet. */
@Composable
fun Modifier.resultEntrance(key: Any, enabled: Boolean = true, distance: Dp = 10.dp, duration: Int = 280): Modifier {
    // Latch the entrance on first composition for a stable item. Recomposition from
    // later arrivals must not restart or cancel its animation.
    val reveal = remember(key) { Animatable(if (enabled) .84f else 1f) }
    LaunchedEffect(reveal) { if (reveal.value < 1f) reveal.animateTo(1f, tween(duration, easing = FastOutSlowInEasing)) }
    return graphicsLayer {
        val p = reveal.value
        alpha = p
        translationY = (1f - p) * 2.8f * distance.toPx()
    }
}
