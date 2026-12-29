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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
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
import com.example.ui.theme.CamelGold
import com.example.ui.theme.CamelGoldDeep
import com.example.ui.theme.CamelGoldSoft
import com.example.ui.theme.DividerSand
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.PalmEmerald
import com.example.ui.theme.PalmEmeraldSoft
import com.example.ui.theme.RankBronze
import com.example.ui.theme.RankSilver
import com.example.ui.theme.ReadexProFont
import com.example.ui.theme.SandBorder
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.SurfaceIvory
import com.example.ui.theme.SurfaceSand
import com.example.ui.theme.UmberSecondary

/**
 * Compact 4-option winner layout switcher: Pyramid, Numbered Sequence, Champion Spotlight, Broadcast Grid.
 */
@Composable
fun WinnerModeSwitcher(
    selectedMode: WinnerDisplayMode,
    onSelectMode: (WinnerDisplayMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceIvory,
        border = BorderStroke(1.dp, SandBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            WinnerDisplayMode.entries.forEach { mode ->
                val selected = mode == selectedMode
                val bg by animateColorAsState(
                    targetValue = if (selected) PalmEmerald else Color.Transparent,
                    animationSpec = tween(200),
                    label = "mode_bg_${mode.name}"
                )
                val fg by animateColorAsState(
                    targetValue = if (selected) OnEmerald else UmberSecondary,
                    animationSpec = tween(180),
                    label = "mode_fg_${mode.name}"
                )
                val icon: ImageVector = when (mode) {
                    WinnerDisplayMode.PYRAMID -> Icons.Filled.Leaderboard
                    WinnerDisplayMode.SEQUENCE -> Icons.Filled.FormatListNumbered
                    WinnerDisplayMode.CHAMPION -> Icons.Filled.Star
                    WinnerDisplayMode.GRID -> Icons.Filled.GridView
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .clickable { onSelectMode(mode) }
                        .testTag("winner_mode_${mode.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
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
                            softWrap = false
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
    AnimatedContent(
        targetState = displayMode,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
        label = "winners_display_mode_switch",
        modifier = modifier
    ) { mode ->
        when (mode) {
            WinnerDisplayMode.PYRAMID -> HeritageWinnerPodium(
                winners = winners,
                showAvatars = showAvatars,
                answerRevealed = false
            )
            WinnerDisplayMode.SEQUENCE -> NumberedSequenceWinners(
                winners = winners,
                showAvatars = showAvatars
            )
            WinnerDisplayMode.CHAMPION -> ChampionSpotlightWinners(
                winners = winners,
                showAvatars = showAvatars
            )
            WinnerDisplayMode.GRID -> BroadcastGridWinners(
                winners = winners,
                showAvatars = showAvatars
            )
        }
    }
}

/**
 * Mode 2: Clean vertical numbered ranking list (1, 2, 3, 4...).
 */
@Composable
private fun NumberedSequenceWinners(
    winners: List<MatchedWinner>,
    showAvatars: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = SurfaceIvory,
        border = BorderStroke(1.dp, SandBorder),
        shadowElevation = 2.dp
    ) {
        if (winners.isEmpty()) {
            EmptyWinnersPlaceholder()
        } else {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                winners.take(15).forEachIndexed { idx, w ->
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
                            color = EspressoInk,
                            fontWeight = if (w.rank <= 3) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Surface(
                            shape = CircleShape,
                            color = if (w.rank == 1) CamelGoldSoft else PalmEmeraldSoft
                        ) {
                            Text(
                                text = formatDeltaSeconds(w.deltaFromStartMs),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (w.rank == 1) CamelGoldDeep else PalmEmerald,
                                fontFamily = ReadexProFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (idx < winners.take(15).lastIndex) {
                        HorizontalDivider(
                            color = DividerSand.copy(alpha = 0.7f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Mode 3: Dramatic Champion Spotlight card for #1 + compact numbered rows for runners-up.
 */
@Composable
private fun ChampionSpotlightWinners(
    winners: List<MatchedWinner>,
    showAvatars: Boolean
) {
    if (winners.isEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = SurfaceIvory,
            border = BorderStroke(1.dp, SandBorder),
            shadowElevation = 2.dp
        ) {
            EmptyWinnersPlaceholder()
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
                                    ringColor = SurfaceIvory,
                                    size = 64.dp
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .background(SurfaceIvory, CircleShape)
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
                            color = SurfaceIvory.copy(alpha = 0.94f)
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
                color = SurfaceIvory,
                border = BorderStroke(1.dp, SandBorder)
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
                                color = EspressoInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatDeltaSeconds(w.deltaFromStartMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = PalmEmerald,
                                fontFamily = ReadexProFont,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (idx < others.lastIndex) {
                            HorizontalDivider(color = DividerSand.copy(alpha = 0.7f), modifier = Modifier.padding(horizontal = 14.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Mode 4: Crisp 2-column numbered broadcast grid fitting many winners cleanly at once.
 */
@Composable
private fun BroadcastGridWinners(
    winners: List<MatchedWinner>,
    showAvatars: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = SurfaceIvory,
        border = BorderStroke(1.dp, SandBorder),
        shadowElevation = 2.dp
    ) {
        if (winners.isEmpty()) {
            EmptyWinnersPlaceholder()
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
                                color = if (w.rank == 1) CamelGoldSoft else SurfaceSand.copy(alpha = 0.65f),
                                border = BorderStroke(
                                    width = if (w.rank == 1) 1.3.dp else 1.dp,
                                    color = if (w.rank == 1) CamelGold.copy(alpha = 0.7f) else SandBorder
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
                                            color = EspressoInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = formatDeltaSeconds(w.deltaFromStartMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (w.rank == 1) CamelGoldDeep else PalmEmerald,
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

@Composable
private fun EmptyWinnersPlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .background(CamelGoldSoft, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.EmojiEvents,
                contentDescription = null,
                tint = CamelGoldDeep,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = "بانتظار أول فائز",
            style = MaterialTheme.typography.titleMedium,
            color = UmberSecondary,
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
        else -> SurfaceSand
    }
    val textColor = if (rank <= 3) OnEmerald else EspressoInk
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.2.dp, if (rank <= 3) SurfaceIvory else SandBorder, CircleShape),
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
                .background(SurfaceIvory)
                .border(2.dp, ringColor, CircleShape)
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .background(SurfaceSand, CircleShape)
                .border(2.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (displayName.isBlank()) {
                Icon(Icons.Filled.Person, contentDescription = null, tint = SandstoneMuted, modifier = Modifier.size(size * 0.55f))
            } else {
                Text(
                    text = displayName.take(1),
                    style = MaterialTheme.typography.titleMedium,
                    color = EspressoInk
                )
            }
        }
    }
}
