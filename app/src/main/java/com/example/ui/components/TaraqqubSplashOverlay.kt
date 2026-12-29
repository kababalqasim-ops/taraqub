package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.BrandWordmarkStyle
import com.example.ui.theme.CamelGold
import com.example.ui.theme.LogoRibbonStageBackdrop
import com.example.ui.theme.NightInk
import com.example.ui.theme.NightInkMuted
import com.example.ui.theme.StageDeepBottom
import com.example.ui.theme.StageDeepMid
import com.example.ui.theme.StageDeepTop
import com.example.ui.theme.TabularNumericStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Calm Midnight Tigris launch overlay:
 * Bounded curved-trajectory entrance for the original Malwiya mark that settles and freezes
 * cleanly (no endless pulsing loops), honoring DESIGN.md motion restraint.
 * Tapping anywhere skips immediately.
 */
@Composable
fun TaraqqubSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(140)),
        exit = fadeOut(tween(340)),
        modifier = modifier.fillMaxSize()
    ) {
        val markProgress = remember { Animatable(0f) }
        val wordmarkAlpha = remember { Animatable(0f) }
        val footerAlpha = remember { Animatable(0f) }

        LaunchedEffect(Unit) {
            launch {
                markProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(180L)
                wordmarkAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(320L)
                footerAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
            delay(1450L)
            onFinished()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(StageDeepTop, StageDeepMid, StageDeepBottom))
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onFinished
                )
        ) {
            LogoRibbonStageBackdrop(
                accentColor = CamelGold,
                lineColor = NightInk,
                modifier = Modifier.matchParentSize()
            )

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Original Malwiya mark arrives along a subtle curved rise, then rests still
                Box(
                    modifier = Modifier
                        .size(112.dp)
                        .graphicsLayer {
                            val p = markProgress.value
                            val inv = 1f - p
                            alpha = p.coerceIn(0f, 1f)
                            scaleX = 0.88f + 0.12f * p
                            scaleY = 0.88f + 0.12f * p
                            translationY = inv * 28f * density
                            translationX = inv * inv * 12f * density
                        }
                        .clip(RoundedCornerShape(28.dp))
                        .border(1.5.dp, CamelGold.copy(alpha = 0.65f), RoundedCornerShape(28.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.taraqqub_icon_fg),
                        contentDescription = "شعار ترقّب",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(Modifier.height(22.dp))

                Text(
                    text = "ترقّب",
                    style = BrandWordmarkStyle,
                    color = NightInk,
                    modifier = Modifier.graphicsLayer {
                        val p = wordmarkAlpha.value
                        alpha = p
                        translationY = (1f - p) * 14f * density
                    }
                )

                Spacer(Modifier.height(10.dp))

                HorizontalDivider(
                    color = CamelGold.copy(alpha = 0.55f),
                    thickness = 1.dp,
                    modifier = Modifier
                        .width(44.dp)
                        .graphicsLayer {
                            alpha = wordmarkAlpha.value
                            scaleX = wordmarkAlpha.value.coerceAtLeast(0.1f)
                        }
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 28.dp)
                    .graphicsLayer { alpha = footerAlpha.value },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "تطوير ربيع العراقي — العراق",
                    style = MaterialTheme.typography.titleSmall,
                    color = NightInk.copy(alpha = 0.88f)
                )
                Text(
                    text = "الإصدار ${BuildConfig.VERSION_NAME}",
                    style = TabularNumericStyle,
                    color = NightInkMuted
                )
            }
        }
    }
}
