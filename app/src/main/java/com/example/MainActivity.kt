package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.platform.LocalView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.outlined.Dashboard
import com.example.ui.screens.BroadcastAudienceScreen
import com.example.ui.screens.buildAudiencePresentation
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Queue
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.isEligibleAccount
import com.example.auth.reauthenticateForDeletion
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.firestore.TaraqqubRepository
import com.example.data.live.DefaultTikTokLiveGateway
import com.example.data.model.LiveConnectionStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.security.SecurePrefs
import com.example.domain.ArabicNormalizer
import com.example.ui.components.TaraqqubSplashOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.EntryConsent
import com.example.ui.screens.CONSENT_VERSION
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveBoardScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.LiveSessionViewModel
import com.example.ui.state.practiceQuestion
import com.example.ui.theme.AlabasterCanvas
import com.example.ui.theme.CamelGoldDeep
import com.example.ui.theme.CamelGoldSoft
import com.example.ui.theme.PalmEmerald
import com.example.ui.theme.SandBorder
import com.example.ui.theme.SandstoneMuted
import com.example.ui.theme.SurfaceIvory
import com.example.ui.theme.TaraqqubTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class TaraqqubDestination(
    val routeTag: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LIVE("nav_live", "المبدع", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    QUEUE("nav_queue", "الإجابات", Icons.Filled.Queue, Icons.Outlined.Queue),
    HISTORY("nav_history", "السجل", Icons.Filled.History, Icons.Outlined.History),
    SETTINGS("nav_settings", "الإعدادات", Icons.Filled.Settings, Icons.Outlined.Settings)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            TaraqqubTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        var splashVisible by rememberSaveable { mutableStateOf(true) }
                        Box(Modifier.fillMaxSize()) {
                            if (!splashVisible) TaraqqubAppRoot()
                            TaraqqubSplashOverlay(splashVisible, { splashVisible = false })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaraqqubAppRoot() {
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser?.takeIf(::isEligibleAccount)) }
    var pendingTiktokHandle by remember { mutableStateOf("") }
    var sessionGeneration by remember { mutableStateOf(0L) }
    var allowAutomaticSignIn by rememberSaveable { mutableStateOf(currentUser == null) }

    DisposableEffect(Unit) {
        fun updateSession(auth: FirebaseAuth) {
            val next = auth.currentUser?.takeIf(::isEligibleAccount)
            if (currentUser?.uid != next?.uid) {
                sessionGeneration++
                if (currentUser != null) allowAutomaticSignIn = false
                pendingTiktokHandle = ""
            }
            currentUser = next
            // Pending Gmail verification must survive long enough to send the verification email.
            if (auth.currentUser != null && currentUser == null &&
                !ArabicNormalizer.validateAndNormalizeGmail(auth.currentUser?.email.orEmpty()).isSuccess) auth.signOut()
        }
        val listener = FirebaseAuth.AuthStateListener { updateSession(it) }
        val tokenListener = FirebaseAuth.IdTokenListener { updateSession(it) }
        Firebase.auth.addAuthStateListener(listener)
        Firebase.auth.addIdTokenListener(tokenListener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
            Firebase.auth.removeIdTokenListener(tokenListener)
        }
    }

    val openSafeHttpsUrl: (String) -> Unit = { rawUrl ->
        val trimmed = rawUrl.trim().trimEnd('/')
        val safeUrl = if (trimmed.isBlank() || trimmed == "https://www.tiktok.com") {
            UserProfile.DEFAULT_DEV_TIKTOK_URL
        } else {
            rawUrl.trim()
        }
        val host = runCatching { java.net.URI(safeUrl).host?.lowercase() }.getOrNull()
        if (ArabicNormalizer.isValidHttpsUrl(safeUrl) && safeUrl.startsWith("https://") &&
            host != null && (host == "tiktok.com" || host.endsWith(".tiktok.com"))) {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)))
            }.onFailure {
                Toast.makeText(context, "تعذّر فتح الرابط", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "الرابط غير آمن (يجب أن يبدأ بـ https://)", Toast.LENGTH_SHORT).show()
        }
    }

    val user = currentUser
    val view = LocalView.current
    val darkBackground = MaterialTheme.colorScheme.background == Color(0xFF101C28)
    DisposableEffect(user == null, darkBackground) {
        val window = context.findActivity()?.window
        if (window != null) {
            WindowInsetsControllerCompat(window, view).apply {
                isAppearanceLightStatusBars = !darkBackground
                isAppearanceLightNavigationBars = !darkBackground
            }
        }
        onDispose {}
    }

    val entryPrefs = remember { context.getSharedPreferences("entry_consent", Context.MODE_PRIVATE) }
    var consent by remember { mutableStateOf(entryPrefs.getInt("version", 0) == CONSENT_VERSION) }


    Box(modifier = Modifier.fillMaxSize()) {
        if (!consent) {
            EntryConsent {
                entryPrefs.edit().putInt("version", CONSENT_VERSION).apply()
                consent = true
            }
        } else if (user == null) {
            AuthScreen(
                allowAutomaticSignIn = allowAutomaticSignIn,
                onAuthSuccess = { handle ->
                    pendingTiktokHandle = handle
                    currentUser = Firebase.auth.currentUser?.takeIf(::isEligibleAccount)
                },
                onOpenDeveloperTikTok = { openSafeHttpsUrl(UserProfile.DEFAULT_DEV_TIKTOK_URL) }
            )
        } else {
            val uid = user.uid
            key(uid, sessionGeneration) {
                val sessionOwner = remember(uid) { com.example.background.LiveSessionHolder.owner(uid) }
                val viewModel: LiveSessionViewModel = viewModel(
                    viewModelStoreOwner = sessionOwner,
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            LiveSessionViewModel(
                                userId = uid,
                                displayName = user.displayName ?: "مضيف ترقب",
                                email = user.email ?: "",
                                initialTiktokUsername = pendingTiktokHandle.ifBlank { if (com.example.auth.isTikTokAccount(user)) user.displayName.orEmpty() else "" },
                                repository = TaraqqubRepository(context.applicationContext, uid),
                                liveGateway = DefaultTikTokLiveGateway(managedTickets = { handle ->
                                    val result = com.example.auth.AccountVerificationApi.call("getRelayTickets",
                                        org.json.JSONObject().put("handle", handle))
                                    com.example.data.live.TikTokRelayPool.managedSpecs(handle, result)
                                }),
                                securePrefs = SecurePrefs(context.applicationContext, uid),
                                appContext = context.applicationContext
                            )
                        }
                    }
                )
                SideEffect { com.example.background.LiveSessionHolder.attach(uid, viewModel) }
                TaraqqubAuthenticatedShell(
                    viewModel = viewModel,
                    onOpenSafeHttpsUrl = openSafeHttpsUrl
                )
            }
        }


    }
}

@Composable
private fun TaraqqubAuthenticatedShell(
    viewModel: LiveSessionViewModel,
    onOpenSafeHttpsUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingConnection by remember { mutableStateOf<String?>(null) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val name = pendingConnection
        pendingConnection = null
        if (name != null) {
            if (granted) viewModel.connectLiveStream(name)
            else scope.launch { snackbarHostState.showSnackbar("اسمح بإشعار البث لإدارة الاتصال عند الخروج من التطبيق.") }
        }
    }


    val guidePrefs = remember { context.getSharedPreferences("creator_guide", Context.MODE_PRIVATE) }
    val guideKey = "guide_" + (Firebase.auth.currentUser?.uid ?: "")
    var guideStep by remember { mutableStateOf(if (guidePrefs.getBoolean(guideKey, false)) -1 else 0) }
    var currentDest by remember { mutableStateOf(TaraqqubDestination.LIVE) }
    // Intentionally not saved: a fresh activity/session always starts in the creator workspace.
    var audienceMode by remember { mutableStateOf(false) }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val profileUiState by viewModel.profileState.collectAsStateWithLifecycle()
    val queueUiState by viewModel.queueState.collectAsStateWithLifecycle()
    val roundsUiState by viewModel.roundsState.collectAsStateWithLifecycle()

    val profileIssue by viewModel.profileIssue.collectAsStateWithLifecycle()
    val write by viewModel.questionWrite.collectAsStateWithLifecycle()
    val queueIssue = (queueUiState as? UiState.Error)?.message
    val accountIssue = (profileUiState as? UiState.Error)?.message ?: profileIssue
    val historyIssue = (roundsUiState as? UiState.Error)?.message
    val profile = (profileUiState as? UiState.Success)?.data ?: UserProfile()
    val queueItems = (queueUiState as? UiState.Success)?.data.orEmpty()
    val boardQueue = if (liveState.localPractice) listOf(practiceQuestion) else queueItems
    val developerTools by viewModel.developerTools.collectAsStateWithLifecycle()
    val canEnterAudience = (liveState.connectionStatus == LiveConnectionStatus.CONNECTED_LIVE &&
        queueItems.any { it.parsedStatus != com.example.data.model.QueueItemStatus.COMPLETED } &&
        queueUiState is UiState.Success && (profileUiState as? UiState.Success)?.data != null) ||
        (developerTools && liveState.connectionStatus == LiveConnectionStatus.CONNECTED_SIMULATION)
    val rounds = (roundsUiState as? UiState.Success)?.data.orEmpty()

    // Apply optional hardware FLAG_SECURE screenshot/recording protection live
    DisposableEffect(liveState.screenPrivacyEnabled) {
        val window = context.findActivity()?.window
        if (liveState.screenPrivacyEnabled) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // Keep screen awake during active live sessions or auto-reconnect so Android does not drop the socket
    val keepScreenOn = liveState.roundRunning ||
        liveState.connectionStatus == LiveConnectionStatus.CONNECTED_LIVE ||
        liveState.connectionStatus == LiveConnectionStatus.CONNECTED_SIMULATION ||
        liveState.connectionStatus == LiveConnectionStatus.CONNECTING
    DisposableEffect(keepScreenOn) {
        val window = context.findActivity()?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    if (guideStep >= 0) {
        val pages = listOf(
            "وثّق حساب بثك" to "أثبت ملكية حساب TikTok قبل تجهيز البث." ,
            "جهّز الإجابات" to "أضف الإجابات والصيغ الأخرى المقبولة. لا تحتاج إلى كتابة السؤال.",
            "جهّز شاشة العرض" to "اضبط الاسم والصورة وطريقة العرض، ثم افتح بث TikTok وافحص وصول تعليق حقيقي. بعد نجاح الاتصال انتقل إلى العرض."
        )
        val finishGuide = { guidePrefs.edit().putBoolean(guideKey, true).apply(); guideStep = -1 }
        androidx.compose.material3.AlertDialog(onDismissRequest = finishGuide, title = { Text(pages[guideStep].first) },
            text = { Text(pages[guideStep].second) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = {
                if (guideStep == pages.lastIndex) { finishGuide(); currentDest = TaraqqubDestination.LIVE }
                else guideStep++
            }) { Text(if (guideStep == pages.lastIndex) "ابدأ" else "التالي") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = finishGuide) { Text("تخطّي") } })
    }

    LaunchedEffect(viewModel, audienceMode) {
        if (!audienceMode) {
            viewModel.messages.collect { message -> snackbarHostState.showSnackbar(message) }
        } else {
            // Never display private connection/account messages on a broadcast stage.
            snackbarHostState.currentSnackbarData?.dismiss()
        }
    }

    BackHandler(enabled = audienceMode || currentDest != TaraqqubDestination.LIVE) {
        if (audienceMode) return@BackHandler
        audienceMode = false
        currentDest = TaraqqubDestination.LIVE
    }

    // Edge-to-edge contrast: white status icons on Midnight Lapis stage (LIVE), dark icons on light tabs
    val view = LocalView.current
    val isDarkTop = audienceMode || MaterialTheme.colorScheme.background == Color(0xFF101C28)
    DisposableEffect(isDarkTop, audienceMode) {
        val window = context.findActivity()?.window
        if (window != null) {
            val controller = WindowInsetsControllerCompat(window, view)
            controller.isAppearanceLightStatusBars = !isDarkTop
            controller.isAppearanceLightNavigationBars = !isDarkTop
        }
        onDispose {}
    }
    DisposableEffect(audienceMode) {
        val controller = context.findActivity()?.window?.let { WindowInsetsControllerCompat(it, view) }
        if (audienceMode) {
            controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else controller?.show(WindowInsetsCompat.Type.systemBars())
        onDispose {
            if (audienceMode) controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    if (audienceMode) {
        // Only rebuild public presentation when a visible field changes, not on
        // comment-per-second telemetry ticks or private connection messages.
        val presentation = remember(
            liveState.activeQueueItemId, liveState.activeQueueItemInstanceId, liveState.activeQueueIndex,
            liveState.roundIntegrityError, liveState.isSavingRound, liveState.roundPendingSave,
            liveState.roundFinished, liveState.roundStarted, liveState.roundRunning,
            liveState.resultRoundMode, liveState.resultQuestionLabel, liveState.currentMode, liveState.connectionStatus,
            liveState.winners, liveState.winnerDisplayMode, liveState.streamBrandName, liveState.streamLogoPath,
            boardQueue, profile.showAvatars, liveState.localPractice
        ) { buildAudiencePresentation(liveState, boardQueue, profile) }
        BroadcastAudienceScreen(presentation, onExit = {
            audienceMode = false
            currentDest = TaraqqubDestination.LIVE
        }, backgroundPath = liveState.audienceBackground, backgroundDim = liveState.audienceDim,
            onFinish = viewModel::finishAudienceRound, onNext = viewModel::startNextAudienceRound,
            onStart = viewModel::startOrResumeRound)
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useNavigationRail) FloatingPillBottomBar(currentDest, { currentDest = it },
                    Modifier.navigationBarsPadding())
            },
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 8.dp)
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            TaraqqubDestination.entries.forEach { dest ->
                                val selected = currentDest == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentDest = dest },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.routeTag)
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = currentDest,
                        transitionSpec = {
                            (fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 28 }) togetherWith
                                fadeOut(tween(150))
                        },
                        label = "tab_transition",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) { dest ->
                        when (dest) {
                            TaraqqubDestination.LIVE -> LiveBoardScreen(
                                liveState = liveState,
                                profile = profile,
                                queueItems = boardQueue,
                                syncIssue = queueIssue ?: accountIssue ?: historyIssue,
                                loading = queueUiState is UiState.Loading,
                                onRetry = viewModel::retryCloud,
                                onVerifyOwnership = viewModel::verifyAndSaveOwnership,
                                canEnterAudience = canEnterAudience,
                                onConnectLive = { handle ->
                                    if (android.os.Build.VERSION.SDK_INT >= 33 &&
                                        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                        pendingConnection = handle
                                        notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                    } else viewModel.connectLiveStream(handle)
                                },
                                onDisconnect = viewModel::disconnectStream,
                                onStartOrResumeRound = viewModel::startOrResumeRound,
                                onPauseRound = viewModel::pauseRound,
                                onResetRound = viewModel::resetCurrentRound,
                                onCompleteAndAdvance = viewModel::completeRoundAndAdvance,
                                onNavigateToQueue = { currentDest = TaraqqubDestination.QUEUE },
                                onSelectDisplayMode = viewModel::setWinnerDisplayMode,
                                onSaveStreamBrand = viewModel::saveStreamBrand,
                                onWinnerLimit = viewModel::setWinnerLimit,
                                onAudienceBackground = viewModel::setAudienceBackground,
                                onAudienceDim = viewModel::setAudienceDim,
                                onEnterAudience = { if (canEnterAudience) audienceMode = true }
                            )

                            TaraqqubDestination.QUEUE -> QueueScreen(
                                queueItems = queueItems,
                                write = write,
                                clearError = viewModel::clearWriteError,
                                syncIssue = queueIssue ?: accountIssue,
                                retry = viewModel::retryCloud,
                                loading = queueUiState is UiState.Loading,
                                activeIndex = liveState.activeQueueIndex,
                                privacyMaskEnabled = profile.privacyMaskInQueue,
                                onTogglePrivacyMask = { viewModel.updateToggleSetting("privacyMaskInQueue", it) },
                                onAddAnswer = viewModel::addQueueAnswer,
                                onAddBulkAnswers = viewModel::addBulkQueueAnswers,
                                onUpdateAnswer = viewModel::updateQueueAnswer,
                                onMoveItem = viewModel::moveQueueItem,
                                onDeleteItem = viewModel::deleteQueueItem,
                                onActivateItem = { idx ->
                                    viewModel.selectQueueIndex(idx)
                                    if (viewModel.liveState.value.activeQueueItemId == queueItems.getOrNull(idx)?.id)
                                        currentDest = TaraqqubDestination.LIVE
                                }
                            )

                            TaraqqubDestination.HISTORY -> HistoryScreen(
                                rounds = rounds,
                                syncIssue = historyIssue, retry = viewModel::retryCloud,
                                onDeleteRound = viewModel::deleteRoundHistory
                            )

                            TaraqqubDestination.SETTINGS -> SettingsScreen(
                                profile = profile,
                                developerTools = developerTools,
                                screenPrivacyEnabled = liveState.screenPrivacyEnabled,
                                syncIssue = accountIssue, retry = viewModel::retryCloud,
                                isDeletingData = liveState.isDeletingAccountData,
                                initialApiKey = remember { viewModel.loadBridgeApiKey() },
                                onToggleSetting = viewModel::updateToggleSetting,
                                onToggleScreenPrivacy = viewModel::setScreenPrivacyEnabled,
                                onSaveConnectionSettings = viewModel::saveConnectionSettings,
                                onStartCalmSimulation = {
                                    viewModel.startSimulationStream(profile.tiktokUsername, burstMode = false)
                                    currentDest = TaraqqubDestination.LIVE
                                },
                                onStartBurstSimulation = {
                                    viewModel.startSimulationStream(profile.tiktokUsername, burstMode = true)
                                    currentDest = TaraqqubDestination.LIVE
                                },
                                onOpenDeveloperTikTok = { onOpenSafeHttpsUrl(UserProfile.DEFAULT_DEV_TIKTOK_URL) },
                                onSignOut = {
                                    viewModel.teardownBeforeSignOut()
                                    signOutUser(credentialManager, scope)
                                },
                                onDeleteAllData = {
                                    viewModel.deleteAllUserDataAndSignOut { user ->
                                        reauthenticateForDeletion(context, credentialManager, user)
                                    }
                                }
                            )
                        }
                    }
                }


            }
        }
    }
}

@Composable
private fun FloatingPillBottomBar(
    currentDest: TaraqqubDestination,
    onSelect: (TaraqqubDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = androidx.compose.ui.graphics.RectangleShape
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TaraqqubDestination.entries.forEach { dest ->
                val selected = currentDest == dest
                val bgColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = tween(180), label = "nav_bg"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(180), label = "nav_tint"
                )
                val emphasis by animateFloatAsState(if (selected) 1f else .91f, tween(180), label = "nav_emphasis")
                Column(
                    modifier = Modifier.weight(1f).heightIn(min = 58.dp).clip(RoundedCornerShape(2.dp))
                        .background(bgColor).selectable(selected, onClick = { onSelect(dest) }, role = Role.Tab)
                        .padding(horizontal = 3.dp, vertical = 7.dp).testTag(dest.routeTag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
                ) {
                    Icon(if (selected) dest.selectedIcon else dest.unselectedIcon, contentDescription = null, tint = iconTint, modifier = Modifier.size(24.dp).scale(emphasis))
                    Text(dest.label, color = iconTint, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
