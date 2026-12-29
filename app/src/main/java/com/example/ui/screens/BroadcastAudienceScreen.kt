package com.example.ui.screens

import com.example.ui.components.BrandCopper
import com.example.ui.components.BrandIvory
import com.example.ui.components.BrandMuted
import com.example.ui.components.resultEntrance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.collect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.CachePolicy
import com.example.data.model.LiveConnectionStatus
import com.example.data.model.QueueItem
import com.example.data.model.RoundMode
import com.example.data.model.UserProfile
import com.example.data.model.WinnerDisplayMode
import com.example.domain.ArabicNormalizer
import com.example.ui.components.AnimatedBrandMark
import com.example.ui.components.BroadcastBackdrop
import com.example.ui.components.formatDeltaSeconds
import com.example.ui.state.LiveBoardState
import com.example.ui.state.resolveActiveQuestionByVersion
import com.example.ui.theme.CamelGold
import com.example.ui.theme.CamelGoldDeep
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.PalmEmerald
import com.example.ui.theme.ReadexProFont
import java.io.File

private val StagePanel = Color(0xFF173144)
private val StagePanelAlt = Color(0xFF244252)
private val StageMuted = BrandMuted
private val StageCopper = BrandCopper
private val StageGreen = Color(0xFF9ADDC1)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BroadcastAudienceScreen(
    presentation: AudiencePresentation,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    backgroundPath: String = "",
    backgroundDim: Float = .62f,
    onFinish: () -> Unit = {},
    onNext: () -> Unit = {},
    onStart: () -> Unit = {}
) {
    val stage = presentation
    // Existing winners should not replay when AUTO_SIZE switches the layout.
    val seenCount = remember(stage.questionCounter) { intArrayOf(stage.winners.size) }
    val previousCount = if (stage.winners.size < seenCount[0]) 0 else seenCount[0]
    SideEffect { seenCount[0] = stage.winners.size }
    val shouldAnimate: (AudienceWinner) -> Boolean = { it.rank > previousCount && it.rank <= 8 }
    val shortScreen = LocalConfiguration.current.screenHeightDp < 480
    val stageEntrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { stageEntrance.animateTo(1f, tween(300, easing = FastOutSlowInEasing)) }
    Box(modifier.fillMaxSize().testTag("audience_screen")) {
        BroadcastBackdrop(Modifier.matchParentSize(), motionKey = stage.questionCounter.ifBlank { stage.question } to stage.finished)
        if (backgroundPath.isNotBlank()) {
            coil.compose.AsyncImage(model = File(backgroundPath), contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Color(0xFF081724).copy(alpha = backgroundDim.coerceIn(.5f, .85f))))
        }
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().graphicsLayer {
                alpha = stageEntrance.value
                translationY = (1f - stageEntrance.value) * 8.dp.toPx()
            },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.widthIn(max = 940.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedBrandMark(if (shortScreen) 48.dp else 56.dp, Modifier.combinedClickable(onClick = {}, onLongClick = onExit,
                    onLongClickLabel = "عودة إلى المبدع").semantics { contentDescription = "شعار ترقّب، اضغط مطولًا للعودة إلى المبدع" }.testTag("exit_audience_button"), animate = false)
                Column(Modifier.weight(1f)) {
                    Text("ترقّب", color = BrandIvory, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = com.example.ui.theme.YearOfTheCamelFont))
                    if (stage.brand != "ترقّب") Text(stage.brand, color = StageMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                AnimatedContent(stage.status, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(100)) }, label = "public_stage_status") { label ->
                    Text(label, color = if (stage.invalid || stage.pending) StageCopper else StageGreen,
                        style = MaterialTheme.typography.labelMedium, maxLines = 2,
                        modifier = Modifier.widthIn(max = 144.dp), textAlign = TextAlign.End)
                }
            }
            androidx.compose.animation.AnimatedVisibility(stage.finished && !stage.invalid,
                enter = fadeIn(tween(320)), exit = fadeOut(tween(140))) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(Modifier.weight(1f), color = BrandCopper.copy(alpha = .7f))
                    Text("ختام الجولة", color = BrandCopper, style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider(Modifier.weight(1f), color = BrandCopper.copy(alpha = .7f))
                }
            }
            BoxWithConstraints(Modifier.weight(1f).widthIn(max = 940.dp).fillMaxWidth()) {
                val gridColumns = when { maxWidth >= 840.dp -> 4; maxWidth >= 620.dp -> 3; else -> 2 }
                val spacious = maxWidth >= 620.dp
                val compact = shortScreen || maxHeight < 360.dp
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = if (spacious) 26.dp else 18.dp, end = if (spacious) 26.dp else 18.dp, top = if (compact) 0.dp else 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
                ) {
                    item("stage_heading") {
                        StageHeading(stage, spacious, compact)
                    }
                    item("answer_arrival") {
                        AcceptedArrivalSignal(stage.winners.size, stage.questionCounter)
                    }
                    if (stage.winners.isEmpty()) {
                        item("empty_stage") { StageEmpty(stage, compact) }
                    } else {
                        item("ranking_title") {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = StageCopper, modifier = Modifier.size(20.dp))
                                Text("ترتيب الفائزين", color = OnEmerald, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                            }
                        }
                        when (stage.layout) {
                            WinnerDisplayMode.PYRAMID -> {
                                item("champion") { StageWinnerHero(stage.winners.first(), compact = compact, animateArrival = shouldAnimate(stage.winners.first())) }
                                if (stage.winners.size > 1) {
                                    item("podium_rest") {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            stage.winners.drop(1).take(2).forEach { winner ->
                                                StageWinnerTile(winner, Modifier.weight(1f), animateArrival = shouldAnimate(winner))
                                            }
                                            if (stage.winners.size == 2) Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                                items(stage.winners.drop(3), key = { "rank_${it.rank}" }) { StageWinnerRow(it, animateArrival = shouldAnimate(it)) }
                            }
                            WinnerDisplayMode.CHAMPION -> {
                                item("spotlight") { StageWinnerHero(stage.winners.first(), prominent = true, compact = compact, animateArrival = shouldAnimate(stage.winners.first())) }
                                items(stage.winners.drop(1), key = { "rank_${it.rank}" }) { StageWinnerRow(it, animateArrival = shouldAnimate(it)) }
                            }
                            WinnerDisplayMode.STRIP -> {
                                val groups = stage.winners.chunked(if (spacious) 3 else 2)
                                items(groups, key = { "strip_${it.first().rank}" }) { group ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        group.forEach { StageWinnerTile(it, Modifier.weight(1f), compact = true, animateArrival = shouldAnimate(it)) }
                                        repeat((if (spacious) 3 else 2) - group.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                            WinnerDisplayMode.SEQUENCE, WinnerDisplayMode.AUTO_SIZE, WinnerDisplayMode.AUTO_ROUND -> {
                                items(stage.winners, key = { "rank_${it.rank}" }) { StageWinnerRow(it, animateArrival = shouldAnimate(it)) }
                            }
                            WinnerDisplayMode.GRID -> {
                                val groups = stage.winners.chunked(gridColumns)
                                items(groups, key = { "grid_${it.first().rank}" }) { group ->
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        group.forEach { StageWinnerTile(it, Modifier.weight(1f), animateArrival = shouldAnimate(it)) }
                                        repeat(gridColumns - group.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (stage.canStart || stage.canFinish || stage.pending || stage.finished) {
                androidx.compose.material3.HorizontalDivider(color = BrandMuted.copy(alpha = .25f))
                AnimatedContent(stage.finished, label = "audience_round_action", transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(130))
                }) { finished ->
                    androidx.compose.material3.Button(
                        onClick = when { finished -> onNext; stage.canStart -> onStart; else -> onFinish },
                        enabled = if (finished) stage.canNext else !stage.saving && (stage.canStart || stage.canFinish),
                        modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)
                            .heightIn(min = 48.dp).testTag("audience_round_action"),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = BrandCopper, contentColor = Color(0xFF24170F)),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(when { stage.saving -> "جاري حفظ الجولة…"; stage.pending -> "إعادة محاولة الحفظ"; finished -> "الجولة القادمة"; stage.canStart -> "بدء الجولة"; else -> "إنهاء الجولة" })
                    }
                }
            }
        }
    }
}

@Composable
private fun StageHeading(stage: AudiencePresentation, spacious: Boolean, compact: Boolean) {
    if (compact) {
        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (stage.logoPath.isNotBlank()) AsyncImage(model = File(stage.logoPath), contentDescription = "صورة البث",
                modifier = Modifier.size(40.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            AnimatedContent(stage.question, transitionSpec = {
                fadeIn(tween(200)) togetherWith fadeOut(tween(100))
            }, label = "round_change_compact", modifier = Modifier.weight(1f)) { round ->
                Text(round, color = BrandIvory, style = MaterialTheme.typography.headlineSmall,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("audience_question"))
            }
            StageRoundMetadata(stage)
        }
        HorizontalDivider(color = StageCopper.copy(alpha = .32f))
    } else Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (stage.logoPath.isNotBlank()) {
            AsyncImage(model = File(stage.logoPath), contentDescription = "صورة البث",
                modifier = Modifier.size(if (spacious) 72.dp else 54.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        }
        AnimatedContent(stage.question, transitionSpec = {
            fadeIn(tween(260)) togetherWith fadeOut(tween(120))
        }, label = "round_change") { round ->
            Text(round, color = BrandIvory, style = if (spacious) MaterialTheme.typography.displayLarge else MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().testTag("audience_question"))
        }
        StageRoundMetadata(stage)
        HorizontalDivider(color = StageCopper.copy(alpha = .32f))
    }
}

@Composable
private fun StageRoundMetadata(stage: AudiencePresentation) {
    if (stage.questionCounter.isNotBlank() || stage.simulation) Row(horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (stage.questionCounter.isNotBlank()) Text(stage.questionCounter, color = StageMuted, style = MaterialTheme.typography.labelLarge, fontFamily = ReadexProFont)
        if (stage.simulation) Text("محاكاة", color = StageCopper, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun StageEmpty(stage: AudiencePresentation, compact: Boolean) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = if (compact) 8.dp else 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (!stage.invalid && !stage.pending) AnimatedBrandMark(if (compact) 76.dp else 100.dp, animate = false)
        else Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = StageCopper, modifier = Modifier.size(48.dp))
        Text(if (stage.invalid) "لا توجد نتيجة معتمدة" else if (stage.pending) "بانتظار تأكيد النتيجة" else "لم يُسجّل فائز بعد",
            style = MaterialTheme.typography.headlineSmall, color = BrandIvory, textAlign = TextAlign.Center)
        if (!stage.invalid && !stage.pending && stage.status == "الجولة جارية") {
            // Three finite sweeps indicate listening. No ongoing motion while idle or after a result.
            val sweep = remember { Animatable(0f) }
            LaunchedEffect(stage.status) {
                repeat(3) {
                    sweep.snapTo(0f)
                    sweep.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
                }
            }
            androidx.compose.foundation.Canvas(Modifier.widthIn(max=170.dp).fillMaxWidth().height(3.dp)) {
                val mid = size.height / 2f
                drawLine(StageMuted.copy(alpha = .24f), Offset(0f, mid), Offset(size.width, mid), strokeWidth = size.height)
                val p = sweep.value
                if (p < 1f) {
                    val x = p * size.width
                    drawLine(StageCopper, Offset((x - size.width * .26f).coerceAtLeast(0f), mid), Offset(x, mid), strokeWidth = size.height)
                }
            }
        }
    }
}

/**
 * Accepted-result cue only. Coalesce fast arrivals while a finite animation is active;
 * the actual count and list update immediately and never wait for motion.
 */
@Composable
private fun AcceptedArrivalSignal(count: Int, roundKey: String) {
    val latest = rememberUpdatedState(count)
    val flash = remember(roundKey) { Animatable(0f) }
    LaunchedEffect(roundKey) {
        var previous = latest.value
        snapshotFlow { latest.value }.conflate().collect { current ->
            if (current > previous) {
                previous = current
                flash.snapTo(1f)
                flash.animateTo(0f, tween(460, easing = FastOutSlowInEasing))
            } else {
                previous = current
                if (current == 0) flash.snapTo(0f)
            }
        }
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 42.dp)
        .drawBehind { drawRect(StageCopper.copy(alpha = .14f * flash.value)) }
        .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("الفائزون المسجّلون", color = StageMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(count.toString(), color = StageCopper, fontFamily = ReadexProFont,
            style = MaterialTheme.typography.titleLarge, modifier = Modifier.graphicsLayer {
                scaleX = 1f + .09f * flash.value
                scaleY = scaleX
            })
    }
}

@Composable
private fun StageWinnerHero(winner: AudienceWinner, prominent: Boolean = false, compact: Boolean = false, animateArrival: Boolean = true) {
    Box(Modifier.fillMaxWidth().resultEntrance("champion_${winner.name}", enabled = animateArrival, distance = 12.dp, duration = 420)
        .background(Brush.verticalGradient(listOf(Color(0xFF254455), StagePanel, Color.Transparent)))) {
        BroadcastBackdrop(Modifier.matchParentSize(), motionKey = winner.rank, animated = animateArrival)
        if (compact) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                if (winner.avatarUrl.isNotBlank()) StageAvatar(winner, 64.dp, StageCopper)
                else RankMedallion(winner.rank, 54.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("المركز الأول", color = StageCopper, style = MaterialTheme.typography.labelLarge)
                    Text(winner.name, color = BrandIvory, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text(formatDeltaSeconds(winner.elapsedMs), color = StageCopper, style = MaterialTheme.typography.titleLarge, fontFamily = ReadexProFont)
            }
        } else Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (prominent) 26.dp else 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("المركز الأول", color = StageCopper, style = MaterialTheme.typography.titleMedium)
            if (winner.avatarUrl.isNotBlank()) StageAvatar(winner, if (prominent) 112.dp else 88.dp, StageCopper)
            else RankMedallion(winner.rank, if (prominent) 84.dp else 64.dp)
            Text(winner.name, color = BrandIvory, style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(formatDeltaSeconds(winner.elapsedMs), style = MaterialTheme.typography.headlineSmall, color = StageCopper, fontFamily = ReadexProFont)
        }
    }
}

@Composable
private fun StageWinnerTile(winner: AudienceWinner, modifier: Modifier = Modifier, compact: Boolean = false, animateArrival: Boolean = true) {
    val tint = rankTint(winner.rank)
    Surface(modifier.resultEntrance(winner.rank, enabled = animateArrival), shape = RoundedCornerShape(6.dp),
        color = if (winner.rank == 1) StagePanelAlt else StagePanel) {
        if (compact) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(winner.rank.toString(), color = tint, fontFamily = ReadexProFont, style = MaterialTheme.typography.titleMedium)
                    if (winner.avatarUrl.isNotBlank()) StageAvatar(winner, 34.dp, tint)
                    Text(winner.name, color = BrandIvory, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(formatDeltaSeconds(winner.elapsedMs), color = tint, fontFamily = ReadexProFont, style = MaterialTheme.typography.labelLarge)
            }
        } else
        Column(Modifier.padding(horizontal = 10.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
            if (winner.avatarUrl.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RankMedallion(winner.rank, 28.dp)
                    StageAvatar(winner, 56.dp, rankTint(winner.rank))
                }
            } else RankMedallion(winner.rank, 48.dp)
            Text(winner.name, color = OnEmerald, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text(formatDeltaSeconds(winner.elapsedMs), color = rankTint(winner.rank), style = MaterialTheme.typography.labelMedium, fontFamily = ReadexProFont)
        }
    }
}

@Composable
private fun StageWinnerRow(winner: AudienceWinner, animateArrival: Boolean = true) {
    Surface(Modifier.fillMaxWidth().resultEntrance(winner.rank, enabled = animateArrival),
        shape = RoundedCornerShape(6.dp), color = if (winner.rank == 1) StagePanelAlt else StagePanel) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RankMedallion(winner.rank, 36.dp)
            if (winner.avatarUrl.isNotBlank()) StageAvatar(winner, 42.dp, rankTint(winner.rank))
            Text(winner.name, color = OnEmerald, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Text(formatDeltaSeconds(winner.elapsedMs), color = rankTint(winner.rank), style = MaterialTheme.typography.labelLarge, fontFamily = ReadexProFont)
        }
    }
}

private fun rankTint(rank: Int): Color = when (rank) {
    1 -> StageCopper
    2 -> Color(0xFFD7E1EE)
    3 -> Color(0xFFE3B397)
    else -> StageMuted
}

@Composable
private fun RankMedallion(rank: Int, size: Dp) {
    val tint = rankTint(rank)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Text(rank.toString(), color = tint, style = if (size >= 60.dp) MaterialTheme.typography.displaySmall else MaterialTheme.typography.labelLarge, fontFamily = ReadexProFont, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun StageAvatar(winner: AudienceWinner, size: Dp, tint: Color) {
    val context = LocalContext.current
    Box(Modifier.size(size).clip(CircleShape).background(StagePanelAlt).border(2.dp, tint, CircleShape), contentAlignment = Alignment.Center) {
        Text(winner.name.take(1), style = MaterialTheme.typography.titleLarge, color = OnEmerald)
        if (winner.avatarUrl.isNotBlank()) {
            val request = remember(winner.avatarUrl, context) {
                ImageRequest.Builder(context).data(winner.avatarUrl).crossfade(true)
                    .memoryCachePolicy(CachePolicy.ENABLED).diskCachePolicy(CachePolicy.ENABLED).size(160).build()
            }
            AsyncImage(request, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}
