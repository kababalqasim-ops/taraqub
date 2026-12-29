package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.deleteCurrentFirebaseAccount
import com.example.auth.signOutUser
import com.example.data.firestore.TaraqqubRepository
import com.example.data.live.DefaultTikTokLiveGateway
import com.example.data.model.AppAppearance
import com.example.data.model.LiveConnectionStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.security.SecurePrefs
import com.example.domain.ArabicNormalizer
import com.example.domain.buildAudiencePresentation
import com.example.ui.components.TaraqqubSplashOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BroadcastAudienceScreen
import com.example.ui.screens.EntryConsentScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveBoardScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.state.LiveSessionViewModel
import com.example.ui.theme.TaraqqubTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class TaraqqubDestination(
    val routeTag: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LIVE("nav_live", "البث", Icons.Filled.EmojiEvents, Icons.Outlined.EmojiEvents),
    QUEUE("nav_queue", "الطابور", Icons.Filled.Queue, Icons.Outlined.Queue),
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
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val securePrefs = remember { SecurePrefs(applicationContext) }
            var appearance by remember { mutableStateOf(securePrefs.getAppearance()) }
            TaraqqubTheme(appearance = appearance) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TaraqqubAppRoot(
                        securePrefs = securePrefs,
                        appearance = appearance,
                        onAppearanceChange = { next ->
                            securePrefs.setAppearance(next)
                            appearance = next
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TaraqqubAppRoot(
    securePrefs: SecurePrefs,
    appearance: AppAppearance,
    onAppearanceChange: (AppAppearance) -> Unit
) {
    val context = LocalContext.current
    val firebaseReady = remember {
        runCatching {
            FirebaseApp.getInstance()
            true
        }.getOrDefault(false)
    }
    if (!firebaseReady) {
        FirebaseNotConfiguredScreen()
        return
    }

    var consentAccepted by remember {
        mutableStateOf(securePrefs.getConsentAcceptedVersion() >= SecurePrefs.CURRENT_CONSENT_VERSION)
    }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var pendingTiktokHandle by rememberSaveable { mutableStateOf("") }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val openSafeHttpsUrl: (String) -> Unit = { rawUrl ->
        val trimmed = rawUrl.trim().trimEnd('/')
        val safeUrl = if (trimmed.isBlank() || trimmed == "https://www.tiktok.com") {
            UserProfile.DEFAULT_DEV_TIKTOK_URL
        } else {
            rawUrl.trim()
        }
        if (ArabicNormalizer.isValidHttpsUrl(safeUrl) && safeUrl.startsWith("https://")) {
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
    val verifiedUser = user?.takeIf { it.isEmailVerified }
    val view = LocalView.current
    val isAppDark = when (appearance) {
        AppAppearance.DARK -> true
        AppAppearance.LIGHT -> false
        AppAppearance.SYSTEM -> isSystemInDarkTheme()
    }
    DisposableEffect(verifiedUser == null, consentAccepted, isAppDark) {
        val window = context.findActivity()?.window
        if (window != null) {
            val controller = WindowInsetsControllerCompat(window, view)
            val useDarkTop = !consentAccepted || verifiedUser == null || isAppDark
            controller.isAppearanceLightStatusBars = !useDarkTop
            controller.isAppearanceLightNavigationBars = !isAppDark
        }
        onDispose {}
    }

    var showSplash by rememberSaveable { mutableStateOf(true) }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            !consentAccepted -> {
                EntryConsentScreen(
                    onAccepted = {
                        securePrefs.setConsentAcceptedVersion(SecurePrefs.CURRENT_CONSENT_VERSION)
                        consentAccepted = true
                    }
                )
            }
            verifiedUser == null -> {
                AuthScreen(
                    onAuthSuccess = { handle ->
                        pendingTiktokHandle = handle
                        currentUser = Firebase.auth.currentUser
                    },
                    onOpenDeveloperTikTok = { openSafeHttpsUrl(UserProfile.DEFAULT_DEV_TIKTOK_URL) }
                )
            }
            else -> {
                val uid = verifiedUser.uid
                key(uid) {
                    val viewModel: LiveSessionViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                LiveSessionViewModel(
                                    userId = uid,
                                    displayName = verifiedUser.displayName ?: "مضيف ترقب",
                                    email = verifiedUser.email ?: "",
                                    initialTiktokUsername = pendingTiktokHandle,
                                    repository = TaraqqubRepository(context.applicationContext),
                                    liveGateway = DefaultTikTokLiveGateway(),
                                    securePrefs = securePrefs
                                )
                            }
                        }
                    )
                    TaraqqubAuthenticatedShell(
                        viewModel = viewModel,
                        appearance = appearance,
                        isAppDark = isAppDark,
                        onAppearanceChange = onAppearanceChange,
                        onOpenSafeHttpsUrl = openSafeHttpsUrl
                    )
                }
            }
        }

        TaraqqubSplashOverlay(
            visible = showSplash,
            onFinished = { showSplash = false }
        )
    }
}

@Composable
private fun TaraqqubAuthenticatedShell(
    viewModel: LiveSessionViewModel,
    appearance: AppAppearance,
    isAppDark: Boolean,
    onAppearanceChange: (AppAppearance) -> Unit,
    onOpenSafeHttpsUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val colors = MaterialTheme.colorScheme

    var currentDest by rememberSaveable { mutableStateOf(TaraqqubDestination.LIVE) }
    var audienceMode by rememberSaveable { mutableStateOf(false) }

    val liveState by viewModel.liveState.collectAsStateWithLifecycle()
    val profileUiState by viewModel.profileState.collectAsStateWithLifecycle()
    val queueUiState by viewModel.queueState.collectAsStateWithLifecycle()
    val roundsUiState by viewModel.roundsState.collectAsStateWithLifecycle()

    val profile = (profileUiState as? UiState.Success)?.data ?: UserProfile()
    val queueItems = (queueUiState as? UiState.Success)?.data.orEmpty()
    val rounds = (roundsUiState as? UiState.Success)?.data.orEmpty()

    val queueLoading = queueUiState is UiState.Loading
    val queueError = (queueUiState as? UiState.Error)?.message
    val roundsLoading = roundsUiState is UiState.Loading
    val roundsError = (roundsUiState as? UiState.Error)?.message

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

    val keepScreenOn = audienceMode ||
        liveState.roundRunning ||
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

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = audienceMode || currentDest != TaraqqubDestination.LIVE) {
        if (audienceMode) audienceMode = false
        else currentDest = TaraqqubDestination.LIVE
    }

    val view = LocalView.current
    val isDarkTop = audienceMode || currentDest == TaraqqubDestination.LIVE || isAppDark
    val isDarkBottom = audienceMode || isAppDark
    DisposableEffect(isDarkTop, isDarkBottom) {
        val window = context.findActivity()?.window
        if (window != null) {
            val controller = WindowInsetsControllerCompat(window, view)
            controller.isAppearanceLightStatusBars = !isDarkTop
            controller.isAppearanceLightNavigationBars = !isDarkBottom
        }
        onDispose {}
    }

    if (audienceMode) {
        val presentation = remember(liveState, queueItems, profile) {
            buildAudiencePresentation(
                state = liveState,
                queue = queueItems,
                profile = profile,
                backgroundPath = liveState.audienceBackgroundPath,
                backgroundDim = liveState.audienceDim
            )
        }
        BroadcastAudienceScreen(
            presentation = presentation,
            showAvatars = profile.showAvatars,
            onStart = viewModel::startOrResumeRound,
            onFinish = viewModel::completeRoundAndAdvance,
            onNext = {
                val nextIdx = (liveState.activeQueueIndex + 1).coerceAtMost((queueItems.size - 1).coerceAtLeast(0))
                if (queueItems.isNotEmpty()) viewModel.selectQueueIndex(nextIdx)
            },
            onExit = { audienceMode = false }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = colors.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = if (useNavigationRail) 12.dp else 86.dp)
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
                            containerColor = colors.surface,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            Spacer(Modifier.height(12.dp))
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
                                        selectedIconColor = colors.onSecondaryContainer,
                                        selectedTextColor = colors.primary,
                                        indicatorColor = colors.secondaryContainer,
                                        unselectedIconColor = colors.onSurfaceVariant,
                                        unselectedTextColor = colors.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.routeTag)
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = currentDest,
                        transitionSpec = {
                            (fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 32 }) togetherWith
                                fadeOut(tween(120))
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
                                queueItems = queueItems,
                                onConnectLive = viewModel::connectLiveStream,
                                onDisconnect = viewModel::disconnectStream,
                                onStartOrResumeRound = viewModel::startOrResumeRound,
                                onPauseRound = viewModel::pauseRound,
                                onResetRound = viewModel::resetCurrentRound,
                                onCompleteAndAdvance = viewModel::completeRoundAndAdvance,
                                onNavigateToQueue = { currentDest = TaraqqubDestination.QUEUE },
                                onSelectDisplayMode = viewModel::setWinnerDisplayMode,
                                onSaveStreamBrand = viewModel::saveStreamBrand,
                                onSaveAudienceBackground = viewModel::saveAudienceBackground,
                                onOpenAudienceScreen = { audienceMode = true }
                            )

                            TaraqqubDestination.QUEUE -> QueueScreen(
                                queueItems = queueItems,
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
                                    currentDest = TaraqqubDestination.LIVE
                                },
                                isLoading = queueLoading,
                                errorMessage = queueError
                            )

                            TaraqqubDestination.HISTORY -> HistoryScreen(
                                rounds = rounds,
                                onDeleteRound = viewModel::deleteRoundHistory,
                                isLoading = roundsLoading,
                                errorMessage = roundsError
                            )

                            TaraqqubDestination.SETTINGS -> SettingsScreen(
                                profile = profile,
                                screenPrivacyEnabled = liveState.screenPrivacyEnabled,
                                isDeletingData = liveState.isDeletingAccountData,
                                initialApiKey = liveState.bridgeApiKeyCached,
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
                                onOpenDeveloperTikTok = { onOpenSafeHttpsUrl(profile.developerTiktokUrl) },
                                onSignOut = {
                                    viewModel.teardownBeforeSignOut()
                                    signOutUser(credentialManager, scope)
                                },
                                onDeleteAllData = {
                                    viewModel.deleteAllUserDataAndSignOut(
                                        onDeleteAuthAccount = {
                                            deleteCurrentFirebaseAccount(credentialManager)
                                        },
                                        onComplete = {
                                            Toast.makeText(context, "تم حذف حسابك وجميع بياناتك نهائياً", Toast.LENGTH_LONG).show()
                                        },
                                        onRequiresRecentLogin = {
                                            signOutUser(credentialManager, scope)
                                        }
                                    )
                                },
                                matchingOptions = liveState.matchingOptions,
                                onUpdateMatchingOptions = viewModel::updateMatchingOptions,
                                roundWinnerLimit = liveState.roundWinnerLimit,
                                onUpdateRoundWinnerLimit = viewModel::updateRoundWinnerLimit,
                                appearance = appearance,
                                onAppearanceChange = onAppearanceChange,
                                isSubmittingSupport = liveState.isSubmittingSupport,
                                onSubmitSupportReport = { category, message, onSuccess ->
                                    viewModel.submitSupportReport(
                                        category = category,
                                        message = message,
                                        appVersion = BuildConfig.VERSION_NAME
                                    ) { result ->
                                        result.onSuccess { refId ->
                                            onSuccess(refId)
                                        }.onFailure { err ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    err.localizedMessage ?: "تعذّر إرسال البلاغ حالياً"
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                        }
                    }
                }

                if (!useNavigationRail) {
                    FloatingPillBottomBar(
                        currentDest = currentDest,
                        onSelect = { currentDest = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    )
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
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = colors.primary.copy(alpha = 0.14f),
                spotColor = colors.primary.copy(alpha = 0.14f)
            ),
        shape = RoundedCornerShape(24.dp),
        color = colors.surface.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TaraqqubDestination.entries.forEach { dest ->
                val isSelected = currentDest == dest
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) colors.secondaryContainer else Color.Transparent,
                    animationSpec = tween(180),
                    label = "pill_bg_${dest.name}"
                )
                val iconTint by animateColorAsState(
                    targetValue = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    animationSpec = tween(160),
                    label = "pill_tint_${dest.name}"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.06f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                    label = "pill_scale_${dest.name}"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(bgColor)
                        .clickable { onSelect(dest) }
                        .semantics { selected = isSelected }
                        .padding(vertical = 5.dp, horizontal = 4.dp)
                        .testTag(dest.routeTag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                ) {
                    Icon(
                        imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier
                            .size(21.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                    )
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = iconTint,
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
private fun FirebaseNotConfiguredScreen() {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .background(colors.secondaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = colors.onSecondaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Text(
                    text = "إعداد Firebase غير مكتمل",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "تم بناء هذه النسخة دون ملف google-services.json. لتفعيل تسجيل الدخول ومزامنة السحابة، أضف ملف الإعدادات الرسمي من مشروع Firebase إلى المجلد app/ ثم أعد البناء.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "لم تُستخدم أي مفاتيح وهمية حفاظاً على أمان التطبيق.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.primary,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
