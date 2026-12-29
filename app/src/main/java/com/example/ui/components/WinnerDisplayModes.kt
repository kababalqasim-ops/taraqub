package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.example.ui.theme.CamelGoldSoft
import com.example.ui.theme.NightBorder
import com.example.ui.theme.NightCopper
import com.example.ui.theme.NightInk
import com.example.ui.theme.NightInkMuted
import com.example.ui.theme.NightPrimary
import com.example.ui.theme.NightSurface
import com.example.ui.theme.NightSurfaceAlt
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.PalmEmerald
import com.example.ui.theme.RankBronze
import com.example.ui.theme.RankBronzeSoft
import com.example.ui.theme.RankSilver
import com.example.ui.theme.RankSilverSoft
import com.example.ui.theme.ReadexProFont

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
 * Horizontally scrollable winner layout switcher supporting all 6 display modes
 * without clipping on narrow phones or larger font scales.
 */
@Composable
fun WinnerModeSwitcher(
    selectedMode: WinnerDisplayMode,
    onSelectMode: (WinnerDisplayMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            WinnerDisplayMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                val bg by animateColorAsState(
                    targetValue = if (selected) colors.primary else Color.Transparent,
                    animationSpec = tween(200),
                    label = "mode_bg_${mode.name}"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) colors.onPrimary else colors.onSurfaceVariant,
                    animationSpec = tween(180),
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
                        .widthIn(min = 78.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .clickable { onSelectMode(mode) }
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
                            contentDescription = mode.label,
                            tint = fg,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = fg,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
    val publicItems = winners.map {
        PublicWinnerItem(
            rank = it.rank,
            displayName = it.displayName,
            avatarUrl = it.avatarUrl,
            deltaFromStartMs = it.deltaFromStartMs
        )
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
 * Shared viewer-safe winners display used by both the creator board and BroadcastAudienceScreen.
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
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
        label = "winners_display_mode_switch",
        modifier = modifier
    ) { mode ->
        when (mode) {
            WinnerDisplayMode.PYRAMID -> PublicPyramidWinners(
                winners = winners,
                showAvatars = showAvatars,
                onDarkStage = onDarkStage
            )
            WinnerDisplayMode.SEQUENCE -> NumberedSequenceWinners(
                winners = winners,
                showAvatars = showAvatars,
                onDarkStage = onDarkStage
            )
            WinnerDisplayMode.CHAMPION -> ChampionSpotlightWinners(
                winners = winners,
                showAvatars = showAvatars,
                onDarkStage = onDarkStage
            )
            WinnerDisplayMode.GRID -> BroadcastGridWinners(
                winners = winners,
                showAvatars = showAvatars,
                onDarkStage = onDarkStage
            )
            WinnerDisplayMode.STRIP -> StripWinners(
                winners = winners,
                showAvatars = showAvatars,
                onDarkStage = onDarkStage
            )
            WinnerDisplayMode.AUTO_SIZE -> NumberedSequenceWinners(
                winners = winners,
                showAvatars = showAvatars,
                onDarkStage = onDarkStage
            )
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
    val accentSoft: Color,
    val secondary: Color,
    val secondarySoft: Color
)

@Composable
private fun rememberShowcasePalette(onDarkStage: Boolean): ShowcasePalette {
    val colors = MaterialTheme.colorScheme
    return if (onDarkStage) {
        ShowcasePalette(
            cardBg = NightSurface.copy(alpha = 0.84f),
            cardAltBg = NightSurfaceAlt.copy(alpha = 0.86f),
            border = NightBorder.copy(alpha = 0.85f),
            divider = NightBorder.copy(alpha = 0.65f),
            ink = NightInk,
            mutedInk = NightInkMuted,
            accent = NightPrimary,
            accentSoft = NightPrimary.copy(alpha = 0.16f),
            secondary = NightCopper,
            secondarySoft = NightCopper.copy(alpha = 0.20f)
        )
    } else {
        ShowcasePalette(
            cardBg = colors.surface,
            cardAltBg = colors.surfaceVariant.copy(alpha = 0.68f),
            border = colors.outline,
            divider = colors.outlineVariant.copy(alpha = 0.72f),
            ink = colors.onSurface,
            mutedInk = colors.onSurfaceVariant,
            accent = colors.primary,
            accentSoft = colors.primaryContainer.copy(alpha = 0.65f),
            secondary = CamelGoldDeep,
            secondarySoft = CamelGoldSoft
        )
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
        shape = RoundedCornerShape(24.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border),
        shadowElevation = if (onDarkStage) 0.dp else 2.dp
    ) {
        Column(modifier = Modifier.padding(top = 18.dp, bottom = 10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PublicPodiumColumn(second, 2, showAvatars, palette, onDarkStage, Modifier.weight(1f))
                PublicPodiumColumn(first, 1, showAvatars, palette, onDarkStage, Modifier.weight(1.15f))
                PublicPodiumColumn(third, 3, showAvatars, palette, onDarkStage, Modifier.weight(1f))
            }

            if (winners.size > 3) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = palette.divider)
                val extras = winners.drop(3).take(12)
                extras.forEachIndexed { idx, w ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RankNumberBadge(rank = w.rank, size = 28.dp)
                        if (showAvatars) {
                            WinnerCircleAvatar(w.avatarUrl, w.displayName, rankAccentColor(w.rank), 32.dp)
                        }
                        Text(
                            text = w.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatDeltaSeconds(w.deltaFromStartMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.secondary,
                            fontFamily = ReadexProFont,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (idx < extras.lastIndex) {
                        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(horizontal = 16.dp))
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
        winner != null && isFirst -> 136.dp
        winner != null && rank == 2 -> 108.dp
        winner != null -> 94.dp
        isFirst -> 112.dp
        rank == 2 -> 94.dp
        else -> 86.dp
    }
    val ringColor = rankAccentColor(rank)
    val pedestalBrush = when {
        isFirst -> Brush.verticalGradient(listOf(CamelGold, Color(0xFFBC4224)))
        onDarkStage && rank == 2 -> Brush.verticalGradient(listOf(Color(0xFF2B3E5A), Color(0xFF1A293F)))
        onDarkStage -> Brush.verticalGradient(listOf(Color(0xFF423128), Color(0xFF281E1A)))
        rank == 2 -> Brush.verticalGradient(listOf(RankSilverSoft, Color(0xFFD5DCE6)))
        else -> Brush.verticalGradient(listOf(RankBronzeSoft, Color(0xFFE5CFC0)))
    }
    val avatarSize = if (isFirst) 58.dp else 46.dp
    val pedestalTextColor = when {
        isFirst -> OnEmerald
        onDarkStage -> NightInk
        else -> Color(0xFF142136)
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
                            .border(2.5.dp, ringColor, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFirst) Icons.Filled.EmojiEvents else Icons.Filled.Person,
                            contentDescription = "المركز $rank",
                            tint = if (isFirst) CamelGold else ringColor,
                            modifier = Modifier.size(if (isFirst) 26.dp else 22.dp)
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
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = if (isFirst) 10.dp else 18.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                .background(pedestalBrush)
                .border(
                    width = if (isFirst) 1.dp else 0.7.dp,
                    color = ringColor.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = if (isFirst) 10.dp else 18.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                )
                .padding(horizontal = 6.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            if (winner == null) {
                Text(
                    text = "بانتظار...",
                    style = MaterialTheme.typography.bodySmall,
                    color = pedestalTextColor.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = winner.displayName,
                        style = if (isFirst) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = pedestalTextColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (isFirst) Color.White.copy(alpha = 0.94f) else palette.cardBg.copy(alpha = 0.9f)
                    ) {
                        Text(
                            text = formatDeltaSeconds(winner.deltaFromStartMs),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isFirst) CamelGoldDeep else palette.ink,
                            fontFamily = ReadexProFont,
                            fontWeight = FontWeight.Bold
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
        shape = RoundedCornerShape(24.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border),
        shadowElevation = if (onDarkStage) 0.dp else 2.dp
    ) {
        if (winners.isEmpty()) {
            EmptyWinnersPlaceholder(palette)
        } else {
            val shown = winners.take(15)
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                shown.forEachIndexed { idx, w ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RankNumberBadge(rank = w.rank, size = 32.dp)

                        if (showAvatars) {
                            WinnerCircleAvatar(
                                avatarUrl = w.avatarUrl,
                                displayName = w.displayName,
                                ringColor = rankAccentColor(w.rank),
                                size = 38.dp
                            )
                        }

                        Text(
                            text = w.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.ink,
                            fontWeight = if (w.rank <= 3) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Surface(
                            shape = CircleShape,
                            color = if (w.rank == 1) palette.secondarySoft else palette.accentSoft
                        ) {
                            Text(
                                text = formatDeltaSeconds(w.deltaFromStartMs),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (w.rank == 1) palette.secondary else palette.accent,
                                fontFamily = ReadexProFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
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
private fun ChampionSpotlightWinners(
    winners: List<PublicWinnerItem>,
    showAvatars: Boolean,
    onDarkStage: Boolean
) {
    val palette = rememberShowcasePalette(onDarkStage)
    if (winners.isEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = palette.cardBg,
            border = BorderStroke(1.dp, palette.border),
            shadowElevation = if (onDarkStage) 0.dp else 2.dp
        ) {
            EmptyWinnersPlaceholder(palette)
        }
        return
    }

    val champion = winners.first()
    val others = winners.drop(1).take(14)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = CamelGold,
            shadowElevation = 6.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(CamelGold, Color(0xFFBC4224))))
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        Box(modifier = Modifier.padding(bottom = 8.dp)) {
                            if (showAvatars) {
                                WinnerCircleAvatar(
                                    avatarUrl = champion.avatarUrl,
                                    displayName = champion.displayName,
                                    ringColor = Color.White,
                                    size = 64.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .background(Color.White, CircleShape)
                                        .border(2.5.dp, PalmEmerald, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Filled.EmojiEvents,
                                        contentDescription = "المركز الأول",
                                        tint = CamelGoldDeep,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                        RankNumberBadge(rank = 1, size = 24.dp)
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = champion.displayName,
                            style = MaterialTheme.typography.headlineSmall,
                            color = OnEmerald,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.94f)
                        ) {
                            Text(
                                text = formatDeltaSeconds(champion.deltaFromStartMs),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = CamelGoldDeep,
                                fontFamily = ReadexProFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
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
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    others.forEachIndexed { idx, w ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RankNumberBadge(rank = w.rank, size = 28.dp)
                            if (showAvatars) {
                                WinnerCircleAvatar(w.avatarUrl, w.displayName, rankAccentColor(w.rank), 32.dp)
                            }
                            Text(
                                text = w.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatDeltaSeconds(w.deltaFromStartMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accent,
                                fontFamily = ReadexProFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (idx < others.lastIndex) {
                            HorizontalDivider(color = palette.divider, modifier = Modifier.padding(horizontal = 14.dp))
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
        shape = RoundedCornerShape(24.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border),
        shadowElevation = if (onDarkStage) 0.dp else 2.dp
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
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp),
                                color = if (w.rank == 1) palette.secondarySoft else palette.cardAltBg,
                                border = BorderStroke(
                                    width = if (w.rank == 1) 1.3.dp else 1.dp,
                                    color = if (w.rank == 1) CamelGold.copy(alpha = 0.72f) else palette.border
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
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
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (w.rank == 1) palette.secondary else palette.accent,
                                            fontFamily = ReadexProFont,
                                            fontWeight = FontWeight.Bold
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
 * Mode 5: Ultra-compact horizontal winner ticker/strip suited for live video overlays.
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
        shape = RoundedCornerShape(20.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.border),
        shadowElevation = if (onDarkStage) 0.dp else 2.dp
    ) {
        if (winners.isEmpty()) {
            EmptyWinnersPlaceholder(palette)
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                winners.take(15).forEach { w ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (w.rank == 1) palette.secondarySoft else palette.cardAltBg,
                        border = BorderStroke(
                            width = if (w.rank == 1) 1.3.dp else 1.dp,
                            color = if (w.rank == 1) CamelGold.copy(alpha = 0.72f) else palette.border
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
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
                                    modifier = Modifier.widthIn(max = 120.dp)
                                )
                                Text(
                                    text = formatDeltaSeconds(w.deltaFromStartMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (w.rank == 1) palette.secondary else palette.accent,
                                    fontFamily = ReadexProFont,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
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
            .padding(vertical = 32.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .background(palette.secondarySoft, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = palette.secondary,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = "بانتظار أول فائز",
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
    val bgColor = when (rank) {
        1 -> CamelGold
        2 -> PalmEmerald
        3 -> CamelGoldDeep
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = if (rank <= 3) OnEmerald else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.2.dp, if (rank <= 3) Color.White else MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "$rank",
            fontFamily = ReadexProFont,
            fontWeight = FontWeight.ExtraBold,
            fontSize = if (size >= 30.dp) 13.sp else 11.sp,
            color = textColor,
            textAlign = TextAlign.Center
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
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(avatarUrl)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .size(128)
                .build(),
            contentDescription = "صورة $displayName",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(colors.surface)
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
                Icon(Icons.Filled.Person, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(size * 0.55f))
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
