package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.example.ui.components.BrandCopper
import com.example.ui.components.BrandIvory
import com.example.ui.components.BrandMuted
import com.example.ui.components.resultEntrance
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedContent
import androidx.compose.material.icons.filled.Queue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import com.example.ui.components.AnimatedBrandMark
import com.example.ui.components.BroadcastBackdrop
import com.example.ui.components.formatDeltaSeconds
import com.example.ui.state.resolveActiveQuestionByVersion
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.LiveConnectionStatus
import com.example.data.model.QueueItem
import com.example.data.model.UserProfile
import com.example.data.model.WinnerDisplayMode
import com.example.ui.components.LiveStatusBadge
import com.example.ui.components.TaraqqubTactileButton
import com.example.ui.components.TaraqqubTactileIconButton
import com.example.ui.components.WinnerModeSwitcher
import com.example.ui.components.WinnersShowcase
import com.example.ui.components.formatQueueCounter
import com.example.ui.state.LiveBoardState
import com.example.ui.theme.AlabasterCanvas
import com.example.ui.theme.CamelGold
import com.example.ui.theme.CamelGoldDeep
import com.example.ui.theme.CamelGoldSoft
import com.example.ui.theme.EspressoInk
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.LiveCrimsonSoft
import com.example.ui.theme.LogoRibbonStageBackdrop
import com.example.ui.theme.OchreSoft
import com.example.ui.theme.OchreWarning
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.PalmEmerald
import com.example.ui.theme.PalmEmeraldLight
import com.example.ui.theme.PalmEmeraldSoft
import com.example.ui.theme.ReadexProFont
import com.example.ui.theme.SandBorder
import com.example.ui.theme.SurfaceIvory
import com.example.ui.theme.UmberSecondary
import com.example.ui.theme.stageBottomArcShape
import kotlinx.coroutines.launch
import java.io.File

/**
 * Pure, broadcast-safe Live Winners Board:
 * - Floating Midnight Lapis stage dedicated strictly to the customizable Stream Logo & Creator Name.
 * - Slim status bar uniting Question number & LiveStatusBadge with minimal vertical footprint.
 * - Multi-mode numbered Winners Showcase (Pyramid, Sequence, Champion, Grid).
 * - Speed/latency telemetry lives inside the Automatic Connection sheet; test modes live in Settings.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LiveBoardScreen(
    liveState: LiveBoardState,
    profile: UserProfile,
    queueItems: List<QueueItem>,
    onConnectLive: (String) -> Unit,
    onDisconnect: () -> Unit,
    onStartOrResumeRound: () -> Unit,
    onPauseRound: () -> Unit,
    onResetRound: () -> Unit,
    onCompleteAndAdvance: () -> Unit,
    onNavigateToQueue: () -> Unit,
    onSelectDisplayMode: (WinnerDisplayMode) -> Unit,
    onSaveStreamBrand: (name: String, logoPath: String?) -> Unit,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    syncIssue: String? = null,
    loading: Boolean = false,
    onEnterAudience: () -> Unit = {},
    onWinnerLimit: (Int) -> Unit = {},
    onAudienceBackground: (String) -> Unit = {},
    onAudienceDim: (Float) -> Unit = {},
    onVerifyOwnership: suspend (String) -> Boolean = { false },
    canEnterAudience: Boolean = false
) {
    val verificationScope = rememberCoroutineScope()
    val verificationContext = LocalContext.current
    var proofCode by remember { mutableStateOf("") }
    var proofError by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }
    var backgroundError by remember { mutableStateOf(false) }
    var imageImporting by remember { mutableStateOf(false) }
    val stagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && !imageImporting) verificationScope.launch {
            imageImporting = true
            try {
                val path = copyImageUriToInternalStorage(verificationContext, uri, true)
                backgroundError = path == null
                if (path != null) onAudienceBackground(path)
            } finally { imageImporting = false }
        }
    }
    val palette = MaterialTheme.colorScheme
    var handle by remember(profile.tiktokUsername) { mutableStateOf(profile.tiktokUsername) }
    var verifiedHandle by remember { mutableStateOf("") }
    var brandName by remember(liveState.streamBrandName) { mutableStateOf(liveState.streamBrandName) }
    var brandImageError by remember { mutableStateOf(false) }
    val brandPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && !imageImporting) verificationScope.launch {
            imageImporting = true
            try {
                val path = copyImageUriToInternalStorage(verificationContext, uri, false)
                brandImageError = path == null
                if (path != null) onSaveStreamBrand(brandName, path)
            } finally { imageImporting = false }
        }
    }
    LaunchedEffect(profile.tiktokUsername) {
        val name = profile.tiktokUsername
        if (name.isNotBlank()) {
            try { if (onVerifyOwnership(name)) verifiedHandle = name }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { verifiedHandle = "" }
        }
    }
    var accountOpen by remember { mutableStateOf(false) }
    var displayOpen by remember { mutableStateOf(false) }
    var resetConfirm by remember { mutableStateOf(false) }
    var expandedResults by remember(liveState.activeQueueItemId) { mutableStateOf(false) }
    val connected = liveState.connectionStatus in listOf(LiveConnectionStatus.CONNECTED_LIVE, LiveConnectionStatus.CONNECTED_SIMULATION)
    val connecting = liveState.connectionStatus == LiveConnectionStatus.CONNECTING || liveState.isReconnecting
    LaunchedEffect(liveState.connectionStatus) {
        if (liveState.connectionStatus == LiveConnectionStatus.CONNECTED_LIVE) accountOpen = false
    }
    val active = resolveActiveQuestionByVersion(liveState, queueItems)
    val locked = liveState.isSavingRound || liveState.roundPendingSave
    val editingLocked = locked || (liveState.roundStarted && !liveState.roundFinished)
    LazyColumn(modifier.fillMaxSize().background(palette.background).statusBarsPadding().testTag("creator_screen"),
        contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        stickyHeader {
            Row(Modifier.fillMaxWidth().background(palette.background).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AnimatedBrandMark(48.dp, animate = false)
                Column(Modifier.weight(1f)) {
                    Text("ترقّب", style = MaterialTheme.typography.headlineMedium.copy(fontFamily = com.example.ui.theme.YearOfTheCamelFont), color = palette.onBackground)
                    Text("وضع المبدع", style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
                }
                val state = when {
                    connecting -> "يتصل…"
                    liveState.localPractice -> "محاكاة"
                    connected -> "متصل"
                    else -> "غير متصل"
                }
                AnimatedContent(state, label = "connection_label", transitionSpec = {
                    fadeIn(tween(160)) togetherWith fadeOut(tween(120))
                }) { label ->
                    Text(label, color = if (connected) palette.primary else palette.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (syncIssue != null) item {
            Surface(color = palette.errorContainer, shape = RoundedCornerShape(4.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(syncIssue, color = palette.onErrorContainer, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = onRetry) { Text("إعادة المحاولة", color = palette.onErrorContainer) }
                }
            }
        }
        item {
            Text("تجهيز البث", style = MaterialTheme.typography.headlineSmall)
            HorizontalDivider(Modifier.padding(top = 8.dp))
            SetupAction("توثيق حساب TikTok", if (verifiedHandle.isBlank()) "أثبت ملكية حسابك" else "@$verifiedHandle", Icons.Filled.Lock, { accountOpen = true })
            HorizontalDivider()
            SetupAction("جهّز الإجابات", if (loading) "جارٍ التحميل" else "${queueItems.size} من 40", Icons.Filled.Queue, onNavigateToQueue)
            HorizontalDivider()
            SetupAction("إعداد صفحة العرض", "اسم البث، الصورة، الترتيب والخلفية", Icons.Filled.Monitor, { displayOpen = !displayOpen })
            HorizontalDivider()
            SetupAction("فحص الاتصال المباشر",
                if (connecting) "بانتظار تعليق حقيقي في البث…" else if (liveState.connectionStatus == LiveConnectionStatus.CONNECTED_LIVE) "تم استقبال تعليق حقيقي" else "ابدأ البث على TikTok أولاً",
                Icons.Filled.Wifi, { accountOpen = true })
            HorizontalDivider()
            Button(onClick = onEnterAudience, enabled = canEnterAudience, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(top = 10.dp).testTag("enter_audience_button"),
                shape = RoundedCornerShape(4.dp)) { Text("الانتقال إلى وضع العرض") }
            if (!canEnterAudience) Text("أضف إجابة، وثّق الحساب، وافحص الاتصال قبل العرض.", style = MaterialTheme.typography.bodySmall, color = palette.onSurfaceVariant)
        }
        item {
            AnimatedVisibility(displayOpen) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("هوية صفحة العرض", style = MaterialTheme.typography.titleLarge)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (liveState.streamLogoPath.isNotBlank()) AsyncImage(model = File(liveState.streamLogoPath), contentDescription = "صورة البث", modifier = Modifier.size(72.dp), contentScale = ContentScale.Crop)
                        else AnimatedBrandMark(72.dp, animate = false)
                        Column(Modifier.weight(1f)) {
                            TextButton(enabled = !imageImporting, onClick = { brandPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("اختيار صورة البروفايل") }
                            if (liveState.streamLogoPath.isNotBlank()) TextButton(onClick = { onSaveStreamBrand(brandName, "") }) { Text("إزالة الصورة") }
                        }
                    }
                    if (imageImporting) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (brandImageError) Text("تعذّر قراءة الصورة", color = palette.error)
                    OutlinedTextField(brandName, { brandName = it.take(36) }, label = { Text("اسم صفحة البث") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { onSaveStreamBrand(brandName, null) }, modifier = Modifier.fillMaxWidth()) { Text("حفظ اسم العرض") }
                }
            }
        }
        item {
            AnimatedVisibility(displayOpen) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("طريقة ترتيب الفائزين", style = MaterialTheme.typography.titleMedium)
                WinnerModeSwitcher(liveState.winnerDisplayMode, onSelectDisplayMode)
                HorizontalDivider()
                Text("خلفية العرض", style = MaterialTheme.typography.titleMedium)
                if (liveState.audienceBackground.isNotBlank()) {
                    AsyncImage(model = File(liveState.audienceBackground), contentDescription = "معاينة الخلفية",
                        modifier = Modifier.fillMaxWidth().height(112.dp), contentScale = ContentScale.Crop)
                    Text("تعتيم الخلفية", style = MaterialTheme.typography.labelLarge)
                    var dim by remember(liveState.audienceDim) { mutableStateOf(liveState.audienceDim) }
                    androidx.compose.material3.Slider(value = dim, onValueChange = { dim = it }, onValueChangeFinished = { onAudienceDim(dim) }, valueRange = .5f..0.85f)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !imageImporting, onClick = { stagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("اختيار صورة") }
                    if (liveState.audienceBackground.isNotBlank()) TextButton(onClick = { onAudienceBackground("") }) { Text("إزالة") }
                }
                if (backgroundError) Text("تعذر قراءة الصورة. اختر صورة JPG أو PNG أو WebP لا تتجاوز 24 MB.", color = palette.error)

                Text("عدد الفائزين", style = MaterialTheme.typography.titleMedium)
                var fixed by remember(liveState.winnerLimit) { mutableStateOf(if (liveState.winnerLimit == 200) "10" else liveState.winnerLimit.toString()) }
                OutlinedTextField(fixed, { fixed = it.filter { c -> c.isDigit() }.take(3) }, label = { Text("عدد محدد (1–200)") }, singleLine = true,
                    enabled = !editingLocked, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { fixed.toIntOrNull()?.let(onWinnerLimit) }, enabled = !editingLocked && (fixed.toIntOrNull() ?: 0) in 1..200, shape = RoundedCornerShape(4.dp)) { Text("تطبيق العدد") }
                    OutlinedButton(onClick = { onWinnerLimit(200) }, enabled = !editingLocked, shape = RoundedCornerShape(4.dp)) { Text("حتى إنهاء الجولة") }
                }
                Text(if (liveState.winnerLimit == 200) "حد الأداء: 200 فائز للجولة" else "الحد الحالي: ${liveState.winnerLimit}", style = MaterialTheme.typography.bodySmall)
            }
        }
        }
        if (liveState.roundStarted || liveState.roundFinished || connected || connecting) item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp))) {
                BroadcastBackdrop(Modifier.matchParentSize(), motionKey = liveState.activeQueueItemId)
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(when {
                                liveState.roundFinished -> "اكتملت الجولة"
                                liveState.roundRunning -> "الجولة جارية"
                                liveState.roundStarted -> "الجولة متوقفة"
                                else -> "جهّز بثك"
                            }, color = BrandIvory,
                                style = MaterialTheme.typography.headlineMedium)
                            Text(if (liveState.localPractice) "محاكاة محلية" else "الجولة ${if(active != null) liveState.activeQueueIndex + 1 else 1} · ${queueItems.size} إجابة مجهزة",
                                color = BrandMuted, style = MaterialTheme.typography.bodyMedium)
                        }
                        Icon(Icons.Filled.Monitor, contentDescription = null, tint = BrandCopper, modifier = Modifier.size(32.dp))
                    }
                    if (liveState.roundStarted || liveState.roundFinished) {
                        HorizontalDivider(color = BrandMuted.copy(alpha = .26f))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text(liveState.winners.size.toString(), style = MaterialTheme.typography.displaySmall,
                                    color = BrandCopper, fontFamily = com.example.ui.theme.ReadexProFont)
                                Text("فائز", color = BrandMuted, style = MaterialTheme.typography.labelMedium)
                            }
                            Column(Modifier.weight(1f)) {
                                Text(liveState.uniqueParticipants.toString(), style = MaterialTheme.typography.headlineSmall,
                                    color = BrandIvory, fontFamily = com.example.ui.theme.ReadexProFont)
                                Text("مشارك", color = BrandMuted, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (connecting || liveState.isSavingRound) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = BrandCopper, trackColor = BrandMuted.copy(alpha = .22f))
                        Text(if (liveState.isSavingRound) "جارٍ حفظ النتائج…" else "جارٍ الاتصال…", color = BrandMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    if (liveState.roundFinished) {
                        TextButton(onClick = onNavigateToQueue, modifier = Modifier.fillMaxWidth()) { Text("اختيار الجولة التالية", color = BrandIvory) }
                    } else if (liveState.roundStarted || connected) {
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val narrow = maxWidth < 300.dp
                            val play: @Composable (Modifier) -> Unit = { buttonModifier ->
                            Button(onClick = if (liveState.roundRunning) onPauseRound else onStartOrResumeRound,
                                enabled = !locked && active != null && !liveState.roundFinished,
                                modifier = buttonModifier.heightIn(min = 48.dp).testTag("play_pause_round_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandIvory, contentColor = Color(0xFF102638)),
                                shape = RoundedCornerShape(4.dp)) {
                                Text(if (liveState.roundRunning) "إيقاف" else if (liveState.roundStarted) "استئناف" else "بدء الجولة")
                            }
                            }
                            val finish: @Composable (Modifier) -> Unit = { buttonModifier ->
                            OutlinedButton(onClick = onCompleteAndAdvance,
                                enabled = liveState.roundStarted && !liveState.roundFinished && !liveState.isSavingRound && liveState.roundIntegrityError == null,
                                modifier = buttonModifier.heightIn(min = 48.dp), shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandIvory), border = BorderStroke(1.dp, BrandMuted)) {
                                Text(if (liveState.localPractice) "إنهاء التجربة" else if (liveState.roundPendingSave) "إعادة الحفظ" else "إنهاء الجولة")
                            }
                            }
                            if (narrow) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                play(Modifier.fillMaxWidth())
                                finish(Modifier.fillMaxWidth())
                            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                play(Modifier.weight(1f))
                                finish(Modifier.weight(1f))
                            }
                        }
                        TextButton(onClick = { resetConfirm = true }, enabled = !locked) { Text("إعادة ضبط الجولة", color = BrandMuted) }
                    }
                    liveState.roundIntegrityError?.let { Text(it, color = Color(0xFFFFB4AB)) }
                }
            }
        }
        if (liveState.winners.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("النتائج", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    if (liveState.winners.size > 3) TextButton(onClick = { expandedResults = !expandedResults }) {
                        Text(if (expandedResults) "عرض أقل" else "عرض الكل")
                    }
                }
            }
            items(if (expandedResults) liveState.winners else liveState.winners.take(3), key = { "creator_result_" + it.rank }) { w ->
                Row(Modifier.fillMaxWidth().resultEntrance(w.userId, w.rank <= 3).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(w.rank.toString(), modifier = Modifier.padding(end = 12.dp), color = palette.primary)
                    Text(w.displayName, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(formatDeltaSeconds(w.deltaFromStartMs), color = palette.onSurfaceVariant)
                }
                HorizontalDivider(color = palette.outlineVariant)
            }
        }
    }
    if (accountOpen) AlertDialog(onDismissRequest = { accountOpen = false }, title = { Text("حساب البث") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(handle, { handle = it.take(32); proofCode = ""; proofError = null }, enabled = !verifying && !connecting, singleLine = true, label = { Text("اسم الحساب") }, modifier = Modifier.fillMaxWidth())
                Text("أثبت ملكية حسابك أولًا. لفحص الاتصال، افتح بثًا مباشرًا فعليًا واطلب إرسال تعليق.", style = MaterialTheme.typography.bodyMedium)
                TextButton(enabled = !verifying, onClick = {
                    verifying = true; proofError = null
                    verificationScope.launch {
                        try {
                            val data = com.example.auth.AccountVerificationApi.call("beginTikTokOAuth", org.json.JSONObject().put("handle", handle))
                            val uri = android.net.Uri.parse(data.getString("url"))
                            require(uri.scheme == "https" && uri.host == "www.tiktok.com")
                            verificationContext.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri))
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { proofError = com.example.auth.verificationMessage(e) }
                        finally { verifying = false }
                    }
                }) { Text("ربط حساب TikTok رسميًا") }
                TextButton(enabled = !verifying && handle.isNotBlank(), onClick = {
                    verifying = true; proofError = null
                    verificationScope.launch {
                        try {
                            val data = com.example.auth.AccountVerificationApi.call("beginBioProof", org.json.JSONObject().put("handle", handle))
                            proofCode = data.getString("code")
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { proofError = com.example.auth.verificationMessage(e) }
                        finally { verifying = false }
                    }
                }) { Text("التحقق من نبذة الحساب") }
                if (proofCode.isNotBlank()) {
                    TextButton(onClick = {
                        val clipboard = verificationContext.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("TikTok verification", proofCode))
                    }) { Text("نسخ رمز التحقق") }
                    Text("احفظ الرمز في النبذة ثم اضغط التحقق. يمكنك حذفه بعدها. الرمز صالح لعشر دقائق.", style = MaterialTheme.typography.bodySmall)
                    Text("أضف الرمز التالي إلى نبذة حسابك مؤقتًا: $proofCode")
                    TextButton(enabled = !verifying, onClick = {
                        verifying = true; proofError = null
                        verificationScope.launch {
                            try {
                                com.example.auth.AccountVerificationApi.call("verifyBioProof", org.json.JSONObject().put("handle", handle))
                                proofCode = ""
                                if (onVerifyOwnership(handle)) verifiedHandle = com.example.domain.ArabicNormalizer.sanitizeTikTokUsername(handle)
                                else proofError = "تم إرسال الطلب لكن لم يظهر إثبات الملكية بعد."
                            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                            catch (e: Exception) { proofError = com.example.auth.verificationMessage(e) }
                            finally { verifying = false }
                        }
                    }) { Text("تحقق من النبذة") }
                }
                TextButton(enabled = handle.isNotBlank() && !verifying, onClick = {
                    verifying = true; proofError = null
                    verificationScope.launch {
                        try {
                            if (onVerifyOwnership(handle)) verifiedHandle = com.example.domain.ArabicNormalizer.sanitizeTikTokUsername(handle)
                            else proofError = "لم يكتمل إثبات الملكية بعد."
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { proofError = com.example.auth.verificationMessage(e) }
                        finally { verifying = false }
                    }
                }) { Text("تحديث حالة التوثيق") }
                if (verifiedHandle.isNotBlank() && verifiedHandle.equals(com.example.domain.ArabicNormalizer.sanitizeTikTokUsername(handle), ignoreCase = true)) Text("تم إثبات ملكية الحساب", color = palette.primary)
                proofError?.let { Text(it, color = palette.error) }
                liveState.connectionError?.let { Text(it, color = palette.error) }
                if (connected || connecting) TextButton(onClick = onDisconnect) { Text("فصل الاتصال") }
            }
        }, confirmButton = { Button(onClick = { onConnectLive(handle) }, enabled = verifiedHandle.isNotBlank() && verifiedHandle.equals(com.example.domain.ArabicNormalizer.sanitizeTikTokUsername(handle), ignoreCase = true) && !verifying && !connecting) { Text(if (connecting) "جارٍ الاتصال…" else "فحص الاتصال المباشر") } },
        dismissButton = { TextButton(onClick = { accountOpen = false }) { Text("إغلاق") } })
    if (resetConfirm) AlertDialog(onDismissRequest = { resetConfirm = false }, title = { Text("إعادة ضبط الجولة؟") },
        confirmButton = { TextButton(onClick = { resetConfirm = false; onResetRound() }) { Text("إعادة الضبط") } },
        dismissButton = { TextButton(onClick = { resetConfirm = false }) { Text("إلغاء") } })
}

@Composable
private fun StudioPanel(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
        color = SurfaceIvory,
        shape = RoundedCornerShape(4.dp),
        border = BorderStroke(1.dp, SandBorder),
        shadowElevation = 1.dp
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun StudioStatusDot(connected: Boolean, label: String) {
    val tint = if (connected) Color(0xFF9ADDC1) else Color(0xFFD4DFEA)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(7.dp).background(tint, CircleShape))
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}

@Composable
private fun StudioMetric(label: String, value: String, modifier: Modifier, accent: Boolean = false) {
    Surface(modifier = modifier, shape = RoundedCornerShape(4.dp), color = if (accent) CamelGoldSoft else PalmEmeraldSoft) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontFamily = ReadexProFont, color = if (accent) CamelGoldDeep else PalmEmerald, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelSmall, color = if (accent) CamelGoldDeep else UmberSecondary, maxLines = 1)
        }
    }
}

private suspend fun copyImageUriToInternalStorage(context: Context, uri: Uri, background: Boolean): String? {
    val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
    val uid = auth.currentUser?.uid ?: return null
    return com.example.data.security.BroadcastImageImporter.importPhoto(context, uri, uid, background) {
        auth.currentUser?.uid == uid
    }
}

@Composable
private fun SetupAction(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).clickable(onClick = action).heightIn(min = 64.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(25.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = CamelGoldDeep)
    }
}

@Composable
internal fun SyncNotice(message: String, retry: () -> Unit) {
    Surface(Modifier.fillMaxWidth().testTag("sync_notice"), shape = RoundedCornerShape(4.dp), color = LiveCrimsonSoft) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = EspressoInk)
            TextButton(onClick = retry, modifier = Modifier.testTag("retry_cloud")) {
                Text("إعادة المحاولة", color = CamelGoldDeep)
            }
        }
    }
}
