package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.LiveConnectionStatus
import com.example.data.model.MatchedWinner
import com.example.ui.theme.CamelGold
import com.example.ui.theme.CamelGoldDeep
import com.example.ui.theme.NightBorder
import com.example.ui.theme.NightInk
import com.example.ui.theme.NightInkMuted
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.RankBronze
import com.example.ui.theme.RankSilver
import com.example.ui.theme.StageDeepBottom
import com.example.ui.theme.StageDeepMid
import com.example.ui.theme.StageDeepTop
import com.example.ui.theme.TabularNumericStyle

/**
 * Unboxed broadcast status readout:
 * - Pulsing indicator is reserved STRICTLY for real active live or connecting telemetry.
 * - Uses graphicsLayer phase deferral so animation never triggers recomposition.
 * - Always paired with explicit Arabic text (never color-only signaling).
 */
@Composable
fun LiveStatusBadge(
    status: LiveConnectionStatus,
    modifier: Modifier = Modifier,
    isReconnecting: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val (label, dotColor) = when {
        status == LiveConnectionStatus.CONNECTED_LIVE -> "مباشر" to colors.error
        status == LiveConnectionStatus.CONNECTED_SIMULATION -> "محاكاة" to colors.tertiary
        status == LiveConnectionStatus.CONNECTING && isReconnecting -> "إعادة ربط" to colors.tertiary
        status == LiveConnectionStatus.CONNECTING -> "جارٍ الربط" to colors.primary
        status == LiveConnectionStatus.ERROR -> "خطأ اتصال" to colors.error
        else -> "غير متصل" to colors.onSurfaceVariant
    }

    val isPulsing = status == LiveConnectionStatus.CONNECTED_LIVE ||
        status == LiveConnectionStatus.CONNECTING

    Row(
        modifier = modifier.semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = "حالة الاتصال: $label"
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        if (isPulsing) {
            val infiniteTransition = rememberInfiniteTransition(label = "live_pulse")
            val pulseAlpha by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = 0.32f,
                animationSpec = infiniteRepeatable(tween(760), RepeatMode.Reverse),
                label = "pulse_alpha"
            )
            val pulseScale by infiniteTransition.animateFloat(
                initialValue = 1.15f,
                targetValue = 0.85f,
                animationSpec = infiniteRepeatable(tween(760), RepeatMode.Reverse),
                label = "pulse_scale"
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .graphicsLayer {
                        scaleX = pulseScale
                        scaleY = pulseScale
                        alpha = pulseAlpha
                    }
                    .background(dotColor, CircleShape)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(dotColor, CircleShape)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = dotColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Theme-aware 3-column Tigris & Copper Winner Podium (kept for backwards compatibility).
 */
@Composable
fun HeritageWinnerPodium(
    winners: List<MatchedWinner>,
    showAvatars: Boolean,
    answerRevealed: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val first = winners.getOrNull(0)
    val second = winners.getOrNull(1)
    val third = winners.getOrNull(2)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Column(modifier = Modifier.padding(top = 18.dp, bottom = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PodiumColumn(second, 2, showAvatars, Modifier.weight(1f))
                PodiumColumn(first, 1, showAvatars, Modifier.weight(1.14f))
                PodiumColumn(third, 3, showAvatars, Modifier.weight(1f))
            }

            if (winners.size > 3) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = colors.outlineVariant)
                val extras = winners.drop(3).take(12)
                extras.forEachIndexed { idx, w ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RankNumberBadge(rank = w.rank, size = 28.dp)
                        if (showAvatars) {
                            SmallAvatar(w.avatarUrl, w.displayName, colors.primary, 30.dp)
                        }
                        Text(
                            text = w.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatDeltaSeconds(w.deltaFromStartMs),
                            style = TabularNumericStyle,
                            color = colors.secondary
                        )
                    }
                    if (idx < extras.lastIndex) {
                        HorizontalDivider(
                            color = colors.outlineVariant.copy(alpha = 0.7f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PodiumColumn(
    winner: MatchedWinner?,
    rank: Int,
    showAvatars: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val isFirst = rank == 1
    val targetHeight = when {
        winner != null && isFirst -> 128.dp
        winner != null && rank == 2 -> 104.dp
        winner != null -> 92.dp
        isFirst -> 112.dp
        rank == 2 -> 92.dp
        else -> 84.dp
    }
    val animatedHeight by animateDpAsState(
        targetValue = targetHeight,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pedestal_height_$rank"
    )
    val ringColor = when (rank) {
        1 -> CamelGold
        2 -> RankSilver
        else -> RankBronze
    }
    val pedestalColor = when (rank) {
        1 -> CamelGold
        2 -> colors.surfaceVariant
        else -> colors.surfaceVariant.copy(alpha = 0.72f)
    }
    val textColor = if (isFirst) OnEmerald else colors.onSurface
    val avatarSize = if (isFirst) 56.dp else 44.dp

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.BottomCenter) {
            AnimatedContent(
                targetState = winner?.userId,
                transitionSpec = {
                    (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn()) togetherWith
                        fadeOut(tween(120))
                },
                label = "avatar_pop_$rank"
            ) {
                Box(modifier = Modifier.padding(bottom = 10.dp)) {
                    if (showAvatars) {
                        SmallAvatar(winner?.avatarUrl.orEmpty(), winner?.displayName.orEmpty(), ringColor, avatarSize)
                    } else {
                        Box(
                            modifier = Modifier
                                .size(avatarSize)
                                .background(colors.surfaceVariant, CircleShape)
                                .border(2.dp, ringColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isFirst) Icons.Filled.EmojiEvents else Icons.Filled.Person,
                                contentDescription = "المركز $rank",
                                tint = if (isFirst) CamelGold else colors.onSurfaceVariant,
                                modifier = Modifier.size(if (isFirst) 24.dp else 20.dp)
                            )
                        }
                    }
                }
            }
            RankNumberBadge(rank = rank, size = if (isFirst) 24.dp else 22.dp)
        }

        Spacer(Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(animatedHeight)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                .background(
                    if (isFirst) Brush.verticalGradient(listOf(CamelGold, CamelGoldDeep))
                    else Brush.verticalGradient(listOf(pedestalColor, pedestalColor.copy(alpha = 0.85f)))
                )
                .border(
                    width = 1.dp,
                    color = if (isFirst) CamelGoldDeep.copy(alpha = 0.5f) else colors.outline,
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                )
                .padding(horizontal = 6.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = winner,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically { it / 4 }) togetherWith fadeOut(tween(120))
                },
                label = "pedestal_text_$rank"
            ) { currentWinner ->
                if (currentWinner == null) {
                    Text(
                        text = "—",
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor.copy(alpha = 0.65f),
                        textAlign = TextAlign.Center
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = currentWinner.displayName,
                            style = if (isFirst) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = formatDeltaSeconds(currentWinner.deltaFromStartMs),
                            style = TabularNumericStyle.copy(fontSize = 12.sp),
                            color = if (isFirst) OnEmerald.copy(alpha = 0.90f) else colors.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallAvatar(
    avatarUrl: String,
    displayName: String,
    ringColor: Color,
    size: Dp
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    if (avatarUrl.startsWith("https://")) {
        val request = remember(avatarUrl, context) {
            ImageRequest.Builder(context)
                .data(avatarUrl)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(128)
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = "صورة $displayName",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(colors.surfaceVariant)
                .border(2.dp, ringColor, CircleShape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .background(colors.surfaceVariant, CircleShape)
                .border(2.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (displayName.isBlank()) {
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(size * 0.55f)
                )
            } else {
                Text(
                    text = displayName.take(1),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface
                )
            }
        }
    }
}

/**
 * Refined Iraqi developer attribution footer.
 * `featured = true` renders on a calm Midnight Tigris stage in Settings.
 * `featured = false` renders as a quiet editorial row on mineral paper / midnight canvas.
 */
@Composable
fun DeveloperAttributionFooter(
    onOpenTikTok: () -> Unit,
    modifier: Modifier = Modifier,
    featured: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    if (featured) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenTikTok)
                .testTag("developer_attribution_card"),
            shape = RoundedCornerShape(20.dp),
            color = StageDeepMid,
            border = BorderStroke(1.dp, NightBorder.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(StageDeepTop, StageDeepMid, StageDeepBottom))
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_dev_rabiee_badge_1798051490312),
                        contentDescription = "شعار المطور ربيع العراقي",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, CamelGold.copy(alpha = 0.85f), CircleShape)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "تطوير ربيع العراقي — العراق",
                            style = MaterialTheme.typography.titleLarge,
                            color = NightInk,
                            maxLines = 2
                        )
                        Text(
                            text = "الصفحة الرسمية على تيك توك",
                            style = MaterialTheme.typography.bodySmall,
                            color = NightInkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                TaraqqubTactileButton(
                    text = "فتح حساب تيك توك",
                    onClick = onOpenTikTok,
                    trailingIcon = Icons.AutoMirrored.Filled.OpenInNew,
                    containerColor = CamelGold,
                    contentColor = OnEmerald,
                    lipColor = CamelGoldDeep,
                    height = 48.dp,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.testTag("open_developer_tiktok_button")
                )
            }
        }
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenTikTok)
                .testTag("developer_attribution_card"),
            shape = RoundedCornerShape(16.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_dev_rabiee_badge_1798051490312),
                    contentDescription = "شعار المطور ربيع العراقي",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, colors.secondary.copy(alpha = 0.75f), CircleShape)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "تطوير ربيع العراقي — العراق",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "حساب المطور الرسمي على تيك توك",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenTikTok)
                        .testTag("open_developer_tiktok_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "فتح حساب تيك توك",
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Crisp tactile control button crafted for Taraqqub:
 * - Physical bottom lip depresses smoothly using graphicsLayer translationY (Draw phase only!).
 * - Guaranteed >= 48dp touch height and crisp light/dark disabled states.
 */
@Composable
fun TaraqqubTactileButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    lipColor: Color? = null,
    borderColor: Color = Color.Transparent,
    height: Dp = 52.dp,
    lipHeight: Dp = 2.5.dp,
    cornerRadius: Dp = 14.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp),
    fillMaxWidth: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressFraction by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "tactile_press_fraction"
    )
    val effectiveContainer = if (enabled) containerColor else colors.surfaceVariant
    val effectiveContent = if (enabled) contentColor else colors.onSurfaceVariant.copy(alpha = 0.55f)
    val effectiveLip = when {
        !enabled -> colors.outlineVariant
        lipColor != null -> lipColor
        else -> lerp(containerColor, Color.Black, 0.24f)
    }
    val shape = RoundedCornerShape(cornerRadius)
    val safeHeight = height.coerceAtLeast(48.dp)
    val faceHeight = (safeHeight - lipHeight).coerceAtLeast(44.dp)
    val maxShiftPx = with(density) { (lipHeight - 0.5.dp).coerceAtLeast(0.dp).toPx() }

    Box(
        modifier = modifier
            .then(if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier)
            .height(safeHeight)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .then(
                    if (fillMaxWidth) Modifier.fillMaxWidth().height(faceHeight).align(Alignment.BottomCenter)
                    else Modifier.matchParentSize().padding(top = lipHeight)
                )
                .background(effectiveLip, shape)
        )
        Surface(
            modifier = Modifier
                .then(if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier)
                .height(faceHeight)
                .graphicsLayer {
                    translationY = pressFraction * maxShiftPx
                }
                .clip(shape),
            shape = shape,
            color = effectiveContainer,
            border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null
        ) {
            Row(
                modifier = Modifier
                    .then(if (fillMaxWidth) Modifier.fillMaxWidth() else Modifier)
                    .height(faceHeight)
                    .padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = effectiveContent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = effectiveContent,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                if (trailingIcon != null) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = effectiveContent,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

/**
 * Tactile square physical icon button matching TaraqqubTactileButton height & feel.
 */
@Composable
fun TaraqqubTactileIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    size: Dp = 52.dp,
    lipHeight: Dp = 2.5.dp,
    cornerRadius: Dp = 14.dp
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressFraction by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "tactile_icon_fraction"
    )
    val shape = RoundedCornerShape(cornerRadius)
    val safeSize = size.coerceAtLeast(48.dp)
    val faceHeight = (safeSize - lipHeight).coerceAtLeast(44.dp)
    val maxShiftPx = with(density) { (lipHeight - 0.5.dp).coerceAtLeast(0.dp).toPx() }

    Box(
        modifier = modifier
            .size(width = safeSize, height = safeSize)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, radius = safeSize / 2),
                enabled = enabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(faceHeight)
                .align(Alignment.BottomCenter)
                .background(lerp(containerColor, Color.Black, 0.16f), shape)
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(faceHeight)
                .graphicsLayer {
                    translationY = pressFraction * maxShiftPx
                },
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (enabled) iconTint else colors.onSurfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

fun formatQueueCounter(current: Int, total: Int = 40): String = "$current من $total"

fun formatDeltaSeconds(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    return if (safeMs < 1000L) {
        "${safeMs}ms"
    } else {
        val sec = safeMs / 1000.0
        String.format(java.util.Locale.US, "%.2fs", sec)
    }
}
