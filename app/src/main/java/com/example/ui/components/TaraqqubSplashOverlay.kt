package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.provider.Settings
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.ui.theme.OnEmerald
import kotlinx.coroutines.delay

/** A skippable one-shot reveal of the exact published mark. */
@Composable
fun TaraqqubSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(0)),
        exit = fadeOut(tween(220)),
        modifier = modifier.fillMaxSize()
    ) {
        val context = LocalContext.current
        val motionEnabled = remember {
            runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }.getOrDefault(true)
        }
        val word = remember { Animatable(if (motionEnabled) 0f else 1f) }
        LaunchedEffect(Unit) {
            if (motionEnabled) {
                delay(860)
                word.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
                delay(300)
            }
            onFinished()
        }
        Box(
            Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "تخطي المقدمة",
                role = Role.Button,
                onClick = onFinished
            )
        ) {
            BroadcastBackdrop(Modifier.matchParentSize(), animated = false)
            Column(
                Modifier.align(Alignment.Center).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedBrandMark(174.dp, animate = motionEnabled)
                Text(
                    "ترقّب", color = OnEmerald, style = MaterialTheme.typography.displayLarge.copy(fontFamily = com.example.ui.theme.YearOfTheCamelFont),
                    modifier = Modifier.graphicsLayer {
                        alpha = word.value
                        translationY = (1f - word.value) * 12.dp.toPx()
                    }
                )
            }
            Column(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(BuildConfig.VERSION_NAME, color = OnEmerald.copy(alpha = .56f), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
