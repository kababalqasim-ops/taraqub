package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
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
import com.example.data.model.MatchedWinner
import com.example.data.model.WinnerDisplayMode
import com.example.domain.PublicWinnerItem
import com.example.ui.theme.CamelGold
import com.example.ui.theme.CamelGoldDeep
import com.example.ui.theme.NightBorder
import com.example.ui.theme.NightCopper
import com.example.ui.theme.NightCopperSoft
import com.example.ui.theme.NightDivider
import com.example.ui.theme.NightInk
import com.example.ui.theme.NightInkMuted
import com.example.ui.theme.NightPrimary
import com.example.ui.theme.NightSurface
import com.example.ui.theme.NightSurfaceAlt
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.PalmEmerald
import com.example.ui.theme.RankBronze
import com.example.ui.theme.RankSilver
import com.example.ui.theme.ReadexProFont
import com.example.ui.theme.TabularNumericStyle

private fun resolveEffectiveWinnerMode(mode: WinnerDisplayMode, count: Int): WinnerDisplayMode {
    if (mode != WinnerDisplayMode.AUTO_SIZE) return mode
    return when (count) {
        0, 1 -> WinnerDisplayMode.CHAMPION
        2, 3 -> WinnerDisplayMode.PYRAMID
        in 4..8 -> WinnerDisplayMode.GRID
        else -> WinnerDisplayMode.SEQUENCE
    }
}

/**
 * Calm, single-level segmented switcher for all 6 winner broadcast layouts.
 */
@Composable
fun WinnerModeSwitcher(
    selectedMode: WinnerDisplayMode,
    onSelectMode: (WinnerDisplayMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.surfaceVariant.copy(alpha = 0.72f))
            .horizontalScroll(rememberScrollState())
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        WinnerDisplayMode.entries.forEach { mode ->
            val isSelected = mode == selectedMode
            val bg by animateColorAsState(
                targetValue = if (isSelected) colors.surface else Color.Transparent,
                animationSpec = tween(180),
                label = "mode_bg_${mode.name}"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) colors.primary else colors.onSurfaceVariant,
                animationSpec = tween(160),
                label = "mode_fg_${mode.name}"
            )
            val icon: ImageVector = when (mode) {
                WinnerDisplayMode.PYRAMID -> Icons.Filled.Leaderboard
                WinnerDisplayMode.SEQUENCE -> Icons.Filled.FormatListNumbered
                WinnerDisplayMode.CHAMPION -> Icons.Filled.Star
                WinnerDisplayMode.GRID -> Icons.Filled.GridView
                WinnerDisplayMode.STRIP -> Icons.Filled.ViewStream
                WinnerDisplayMode.AUTO_SIZE -> Icons.Filled.AutoAwesome
            }

            Box(
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 76.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .border(
                        width = if (isSelected) 1.dp else 0.dp,
                        color = if (isSelected) colors.outlineVariant else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelectMode(mode) }
                    .semantics { selected = isSelected }
                    .padding(horizontal = 12.dp)
                    .testTag("winner_mode_${mode.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = mode.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = fg,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun WinnersShowcase(
    winners: List<MatchedWinner>,
    displayMode: WinnerDisplayMode,
    showAvatars: Boolean,
    modifier: Modifier = Modifier
) {
    val publicItems = remember(winners) {
        winners.map {
            PublicWinnerItem(
                rank = it.rank,
                displayName = it.displayName,
                avatarUrl = it.avatarUrl,
                deltaFromStartMs = it.deltaFromStartMs
            )
        }
    }
    PublicWinnersShowcase(
        winners = publicItems,
        displayMode = displayMode,
        showAvatars = showAvatars,
        modifier = modifier,
        onDarkStage = false
    )
}

/**
 * Broadcast-grade viewer-safe winners scoreboard shared by LiveBoardScreen and BroadcastAudienceScreen.
 */
@Composable
fun PublicWinnersShowcase(
    winners: List<PublicWinnerItem>,
    displayMode: WinnerDisplayMode,
    showAvatars: Boolean,
    modifier: Modifier = Modifier,
    onDarkStage: Boolean = false
) {
    val effectiveMode = resolveEffectiveWinnerMode(displayMode, winners.size)
    AnimatedContent(
        targetState = effectiveMode,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
        label = "winners_display_mode_switch",
        modifier = modifier
    ) { mode ->
        when (mode) {
            WinnerDisplayMode.PYRAMID -> PublicPyramidWinners(winners, showAvatars, onDarkStage)
            WinnerDisplayMode.SEQUENCE -> NumberedSequenceWinners(winners, showAvatars, onDarkStage)
            WinnerDisplayMode.CHAMPION -> ChampionSpotlightWinners(winners, showAvatars, onDarkStage)
            WinnerDisplayMode.GRID -> BroadcastGridWinners(winners, showAvatars, onDarkStage)
            WinnerDisplayMode.STRIP -> StripWinners(winners, showAvatars, onDarkStage)
            WinnerDisplayMode.AUTO_SIZE -> NumberedSequenceWinners(winners, showAvatars, onDarkStage)
        }
    }
}

private data class ShowcasePalette(
    val cardBg: Color,
    val cardAltBg: Color,
    val border: Color,
    val divider: Color,
    val ink: Color,
    val mutedInk: Color,
    val accent: Color,
    val copper: Color,
    val copperSoft: Color
)

@Composable
private fun rememberShowcasePalette(onDarkStage: Boolean): ShowcasePalette {
    val colors = MaterialTheme.colorScheme
    return if (onDarkStage) {
        ShowcasePalette(
            cardBg = NightSurface.copy(alpha = 0.86f),
            cardAltBg = NightSurfaceAlt.copy(alpha = 0.84f),
            border = NightBorder.copy(alpha = 0.72f),
            divider = NightDivider.copy(alpha = 0.85f),
            ink = NightInk,
            mutedInk = NightInkMuted,
            accent = NightPrimary,
            copper = NightCopper,
            copperSoft = NightCopperSoft
        )
    } else {
        ShowcasePalette(
            cardBg = colors.surface,
            cardAltBg = colors.surfaceVariant.copy(alpha = 0.56f),
            border = colors.outline,
            divider = colors.outlineVariant,
            ink = colors.onSurface,
            mutedInk = colors.onSurfaceVariant,
            accent = colors.primary,
            copper = colors.secondary,
            copperSoft = colors.secondaryContainer
        )
    }
}

/**
 * Bounded per-winner entrance animation (copper arrival cue without replaying the whole stage).
 */
@Composable
private fun WinnerArrivalCue(
    winnerKey: String?,
    content: @Composable () -> Unit
) {
    val progress = remember(winnerKey) { Animatable(if (winnerKey == null) 1f else 0f) }
    LaunchedEffect(winnerKey) {
        if (winnerKey != null) {
            progress.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
        }
    }
    Box(
        modifier = Modifier.graphicsLayer {
            val p = progress.value
            alpha = 0.25f + 0.75f * p
            translationY = (1f - p) * 10f * density
        }
    ) {
        content()
    }
}

@Composable
private fun PublicPyramidWinners(
    winners: List<PublicWinnerItem>,
    showAvatars: Boolean,
    onDarkStage: Boolean
) {
    val palette = rememberShowcasePalette(onDarkStage)
    val first = winners.getOrNull(0)
    val second = winners.getOrNull(1)
    val third = winners.getOrNull(2)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border)
    ) {
        Column(modifier = Modifier.padding(top = 20.dp, bottom = 10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PublicPodiumColumn(second, 2, showAvatars, palette, onDarkStage, Modifier.weight(1f))
                PublicPodiumColumn(first, 1, showAvatars, palette, onDarkStage, Modifier.weight(1.16f))
                PublicPodiumColumn(third, 3, showAvatars, palette, onDarkStage, Modifier.weight(1f))
            }

            if (winners.size > 3) {
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = palette.divider)
                val extras = winners.drop(3).take(12)
                extras.forEachIndexed { idx, w ->
                    WinnerRowItem(
                        winner = w,
                        showAvatars = showAvatars,
                        palette = palette,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                    )
                    if (idx < extras.lastIndex) {
                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PublicPodiumColumn(
    winner: PublicWinnerItem?,
    rank: Int,
    showAvatars: Boolean,
    palette: ShowcasePalette,
    onDarkStage: Boolean,
    modifier: Modifier = Modifier
) {
    val isFirst = rank == 1
    val pedestalHeight = when {
        winner != null && isFirst -> 124.dp
        winner != null && rank == 2 -> 98.dp
        winner != null -> 86.dp
        isFirst -> 106.dp
        rank == 2 -> 86.dp
        else -> 76.dp
    }
    val ringColor = rankAccentColor(rank)
    val pedestalBrush = when {
        isFirst -> Brush.verticalGradient(listOf(CamelGold, CamelGoldDeep))
        onDarkStage && rank == 2 -> Brush.verticalGradient(listOf(Color(0xFF213D47), Color(0xFF152931)))
        onDarkStage -> Brush.verticalGradient(listOf(Color(0xFF3A2922), Color(0xFF251A16)))
        else -> Brush.verticalGradient(listOf(palette.cardAltBg, palette.cardAltBg.copy(alpha = 0.8f)))
    }
    val avatarSize = if (isFirst) 58.dp else 44.dp
    val textColor = when {
        isFirst -> OnEmerald
        else -> palette.ink
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.BottomCenter) {
            Box(modifier = Modifier.padding(bottom = 10.dp)) {
                if (showAvatars) {
                    WinnerCircleAvatar(
                        avatarUrl = winner?.avatarUrl.orEmpty(),
                        displayName = winner?.displayName.orEmpty(),
                        ringColor = ringColor,
                        size = avatarSize
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(avatarSize)
                            .background(palette.cardAltBg, CircleShape)
                            .border(2.dp, ringColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFirst) Icons.Filled.EmojiEvents else Icons.Filled.Person,
                            contentDescription = "المركز $rank",
                            tint = if (isFirst) CamelGold else palette.mutedInk,
                            modifier = Modifier.size(if (isFirst) 26.dp else 20.dp)
                        )
                    }
                }
            }
            RankNumberBadge(rank = rank, size = if (isFirst) 24.dp else 22.dp)
        }

        Spacer(Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(pedestalHeight)
                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 6.dp))
                .background(pedestalBrush)
                .border(
                    width = 1.dp,
                    color = if (isFirst) CamelGoldDeep.copy(alpha = 0.55f) else palette.border,
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
                )
                .padding(horizontal = 8.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            WinnerArrivalCue(winnerKey = winner?.let { "${it.rank}_${it.displayName}_${it.deltaFromStartMs}" }) {
                if (winner == null) {
                    Text(
                        text = "—",
                        style = MaterialTheme.typography.titleMedium,
                        color = textColor.copy(alpha = 0.5f),
                        textAlign = TextAlign.Center
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = winner.displayName,
                            style = if (isFirst) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = formatDeltaSeconds(winner.deltaFromStartMs),
                            style = TabularNumericStyle.copy(fontSize = 12.sp),
                            color = if (isFirst) OnEmerald.copy(alpha = 0.92f) else palette.copper
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberedSequenceWinners(
    winners: List<PublicWinnerItem>,
    showAvatars: Boolean,
    onDarkStage: Boolean
) {
    val palette = rememberShowcasePalette(onDarkStage)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border)
    ) {
        if (winners.isEmpty()) {
            EmptyWinnersPlaceholder(palette)
        } else {
            val shown = winners.take(15)
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                shown.forEachIndexed { idx, w ->
                    WinnerArrivalCue(winnerKey = "${w.rank}_${w.displayName}_${w.deltaFromStartMs}") {
                        WinnerRowItem(
                            winner = w,
                            showAvatars = showAvatars,
                            palette = palette,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                    if (idx < shown.lastIndex) {
                        HorizontalDivider(
                            color = palette.divider,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WinnerRowItem(
    winner: PublicWinnerItem,
    showAvatars: Boolean,
    palette: ShowcasePalette,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RankNumberBadge(rank = winner.rank, size = 30.dp)
        if (showAvatars) {
            WinnerCircleAvatar(
                avatarUrl = winner.avatarUrl,
                displayName = winner.displayName,
                ringColor = rankAccentColor(winner.rank),
                size = 36.dp
            )
        }
        Text(
            text = winner.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = palette.ink,
            fontWeight = if (winner.rank <= 3) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatDeltaSeconds(winner.deltaFromStartMs),
            style = TabularNumericStyle,
            color = if (winner.rank == 1) palette.copper else palette.mutedInk
        )
    }
}

@Composable
private fun ChampionSpotlightWinners(
    winners: List<PublicWinnerItem>,
    showAvatars: Boolean,
    onDarkStage: Boolean
) {
    val palette = rememberShowcasePalette(onDarkStage)
    if (winners.isEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = palette.cardBg,
            border = BorderStroke(1.dp, palette.border)
        ) {
            EmptyWinnersPlaceholder(palette)
        }
        return
    }

    val champion = winners.first()
    val others = winners.drop(1).take(14)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        WinnerArrivalCue(winnerKey = "champ_${champion.displayName}_${champion.deltaFromStartMs}") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = CamelGold,
                border = BorderStroke(1.dp, CamelGoldDeep.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(CamelGold, CamelGoldDeep)))
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        Box(modifier = Modifier.padding(bottom = 8.dp)) {
                            if (showAvatars) {
                                WinnerCircleAvatar(
                                    avatarUrl = champion.avatarUrl,
                                    displayName = champion.displayName,
                                    ringColor = OnEmerald,
                                    size = 62.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .background(OnEmerald, CircleShape)
                                        .border(2.dp, PalmEmerald, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.EmojiEvents,
                                        contentDescription = "المركز الأول",
                                        tint = CamelGoldDeep,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                        }
                        RankNumberBadge(rank = 1, size = 24.dp)
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "المركز الأول",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnEmerald.copy(alpha = 0.85f)
                        )
                        Text(
                            text = champion.displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = OnEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = formatDeltaSeconds(champion.deltaFromStartMs),
                        style = TabularNumericStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = OnEmerald
                    )
                }
            }
        }

        if (others.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = palette.cardBg,
                border = BorderStroke(1.dp, palette.border)
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    others.forEachIndexed { idx, w ->
                        WinnerRowItem(
                            winner = w,
                            showAvatars = showAvatars,
                            palette = palette,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                        if (idx < others.lastIndex) {
                            HorizontalDivider(
                                color = palette.divider,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BroadcastGridWinners(
    winners: List<PublicWinnerItem>,
    showAvatars: Boolean,
    onDarkStage: Boolean
) {
    val palette = rememberShowcasePalette(onDarkStage)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border)
    ) {
        if (winners.isEmpty()) {
            EmptyWinnersPlaceholder(palette)
        } else {
            val rows = winners.take(12).chunked(2)
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { w ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (w.rank == 1) palette.copperSoft else palette.cardAltBg)
                                    .border(
                                        width = 1.dp,
                                        color = if (w.rank == 1) palette.copper.copy(alpha = 0.55f) else palette.divider,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    RankNumberBadge(rank = w.rank, size = 26.dp)
                                    if (showAvatars) {
                                        WinnerCircleAvatar(w.avatarUrl, w.displayName, rankAccentColor(w.rank), 28.dp)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = w.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatDeltaSeconds(w.deltaFromStartMs),
                                            style = TabularNumericStyle.copy(fontSize = 11.sp),
                                            color = if (w.rank == 1) palette.copper else palette.mutedInk
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Mode 5: Broadcast lower-third horizontal winner strip for live video overlays.
 */
@Composable
private fun StripWinners(
    winners: List<PublicWinnerItem>,
    showAvatars: Boolean,
    onDarkStage: Boolean
) {
    val palette = rememberShowcasePalette(onDarkStage)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border)
    ) {
        if (winners.isEmpty()) {
            EmptyWinnersPlaceholder(palette)
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                winners.take(15).forEachIndexed { idx, w ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RankNumberBadge(rank = w.rank, size = 24.dp)
                        if (showAvatars) {
                            WinnerCircleAvatar(w.avatarUrl, w.displayName, rankAccentColor(w.rank), 26.dp)
                        }
                        Column {
                            Text(
                                text = w.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 124.dp)
                            )
                            Text(
                                text = formatDeltaSeconds(w.deltaFromStartMs),
                                style = TabularNumericStyle.copy(fontSize = 11.sp),
                                color = if (w.rank == 1) palette.copper else palette.mutedInk
                            )
                        }
                    }
                    if (idx < winners.take(15).lastIndex) {
                        Box(
                            modifier = Modifier
                                .size(width = 1.dp, height = 28.dp)
                                .background(palette.divider)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyWinnersPlaceholder(palette: ShowcasePalette) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.EmojiEvents,
            contentDescription = null,
            tint = palette.copper.copy(alpha = 0.85f),
            modifier = Modifier.size(30.dp)
        )
        Text(
            text = "بانتظار أول إجابة صحيحة",
            style = MaterialTheme.typography.titleMedium,
            color = palette.mutedInk,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun RankNumberBadge(
    rank: Int,
    size: Dp = 28.dp
) {
    val colors = MaterialTheme.colorScheme
    val bgColor = when (rank) {
        1 -> CamelGold
        2 -> PalmEmerald
        3 -> RankBronze
        else -> colors.surfaceVariant
    }
    val textColor = if (rank <= 3) OnEmerald else colors.onSurface
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, if (rank <= 3) OnEmerald.copy(alpha = 0.8f) else colors.outline, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "$rank",
            fontFamily = ReadexProFont,
            fontWeight = FontWeight.Bold,
            fontSize = if (size >= 30.dp) 13.sp else 11.sp,
            color = textColor,
            textAlign = TextAlign.Center,
            style = TabularNumericStyle
        )
    }
}

private fun rankAccentColor(rank: Int): Color = when (rank) {
    1 -> CamelGold
    2 -> RankSilver
    3 -> RankBronze
    else -> PalmEmerald
}

@Composable
private fun WinnerCircleAvatar(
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
                    Icons.Filled.Person,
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
