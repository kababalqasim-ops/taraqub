package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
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
import com.example.domain.ArabicNormalizer
import com.example.ui.components.LiveStatusBadge
import com.example.ui.components.TaraqqubTactileButton
import com.example.ui.components.TaraqqubTactileIconButton
import com.example.ui.components.WinnerModeSwitcher
import com.example.ui.components.WinnersShowcase
import com.example.ui.components.formatQueueCounter
import com.example.ui.state.LiveBoardState
import com.example.ui.theme.BrandWordmarkCompactStyle
import com.example.ui.theme.CamelGold
import com.example.ui.theme.LogoRibbonStageBackdrop
import com.example.ui.theme.NightInk
import com.example.ui.theme.NightInkMuted
import com.example.ui.theme.NightWarning
import com.example.ui.theme.OnEmerald
import com.example.ui.theme.StageDeepBottom
import com.example.ui.theme.StageDeepMid
import com.example.ui.theme.StageDeepTop
import com.example.ui.theme.TabularNumericStyle
import com.example.ui.theme.stageBottomArcShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Primary Live Control Room (غرفة تحكم ترقّب):
 * - Calm Midnight Tigris header stage dedicated to the customizable Stream Logo & Creator Name.
 * - Unboxed round metadata & LiveStatusBadge line (zero candy pills).
 * - Dominant Winners Showcase with 6 broadcast layouts & bounded arrival cue.
 * - Ergonomic bottom tactile controls dock + safe Audience Screen launch.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    onSaveAudienceBackground: (backgroundPath: String?, dim: Float) -> Unit = { _, _ -> },
    onOpenAudienceScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val listState = rememberLazyListState()

    var usernameDraft by remember(profile.tiktokUsername, liveState.connectedUsername) {
        mutableStateOf(liveState.connectedUsername.ifBlank { profile.tiktokUsername })
    }
    var showConnectSheet by remember { mutableStateOf(false) }
    var showBrandSheet by remember { mutableStateOf(false) }

    val activeItem = remember(
        queueItems,
        liveState.activeQueueItemId,
        liveState.activeQueueItemInstanceId,
        liveState.activeQueueIndex
    ) {
        if (queueItems.isEmpty()) {
            null
        } else {
            val activeId = liveState.activeQueueItemId
            val activeInstance = liveState.activeQueueItemInstanceId?.trim() ?: ""
            if (activeId != null) {
                queueItems.firstOrNull {
                    it.id == activeId && it.itemInstanceId.trim() == activeInstance
                }
            } else {
                queueItems[liveState.activeQueueIndex.coerceIn(0, queueItems.lastIndex)]
            }
        }
    }
    val safeIndex = remember(queueItems, activeItem, liveState.activeQueueIndex) {
        if (queueItems.isEmpty()) 0
        else activeItem?.let { item -> queueItems.indexOfFirst { it.id == item.id }.takeIf { it >= 0 } }
            ?: liveState.activeQueueIndex.coerceIn(0, queueItems.lastIndex)
    }
    val isConnected = liveState.connectionStatus == LiveConnectionStatus.CONNECTED_LIVE ||
        liveState.connectionStatus == LiveConnectionStatus.CONNECTED_SIMULATION
    val isConnectingOrReconnecting = liveState.connectionStatus == LiveConnectionStatus.CONNECTING
    val logoFile = remember(liveState.streamLogoPath) {
        liveState.streamLogoPath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Midnight Tigris Stage — dedicated strictly to brand mark & customizable stream identity
        item(key = "hero_stage", contentType = "stage") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(stageBottomArcShape(26.dp))
                    .background(Brush.verticalGradient(listOf(StageDeepTop, StageDeepMid, StageDeepBottom)))
            ) {
                LogoRibbonStageBackdrop(
                    accentColor = CamelGold,
                    lineColor = NightInk,
                    modifier = Modifier.matchParentSize()
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 18.dp)
                        .padding(top = 10.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.taraqqub_icon_fg),
                                contentDescription = "شعار ترقّب",
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(1.dp, CamelGold.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            )
                            Text(
                                text = "ترقّب",
                                style = BrandWordmarkCompactStyle,
                                color = NightInk
                            )
                        }

                        IconButton(
                            onClick = { showConnectSheet = true },
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    if (isConnected) CamelGold.copy(alpha = 0.28f) else NightInk.copy(alpha = 0.12f),
                                    CircleShape
                                )
                                .testTag("open_connect_sheet_button")
                        ) {
                            Icon(
                                imageVector = if (isConnected) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                                contentDescription = "اتصال البث التلقائي",
                                tint = NightInk
                            )
                        }
                    }

                    // Customizable Stream Logo & Creator Name
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showBrandSheet = true }
                            .padding(horizontal = 18.dp, vertical = 4.dp)
                            .testTag("customize_stream_brand_area"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(contentAlignment = Alignment.BottomEnd) {
                            Box(
                                modifier = Modifier
                                    .size(82.dp)
                                    .clip(CircleShape)
                                    .background(NightInk.copy(alpha = 0.08f))
                                    .border(2.dp, CamelGold.copy(alpha = 0.85f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (logoFile != null) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(logoFile)
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = "شعار البث",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.taraqqub_icon_fg),
                                        contentDescription = "شعار البث الافتراضي",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Surface(
                                modifier = Modifier.size(26.dp),
                                shape = CircleShape,
                                color = CamelGold,
                                border = BorderStroke(1.5.dp, StageDeepMid)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "تخصيص شعار واسم البث",
                                        tint = OnEmerald,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = liveState.streamBrandName.ifBlank { "اضغط لتخصيص اسم البث" },
                            style = if (liveState.streamBrandName.isNotBlank()) MaterialTheme.typography.headlineSmall
                            else MaterialTheme.typography.titleMedium,
                            color = if (liveState.streamBrandName.isNotBlank()) NightInk else NightInkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (liveState.connectionStatus == LiveConnectionStatus.CONNECTED_SIMULATION) {
                        Text(
                            text = if (liveState.simulationBurstMode) "اختبار ضغط محلي" else "وضع تجربة محلي",
                            style = MaterialTheme.typography.labelSmall,
                            color = NightWarning,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (liveState.isReconnecting) {
                        Text(
                            text = liveState.connectionError ?: "إعادة ربط تلقائية...",
                            style = MaterialTheme.typography.labelSmall,
                            color = NightWarning,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Unboxed Broadcast Metadata Bar (Question · Counter · Live Status)
        item(key = "status_strip", contentType = "status") {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (queueItems.isEmpty()) "السؤال" else {
                                activeItem?.promptLabel?.ifBlank { "السؤال ${safeIndex + 1}" } ?: "السؤال ${safeIndex + 1}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onBackground,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "·",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurfaceVariant
                        )
                        Text(
                            text = if (queueItems.isEmpty()) formatQueueCounter(0, 40)
                            else formatQueueCounter(safeIndex + 1, queueItems.size),
                            style = TabularNumericStyle,
                            color = colors.secondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (liveState.roundWinnerLimitReached) {
                            Text(
                                text = "اكتمل ${liveState.winners.size}/${liveState.roundWinnerLimit}",
                                style = TabularNumericStyle.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                                color = colors.secondary
                            )
                        }
                        LiveStatusBadge(
                            status = liveState.connectionStatus,
                            isReconnecting = liveState.isReconnecting
                        )
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
            }
        }

        // Winner Display Mode Switcher
        item(key = "mode_switcher", contentType = "switcher") {
            WinnerModeSwitcher(
                selectedMode = liveState.winnerDisplayMode,
                onSelectMode = onSelectDisplayMode,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 18.dp)
            )
        }

        // Dominant Hero Winners Scoreboard
        item(key = "winners_showcase", contentType = "showcase") {
            WinnersShowcase(
                winners = liveState.winners,
                displayMode = liveState.winnerDisplayMode,
                showAvatars = profile.showAvatars,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .padding(horizontal = 18.dp)
            )
        }

        // Ergonomic Broadcast Controls Dock
        item(key = "controls_dock", contentType = "controls") {
            Column(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TaraqqubTactileButton(
                        text = if (liveState.roundRunning) "إيقاف" else "بدء",
                        onClick = if (liveState.roundRunning) onPauseRound else onStartOrResumeRound,
                        leadingIcon = if (liveState.roundRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        containerColor = if (liveState.roundRunning) colors.tertiaryContainer else colors.primary,
                        contentColor = if (liveState.roundRunning) colors.onTertiaryContainer else colors.onPrimary,
                        borderColor = if (liveState.roundRunning) colors.tertiary.copy(alpha = 0.4f) else Color.Transparent,
                        height = 54.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1.05f)
                            .testTag("play_pause_round_button")
                    )

                    TaraqqubTactileIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "تصفير السؤال",
                        onClick = onResetRound,
                        containerColor = colors.surface,
                        iconTint = colors.onSurfaceVariant,
                        borderColor = colors.outline,
                        size = 54.dp,
                        modifier = Modifier.testTag("reset_round_button")
                    )

                    TaraqqubTactileButton(
                        text = if (queueItems.isEmpty()) "الطابور" else "التالي",
                        onClick = if (queueItems.isEmpty()) onNavigateToQueue else onCompleteAndAdvance,
                        trailingIcon = Icons.AutoMirrored.Filled.NavigateNext,
                        enabled = !liveState.isSavingRound,
                        containerColor = colors.surface,
                        contentColor = colors.onSurface,
                        borderColor = colors.outline,
                        height = 54.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1.05f)
                            .testTag("next_queue_button")
                    )
                }

                TaraqqubTactileButton(
                    text = "فتح شاشة العرض للجمهور",
                    onClick = onOpenAudienceScreen,
                    leadingIcon = Icons.Filled.Tv,
                    containerColor = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer,
                    borderColor = colors.secondary.copy(alpha = 0.42f),
                    height = 48.dp,
                    modifier = Modifier.testTag("open_audience_screen_button")
                )
            }
        }
    }

    // Automatic Connection Modal Bottom Sheet
    if (showConnectSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var handleValidationError by remember { mutableStateOf<String?>(null) }
        ModalBottomSheet(
            onDismissRequest = { showConnectSheet = false },
            sheetState = sheetState,
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "اتصال البث التلقائي",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    if (isConnected || isConnectingOrReconnecting) {
                        IconButton(
                            onClick = {
                                onDisconnect()
                                showConnectSheet = false
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(colors.errorContainer, CircleShape)
                                .testTag("disconnect_stream_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "قطع الاتصال", tint = colors.error)
                        }
                    }
                }

                // Speed & Relay Readout
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.22f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = when {
                                    isConnected && liveState.activeRelayLabel.isNotBlank() -> liveState.activeRelayLabel
                                    liveState.isReconnecting -> "إعادة اختيار الأسرع..."
                                    else -> "جاهز لاختيار أسرع خادم"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onPrimaryContainer
                            )
                        }
                        Text(
                            text = when {
                                liveState.commentsPerSecond > 0 -> "${liveState.commentsPerSecond} تعليق/ث"
                                liveState.activeRelayLatencyMs > 0L -> "${liveState.activeRelayLatencyMs}ms"
                                else -> "تلقائي"
                            },
                            style = TabularNumericStyle,
                            color = colors.secondary
                        )
                    }
                }

                OutlinedTextField(
                    value = usernameDraft,
                    onValueChange = {
                        usernameDraft = it.take(36)
                        handleValidationError = null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("live_tiktok_handle_input"),
                    label = { Text("يوزر تيك توك للبث") },
                    placeholder = {
                        Text(
                            "rabieealiraqi",
                            style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr)
                        )
                    },
                    isError = handleValidationError != null,
                    supportingText = handleValidationError?.let { msg -> { Text(msg, color = colors.error) } },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr),
                    leadingIcon = {
                        Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = colors.primary)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outline,
                        focusedLabelColor = colors.primary,
                        cursorColor = colors.primary
                    )
                )

                TaraqqubTactileButton(
                    text = "اتصال تلقائي بأسرع خادم",
                    onClick = {
                        val cleanUser = ArabicNormalizer.sanitizeTikTokUsername(usernameDraft)
                        if (!ArabicNormalizer.isValidTikTokUsername(cleanUser)) {
                            handleValidationError = "اكتب اسم حساب تيك توك صحيحاً (بدون فراغات أو رموز غير مسموحة)"
                        } else {
                            handleValidationError = null
                            onConnectLive(cleanUser)
                            showConnectSheet = false
                        }
                    },
                    leadingIcon = Icons.Filled.Wifi,
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    height = 52.dp,
                    modifier = Modifier.testTag("connect_live_button")
                )

                if (liveState.connectionError != null) {
                    val isSoftReconnect = liveState.isReconnecting
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSoftReconnect) colors.tertiaryContainer else colors.errorContainer,
                        border = BorderStroke(
                            1.dp,
                            if (isSoftReconnect) colors.tertiary.copy(alpha = 0.35f) else colors.error.copy(alpha = 0.30f)
                        )
                    ) {
                        Text(
                            text = liveState.connectionError,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSoftReconnect) colors.onTertiaryContainer else colors.error
                        )
                    }
                }
            }
        }
    }

    // Customizable Stream Logo, Name & Audience Background Bottom Sheet
    if (showBrandSheet) {
        var nameDraft by remember(liveState.streamBrandName) { mutableStateOf(liveState.streamBrandName) }
        var pendingLogoPath by remember(liveState.streamLogoPath) { mutableStateOf<String?>(null) }
        var resetLogo by remember { mutableStateOf(false) }

        var pendingBgPath by remember(liveState.audienceBackgroundPath) { mutableStateOf<String?>(null) }
        var resetBg by remember { mutableStateOf(false) }
        var dimDraft by remember(liveState.audienceDim) { mutableStateOf(liveState.audienceDim) }

        val previewFile = remember(pendingLogoPath, liveState.streamLogoPath, resetLogo) {
            when {
                resetLogo -> null
                !pendingLogoPath.isNullOrBlank() -> File(pendingLogoPath!!).takeIf { it.exists() }
                liveState.streamLogoPath.isNotBlank() -> File(liveState.streamLogoPath).takeIf { it.exists() }
                else -> null
            }
        }

        val bgPreviewFile = remember(pendingBgPath, liveState.audienceBackgroundPath, resetBg) {
            when {
                resetBg -> null
                !pendingBgPath.isNullOrBlank() -> File(pendingBgPath!!).takeIf { it.exists() }
                liveState.audienceBackgroundPath.isNotBlank() -> File(liveState.audienceBackgroundPath).takeIf { it.exists() }
                else -> null
            }
        }

        val photoPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    val savedPath = copyDownsampledImageToInternalStorage(
                        context = context,
                        uri = uri,
                        filePrefix = "stream_logo",
                        maxDimensionPx = 512,
                        quality = 86
                    )
                    if (savedPath != null) {
                        pendingLogoPath?.let { oldTemp ->
                            if (oldTemp != liveState.streamLogoPath && oldTemp != savedPath) {
                                runCatching { File(oldTemp).delete() }
                            }
                        }
                        pendingLogoPath = savedPath
                        resetLogo = false
                    }
                }
            }
        }

        val bgPickerLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri: Uri? ->
            if (uri != null) {
                scope.launch {
                    val savedPath = copyDownsampledImageToInternalStorage(
                        context = context,
                        uri = uri,
                        filePrefix = "audience_bg",
                        maxDimensionPx = 1280,
                        quality = 82
                    )
                    if (savedPath != null) {
                        pendingBgPath?.let { oldTemp ->
                            if (oldTemp != liveState.audienceBackgroundPath && oldTemp != savedPath) {
                                runCatching { File(oldTemp).delete() }
                            }
                        }
                        pendingBgPath = savedPath
                        resetBg = false
                    }
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = {
                pendingLogoPath?.let { temp ->
                    if (temp != liveState.streamLogoPath) runCatching { File(temp).delete() }
                }
                pendingBgPath?.let { temp ->
                    if (temp != liveState.audienceBackgroundPath) runCatching { File(temp).delete() }
                }
                showBrandSheet = false
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "تخصيص واجهة البث وشاشة العرض",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onSurface,
                    modifier = Modifier.fillMaxWidth()
                )

                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(colors.primaryContainer)
                        .border(2.dp, CamelGold, CircleShape)
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (previewFile != null) {
                        AsyncImage(
                            model = previewFile,
                            contentDescription = "معاينة الشعار",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.taraqqub_icon_fg),
                            contentDescription = "الشعار الافتراضي",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TaraqqubTactileButton(
                        text = "اختيار شعار",
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        leadingIcon = Icons.Filled.AddPhotoAlternate,
                        containerColor = colors.secondaryContainer,
                        contentColor = colors.onSecondaryContainer,
                        borderColor = colors.secondary.copy(alpha = 0.45f),
                        height = 48.dp,
                        fillMaxWidth = false,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier.testTag("pick_stream_logo_button")
                    )

                    if (previewFile != null) {
                        TextButton(
                            onClick = {
                                pendingLogoPath?.let { temp ->
                                    if (temp != liveState.streamLogoPath) runCatching { File(temp).delete() }
                                }
                                pendingLogoPath = null
                                resetLogo = true
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = colors.error, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("إزالة", color = colors.error)
                        }
                    }
                }

                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(36) },
                    label = { Text("اسم مبدع البث") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stream_brand_name_input"),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outline,
                        focusedLabelColor = colors.primary
                    )
                )

                HorizontalDivider(color = colors.outlineVariant)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "خلفية شاشة الجمهور",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurface
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    bgPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Text(if (bgPreviewFile == null) "اختيار صورة" else "تغيير")
                            }
                            if (bgPreviewFile != null) {
                                TextButton(
                                    onClick = {
                                        pendingBgPath?.let { temp ->
                                            if (temp != liveState.audienceBackgroundPath) runCatching { File(temp).delete() }
                                        }
                                        pendingBgPath = null
                                        resetBg = true
                                    }
                                ) {
                                    Text("إزالة", color = colors.error)
                                }
                            }
                        }
                    }

                    if (bgPreviewFile != null) {
                        Text(
                            text = "تعتيم الخلفية لوضوح الأسماء: ${(dimDraft * 100).toInt()}%",
                            style = TabularNumericStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                            color = colors.onSurfaceVariant
                        )
                        Slider(
                            value = dimDraft,
                            onValueChange = { dimDraft = it.coerceIn(0.25f, 0.90f) },
                            valueRange = 0.25f..0.90f
                        )
                    }
                }

                TaraqqubTactileButton(
                    text = "حفظ",
                    onClick = {
                        val finalLogo = when {
                            resetLogo -> ""
                            pendingLogoPath != null -> pendingLogoPath
                            else -> null
                        }
                        val finalBg = when {
                            resetBg -> ""
                            pendingBgPath != null -> pendingBgPath
                            else -> null
                        }
                        onSaveStreamBrand(nameDraft, finalLogo)
                        onSaveAudienceBackground(finalBg, dimDraft)
                        showBrandSheet = false
                    },
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                    height = 50.dp,
                    modifier = Modifier.testTag("save_stream_brand_button")
                )
            }
        }
    }
}

private suspend fun copyDownsampledImageToInternalStorage(
    context: Context,
    uri: Uri,
    filePrefix: String,
    maxDimensionPx: Int,
    quality: Int
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return@withContext null

        var sampleSize = 1
        while ((origW / sampleSize) > maxDimensionPx * 2 || (origH / sampleSize) > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@withContext null

        val maxSide = maxOf(decoded.width, decoded.height)
        val finalBitmap = if (maxSide > maxDimensionPx) {
            val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        val destFile = File(context.filesDir, "${filePrefix}_${System.currentTimeMillis()}.jpg")
        try {
            destFile.outputStream().use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(60, 95), out)
            }
            destFile.absolutePath
        } finally {
            finalBitmap.recycle()
        }
    }.getOrNull()
}
